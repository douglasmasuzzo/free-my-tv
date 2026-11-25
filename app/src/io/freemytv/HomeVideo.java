package io.freemytv;

import android.content.Context;
import android.graphics.SurfaceTexture;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.view.Surface;
import android.view.TextureView;

import java.io.IOException;

/**
 * The home screen's background video (R4): one silent looping stream for the theme's period now, from config.properties'
 * video_light, video_sunset, video_dark and video_late. Android TV only (LG and Samsung keep the gradient).
 *
 * <p>It is a TextureView HomeView lays out under the sky layer, so a pick's photo (drawn by that layer) still covers
 * it, and the gradient shows until the video's first frame does: without a URL for the period, on a low-Ram TV, or on
 * any failure the view stays transparent and drawLightSky draws the gradient as it always did. Nothing waits on the
 * network on the main thread — the URL is opened by prepareAsync, so the arrows and OK keep answering while it loads.
 */
final class HomeVideo extends TextureView implements TextureView.SurfaceTextureListener {
    /** No first frame by then: the codec or the URL isn't playing, so fall back to the gradient rather than wait. */
    private static final long FIRST_FRAME_MS = 5_000;

    /** Called when a frame reaches the screen, and when the video stops: the sky layer redraws either way. */
    private final Runnable rendering;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable giveUp = this::noFirstFrame;

    private Surface surface;         // the SurfaceTexture's surface, released with the player
    private MediaPlayer player;
    private String want = "";        // the period's URL ("" = no video for it, the gradient)
    private boolean paused;          // another app is in front (or the screen is off): no decoding, same URL
    private boolean onScreen;        // a frame has reached the screen: drawLightSky then leaves the background to it
    private int videoW, videoH;      // the codec's size, once it says it (0 before that)

    HomeVideo(Context c, Runnable rendering) {
        super(c);
        this.rendering = rendering;
        setSurfaceTextureListener(this);
        setOpaque(false);   // nothing to show yet is transparent: the gradient is drawn over it either way
        setFocusable(false);
        setClickable(false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    /** The period's URL to play now ("" for none): a change stops what plays and starts the new one. */
    void period(String url) {
        if (url == null) url = "";
        if (url.equals(want)) return;
        want = url;
        stop();
        start();
    }

    /** Another app took the screen: stop decoding, keep the URL (resume() starts it again from the top). */
    void pause() {
        if (paused) return;
        paused = true;
        stop();
    }

    /** The home screen is back: play the period's URL again. */
    void resume() {
        if (!paused) return;
        paused = false;
        start();
    }

    /** Whether a frame is on screen. */
    boolean onScreen() {
        return onScreen;
    }

    /** The video's own size, once the codec says it; 0 before that (HomeView then lays the view out as the screen). */
    int videoWidth() {
        return videoW;
    }

    int videoHeight() {
        return videoH;
    }

    /** The URL the player is for: the one period() was last given. */
    String url() {
        return want;
    }

    private void start() {
        if (surface == null || player != null || want.isEmpty() || paused) return;
        try {
            MediaPlayer mp = new MediaPlayer();
            player = mp;   // first: a throw below then releases it in stop()
            mp.setAudioAttributes(new AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
                    .setUsage(AudioAttributes.USAGE_MEDIA).build());
            mp.setDataSource(getContext(), Uri.parse(want));
            mp.setSurface(surface);
            mp.setLooping(true);
            mp.setVolume(0, 0);   // never a sound
            mp.setOnVideoSizeChangedListener((p, w, h) -> {
                if (p != player || w <= 0 || h <= 0) return;
                videoW = w;
                videoH = h;
                requestLayout();   // the centre-crop follows the video's own aspect
            });
            mp.setOnPreparedListener(p -> {
                if (p != player) return;
                p.start();
                handler.postDelayed(giveUp, FIRST_FRAME_MS);
            });
            mp.setOnInfoListener((p, what, extra) -> {
                if (what == MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) firstFrame();
                return true;
            });
            mp.setOnErrorListener((p, what, extra) -> {
                handler.post(() -> fail("won't play (" + what + "/" + extra + ")"));
                return true;
            });
            mp.prepareAsync();   // the network on its own thread: the remote keeps answering
        } catch (IOException | RuntimeException e) {   // a URL the codec refuses before it even starts
            fail("won't play (" + e.getMessage() + ")");
        }
    }

    /** Nothing reached the screen in time: treat it as the failure it is and let the gradient show. */
    private void noFirstFrame() {
        if (!onScreen) fail("no first frame in " + FIRST_FRAME_MS / 1000 + " s");
    }

    private void fail(String why) {
        AppLog.w("background video " + want + ": " + why);
        stop();
    }

    /** The first frame is on screen: the sky layer redraws and leaves the background to the video. */
    private void firstFrame() {
        if (onScreen) return;
        onScreen = true;
        handler.removeCallbacks(giveUp);
        rendering.run();
    }

    private void stop() {
        handler.removeCallbacks(giveUp);
        MediaPlayer p = player;
        player = null;
        videoW = videoH = 0;
        boolean wasOnScreen = onScreen;
        onScreen = false;
        if (p != null) {
            try {
                p.reset();   // a player still preparing throws on stop(); release alone is always safe
            } catch (RuntimeException ignored) {
            }
            p.release();
        }
        if (wasOnScreen) rendering.run();   // the sky layer draws the gradient again
    }

    @Override public void onSurfaceTextureAvailable(SurfaceTexture st, int width, int height) {
        surface = new Surface(st);
        start();
    }

    @Override public void onSurfaceTextureSizeChanged(SurfaceTexture st, int width, int height) {
    }

    @Override public void onSurfaceTextureUpdated(SurfaceTexture st) {
        firstFrame();   // the texture now holds a frame, so the view draws it
    }

    @Override public boolean onSurfaceTextureDestroyed(SurfaceTexture st) {
        stop();
        if (surface != null) {
            surface.release();
            surface = null;
        }
        return true;   // the SurfaceTexture is TextureView's to release with the view
    }
}

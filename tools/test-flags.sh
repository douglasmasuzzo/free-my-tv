#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
mkdir -p out/flags-tests
"${JAVA_HOME:+$JAVA_HOME/bin/}javac" -encoding UTF-8 -d out/flags-tests \
  app/src/io/freemytv/TestFlags.java tests/TestFlagsTest.java
"${JAVA_HOME:+$JAVA_HOME/bin/}java" -cp out/flags-tests io.freemytv.TestFlagsTest

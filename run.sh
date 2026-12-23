#!/bin/bash
# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Brian Lantz

# Starts the Trivia Quiz in the foreground (launchd supervises it:
# deploy/net.blantz.trivia-quiz.plist). Runs the jar next to this script (deployed: ~/ai-env/trivia-quiz)
# or build/libs (dev).
set -euo pipefail
DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
JAR="$(ls -1 "$DIR"/trivia-quiz-*.jar "$DIR"/build/libs/trivia-quiz-*.jar 2>/dev/null | head -1 || true)"
[[ -n "$JAR" ]] || { echo "No trivia-quiz jar next to $DIR or in build/libs" >&2; exit 1; }
mkdir -p "$DIR/logs"
[[ -e "$DIR/logs/trivia-quiz.log" ]] && mv "$DIR/logs/trivia-quiz.log" "$DIR/logs/trivia-quiz.log.last"
# A ceiling on the heap: without one Java takes a quarter of the machine (30 GB on defiant) as
# its limit, so a leak or a request built to use memory could grow that far beside the models.
# Word Search, much the same kind of app, used 128 MB at most in two weeks (cluster-build#47). At the ceiling the app stops and
# launchd starts it again, rather than carrying on after an OutOfMemoryError in some thread.
exec java -Xmx256m -XX:+ExitOnOutOfMemoryError -jar "$JAR" "$@" >"$DIR/logs/trivia-quiz.log" 2>&1 </dev/null

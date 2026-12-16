#!/bin/bash
# Restarts the Trivia Quiz (launchd daemon com.lantz.trivia-quiz) and waits for its
# health endpoint.
exec "$(dirname "$0")/../cluster-build/ops/restart-service.sh" com.lantz.trivia-quiz \
  http://localhost:8098/actuator/health 'trivia-quiz-.*\.jar'

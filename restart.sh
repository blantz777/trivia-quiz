#!/bin/bash
# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Brian Lantz

# Restarts the Trivia Quiz (launchd daemon net.blantz.trivia-quiz) and waits for its
# health endpoint.
exec "$(dirname "$0")/../cluster-build/ops/restart-service.sh" net.blantz.trivia-quiz \
  http://localhost:8098/actuator/health 'trivia-quiz-.*\.jar'

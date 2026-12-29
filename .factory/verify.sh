#!/usr/bin/env bash
set -euo pipefail

# Deterministic Android verification gate for SafeQrInspector (exit 0 = green)
./gradlew ktlintCheck testDebugUnitTest --no-daemon

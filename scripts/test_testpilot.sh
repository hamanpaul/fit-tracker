#!/usr/bin/env bash
# Test suite for testpilot.sh

set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
TESTPILOT_BIN="$SCRIPT_DIR/testpilot.sh"

echo "[TestPilot-Test] Running test suite for testpilot.sh..."

# Test 1: --help
if ! "$TESTPILOT_BIN" --help | grep -q "TestPilot — Automated PR Verification Tool"; then
    echo "FAIL: --help output missing header" >&2
    exit 1
fi
echo "PASS: Test 1 (--help)"

# Test 2: Invalid option
if "$TESTPILOT_BIN" --invalid-flag 2>/dev/null; then
    echo "FAIL: expected non-zero exit for invalid flag" >&2
    exit 1
fi
echo "PASS: Test 2 (invalid option)"

# Test 3: Invalid commit
if "$TESTPILOT_BIN" --commit invalid_commit_hash 2>/dev/null; then
    echo "FAIL: expected non-zero exit for invalid commit" >&2
    exit 1
fi
echo "PASS: Test 3 (invalid commit)"

# Test 4: --pr 58 --dry-run
PR_OUTPUT="$("$TESTPILOT_BIN" --pr 58 --dry-run)"
if ! echo "$PR_OUTPUT" | grep -q "Target Commit: 8b2d8778f99359a417c0bc14556bfb00a8a1a150"; then
    echo "FAIL: --pr 58 did not resolve target commit 8b2d8778" >&2
    exit 1
fi
echo "PASS: Test 4 (--pr 58)"

# Test 5: --recent 1 --dry-run
RECENT_OUTPUT="$("$TESTPILOT_BIN" --recent 1 --dry-run)"
if ! echo "$RECENT_OUTPUT" | grep -q "Target Commit:"; then
    echo "FAIL: --recent 1 did not output target commit" >&2
    exit 1
fi
echo "PASS: Test 5 (--recent 1)"

# Test 6: --test-class FQCN --dry-run
CLASS_OUTPUT="$("$TESTPILOT_BIN" --dry-run -C com.example.MyTest)"
if ! echo "$CLASS_OUTPUT" | grep -q -- "-Pandroid.testInstrumentationRunnerArguments.class=com.example.MyTest"; then
    echo "FAIL: --test-class argument missing from gradle command" >&2
    exit 1
fi
echo "PASS: Test 6 (--test-class FQCN)"

# Test 7: --skip-emulator --jvm-fallback --dry-run
JVM_OUTPUT="$("$TESTPILOT_BIN" --skip-emulator --jvm-fallback --dry-run)"
if ! echo "$JVM_OUTPUT" | grep -q "Execution Mode: jvm"; then
    echo "FAIL: --jvm-fallback mode was not set to jvm" >&2
    exit 1
fi
echo "PASS: Test 7 (--jvm-fallback)"

# Test 8: 只接了手機時不自動選用，指定 ANDROID_SERIAL 才會用；Gradle 只收到選到的那一台
FAKE="$(mktemp -d)"
trap 'rm -rf "$FAKE"' EXIT
printf '#!/bin/sh\necho "List of devices attached"\nprintf "PHONE1\\tdevice\\nemulator-5556\\toffline\\n"\n' > "$FAKE/adb"
chmod +x "$FAKE/adb"
run_with_phone() {
    ANDROID_HOME="$FAKE" ANDROID_SDK_ROOT="$FAKE" PATH="$FAKE:$PATH" "$TESTPILOT_BIN" --skip-emulator --jvm-fallback --dry-run
}
PHONE_OUTPUT="$(run_with_phone)"
if ! echo "$PHONE_OUTPUT" | grep -q "Execution Mode: jvm"; then
    echo "FAIL: a physical phone was picked automatically" >&2
    exit 1
fi
SERIAL_OUTPUT="$(ANDROID_SERIAL=PHONE1 run_with_phone)"
if ! echo "$SERIAL_OUTPUT" | grep -q "Target Device: PHONE1"; then
    echo "FAIL: ANDROID_SERIAL was not honoured" >&2
    exit 1
fi
echo "PASS: Test 8 (physical phone needs ANDROID_SERIAL)"

echo "[TestPilot-Test] ALL 8 TESTS PASSED!"

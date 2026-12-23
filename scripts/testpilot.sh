#!/usr/bin/env bash
# testpilot.sh - TestPilot verification plugin script for validating merged PR commits on Android emulator/connected device.
# Part of Issue #57.

set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "$SCRIPT_DIR/.." && pwd)"

# Default settings
COMMIT=""
PR_NUM=""
RECENT_N=1
AVD_NAME=""
TIMEOUT=300
DRY_RUN=false
SKIP_EMULATOR=false
JVM_FALLBACK=false
TEST_CLASS=""
TARGET_COMMIT=""
COMMIT_INFO=""
RUN_MODE="connected"
DEVICE_SERIAL=""
ADB_BIN=""
EMULATOR_BIN=""

usage() {
    cat <<'USAGE_EOF'
TestPilot — Automated PR Verification Tool on Android Emulator/Device

Usage:
  ./scripts/testpilot.sh [OPTIONS]

Options:
  -c, --commit <HASH>       Specify a commit hash to verify.
  -p, --pr <PR_NUM>         Specify PR number to find its merged commit.
  -r, --recent <N>          Verify the N-th recent merged PR commit (default: 1).
  -a, --avd <AVD_NAME>      Specify Android AVD name to launch if no device is connected.
  -t, --timeout <SECONDS>   Timeout in seconds for emulator boot (default: 300).
  -C, --test-class <FQCN>   Run specific instrumentation test class.
  -n, --dry-run             Parse commit and emulator status, show plan without running gradle.
  -s, --skip-emulator       Do not auto-launch emulator if no device is connected.
  -j, --jvm-fallback        Fallback to JVM tests if no emulator/device is connected.
  -h, --help                Show this help message.

Only emulators are picked automatically: the tests uninstall the app and its training records.
Set ANDROID_SERIAL=<serial> to run on any other connected device.

Examples:
  ./scripts/testpilot.sh --dry-run
  ./scripts/testpilot.sh --recent 1
  ./scripts/testpilot.sh --pr 58
  ./scripts/testpilot.sh --commit 8b2d8778f99359a417c0bc14556bfb00a8a1a150
  ./scripts/testpilot.sh -C com.hamanpaul.healthintegrator.data.TrainingDaoTest
USAGE_EOF
    exit 0
}

parse_args() {
    while [[ $# -gt 0 ]]; do
        case "$1" in
            -c|--commit)
                COMMIT="$2"
                shift 2
                ;;
            -p|--pr)
                PR_NUM="$2"
                shift 2
                ;;
            -r|--recent)
                RECENT_N="$2"
                shift 2
                ;;
            -a|--avd)
                AVD_NAME="$2"
                shift 2
                ;;
            -t|--timeout)
                TIMEOUT="$2"
                shift 2
                ;;
            -C|--test-class)
                TEST_CLASS="$2"
                shift 2
                ;;
            -n|--dry-run)
                DRY_RUN=true
                shift
                ;;
            -s|--skip-emulator)
                SKIP_EMULATOR=true
                shift
                ;;
            -j|--jvm-fallback)
                JVM_FALLBACK=true
                shift
                ;;
            -h|--help)
                usage
                ;;
            *)
                echo "ERROR: Unknown option '$1'" >&2
                echo "Use --help for usage details." >&2
                exit 1
                ;;
        esac
    done
}

setup_android_env() {
    if [[ -z "${ANDROID_HOME:-}" ]]; then
        if [[ -d "${ANDROID_SDK_ROOT:-}" ]]; then
            export ANDROID_HOME="$ANDROID_SDK_ROOT"
        else
            for candidate in "$HOME/android-dev" "$HOME/Android/Sdk" "$HOME/Library/Android/sdk" "/usr/local/lib/android/sdk"; do
                if [[ -d "$candidate" ]]; then
                    export ANDROID_HOME="$candidate"
                    export ANDROID_SDK_ROOT="$candidate"
                    break
                fi
            done
        fi
    fi

    if [[ -n "${ANDROID_HOME:-}" ]]; then
        export PATH="$ANDROID_HOME/platform-tools:$ANDROID_HOME/emulator:$PATH"
    fi

    if command -v adb >/dev/null 2>&1; then
        ADB_BIN="$(command -v adb)"
    elif [[ -n "${ANDROID_HOME:-}" && -x "$ANDROID_HOME/platform-tools/adb" ]]; then
        ADB_BIN="$ANDROID_HOME/platform-tools/adb"
    else
        ADB_BIN=""
    fi

    if command -v emulator >/dev/null 2>&1; then
        EMULATOR_BIN="$(command -v emulator)"
    elif [[ -n "${ANDROID_HOME:-}" && -x "$ANDROID_HOME/emulator/emulator" ]]; then
        EMULATOR_BIN="$ANDROID_HOME/emulator/emulator"
    else
        EMULATOR_BIN=""
    fi
}

resolve_target_commit() {
    cd "$REPO_ROOT"
    if [[ -n "$COMMIT" ]]; then
        TARGET_COMMIT="$(git rev-parse --verify "$COMMIT" 2>/dev/null || true)"
        if [[ -z "$TARGET_COMMIT" ]]; then
            echo "ERROR: Invalid commit hash '$COMMIT'" >&2
            exit 1
        fi
    elif [[ -n "$PR_NUM" ]]; then
        TARGET_COMMIT="$(git log --all --grep="(#${PR_NUM})" -n 1 --format="%H" 2>/dev/null || true)"
        if [[ -z "$TARGET_COMMIT" ]]; then
            TARGET_COMMIT="$(git log --all --grep="Merge pull request #${PR_NUM}" -n 1 --format="%H" 2>/dev/null || true)"
        fi
        if [[ -z "$TARGET_COMMIT" ]]; then
            echo "ERROR: Could not resolve PR #${PR_NUM} to a git commit." >&2
            exit 1
        fi
    else
        local merges
        mapfile -t merges < <(git log --all --grep="(#" --format="%H" -n 20 2>/dev/null || true)
        if [[ ${#merges[@]} -eq 0 ]]; then
            mapfile -t merges < <(git log --merges --format="%H" -n 20 2>/dev/null || true)
        fi

        if [[ ${#merges[@]} -ge "$RECENT_N" && "$RECENT_N" -gt 0 ]]; then
            TARGET_COMMIT="${merges[$((RECENT_N - 1))]}"
        else
            TARGET_COMMIT="$(git rev-parse HEAD)"
        fi
    fi

    COMMIT_INFO="$(git log -n 1 --format="Hash: %H%nSubject: %s%nAuthor: %an <%ae>%nDate: %ad" "$TARGET_COMMIT")"
}

# 測試結束會移除 app 與裡面的訓練紀錄，所以只自動選模擬器；手機等其他裝置必須用 ANDROID_SERIAL 指定。
find_device() {
    local serials
    serials="$("$ADB_BIN" devices 2>/dev/null | awk '$2 == "device" {print $1}')"
    if [[ -n "${ANDROID_SERIAL:-}" ]]; then
        grep -xF -- "$ANDROID_SERIAL" <<<"$serials" || true
    else
        grep -m 1 '^emulator-' <<<"$serials" || true
    fi
}

# 沒有模擬器可用：退回 JVM 測試；dry-run 只顯示計畫；否則結束。
no_emulator() {
    if [[ "$JVM_FALLBACK" == true ]]; then
        echo "[TestPilot] Warning: $1 Falling back to JVM tests."
        RUN_MODE="jvm"
    elif [[ "$DRY_RUN" == true ]]; then
        echo "[TestPilot] Warning: $1"
        RUN_MODE="connected"
        DEVICE_SERIAL="none"
    else
        echo "ERROR: $1 Set ANDROID_SERIAL to use another connected device." >&2
        exit 1
    fi
}

ensure_device_ready() {
    setup_android_env

    if [[ -z "$ADB_BIN" ]]; then
        if [[ "$JVM_FALLBACK" == true ]]; then
            echo "[TestPilot] Warning: adb tool not found. Falling back to JVM unit tests."
            RUN_MODE="jvm"
            return 0
        fi
        echo "ERROR: adb executable not found. Please set ANDROID_HOME or install Android platform-tools." >&2
        exit 1
    fi

    DEVICE_SERIAL="$(find_device)"
    if [[ -n "$DEVICE_SERIAL" ]]; then
        echo "[TestPilot] Connected device/emulator found: $DEVICE_SERIAL"
        RUN_MODE="connected"
        return 0
    fi

    if [[ -n "${ANDROID_SERIAL:-}" ]]; then
        echo "ERROR: ANDROID_SERIAL device '$ANDROID_SERIAL' is not connected." >&2
        exit 1
    fi

    if [[ "$SKIP_EMULATOR" == true ]]; then
        if [[ "$JVM_FALLBACK" == true ]]; then
            echo "[TestPilot] No connected emulator found (--skip-emulator active; set ANDROID_SERIAL to use another device). Falling back to JVM tests."
            RUN_MODE="jvm"
            return 0
        else
            echo "ERROR: No connected emulator found and --skip-emulator flag is active. Set ANDROID_SERIAL to use another device." >&2
            exit 1
        fi
    fi

    if [[ -z "$EMULATOR_BIN" ]]; then
        no_emulator "Android emulator binary not found."
        return 0
    fi

    local avd_list
    avd_list="$("$EMULATOR_BIN" -list-avds 2>/dev/null || true)"
    if [[ -z "$avd_list" ]]; then
        no_emulator "No Android Virtual Devices (AVDs) found to auto-launch."
        return 0
    fi

    if [[ -z "$AVD_NAME" ]]; then
        AVD_NAME="$(echo "$avd_list" | head -n 1)"
    fi

    echo "[TestPilot] Selected AVD: $AVD_NAME"
    if [[ "$DRY_RUN" == true ]]; then
        RUN_MODE="connected"
        DEVICE_SERIAL="emulator-5554 (simulated)"
        return 0
    fi

    echo "[TestPilot] Auto-launching Android emulator AVD '$AVD_NAME'..."
    "$EMULATOR_BIN" -avd "$AVD_NAME" -no-snapshot-load -no-boot-anim >/dev/null 2>&1 &
    
    echo "[TestPilot] Waiting for emulator device to attach (timeout ${TIMEOUT}s)..."
    local start_time elapsed boot_completed
    start_time=$(date +%s)

    while true; do
        elapsed=$(( $(date +%s) - start_time ))
        if [[ $elapsed -ge $TIMEOUT ]]; then
            echo "ERROR: Emulator boot timed out after ${TIMEOUT}s." >&2
            exit 1
        fi

        DEVICE_SERIAL="$(find_device)"
        boot_completed=""
        if [[ -n "$DEVICE_SERIAL" ]]; then
            boot_completed="$("$ADB_BIN" -s "$DEVICE_SERIAL" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r\n' || true)"
        fi
        if [[ "$boot_completed" == "1" ]]; then
            echo "[TestPilot] Emulator ready after ${elapsed}s."
            break
        fi
        sleep 2
    done

    RUN_MODE="connected"
}

run_verification() {
    echo "=================================================="
    echo " [TestPilot] Merged PR Verification"
    echo " Target Commit: $TARGET_COMMIT"
    echo "$COMMIT_INFO"
    echo " Execution Mode: $RUN_MODE"
    if [[ "$RUN_MODE" == "connected" ]]; then
        echo " Target Device: ${DEVICE_SERIAL:-unknown}"
    fi
    echo "=================================================="

    local gradle_cmd=("$REPO_ROOT/tools/android-gradle")
    if [[ ! -x "${gradle_cmd[0]}" ]]; then
        gradle_cmd=("$REPO_ROOT/gradlew")
    fi

    local gradle_args=()
    if [[ "$RUN_MODE" == "connected" ]]; then
        gradle_args+=(":app:connectedDebugAndroidTest")
        if [[ -n "$TEST_CLASS" ]]; then
            gradle_args+=("-Pandroid.testInstrumentationRunnerArguments.class=$TEST_CLASS")
        fi
    else
        gradle_args+=(":app:testDebugUnitTest" ":app:assembleDebug")
    fi

    if [[ "$DRY_RUN" == true ]]; then
        echo "[TestPilot] Dry-run mode. Command to execute:"
        echo "  ${gradle_cmd[*]} ${gradle_args[*]}"
        echo "[TestPilot] Dry-run complete."
        exit 0
    fi

    # Gradle 預設會在每一台連線裝置上跑測試，這裡限定只用選到的那一台。
    if [[ "$RUN_MODE" == "connected" ]]; then
        export ANDROID_SERIAL="$DEVICE_SERIAL"
    fi

    echo "[TestPilot] Running: ${gradle_cmd[*]} ${gradle_args[*]}"
    "${gradle_cmd[@]}" "${gradle_args[@]}"
    echo "[TestPilot] SUCCESS: Verification passed for commit $TARGET_COMMIT."
}

main() {
    parse_args "$@"
    resolve_target_commit
    ensure_device_ready
    run_verification
}

main "$@"

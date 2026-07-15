#!/usr/bin/env python3
"""Validate the static contract of the Android instrumented CI job."""

from __future__ import annotations

import re
import sys
from pathlib import Path


WORKFLOW = Path(__file__).resolve().parents[1] / ".github/workflows/android-ci.yml"


def main(workflow: Path = WORKFLOW) -> int:
    text = workflow.read_text(encoding="utf-8")
    unit_job_match = re.search(
        r"(?ms)^  unit-tests:\s*\n(?P<body>.*?)(?=^  [A-Za-z0-9_-]+:\s*$|\Z)",
        text,
    )
    if unit_job_match is None:
        print("FAIL: missing unit-tests job", file=sys.stderr)
        return 1

    job_match = re.search(
        r"(?ms)^  instrumented-tests:\s*\n(?P<body>.*?)(?=^  [A-Za-z0-9_-]+:\s*$|\Z)",
        text,
    )
    if job_match is None:
        print("FAIL: missing instrumented-tests job", file=sys.stderr)
        return 1

    body = job_match.group("body")
    unit_body = unit_job_match.group("body")
    required: tuple[tuple[str, str], ...] = (
        ("Ubuntu runner", "runs-on: ubuntu-latest"),
        ("25-minute timeout", "timeout-minutes: 25"),
        ("independent job", "needs:"),
        ("KVM udev rule", "static_node=kvm"),
        ("KVM rule reload", "udevadm control --reload-rules"),
        ("KVM device trigger", "udevadm trigger --name-match=kvm"),
        (
            "exact emulator action release",
            "uses: reactivecircus/android-emulator-runner@v2.38.0",
        ),
        ("API 29 emulator", "api-level: 29"),
        ("x86_64 emulator", "arch: x86_64"),
        ("disabled animations", "disable-animations: true"),
        (
            "connected debug test task",
            "script: ./gradlew :app:connectedDebugAndroidTest --stacktrace",
        ),
        ("report uploader", "uses: actions/upload-artifact@v4"),
        ("always upload reports", "if: always()"),
        (
            "HTML report path",
            "app/build/reports/androidTests/connected/**",
        ),
        (
            "XML result path",
            "app/build/outputs/androidTest-results/connected/**",
        ),
        ("seven-day retention", "retention-days: 7"),
        ("missing report warning", "if-no-files-found: warn"),
    )

    failures: list[str] = []
    contract_command = "run: python3 tools/check_android_ci_workflow.py"
    contract_position = unit_body.find(contract_command)
    if contract_position == -1:
        failures.append("unit-tests job must execute the workflow contract check")
    else:
        first_gradle_position = unit_body.find("./gradlew")
        if first_gradle_position != -1 and contract_position > first_gradle_position:
            failures.append(
                "unit-tests must execute the workflow contract check before ./gradlew"
            )
    for label, needle in required:
        if label == "independent job":
            if needle in body:
                failures.append("instrumented-tests must not declare needs:")
        elif needle not in body:
            failures.append(f"missing {label}: {needle}")

    if failures:
        for failure in failures:
            print(f"FAIL: {failure}", file=sys.stderr)
        return 1

    print("PASS: android-ci instrumented job contract satisfied")
    return 0


if __name__ == "__main__":
    if len(sys.argv) > 2:
        print(f"usage: {Path(sys.argv[0]).name} [workflow]", file=sys.stderr)
        raise SystemExit(2)
    selected_workflow = Path(sys.argv[1]) if len(sys.argv) == 2 else WORKFLOW
    raise SystemExit(main(selected_workflow))

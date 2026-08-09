#!/usr/bin/env python3
"""Run the original installed fitness-logo gate after package verification."""

from __future__ import annotations

import argparse
import os
import subprocess
import sys
from pathlib import Path


def parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser()
    parser.add_argument("--project", type=Path, required=True)
    return parser.parse_args()


def find_skill() -> Path:
    candidates: list[Path] = []
    configured = os.environ.get("FITNESS_LOGO_PIPELINE_DIR")
    if configured:
        candidates.append(Path(configured))
    candidates.extend(
        [
            Path.home() / ".agents/skills/fitness-action-logo-pipeline",
            Path.home() / ".codex/skills/fitness-action-logo-pipeline",
        ]
    )
    for candidate in candidates:
        if (candidate / "tools/fitness_logo_gate.py").is_file() and (
            candidate / "tools/validate_skill_package.py"
        ).is_file():
            return candidate
    raise SystemExit(
        "fitness-action-logo-pipeline is required; set "
        "FITNESS_LOGO_PIPELINE_DIR to its package directory"
    )


def run(command: list[str]) -> None:
    completed = subprocess.run(command, check=False)
    if completed.returncode:
        raise SystemExit(completed.returncode)


def main() -> int:
    args = parse_args()
    skill = find_skill()
    run(
        [
            sys.executable,
            str(skill / "tools/validate_skill_package.py"),
            str(skill),
        ]
    )
    run(
        [
            sys.executable,
            str(skill / "tools/fitness_logo_gate.py"),
            "--project",
            str(args.project.resolve()),
            "--fail-on",
            "major",
            "--detail",
        ]
    )
    return 0


if __name__ == "__main__":
    raise SystemExit(main())

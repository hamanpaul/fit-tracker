#!/usr/bin/env python3
"""Run the pinned repository-owned snapshot of the fitness-logo gate."""

from __future__ import annotations

import argparse
import hashlib
import subprocess
import sys
from pathlib import Path


BUNDLED_GATE = Path(__file__).with_name("fitness_logo_gate.py")
BUNDLED_GATE_SHA256 = "cc4e8eb138f385ba26c6df86bcf587dac9232d93a51e21e6ae1a77334fcdd969"


def parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser()
    parser.add_argument("--project", type=Path, required=True)
    return parser.parse_args()


def verified_bundled_gate() -> Path:
    try:
        actual = hashlib.sha256(BUNDLED_GATE.read_bytes()).hexdigest()
    except OSError as exc:
        raise SystemExit(f"cannot read pinned fitness-logo gate: {exc}") from exc
    if actual != BUNDLED_GATE_SHA256:
        raise SystemExit(
            "pinned fitness-logo gate hash mismatch: "
            f"expected {BUNDLED_GATE_SHA256}, got {actual}"
        )
    return BUNDLED_GATE


def run(command: list[str]) -> None:
    completed = subprocess.run(command, check=False)
    if completed.returncode:
        raise SystemExit(completed.returncode)


def main() -> int:
    args = parse_args()
    gate = verified_bundled_gate()
    run(
        [
            sys.executable,
            str(gate),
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

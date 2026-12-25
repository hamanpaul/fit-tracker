#!/usr/bin/env python3
"""Run the pinned repository-owned snapshot of the fitness-logo gate.

Decoding the PNGs in pure Python takes about 25 minutes on one core, so the
images are inspected in parallel first. The pinned gate itself is unchanged and
still makes every decision.
"""

from __future__ import annotations

import argparse
import hashlib
import multiprocessing
import os
import sys
import types
from pathlib import Path


BUNDLED_GATE = Path(__file__).with_name("fitness_logo_gate.py")
BUNDLED_GATE_SHA256 = "cc4e8eb138f385ba26c6df86bcf587dac9232d93a51e21e6ae1a77334fcdd969"


def parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser()
    parser.add_argument("--project", type=Path, required=True)
    return parser.parse_args()


def load_verified_gate() -> types.ModuleType:
    try:
        source = BUNDLED_GATE.read_bytes()
    except OSError as exc:
        raise SystemExit(f"cannot read pinned fitness-logo gate: {exc}") from exc
    actual = hashlib.sha256(source).hexdigest()
    if actual != BUNDLED_GATE_SHA256:
        raise SystemExit(
            "pinned fitness-logo gate hash mismatch: "
            f"expected {BUNDLED_GATE_SHA256}, got {actual}"
        )
    # Execute the bytes that were just verified; a regular import could pick up a stale .pyc.
    gate = types.ModuleType("fitness_logo_gate")
    gate.__file__ = str(BUNDLED_GATE)
    sys.modules[gate.__name__] = gate
    exec(compile(source, str(BUNDLED_GATE), "exec"), gate.__dict__)
    return gate


def inspect(path: Path):
    """Return the stats, or the exception for the gate to report as usual."""
    try:
        return sys.modules["fitness_logo_gate"].inspect_image(path)
    except Exception as exc:
        return exc


def inspect_in_parallel(gate: types.ModuleType, project: Path) -> None:
    images = sorted((project / "images").glob("*.png"))
    workers = max(1, (os.cpu_count() or 1) // 2)
    with multiprocessing.get_context("fork").Pool(workers) as pool:
        inspected = dict(zip(images, pool.map(inspect, images, chunksize=4)))
    inspect_one = gate.inspect_image

    def lookup(path: Path):
        result = inspected[path] if path in inspected else inspect_one(path)
        if isinstance(result, Exception):
            raise result
        return result

    gate.inspect_image = lookup


def main() -> int:
    project = parse_args().project.resolve()
    gate = load_verified_gate()
    inspect_in_parallel(gate, project)
    return gate.main(["--project", str(project), "--fail-on", "major", "--detail"])


if __name__ == "__main__":
    raise SystemExit(main())

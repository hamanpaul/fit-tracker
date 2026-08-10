#!/usr/bin/env python3
"""Create stable, non-overlapping exercise batches for issue #63 logo work.

The output contains the complete exercise metadata needed to write a movement
contract without consulting the third-party photographs.  Re-running the tool
is deterministic as long as ``exercises.json`` is unchanged.
"""

from __future__ import annotations

import argparse
import json
import re
from pathlib import Path


REPO_ROOT = Path(__file__).resolve().parents[1]
DEFAULT_SOURCE = REPO_ROOT / "app/src/main/assets/exercises.json"
DEFAULT_OUTPUT = REPO_ROOT / "artwork/fitness-action-logos/batches"
LOGO_ID_RE = re.compile(r"^\d{2}-[a-z0-9]+(?:-[a-z0-9]+)*$")


def logo_id(batch: int, source_exercise_id: str) -> str:
    """Return the gate-compatible ID while preserving source IDs separately."""

    slug = re.sub(r"[^a-z0-9]+", "-", source_exercise_id.lower()).strip("-")
    value = f"{batch:02d}-{slug}"
    if not LOGO_ID_RE.fullmatch(value):
        raise ValueError(f"cannot derive a valid logo ID from {source_exercise_id!r}")
    return value


def parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser()
    parser.add_argument("--source", type=Path, default=DEFAULT_SOURCE)
    parser.add_argument("--output", type=Path, default=DEFAULT_OUTPUT)
    parser.add_argument("--batch-count", type=int, default=11)
    parser.add_argument("--exclude", action="append", default=["Barbell_Squat"])
    return parser.parse_args()


def main() -> int:
    args = parse_args()
    if args.batch_count < 1:
        raise SystemExit("--batch-count must be positive")

    exercises = json.loads(args.source.read_text(encoding="utf-8"))
    excluded = set(args.exclude)
    selected = sorted(
        (exercise for exercise in exercises if exercise["id"] not in excluded),
        key=lambda exercise: exercise["id"].casefold(),
    )
    if len(selected) + len(excluded) != len(exercises):
        missing = sorted(excluded - {exercise["id"] for exercise in exercises})
        raise SystemExit(f"excluded exercise ids not found: {missing}")

    args.output.mkdir(parents=True, exist_ok=True)
    base, remainder = divmod(len(selected), args.batch_count)
    offset = 0
    batch_index: dict[str, object] = {
        "schema_version": "1.1",
        "source": str(args.source.relative_to(REPO_ROOT)),
        "excluded_pilot_ids": sorted(excluded),
        "exercise_count": len(selected),
        "batch_count": args.batch_count,
        "batches": [],
    }
    all_logo_ids: set[str] = set()

    for number in range(1, args.batch_count + 1):
        size = base + (1 if number <= remainder else 0)
        members = selected[offset : offset + size]
        offset += size
        filename = f"batch-{number:02d}.json"
        logo_items = [
            {
                "logo_id": logo_id(number, exercise["id"]),
                "source_exercise_id": exercise["id"],
            }
            for exercise in members
        ]
        duplicate_logo_ids = all_logo_ids.intersection(
            item["logo_id"] for item in logo_items
        )
        if duplicate_logo_ids:
            raise ValueError(f"duplicate logo IDs: {sorted(duplicate_logo_ids)}")
        all_logo_ids.update(item["logo_id"] for item in logo_items)
        payload = {
            "schema_version": "1.1",
            "batch": number,
            "exercise_count": len(members),
            "exercise_ids": [exercise["id"] for exercise in members],
            "logo_items": logo_items,
            "exercises": members,
        }
        (args.output / filename).write_text(
            json.dumps(payload, ensure_ascii=False, indent=2) + "\n",
            encoding="utf-8",
        )
        batch_index["batches"].append(
            {
                "batch": number,
                "file": filename,
                "exercise_count": len(members),
                "first_id": members[0]["id"],
                "last_id": members[-1]["id"],
            }
        )

    (args.output / "index.json").write_text(
        json.dumps(batch_index, ensure_ascii=False, indent=2) + "\n",
        encoding="utf-8",
    )
    return 0


if __name__ == "__main__":
    raise SystemExit(main())

#!/usr/bin/env python3
"""Build the deterministic 873-item fitness-logo series manifest."""

from __future__ import annotations

import argparse
import json
import re
from pathlib import Path
from typing import Any


REPO_ROOT = Path(__file__).resolve().parents[1]
DEFAULT_PROJECT = REPO_ROOT / "artwork/fitness-action-logos"
DEFAULT_EXERCISES = REPO_ROOT / "app/src/main/assets/exercises.json"


def parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser()
    parser.add_argument("--project", type=Path, default=DEFAULT_PROJECT)
    parser.add_argument("--exercises", type=Path, default=DEFAULT_EXERCISES)
    mode = parser.add_mutually_exclusive_group(required=True)
    mode.add_argument("--write", action="store_true")
    mode.add_argument("--check", action="store_true")
    return parser.parse_args()


def load_json(path: Path) -> Any:
    return json.loads(path.read_text(encoding="utf-8"))


def logo_mapping(project: Path) -> dict[str, str]:
    mapping = {"Barbell_Squat": "00-barbell-squat"}
    for path in sorted((project / "batches").glob("batch-*.json")):
        batch = load_json(path)
        for item in batch.get("logo_items", []):
            source_id = item["source_exercise_id"]
            logo_id = item["logo_id"]
            slug = re.sub(r"[^a-z0-9]+", "-", source_id.lower()).strip("-")
            expected_logo_id = f"{int(batch['batch']):02d}-{slug}"
            if logo_id != expected_logo_id:
                raise ValueError(
                    f"non-deterministic logo mapping in {path}: "
                    f"{logo_id!r} != {expected_logo_id!r}"
                )
            if source_id in mapping or logo_id in mapping.values():
                raise ValueError(f"duplicate logo mapping in {path}: {item}")
            mapping[source_id] = logo_id
    return mapping


def payload(project: Path, exercises_path: Path) -> dict[str, Any]:
    exercise_ids = [item["id"] for item in load_json(exercises_path)]
    mapping = logo_mapping(project)
    if len(exercise_ids) != 873 or len(set(exercise_ids)) != 873:
        raise ValueError("exercises.json must contain exactly 873 unique IDs")
    if set(mapping) != set(exercise_ids):
        missing = sorted(set(exercise_ids) - set(mapping))
        extra = sorted(set(mapping) - set(exercise_ids))
        raise ValueError(f"logo mapping mismatch: missing={missing[:10]} extra={extra[:10]}")

    items: list[dict[str, str]] = []
    for source_id in exercise_ids:
        logo_id = mapping[source_id]
        spec_path = project / f"specs/{logo_id}.json"
        if not spec_path.is_file():
            raise ValueError(f"{logo_id}: missing movement spec")
        spec = load_json(spec_path)
        if spec.get("id") != logo_id:
            raise ValueError(f"{logo_id}: spec ID mismatch")
        if spec.get("source_exercise_id") != source_id:
            raise ValueError(f"{logo_id}: spec source exercise ID mismatch")
        items.append(
            {
                "id": logo_id,
                "source_exercise_id": source_id,
                "spec": f"specs/{logo_id}.json",
                "prompt": f"prompts/{logo_id}.txt",
                "image": f"images/{logo_id}.png",
                "audit": f"audits/{logo_id}.json",
            }
        )

    return {
        "schema_version": "1.0",
        "series_id": "health-integrator-fitness-action-logos",
        "style_reference": "style-references/07-back-squat.png",
        "style_reference_role": "style-only",
        "style_reference_manifest": "style-references/manifest.json",
        "canvas": {
            "aspect_ratio": 1.0,
            "aspect_tolerance": 0.015,
            "min_side": 1024,
            "min_foreground_ratio": 0.035,
            "max_foreground_ratio": 0.72,
            "min_margin_ratio": 0.018,
            "max_centroid_offset_ratio": 0.18,
            "max_colorfulness_ratio": 0.01,
            "min_dark_foreground_ratio": 0.35,
            "background": "white-or-transparent",
        },
        "items": items,
    }


def main() -> int:
    args = parse_args()
    project = args.project.resolve()
    output = project / "series.json"
    rendered = json.dumps(
        payload(project, args.exercises.resolve()), ensure_ascii=False, indent=2
    ) + "\n"
    if args.check:
        if not output.is_file() or output.read_text(encoding="utf-8") != rendered:
            raise SystemExit(f"FAIL: {output} is absent or stale")
        print("PASS: series.json deterministically maps all 873 exercise IDs")
    else:
        output.write_text(rendered, encoding="utf-8")
        print(f"WROTE: {output}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())

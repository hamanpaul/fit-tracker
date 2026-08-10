#!/usr/bin/env python3
"""Build and verify APK WebP assets from reviewed fitness-logo PNG sources.

This tool never downloads images.  It fails closed unless every exercise has a
movement spec, deterministic prompt, final PNG, actual-pixel audit, and matching
audit SHA-256 in the series manifest.
"""

from __future__ import annotations

import argparse
import hashlib
import json
import os
import re
import shutil
import sys
import tempfile
from pathlib import Path
from typing import Any

from PIL import Image, __version__ as pillow_version


REPO_ROOT = Path(__file__).resolve().parents[1]
DEFAULT_PROJECT = REPO_ROOT / "artwork/fitness-action-logos"
DEFAULT_ASSET_DIR = REPO_ROOT / "app/src/main/assets/exercise_images"
DEFAULT_MANIFEST = REPO_ROOT / "app/src/main/assets/exercise_logo_manifest.json"
EXERCISES = REPO_ROOT / "app/src/main/assets/exercises.json"
METADATA_SOURCE = REPO_ROOT / "tools/exercises.src.json"
METADATA_REVISION = "b0eed061e1c832b3ed815fbaa4b45b3cdc14df49"
METADATA_SHA256 = "d68a817484964095e6af0be2cdcbcc2c2504168d1d190c7d5c725ce52f3ae1f4"
ASSET_KIND = "project-generated-monochrome-fitness-pictogram"
REQUIRED_AUDIT_CHECKS = {
    "movement_identity",
    "anatomy_complete",
    "joint_geometry",
    "equipment_topology",
    "perspective_consistency",
    "load_path_and_contact",
    "occlusion_readability",
    "series_style_consistency",
    "small_size_legibility",
    "no_text_or_generation_artifacts",
    "confusion_test",
}
SHA256_RE = re.compile(r"^[0-9a-f]{64}$")
LOGO_ID_RE = re.compile(r"^\d{2}-[a-z0-9]+(?:-[a-z0-9]+)*$")
FINAL_REVIEWER = "Codex root"


def parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser()
    parser.add_argument("--project", type=Path, default=DEFAULT_PROJECT)
    parser.add_argument("--asset-dir", type=Path, default=DEFAULT_ASSET_DIR)
    parser.add_argument("--manifest", type=Path, default=DEFAULT_MANIFEST)
    mode = parser.add_mutually_exclusive_group(required=True)
    mode.add_argument("--build", action="store_true")
    mode.add_argument("--check", action="store_true")
    parser.add_argument(
        "--replace",
        action="store_true",
        help="Allow --build to replace the exact existing exercise_images directory.",
    )
    return parser.parse_args()


def sha256(path: Path) -> str:
    digest = hashlib.sha256()
    with path.open("rb") as handle:
        for chunk in iter(lambda: handle.read(1024 * 1024), b""):
            digest.update(chunk)
    return digest.hexdigest()


def load_json(path: Path) -> Any:
    return json.loads(path.read_text(encoding="utf-8"))


def relative(path: Path) -> str:
    return path.resolve().relative_to(REPO_ROOT.resolve()).as_posix()


def validate_sha(value: object, label: str) -> str:
    if not isinstance(value, str) or not SHA256_RE.fullmatch(value):
        raise ValueError(f"{label} is not a lowercase SHA-256")
    return value


def validate_project(project: Path) -> tuple[list[str], dict[str, Any], list[dict[str, Any]]]:
    series_path = project / "series.json"
    series = load_json(series_path)
    if sha256(METADATA_SOURCE) != METADATA_SHA256:
        raise ValueError("metadata source no longer matches its pinned revision")
    exercise_ids = [entry["id"] for entry in load_json(EXERCISES)]
    if len(exercise_ids) != 873 or len(set(exercise_ids)) != 873:
        raise ValueError("exercises.json must contain exactly 873 unique IDs")

    items = series.get("items")
    if not isinstance(items, list):
        raise ValueError("series.json items must be a list")
    logo_ids = [item.get("id") for item in items]
    source_ids = [item.get("source_exercise_id") for item in items]
    if len(logo_ids) != len(set(logo_ids)):
        raise ValueError("series.json contains duplicate logo IDs")
    if len(source_ids) != len(set(source_ids)):
        raise ValueError("series.json contains duplicate source exercise IDs")
    invalid_logo_ids = [
        logo_id
        for logo_id in logo_ids
        if not isinstance(logo_id, str) or not LOGO_ID_RE.fullmatch(logo_id)
    ]
    if invalid_logo_ids:
        raise ValueError(f"series.json contains invalid logo IDs: {invalid_logo_ids[:10]}")
    if set(source_ids) != set(exercise_ids):
        missing = sorted(set(exercise_ids) - set(source_ids))
        extra = sorted(set(source_ids) - set(exercise_ids))
        raise ValueError(
            "series/source exercise ID mismatch: "
            f"missing={missing[:10]} extra={extra[:10]}"
        )

    records: list[dict[str, Any]] = []
    by_source_id = {item["source_exercise_id"]: item for item in items}
    for exercise_id in exercise_ids:
        item = by_source_id[exercise_id]
        logo_id = item["id"]
        expected_paths = {
            "spec": f"specs/{logo_id}.json",
            "prompt": f"prompts/{logo_id}.txt",
            "image": f"images/{logo_id}.png",
            "audit": f"audits/{logo_id}.json",
        }
        for key, expected in expected_paths.items():
            if item.get(key) != expected:
                raise ValueError(
                    f"{exercise_id}: {key} must be the canonical path {expected}"
                )
        paths = {
            key: project / item[key]
            for key in ("spec", "prompt", "image", "audit")
        }
        for key, path in paths.items():
            if not path.is_file():
                raise ValueError(f"{exercise_id}: missing {key} file {path}")

        spec = load_json(paths["spec"])
        audit = load_json(paths["audit"])
        if spec.get("id") != logo_id:
            raise ValueError(f"{exercise_id}: spec logo id mismatch")
        if spec.get("source_exercise_id") != exercise_id:
            raise ValueError(f"{exercise_id}: spec source exercise id mismatch")
        if audit.get("evidence_source") != "actual-pixels" or audit.get("overall") != "PASS":
            raise ValueError(f"{exercise_id}: audit is not an actual-pixel PASS")
        if audit.get("reviewer") != FINAL_REVIEWER:
            raise ValueError(f"{exercise_id}: final audit reviewer must be {FINAL_REVIEWER!r}")
        if audit.get("reviewer_type") != "vision-audit":
            raise ValueError(f"{exercise_id}: final audit must be a vision-audit")
        if audit.get("image") != paths["image"].name:
            raise ValueError(f"{exercise_id}: audit image filename mismatch")
        if audit.get("image_sha256") != sha256(paths["image"]):
            raise ValueError(f"{exercise_id}: audit/source PNG SHA mismatch")
        checks = audit.get("checks")
        if not isinstance(checks, dict) or set(checks) != REQUIRED_AUDIT_CHECKS:
            raise ValueError(f"{exercise_id}: audit checks are incomplete")
        for check_name, check in checks.items():
            if check.get("status") != "PASS" or not str(check.get("evidence", "")).strip():
                raise ValueError(f"{exercise_id}: audit check {check_name} lacks PASS evidence")

        with Image.open(paths["image"]) as image:
            if image.format != "PNG":
                raise ValueError(f"{exercise_id}: source must be PNG")
            if image.width != image.height or image.width < 1024:
                raise ValueError(f"{exercise_id}: source must be square and at least 1024px")

        records.append({"id": exercise_id, "logo_id": logo_id, "paths": paths})
    return exercise_ids, series, records


def validate_logo_pixels(path: Path, exercise_id: str) -> None:
    with Image.open(path) as image:
        if image.format != "WEBP" or image.size != (256, 256):
            raise ValueError(f"{exercise_id}: APK logo must be a 256x256 WebP")
        rgb = image.convert("RGB")
        sampled = colored = foreground = deep_black = 0
        for y in range(0, 256, 4):
            for x in range(0, 256, 4):
                red, green, blue = rgb.getpixel((x, y))
                sampled += 1
                colored += int(max(red, green, blue) - min(red, green, blue) > 12)
                luminance = (red + green + blue) // 3
                foreground += int(luminance < 220)
                deep_black += int(luminance < 80)
        color_ratio = colored / sampled
        foreground_ratio = foreground / sampled
        if color_ratio > 0.01:
            raise ValueError(f"{exercise_id}: colorfulness ratio {color_ratio:.4f} > 0.01")
        if not 0.035 <= foreground_ratio <= 0.72:
            raise ValueError(f"{exercise_id}: foreground ratio {foreground_ratio:.4f} out of range")
        if deep_black < foreground * 0.35:
            raise ValueError(f"{exercise_id}: insufficient deep-black foreground")

        corner = 12
        for left, top in ((0, 0), (244, 0), (0, 244), (244, 244)):
            values = [
                channel
                for y in range(top, top + corner)
                for x in range(left, left + corner)
                for channel in rgb.getpixel((x, y))
            ]
            average = sum(values) / len(values)
            if average < 245:
                raise ValueError(f"{exercise_id}: dirty corner average {average:.2f}")


def manifest_payload(
    project: Path,
    series: dict[str, Any],
    built: list[dict[str, str]],
) -> dict[str, Any]:
    style_manifest = project / "style-references/manifest.json"
    return {
        "schema_version": "1.0",
        "asset_kind": ASSET_KIND,
        "exercise_count": len(built),
        "metadata": {
            "source_repository": "https://github.com/yuhonas/free-exercise-db",
            "revision": METADATA_REVISION,
            "source_path": "dist/exercises.json",
            "source_sha256": METADATA_SHA256,
            "license": "The Unlicense",
            "license_path": "LICENSE.md",
        },
        "generation": {
            "renderer": "OpenAI built-in image_gen",
            "source_photos_used_as_inputs": False,
            "style_reference_manifest": relative(style_manifest),
            "style_reference_manifest_sha256": sha256(style_manifest),
            "series": relative(project / "series.json"),
            "series_sha256": sha256(project / "series.json"),
            "builder": relative(Path(__file__)),
            "builder_sha256": sha256(Path(__file__)),
            "pillow_version": pillow_version,
            "webp_encoding": "256x256 lossless RGB, method=6",
        },
        "items": built,
    }


def build(project: Path, asset_dir: Path, manifest_path: Path, replace: bool) -> None:
    _, series, records = validate_project(project)
    if asset_dir.exists() and not replace:
        raise ValueError(f"refusing to replace {asset_dir}; pass --replace explicitly")

    asset_dir.parent.mkdir(parents=True, exist_ok=True)
    temp_manifest = manifest_path.with_name(f".{manifest_path.name}.next")
    asset_backup = asset_dir.with_name(f".{asset_dir.name}.backup")
    manifest_backup = manifest_path.with_name(f".{manifest_path.name}.backup")
    for temporary in (temp_manifest, asset_backup, manifest_backup):
        if temporary.exists():
            raise ValueError(f"stale transaction path exists: {temporary}")
    staging = Path(tempfile.mkdtemp(prefix=".exercise_images.next-", dir=asset_dir.parent))
    had_asset_dir = asset_dir.exists()
    had_manifest = manifest_path.exists()

    built: list[dict[str, str]] = []
    try:
        for index, record in enumerate(records, 1):
            exercise_id = record["id"]
            logo_id = record["logo_id"]
            paths = record["paths"]
            output = staging / f"{exercise_id}.webp"
            with Image.open(paths["image"]) as source:
                source.convert("RGB").resize((256, 256), Image.Resampling.LANCZOS).save(
                    output,
                    "WEBP",
                    lossless=True,
                    method=6,
                )
            validate_logo_pixels(output, exercise_id)
            built.append(
                {
                    "id": exercise_id,
                    "logo_id": logo_id,
                    "asset": f"exercise_images/{exercise_id}.webp",
                    "asset_sha256": sha256(output),
                    "source_png": relative(paths["image"]),
                    "source_png_sha256": sha256(paths["image"]),
                    "spec": relative(paths["spec"]),
                    "spec_sha256": sha256(paths["spec"]),
                    "prompt": relative(paths["prompt"]),
                    "prompt_sha256": sha256(paths["prompt"]),
                    "audit": relative(paths["audit"]),
                    "audit_sha256": sha256(paths["audit"]),
                }
            )
            if index % 50 == 0:
                print(f"validated and built {index}/{len(records)}")

        payload = manifest_payload(project, series, built)
        temp_manifest.write_text(
            json.dumps(payload, ensure_ascii=False, indent=2) + "\n",
            encoding="utf-8",
        )

        if asset_dir.exists():
            asset_dir.rename(asset_backup)
        if manifest_path.exists():
            manifest_path.rename(manifest_backup)
        staging.rename(asset_dir)
        os.replace(temp_manifest, manifest_path)
        check(project, asset_dir, manifest_path)
    except Exception:
        if asset_backup.exists():
            if asset_dir.exists():
                shutil.rmtree(asset_dir)
            asset_backup.rename(asset_dir)
        elif not had_asset_dir and asset_dir.exists():
            shutil.rmtree(asset_dir)
        if manifest_backup.exists():
            if manifest_path.exists():
                manifest_path.unlink()
            manifest_backup.rename(manifest_path)
        elif not had_manifest and manifest_path.exists():
            manifest_path.unlink()
        if staging.exists():
            shutil.rmtree(staging)
        if temp_manifest.exists():
            temp_manifest.unlink()
        raise

    # Installation is complete and internally consistent at this point.
    # Backup cleanup must never trigger rollback: a partial cleanup cannot be
    # trusted as a restoration source and rolling back only one side would
    # split the assets from their manifest.
    for backup in (asset_backup, manifest_backup):
        if not backup.exists():
            continue
        try:
            if backup.is_dir():
                shutil.rmtree(backup)
            else:
                backup.unlink()
        except OSError as error:
            print(
                f"WARNING: installed assets are valid but backup cleanup failed: "
                f"{backup}: {error}",
                file=sys.stderr,
            )


def check(project: Path, asset_dir: Path, manifest_path: Path) -> None:
    exercise_ids, _, records = validate_project(project)
    if not manifest_path.is_file():
        raise ValueError(f"missing manifest: {manifest_path}")
    manifest = load_json(manifest_path)
    if manifest.get("asset_kind") != ASSET_KIND or manifest.get("exercise_count") != 873:
        raise ValueError("manifest identity/count mismatch")
    if sha256(METADATA_SOURCE) != METADATA_SHA256:
        raise ValueError("metadata source no longer matches its pinned revision")
    if manifest.get("metadata") != {
        "source_repository": "https://github.com/yuhonas/free-exercise-db",
        "revision": METADATA_REVISION,
        "source_path": "dist/exercises.json",
        "source_sha256": METADATA_SHA256,
        "license": "The Unlicense",
        "license_path": "LICENSE.md",
    }:
        raise ValueError("manifest metadata provenance mismatch")

    actual_files = {path.name for path in asset_dir.glob("*.webp") if path.is_file()}
    expected_files = {f"{exercise_id}.webp" for exercise_id in exercise_ids}
    if actual_files != expected_files:
        raise ValueError("asset directory has missing or orphan WebP files")

    manifest_items = manifest.get("items")
    if not isinstance(manifest_items, list) or len(manifest_items) != 873:
        raise ValueError("manifest must contain 873 items")
    item_by_id = {item.get("id"): item for item in manifest_items}
    if set(item_by_id) != set(exercise_ids):
        raise ValueError("manifest IDs do not equal exercise IDs")

    record_by_id = {record["id"]: record for record in records}
    for index, exercise_id in enumerate(exercise_ids, 1):
        item = item_by_id[exercise_id]
        record = record_by_id[exercise_id]
        paths = record["paths"]
        if item.get("logo_id") != record["logo_id"]:
            raise ValueError(f"{exercise_id}: manifest logo ID mismatch")
        if item.get("source_png") != relative(paths["image"]):
            raise ValueError(f"{exercise_id}: manifest source PNG path mismatch")
        for key in ("spec", "prompt", "audit"):
            if item.get(key) != relative(paths[key]):
                raise ValueError(f"{exercise_id}: manifest {key} path mismatch")
        expected_asset_value = f"exercise_images/{exercise_id}.webp"
        if item.get("asset") != expected_asset_value:
            raise ValueError(f"{exercise_id}: manifest asset path mismatch")
        asset = asset_dir / f"{exercise_id}.webp"
        checks = {
            "asset_sha256": sha256(asset),
            "source_png_sha256": sha256(paths["image"]),
            "spec_sha256": sha256(paths["spec"]),
            "prompt_sha256": sha256(paths["prompt"]),
            "audit_sha256": sha256(paths["audit"]),
        }
        for key, actual in checks.items():
            if validate_sha(item.get(key), f"{exercise_id}.{key}") != actual:
                raise ValueError(f"{exercise_id}: {key} mismatch")
        validate_logo_pixels(asset, exercise_id)
        if index % 100 == 0:
            print(f"checked {index}/{len(exercise_ids)}")

    generation = manifest.get("generation", {})
    if generation.get("series_sha256") != sha256(project / "series.json"):
        raise ValueError("manifest series SHA mismatch")
    if generation.get("builder") != relative(Path(__file__)):
        raise ValueError("manifest builder path mismatch")
    if generation.get("builder_sha256") != sha256(Path(__file__)):
        raise ValueError("manifest builder SHA mismatch")
    style_manifest = project / "style-references/manifest.json"
    if generation.get("style_reference_manifest_sha256") != sha256(style_manifest):
        raise ValueError("style reference manifest SHA mismatch")


def main() -> int:
    args = parse_args()
    if args.check:
        check(args.project.resolve(), args.asset_dir.resolve(), args.manifest.resolve())
        print("PASS: all 873 generated logo assets and hashes are valid")
    else:
        build(args.project.resolve(), args.asset_dir.resolve(), args.manifest.resolve(), args.replace)
        print("PASS: atomically installed 873 generated logo assets and manifest")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())

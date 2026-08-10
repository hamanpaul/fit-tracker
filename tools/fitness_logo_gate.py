#!/usr/bin/env python3
"""Fail-closed gate for monochrome fitness action logo projects.

The gate verifies the project contract, English prompt files, PNG structure and
basic visual properties, stale-audit protection, and manual actual-pixel audit
coverage. It deliberately does not claim to understand anatomy from pixels.
"""
from __future__ import annotations

import argparse
import hashlib
import json
import math
import re
import struct
import zlib
from dataclasses import asdict, dataclass
from pathlib import Path
from typing import Any, Iterable, Sequence

VERSION = "1.0.0"
SEVERITY_RANK = {"advisory": 1, "major": 2, "hard": 3}
ID_RE = re.compile(r"^\d{2}-[a-z0-9]+(?:-[a-z0-9]+)*$")
CJK_RE = re.compile(r"[\u3400-\u4DBF\u4E00-\u9FFF\uF900-\uFAFF]")

VALID_VIEW_FAMILIES = {
    "front",
    "rear",
    "side",
    "three-quarter-front",
    "three-quarter-rear",
}
VALID_EQUIPMENT_AXES = {
    "transverse",
    "sagittal",
    "vertical",
    "cable-path",
    "none",
}
VALID_BAR_VISIBILITY = {"both-ends", "foreshortened", "not-applicable"}
VALID_REFERENCE_ROLES = {"style-only", "none"}
VALID_REVIEWER_TYPES = {"human", "vision-audit", "human+vision"}
REQUIRED_AUDIT_CHECKS = (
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
)

DEFAULT_CANVAS: dict[str, float | int | str] = {
    "aspect_ratio": 1.0,
    "aspect_tolerance": 0.015,
    "min_side": 512,
    "min_foreground_ratio": 0.035,
    "max_foreground_ratio": 0.72,
    "min_margin_ratio": 0.018,
    "max_centroid_offset_ratio": 0.18,
    "max_colorfulness_ratio": 0.01,
    "min_dark_foreground_ratio": 0.35,
    "background": "white-or-transparent",
}


@dataclass(frozen=True)
class Finding:
    severity: str
    code: str
    message: str
    item_id: str | None = None


@dataclass
class GateResult:
    version: str
    status: str
    findings: list[Finding]
    metrics: dict[str, Any]


@dataclass(frozen=True)
class PngImage:
    width: int
    height: int
    rgba: bytes


@dataclass(frozen=True)
class ImageStats:
    width: int
    height: int
    foreground_ratio: float
    colorfulness_ratio: float
    dark_foreground_ratio: float
    margins: tuple[float, float, float, float]
    centroid_offset: tuple[float, float]
    corner_background_ratio: float
    dhash: int


def sha256_file(path: Path) -> str:
    h = hashlib.sha256()
    with path.open("rb") as fh:
        for chunk in iter(lambda: fh.read(1024 * 1024), b""):
            h.update(chunk)
    return h.hexdigest()


def _paeth(a: int, b: int, c: int) -> int:
    p = a + b - c
    pa = abs(p - a)
    pb = abs(p - b)
    pc = abs(p - c)
    if pa <= pb and pa <= pc:
        return a
    if pb <= pc:
        return b
    return c


def decode_png(path: Path) -> PngImage:
    """Decode common non-interlaced 8-bit PNG files using only stdlib."""
    data = path.read_bytes()
    if data[:8] != b"\x89PNG\r\n\x1a\n":
        raise ValueError("not a PNG")

    pos = 8
    width = height = bit_depth = color_type = interlace = None
    palette: list[tuple[int, int, int]] | None = None
    transparency: bytes | None = None
    idat = bytearray()

    while pos + 12 <= len(data):
        length = struct.unpack(">I", data[pos : pos + 4])[0]
        ctype = data[pos + 4 : pos + 8]
        chunk = data[pos + 8 : pos + 8 + length]
        crc_expected = struct.unpack(">I", data[pos + 8 + length : pos + 12 + length])[0]
        crc_actual = zlib.crc32(ctype)
        crc_actual = zlib.crc32(chunk, crc_actual) & 0xFFFFFFFF
        if crc_actual != crc_expected:
            raise ValueError(f"CRC mismatch in {ctype.decode('ascii', 'replace')} chunk")
        pos += 12 + length

        if ctype == b"IHDR":
            width, height, bit_depth, color_type, compression, filtering, interlace = struct.unpack(
                ">IIBBBBB", chunk
            )
            if compression != 0 or filtering != 0:
                raise ValueError("unsupported PNG compression/filter method")
        elif ctype == b"PLTE":
            if len(chunk) % 3:
                raise ValueError("invalid PLTE length")
            palette = [tuple(chunk[i : i + 3]) for i in range(0, len(chunk), 3)]  # type: ignore[list-item]
        elif ctype == b"tRNS":
            transparency = bytes(chunk)
        elif ctype == b"IDAT":
            idat.extend(chunk)
        elif ctype == b"IEND":
            break

    if None in {width, height, bit_depth, color_type, interlace}:
        raise ValueError("missing IHDR")
    assert width is not None and height is not None
    assert bit_depth is not None and color_type is not None and interlace is not None
    if bit_depth != 8:
        raise ValueError(f"unsupported bit depth: {bit_depth}; require 8-bit PNG")
    if interlace != 0:
        raise ValueError("interlaced PNG is not supported")

    channels = {0: 1, 2: 3, 3: 1, 4: 2, 6: 4}.get(color_type)
    if channels is None:
        raise ValueError(f"unsupported color type: {color_type}")
    if color_type == 3 and palette is None:
        raise ValueError("palette PNG missing PLTE")

    raw = zlib.decompress(bytes(idat))
    row_bytes = width * channels
    expected = height * (row_bytes + 1)
    if len(raw) != expected:
        raise ValueError(f"unexpected decompressed size: {len(raw)} != {expected}")

    recon_rows: list[bytearray] = []
    offset = 0
    previous = bytearray(row_bytes)
    for _ in range(height):
        filter_type = raw[offset]
        offset += 1
        scan = bytearray(raw[offset : offset + row_bytes])
        offset += row_bytes
        recon = bytearray(row_bytes)
        for i, value in enumerate(scan):
            left = recon[i - channels] if i >= channels else 0
            up = previous[i]
            up_left = previous[i - channels] if i >= channels else 0
            if filter_type == 0:
                predictor = 0
            elif filter_type == 1:
                predictor = left
            elif filter_type == 2:
                predictor = up
            elif filter_type == 3:
                predictor = (left + up) // 2
            elif filter_type == 4:
                predictor = _paeth(left, up, up_left)
            else:
                raise ValueError(f"unsupported PNG filter: {filter_type}")
            recon[i] = (value + predictor) & 0xFF
        recon_rows.append(recon)
        previous = recon

    rgba = bytearray(width * height * 4)
    out = 0
    for row in recon_rows:
        if color_type == 0:
            transparent_gray = None
            if transparency and len(transparency) >= 2:
                transparent_gray = struct.unpack(">H", transparency[:2])[0] & 0xFF
            for gray in row:
                alpha = 0 if transparent_gray is not None and gray == transparent_gray else 255
                rgba[out : out + 4] = bytes((gray, gray, gray, alpha))
                out += 4
        elif color_type == 2:
            transparent_rgb = None
            if transparency and len(transparency) >= 6:
                rr, gg, bb = struct.unpack(">HHH", transparency[:6])
                transparent_rgb = (rr & 0xFF, gg & 0xFF, bb & 0xFF)
            for i in range(0, len(row), 3):
                rgb = tuple(row[i : i + 3])
                alpha = 0 if transparent_rgb is not None and rgb == transparent_rgb else 255
                rgba[out : out + 4] = bytes((*rgb, alpha))
                out += 4
        elif color_type == 3:
            assert palette is not None
            for index in row:
                if index >= len(palette):
                    raise ValueError("palette index out of range")
                rgb = palette[index]
                alpha = transparency[index] if transparency and index < len(transparency) else 255
                rgba[out : out + 4] = bytes((*rgb, alpha))
                out += 4
        elif color_type == 4:
            for i in range(0, len(row), 2):
                gray, alpha = row[i], row[i + 1]
                rgba[out : out + 4] = bytes((gray, gray, gray, alpha))
                out += 4
        elif color_type == 6:
            for i in range(0, len(row), 4):
                rgba[out : out + 4] = row[i : i + 4]
                out += 4

    return PngImage(width=width, height=height, rgba=bytes(rgba))


def _composite_luma(r: int, g: int, b: int, a: int) -> float:
    # Composite on white because white/transparent are the two supported backgrounds.
    alpha = a / 255.0
    rr = r * alpha + 255.0 * (1.0 - alpha)
    gg = g * alpha + 255.0 * (1.0 - alpha)
    bb = b * alpha + 255.0 * (1.0 - alpha)
    return (2126.0 * rr + 7152.0 * gg + 722.0 * bb) / 10000.0


def _pixel_at(image: PngImage, x: int, y: int) -> tuple[int, int, int, int]:
    i = (y * image.width + x) * 4
    return tuple(image.rgba[i : i + 4])  # type: ignore[return-value]


def _dhash(image: PngImage) -> int:
    values: list[list[float]] = []
    for gy in range(8):
        row: list[float] = []
        y = min(image.height - 1, int((gy + 0.5) * image.height / 8.0))
        for gx in range(9):
            x = min(image.width - 1, int((gx + 0.5) * image.width / 9.0))
            row.append(_composite_luma(*_pixel_at(image, x, y)))
        values.append(row)
    bits = 0
    bit_index = 0
    for row in values:
        for left, right in zip(row, row[1:]):
            if left > right:
                bits |= 1 << bit_index
            bit_index += 1
    return bits


def inspect_image(path: Path) -> ImageStats:
    image = decode_png(path)
    width, height = image.width, image.height
    total = width * height
    foreground = 0
    colored = 0
    dark = 0
    sum_x = 0.0
    sum_y = 0.0
    min_x, min_y = width, height
    max_x = max_y = -1

    sample_size = max(1, min(width, height) // 50)
    corner_total = sample_size * sample_size * 4
    corner_background = 0
    corner_regions = (
        (0, 0),
        (width - sample_size, 0),
        (0, height - sample_size),
        (width - sample_size, height - sample_size),
    )
    for start_x, start_y in corner_regions:
        for y in range(start_y, start_y + sample_size):
            for x in range(start_x, start_x + sample_size):
                r, g, b, a = _pixel_at(image, x, y)
                luma = _composite_luma(r, g, b, a)
                if a <= 16 or (luma >= 247 and max(r, g, b) - min(r, g, b) <= 10):
                    corner_background += 1

    rgba = image.rgba
    for y in range(height):
        row_offset = y * width * 4
        for x in range(width):
            i = row_offset + x * 4
            r, g, b, a = rgba[i], rgba[i + 1], rgba[i + 2], rgba[i + 3]
            luma = _composite_luma(r, g, b, a)
            saturation_span = max(r, g, b) - min(r, g, b)
            if a > 16 and saturation_span > 18:
                colored += 1
            is_foreground = a > 24 and luma < 244
            if is_foreground:
                foreground += 1
                sum_x += x
                sum_y += y
                min_x = min(min_x, x)
                max_x = max(max_x, x)
                min_y = min(min_y, y)
                max_y = max(max_y, y)
                if luma < 96:
                    dark += 1

    if foreground:
        left = min_x / width
        right = (width - 1 - max_x) / width
        top = min_y / height
        bottom = (height - 1 - max_y) / height
        center_x = sum_x / foreground
        center_y = sum_y / foreground
        offset_x = abs(center_x - (width - 1) / 2.0) / width
        offset_y = abs(center_y - (height - 1) / 2.0) / height
        dark_ratio = dark / foreground
    else:
        left = right = top = bottom = 1.0
        offset_x = offset_y = 1.0
        dark_ratio = 0.0

    return ImageStats(
        width=width,
        height=height,
        foreground_ratio=foreground / total,
        colorfulness_ratio=colored / total,
        dark_foreground_ratio=dark_ratio,
        margins=(left, right, top, bottom),
        centroid_offset=(offset_x, offset_y),
        corner_background_ratio=corner_background / corner_total,
        dhash=_dhash(image),
    )


def _load_json(path: Path, findings: list[Finding], code: str, item_id: str | None = None) -> dict[str, Any] | None:
    try:
        value = json.loads(path.read_text(encoding="utf-8"))
    except FileNotFoundError:
        findings.append(Finding("hard", f"{code}_MISSING", f"Missing file: {path}", item_id))
        return None
    except Exception as exc:  # pragma: no cover - defensive
        findings.append(Finding("hard", f"{code}_INVALID", f"Invalid JSON {path}: {exc}", item_id))
        return None
    if not isinstance(value, dict):
        findings.append(Finding("hard", f"{code}_NOT_OBJECT", f"JSON root must be an object: {path}", item_id))
        return None
    return value


def _safe_path(root: Path, relative: str, findings: list[Finding], item_id: str, field: str) -> Path | None:
    try:
        candidate = (root / relative).resolve()
    except Exception as exc:  # pragma: no cover - defensive
        findings.append(Finding("hard", "INVALID_PATH", f"{field}: {exc}", item_id))
        return None
    if candidate != root and root not in candidate.parents:
        findings.append(Finding("hard", "PATH_ESCAPE", f"{field} escapes project root: {relative}", item_id))
        return None
    return candidate


def _english_values(spec: dict[str, Any]) -> Iterable[str]:
    for key, value in spec.items():
        if not key.endswith("_en"):
            continue
        if isinstance(value, str):
            yield value
        elif isinstance(value, list):
            for item in value:
                if isinstance(item, str):
                    yield item


def _validate_spec(spec: dict[str, Any], item_id: str, findings: list[Finding]) -> None:
    required_scalar = (
        "id",
        "slug",
        "display_name_zh",
        "exercise_en",
        "variant_en",
        "phase_en",
        "view_family",
        "view_description_en",
        "equipment_axis",
        "bar_visibility",
        "load_path_en",
        "reference_role",
    )
    for field in required_scalar:
        if not isinstance(spec.get(field), str) or not str(spec[field]).strip():
            findings.append(Finding("hard", "SPEC_FIELD_MISSING", f"Missing or empty spec field: {field}", item_id))
    if spec.get("id") != item_id:
        findings.append(Finding("hard", "SPEC_ID_MISMATCH", f"Spec id {spec.get('id')!r} != item id {item_id!r}", item_id))
    if spec.get("view_family") not in VALID_VIEW_FAMILIES:
        findings.append(Finding("hard", "INVALID_VIEW_FAMILY", f"Unsupported view_family: {spec.get('view_family')}", item_id))
    if spec.get("equipment_axis") not in VALID_EQUIPMENT_AXES:
        findings.append(Finding("hard", "INVALID_EQUIPMENT_AXIS", f"Unsupported equipment_axis: {spec.get('equipment_axis')}", item_id))
    if spec.get("bar_visibility") not in VALID_BAR_VISIBILITY:
        findings.append(Finding("hard", "INVALID_BAR_VISIBILITY", f"Unsupported bar_visibility: {spec.get('bar_visibility')}", item_id))
    if spec.get("reference_role") not in VALID_REFERENCE_ROLES:
        findings.append(Finding("hard", "INVALID_REFERENCE_ROLE", f"reference_role must be style-only or none", item_id))

    list_minimums = {
        "body_cues_en": 3,
        "equipment_cues_en": 1,
        "must_show_en": 3,
        "must_not_show_en": 3,
        "confusion_set_en": 1,
    }
    for field, minimum in list_minimums.items():
        value = spec.get(field)
        if not isinstance(value, list) or len([x for x in value if isinstance(x, str) and x.strip()]) < minimum:
            findings.append(Finding("hard", "SPEC_LIST_INCOMPLETE", f"{field} requires at least {minimum} non-empty entries", item_id))

    for value in _english_values(spec):
        if CJK_RE.search(value):
            findings.append(Finding("hard", "SPEC_EN_FIELD_HAS_CJK", "An *_en field contains CJK text", item_id))
            break

    # The exact failure that triggered this skill: a pure side body cannot show a
    # full transverse bar with two symmetric plate stacks without perspective conflict.
    if spec.get("view_family") == "side" and spec.get("bar_visibility") == "both-ends":
        findings.append(
            Finding(
                "hard",
                "PERSPECTIVE_CONTRACT_CONFLICT",
                "Pure side view cannot claim both barbell ends are fully visible; use a three-quarter/front/rear view or foreshorten the bar.",
                item_id,
            )
        )

    if spec.get("equipment_axis") == "cable-path" and len(spec.get("equipment_cues_en", [])) < 3:
        findings.append(
            Finding(
                "major",
                "CABLE_TOPOLOGY_UNDERSPECIFIED",
                "Cable-path equipment should define pulley/cable, handle/bar, and seat/pad or support topology.",
                item_id,
            )
        )


def _validate_prompt(prompt: str, spec: dict[str, Any], item_id: str, findings: list[Finding]) -> None:
    if CJK_RE.search(prompt):
        findings.append(Finding("hard", "PROMPT_NOT_ENGLISH", "Prompt contains CJK characters", item_id))
    if len(prompt.strip()) < 300:
        findings.append(Finding("major", "PROMPT_TOO_SHORT", "Prompt is too short to carry the movement and perspective contract", item_id))
    lower = prompt.lower()
    exercise = str(spec.get("exercise_en", "")).lower()
    if exercise and exercise not in lower:
        findings.append(Finding("major", "PROMPT_EXERCISE_MISSING", f"Prompt does not name exercise: {exercise}", item_id))
    for phrase, code in (
        ("no text", "PROMPT_NO_TEXT_RULE_MISSING"),
        ("plain white background", "PROMPT_BACKGROUND_RULE_MISSING"),
        ("anatomically coherent", "PROMPT_ANATOMY_RULE_MISSING"),
        ("perspective", "PROMPT_PERSPECTIVE_RULE_MISSING"),
    ):
        if phrase not in lower:
            findings.append(Finding("major", code, f"Prompt missing required phrase: {phrase}", item_id))


def _validate_image_stats(
    stats: ImageStats,
    config: dict[str, Any],
    item_id: str,
    findings: list[Finding],
) -> None:
    expected_ratio = float(config["aspect_ratio"])
    tolerance = float(config["aspect_tolerance"])
    actual_ratio = stats.width / stats.height
    if abs(actual_ratio - expected_ratio) > tolerance:
        findings.append(
            Finding(
                "hard",
                "WRONG_ASPECT_RATIO",
                f"{stats.width}x{stats.height} gives ratio {actual_ratio:.4f}; expected {expected_ratio:.4f} ± {tolerance:.4f}",
                item_id,
            )
        )
    if min(stats.width, stats.height) < int(config["min_side"]):
        findings.append(Finding("hard", "IMAGE_TOO_SMALL", f"Minimum side is {min(stats.width, stats.height)}; require >= {config['min_side']}", item_id))
    if stats.foreground_ratio < float(config["min_foreground_ratio"]):
        findings.append(Finding("hard", "FOREGROUND_TOO_SPARSE", f"Foreground ratio {stats.foreground_ratio:.3f} is too low", item_id))
    if stats.foreground_ratio > float(config["max_foreground_ratio"]):
        findings.append(Finding("hard", "FOREGROUND_TOO_DENSE", f"Foreground ratio {stats.foreground_ratio:.3f} is too high", item_id))
    if stats.colorfulness_ratio > float(config["max_colorfulness_ratio"]):
        findings.append(Finding("hard", "NON_MONOCHROME_PIXELS", f"Colorful pixel ratio {stats.colorfulness_ratio:.4f} exceeds limit", item_id))
    if stats.dark_foreground_ratio < float(config["min_dark_foreground_ratio"]):
        findings.append(Finding("major", "LOW_SILHOUETTE_CONTRAST", f"Dark foreground ratio {stats.dark_foreground_ratio:.3f} is too low", item_id))
    if stats.corner_background_ratio < 0.96:
        findings.append(Finding("hard", "BACKGROUND_NOT_CLEAN", f"Only {stats.corner_background_ratio:.1%} of corner pixels are white/transparent", item_id))
    min_margin = float(config["min_margin_ratio"])
    if min(stats.margins) < min_margin:
        findings.append(Finding("hard", "CONTENT_TOUCHES_EDGE", f"Margins {tuple(round(x, 4) for x in stats.margins)} violate minimum {min_margin}", item_id))
    max_offset = float(config["max_centroid_offset_ratio"])
    if max(stats.centroid_offset) > max_offset:
        findings.append(Finding("major", "COMPOSITION_OFF_CENTER", f"Centroid offset {tuple(round(x, 4) for x in stats.centroid_offset)} exceeds {max_offset}", item_id))


def _validate_audit(
    audit: dict[str, Any],
    image_path: Path,
    item_id: str,
    findings: list[Finding],
) -> bool:
    if audit.get("overall") != "PASS":
        findings.append(Finding("hard", "AUDIT_NOT_PASS", f"Audit overall is {audit.get('overall')!r}, not PASS", item_id))
    if audit.get("evidence_source") != "actual-pixels":
        findings.append(Finding("hard", "AUDIT_NOT_PIXEL_GROUNDED", "Audit evidence_source must be actual-pixels", item_id))
    if audit.get("reviewer_type") not in VALID_REVIEWER_TYPES:
        findings.append(Finding("hard", "INVALID_REVIEWER_TYPE", f"reviewer_type must be one of {sorted(VALID_REVIEWER_TYPES)}", item_id))
    if not str(audit.get("reviewer", "")).strip():
        findings.append(Finding("hard", "AUDIT_REVIEWER_MISSING", "Audit reviewer is empty", item_id))
    if not str(audit.get("reviewed_at", "")).strip():
        findings.append(Finding("hard", "AUDIT_TIME_MISSING", "Audit reviewed_at is empty", item_id))

    actual_hash = sha256_file(image_path)
    if audit.get("image_sha256") != actual_hash:
        findings.append(
            Finding(
                "hard",
                "STALE_AUDIT_HASH",
                "Audit image_sha256 does not match the current rendered image; regenerate the audit after the final pixel change.",
                item_id,
            )
        )

    checks = audit.get("checks")
    if not isinstance(checks, dict):
        findings.append(Finding("hard", "AUDIT_CHECKS_MISSING", "Audit checks must be an object", item_id))
        return False
    all_pass = True
    for check_id in REQUIRED_AUDIT_CHECKS:
        row = checks.get(check_id)
        if not isinstance(row, dict):
            findings.append(Finding("hard", "AUDIT_CHECK_MISSING", f"Missing audit check: {check_id}", item_id))
            all_pass = False
            continue
        if row.get("status") != "PASS":
            findings.append(Finding("hard", "AUDIT_CHECK_FAILED", f"{check_id} is {row.get('status')!r}", item_id))
            all_pass = False
        evidence = str(row.get("evidence", "")).strip()
        if len(evidence) < 8:
            findings.append(Finding("major", "AUDIT_EVIDENCE_THIN", f"{check_id} evidence is empty or too short", item_id))
    return all_pass


def _iter_project_files(root: Path, relative_dir: str, suffix: str) -> set[Path]:
    directory = root / relative_dir
    if not directory.is_dir():
        return set()
    return {p.resolve() for p in directory.rglob(f"*{suffix}") if p.is_file()}


def analyze_project(project_root: Path) -> GateResult:
    root = project_root.resolve()
    findings: list[Finding] = []
    series_path = root / "series.json"
    series = _load_json(series_path, findings, "SERIES")
    if series is None:
        return GateResult(VERSION, "FAIL", findings, {"items": 0})

    config = dict(DEFAULT_CANVAS)
    canvas = series.get("canvas")
    if isinstance(canvas, dict):
        for key in DEFAULT_CANVAS:
            if key in canvas:
                config[key] = canvas[key]

    items = series.get("items")
    if not isinstance(items, list) or not items:
        findings.append(Finding("hard", "SERIES_ITEMS_MISSING", "series.json requires a non-empty items array"))
        return GateResult(VERSION, "FAIL", findings, {"items": 0})

    seen_ids: set[str] = set()
    referenced_specs: set[Path] = set()
    referenced_prompts: set[Path] = set()
    referenced_images: set[Path] = set()
    referenced_audits: set[Path] = set()
    image_hashes: dict[str, list[str]] = {}
    image_dhashes: list[tuple[str, int]] = []
    valid_audits = 0

    for raw_item in items:
        if not isinstance(raw_item, dict):
            findings.append(Finding("hard", "INVALID_ITEM", "Each series item must be an object"))
            continue
        item_id = str(raw_item.get("id", ""))
        if not ID_RE.match(item_id):
            findings.append(Finding("hard", "INVALID_ITEM_ID", f"Invalid id: {item_id!r}", item_id or None))
        if item_id in seen_ids:
            findings.append(Finding("hard", "DUPLICATE_ITEM_ID", f"Duplicate id: {item_id}", item_id))
        seen_ids.add(item_id)

        resolved: dict[str, Path] = {}
        for field in ("spec", "prompt", "image", "audit"):
            value = raw_item.get(field)
            if not isinstance(value, str) or not value.strip():
                findings.append(Finding("hard", "ITEM_PATH_MISSING", f"Missing item path: {field}", item_id))
                continue
            path = _safe_path(root, value, findings, item_id, field)
            if path is not None:
                resolved[field] = path

        spec_path = resolved.get("spec")
        prompt_path = resolved.get("prompt")
        image_path = resolved.get("image")
        audit_path = resolved.get("audit")
        if spec_path:
            referenced_specs.add(spec_path)
        if prompt_path:
            referenced_prompts.add(prompt_path)
        if image_path:
            referenced_images.add(image_path)
        if audit_path:
            referenced_audits.add(audit_path)

        if image_path and image_path.name != f"{item_id}.png":
            findings.append(Finding("major", "UNSTABLE_IMAGE_FILENAME", f"Expected image filename {item_id}.png, got {image_path.name}", item_id))

        spec = _load_json(spec_path, findings, "SPEC", item_id) if spec_path else None
        if spec is not None:
            _validate_spec(spec, item_id, findings)

        if prompt_path:
            try:
                prompt = prompt_path.read_text(encoding="utf-8")
            except FileNotFoundError:
                findings.append(Finding("hard", "PROMPT_MISSING", f"Missing prompt: {prompt_path}", item_id))
            except Exception as exc:
                findings.append(Finding("hard", "PROMPT_INVALID", f"Cannot read prompt: {exc}", item_id))
            else:
                if spec is not None:
                    _validate_prompt(prompt, spec, item_id, findings)

        image_stats: ImageStats | None = None
        if image_path:
            if not image_path.is_file():
                findings.append(Finding("hard", "IMAGE_MISSING", f"Missing image: {image_path}", item_id))
            elif image_path.suffix.lower() != ".png":
                findings.append(Finding("hard", "IMAGE_NOT_PNG", f"Image must be PNG: {image_path.name}", item_id))
            else:
                try:
                    image_stats = inspect_image(image_path)
                except Exception as exc:
                    findings.append(Finding("hard", "INVALID_PNG", f"Cannot inspect {image_path.name}: {exc}", item_id))
                else:
                    _validate_image_stats(image_stats, config, item_id, findings)
                    digest = sha256_file(image_path)
                    image_hashes.setdefault(digest, []).append(item_id)
                    image_dhashes.append((item_id, image_stats.dhash))

        audit = _load_json(audit_path, findings, "AUDIT", item_id) if audit_path else None
        if audit is not None and image_path and image_path.is_file():
            if _validate_audit(audit, image_path, item_id, findings):
                valid_audits += 1

    for digest, ids in image_hashes.items():
        if len(ids) > 1:
            findings.append(Finding("hard", "EXACT_DUPLICATE_IMAGES", f"Exact duplicate image shared by: {', '.join(ids)}; sha256={digest[:12]}"))

    for index, (left_id, left_hash) in enumerate(image_dhashes):
        for right_id, right_hash in image_dhashes[index + 1 :]:
            distance = (left_hash ^ right_hash).bit_count()
            if distance <= 2:
                findings.append(Finding("advisory", "NEAR_DUPLICATE_IMAGES", f"{left_id} and {right_id} have perceptual hash distance {distance}"))

    # Orphan artifacts usually mean the gate is not evaluating the complete delivery.
    for directory, suffix, referenced, code in (
        ("specs", ".json", referenced_specs, "ORPHAN_SPEC"),
        ("prompts", ".txt", referenced_prompts, "ORPHAN_PROMPT"),
        ("images", ".png", referenced_images, "ORPHAN_IMAGE"),
        ("audits", ".json", referenced_audits, "ORPHAN_AUDIT"),
    ):
        for path in sorted(_iter_project_files(root, directory, suffix) - referenced):
            findings.append(Finding("major", code, f"Unlisted artifact: {path.relative_to(root)}"))

    status = "FAIL" if any(f.severity in {"hard", "major"} for f in findings) else "REVIEW" if findings else "PASS"
    metrics = {
        "items": len(items),
        "specs_referenced": len(referenced_specs),
        "prompts_referenced": len(referenced_prompts),
        "images_referenced": len(referenced_images),
        "audits_passed": valid_audits,
        "hard_findings": sum(f.severity == "hard" for f in findings),
        "major_findings": sum(f.severity == "major" for f in findings),
        "advisory_findings": sum(f.severity == "advisory" for f in findings),
    }
    return GateResult(VERSION, status, findings, metrics)


def render_text(result: GateResult, detail: bool = False) -> str:
    lines = [
        f"Fitness Action Logo Gate v{result.version}",
        f"Status: {result.status}",
        "",
        "Metrics",
    ]
    lines.extend(f"  {key}: {value}" for key, value in result.metrics.items())
    lines.append("")
    lines.append("Findings")
    if not result.findings:
        lines.append("  none")
    else:
        for finding in result.findings:
            scope = f" [{finding.item_id}]" if finding.item_id else ""
            lines.append(f"  {finding.severity.upper()} {finding.code}{scope}: {finding.message}")
    if detail:
        lines.extend(
            [
                "",
                "Manual boundary",
                "  The gate can reject stale audits, bad contracts, non-English prompts, malformed PNGs,",
                "  color/style drift, unsafe framing, and missing review evidence. It cannot infer whether",
                "  hips, knees, elbows, bar placement, cable routing, or exercise identity are anatomically",
                "  correct. Final PASS therefore requires a hash-bound actual-pixel audit.",
            ]
        )
    return "\n".join(lines) + "\n"


def main(argv: Sequence[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--project", type=Path, default=Path.cwd(), help="Project root containing series.json")
    parser.add_argument("--fail-on", choices=["hard", "major", "advisory"], default="major")
    parser.add_argument("--json", action="store_true", help="Emit JSON")
    parser.add_argument("--detail", action="store_true", help="Show the manual-review boundary")
    args = parser.parse_args(argv)

    result = analyze_project(args.project)
    if args.json:
        payload = asdict(result)
        print(json.dumps(payload, ensure_ascii=False, indent=2))
    else:
        print(render_text(result, args.detail), end="")

    threshold = SEVERITY_RANK[args.fail_on]
    return 1 if any(SEVERITY_RANK[f.severity] >= threshold for f in result.findings) else 0


if __name__ == "__main__":
    raise SystemExit(main())

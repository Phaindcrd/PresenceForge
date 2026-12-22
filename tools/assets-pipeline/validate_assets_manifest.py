#!/usr/bin/env python3
"""
PresenceForge Public Artwork & Personal GIF Manifest Validator.

Zero external dependencies (Python 3.9+ stdlib only).
Validates manifest.json schema, filename safety, unique IDs/paths/hashes,
46 built-in PNG key parity, GIF animation frame counts, image dimensions,
file-size budgets, and Discord ActivityAssets URL limits (<= 300 chars).
"""

from __future__ import annotations

import argparse
import hashlib
import json
import re
import struct
import sys
from pathlib import Path
from typing import Any

EXPECTED_BASE_URL = "https://phaindcrd.github.io/PresenceForge-assets/assets/"
DISCORD_ASSET_URL_MAX = 300

MAX_SIZE_BYTES = {
    "png": 2 * 1024 * 1024,   # 2 MiB
    "gif": 8 * 1024 * 1024,   # 8 MiB
    "webp": 8 * 1024 * 1024,  # 8 MiB
    "avif": 8 * 1024 * 1024,  # 8 MiB
}
MIN_DIM = 64
MAX_DIM = 2048

SAFE_ID_RE = re.compile(r"^[a-z0-9][a-z0-9_-]{1,63}$")
SAFE_REL_PATH_RE = re.compile(r"^[a-z0-9][a-z0-9/_-]*\.(png|gif|webp|avif)$")
SHA256_RE = re.compile(r"^[0-9a-f]{64}$")

ALLOWED_GIF_SUBDIRS = {
    "anime",
    "eboy-egirl",
    "cybercore",
    "gaming",
    "emo-gothic",
    "lofi-dreamcore",
    "romantic-soft",
    "rhythm-indie",
    "minimal-retro",
    "meme-seasonal",
}

BUILTIN_46_PNG_KEYS = {
    "tpl_gaming_ranked", "tpl_gaming_coop", "tpl_gaming_tournament", "tpl_gaming_chill_rpg",
    "tpl_coding", "tpl_coding_debug", "tpl_coding_ship", "tpl_design",
    "tpl_study", "tpl_pomodoro", "tpl_exam_prep", "tpl_reading",
    "tpl_music", "tpl_lofi_beats", "tpl_drive", "tpl_podcast",
    "tpl_rain", "tpl_cinema", "tpl_anime_binge", "tpl_night_owl",
    "tpl_stargaze", "tpl_work_focus", "tpl_work_meeting", "tpl_work_writing",
    "tpl_afk_short", "tpl_coffee", "tpl_cooking", "tpl_workout",
    "tpl_travel", "tpl_chill", "tpl_cozy", "tpl_cyberpunk",
    "tpl_minimal", "tpl_badge_party", "tpl_badge_timer", "tpl_badge_audio",
    "tpl_creative_art", "tpl_creative_video", "tpl_creative_3d", "tpl_creative_beats",
    "tpl_comp_scrims", "tpl_comp_speedrun", "tpl_minimal_dnd", "tpl_minimal_silent",
    "tpl_chill_tea", "tpl_badge_code",
}


def inspect_png(data: bytes) -> tuple[int, int, int]:
    if len(data) < 24 or data[:8] != b"\x89PNG\r\n\x1a\n":
        raise ValueError("Invalid PNG signature")
    if data[12:16] != b"IHDR":
        raise ValueError("PNG missing IHDR header")
    width, height = struct.unpack(">II", data[16:24])
    return width, height, 1


def inspect_gif(data: bytes) -> tuple[int, int, int]:
    if len(data) < 13 or data[:6] not in (b"GIF87a", b"GIF89a"):
        raise ValueError("Invalid GIF signature")
    width, height = struct.unpack("<HH", data[6:10])
    packed = data[10]
    pos = 13
    if packed & 0x80:
        gct_size = 3 * (1 << ((packed & 0x07) + 1))
        pos += gct_size

    frames = 0
    n = len(data)
    while pos < n:
        block = data[pos]
        pos += 1
        if block == 0x3B:  # Trailer
            break
        elif block == 0x2C:  # Image Descriptor
            if pos + 9 > n:
                raise ValueError("Truncated GIF image descriptor")
            img_packed = data[pos + 8]
            pos += 9
            if img_packed & 0x80:
                lct_size = 3 * (1 << ((img_packed & 0x07) + 1))
                pos += lct_size
            if pos >= n:
                raise ValueError("Truncated GIF LZW block")
            pos += 1  # LZW minimum code size
            while pos < n:
                sub_len = data[pos]
                pos += 1
                if sub_len == 0:
                    break
                pos += sub_len
            frames += 1
        elif block == 0x21:  # Extension
            if pos >= n:
                raise ValueError("Truncated GIF extension")
            pos += 1  # Extension label
            while pos < n:
                sub_len = data[pos]
                pos += 1
                if sub_len == 0:
                    break
                pos += sub_len
        elif block == 0x00:
            continue
        else:
            raise ValueError(f"Unexpected GIF block introducer 0x{block:02x} at byte {pos - 1}")
    if frames < 1:
        raise ValueError("GIF contains zero image frames")
    return width, height, frames


def inspect_webp(data: bytes) -> tuple[int, int, int]:
    if len(data) < 30 or data[:4] != b"RIFF" or data[8:12] != b"WEBP":
        raise ValueError("Invalid WebP signature")
    chunk = data[12:16]
    if chunk == b"VP8X" and len(data) >= 30:
        flags = data[20]
        width = 1 + int.from_bytes(data[24:27], "little")
        height = 1 + int.from_bytes(data[27:30], "little")
        animated = bool(flags & 0x02)
        frames = data.count(b"ANMF") if animated else 1
        return width, height, max(frames, 2 if animated else 1)
    if chunk == b"VP8 " and len(data) >= 30:
        width = struct.unpack("<H", data[26:28])[0] & 0x3FFF
        height = struct.unpack("<H", data[28:30])[0] & 0x3FFF
        return width, height, 1
    if chunk == b"VP8L" and len(data) >= 25:
        bits = struct.unpack("<I", data[21:25])[0]
        width = (bits & 0x3FFF) + 1
        height = ((bits >> 14) & 0x3FFF) + 1
        return width, height, 1
    raise ValueError("Unsupported WebP chunk layout")


def inspect_image_file(file_path: Path, fmt: str) -> tuple[int, int, int, int, str]:
    data = file_path.read_bytes()
    sha256 = hashlib.sha256(data).hexdigest()
    size_bytes = len(data)
    if fmt == "png":
        w, h, frames = inspect_png(data)
    elif fmt == "gif":
        w, h, frames = inspect_gif(data)
    elif fmt == "webp":
        w, h, frames = inspect_webp(data)
    else:
        raise ValueError(f"Binary inspection not implemented for format '{fmt}'")
    return w, h, frames, size_bytes, sha256


def validate_manifest(manifest_path: Path, repo_root: Path | None) -> list[str]:
    errors: list[str] = []
    try:
        raw: Any = json.loads(manifest_path.read_text(encoding="utf-8"))
    except Exception as exc:
        return [f"Failed to parse manifest JSON: {exc}"]

    if not isinstance(raw, dict):
        return ["Manifest root must be a JSON object"]

    if raw.get("schemaVersion") != 1:
        errors.append(f"Unsupported schemaVersion: {raw.get('schemaVersion')!r} (expected 1)")

    base_url = raw.get("baseUrl")
    if base_url != EXPECTED_BASE_URL:
        errors.append(f"baseUrl must equal {EXPECTED_BASE_URL!r}, got {base_url!r}")

    assets = raw.get("assets")
    if not isinstance(assets, list) or not assets:
        errors.append("assets must be a non-empty JSON array")
        return errors

    seen_ids: set[str] = set()
    seen_paths: set[str] = set()
    seen_hashes: dict[str, str] = {}

    for idx, entry in enumerate(assets):
        prefix = f"assets[{idx}]"
        if not isinstance(entry, dict):
            errors.append(f"{prefix}: entry must be a JSON object")
            continue

        aid = entry.get("id", "")
        rel_path = entry.get("path", "")
        fmt = str(entry.get("format", "")).lower()
        animated = entry.get("animated")
        frame_count = entry.get("frameCount")
        width = entry.get("width")
        height = entry.get("height")
        size_bytes = entry.get("sizeBytes")
        sha256 = str(entry.get("sha256", "")).lower()
        attribution = str(entry.get("attribution", "")).strip()
        permission = str(entry.get("permission", "")).strip()

        if not isinstance(aid, str) or not SAFE_ID_RE.match(aid):
            errors.append(f"{prefix}: invalid id {aid!r} (must match {SAFE_ID_RE.pattern})")
        elif aid in seen_ids:
            errors.append(f"{prefix}: duplicate asset id {aid!r}")
        else:
            seen_ids.add(aid)

        if (
            not isinstance(rel_path, str)
            or ".." in rel_path
            or "//" in rel_path
            or not SAFE_REL_PATH_RE.match(rel_path)
        ):
            errors.append(f"{prefix} ({aid}): unsafe or invalid relative path {rel_path!r}")
        elif rel_path in seen_paths:
            errors.append(f"{prefix} ({aid}): duplicate asset path {rel_path!r}")
        else:
            seen_paths.add(rel_path)

        if fmt not in MAX_SIZE_BYTES:
            errors.append(f"{prefix} ({aid}): unsupported format {fmt!r}")
        elif isinstance(rel_path, str) and not rel_path.endswith(f".{fmt}"):
            errors.append(f"{prefix} ({aid}): path {rel_path!r} does not match format {fmt!r}")

        if isinstance(rel_path, str) and rel_path.startswith("gif/"):
            parts = rel_path.split("/")
            if len(parts) != 3 or parts[1] not in ALLOWED_GIF_SUBDIRS:
                errors.append(
                    f"{prefix} ({aid}): GIF path {rel_path!r} must use assets/gif/<category>/<name>.gif "
                    f"with category in {sorted(ALLOWED_GIF_SUBDIRS)}"
                )

        full_url = f"{EXPECTED_BASE_URL}{rel_path}"
        if len(full_url) > DISCORD_ASSET_URL_MAX:
            errors.append(f"{prefix} ({aid}): public URL exceeds Discord 300-char limit ({len(full_url)})")

        if not isinstance(animated, bool):
            errors.append(f"{prefix} ({aid}): animated must be boolean")
        if not isinstance(frame_count, int) or frame_count < 1:
            errors.append(f"{prefix} ({aid}): frameCount must be integer >= 1")
        elif animated is True and frame_count < 2:
            errors.append(f"{prefix} ({aid}): animated asset must have frameCount >= 2 (got {frame_count})")

        if not isinstance(width, int) or not (MIN_DIM <= width <= MAX_DIM):
            errors.append(f"{prefix} ({aid}): width {width!r} outside {MIN_DIM}..{MAX_DIM}")
        if not isinstance(height, int) or not (MIN_DIM <= height <= MAX_DIM):
            errors.append(f"{prefix} ({aid}): height {height!r} outside {MIN_DIM}..{MAX_DIM}")

        budget = MAX_SIZE_BYTES.get(fmt, 2 * 1024 * 1024)
        if not isinstance(size_bytes, int) or size_bytes <= 0 or size_bytes > budget:
            errors.append(f"{prefix} ({aid}): sizeBytes {size_bytes!r} exceeds budget {budget}")

        if not SHA256_RE.match(sha256):
            errors.append(f"{prefix} ({aid}): invalid sha256 {sha256!r}")
        elif sha256 in seen_hashes:
            errors.append(f"{prefix} ({aid}): duplicate file content sha256 also used by {seen_hashes[sha256]!r}")
        else:
            seen_hashes[sha256] = aid

        if not attribution:
            errors.append(f"{prefix} ({aid}): attribution is required")
        if not permission:
            errors.append(f"{prefix} ({aid}): permission is required")

        if repo_root is not None and isinstance(rel_path, str):
            disk_file = repo_root / "assets" / rel_path
            if not disk_file.is_file():
                errors.append(f"{prefix} ({aid}): missing file on disk: {disk_file}")
            elif fmt in ("png", "gif", "webp"):
                try:
                    aw, ah, aframes, asize, asha = inspect_image_file(disk_file, fmt)
                    if aw != width or ah != height:
                        errors.append(f"{prefix} ({aid}): dimensions mismatch (manifest {width}x{height} vs disk {aw}x{ah})")
                    if aframes != frame_count:
                        errors.append(f"{prefix} ({aid}): frameCount mismatch (manifest {frame_count} vs disk {aframes})")
                    if animated is True and aframes < 2:
                        errors.append(f"{prefix} ({aid}): GIF on disk is static (1 frame) despite animated=true")
                    if asize != size_bytes:
                        errors.append(f"{prefix} ({aid}): sizeBytes mismatch (manifest {size_bytes} vs disk {asize})")
                    if asha != sha256:
                        errors.append(f"{prefix} ({aid}): sha256 mismatch (manifest {sha256} vs disk {asha})")
                except Exception as exc:
                    errors.append(f"{prefix} ({aid}): binary validation failed: {exc}")

    missing_builtin = sorted(BUILTIN_46_PNG_KEYS - seen_ids)
    if missing_builtin:
        errors.append(f"Missing required built-in 46 PNG keys: {missing_builtin}")

    if repo_root is not None:
        assets_dir = repo_root / "assets"
        if assets_dir.is_dir():
            for file_path in sorted(assets_dir.rglob("*")):
                if not file_path.is_file():
                    continue
                rel = file_path.relative_to(assets_dir).as_posix()
                if rel.startswith("."):
                    continue
                if rel not in seen_paths:
                    errors.append(f"Unindexed file in assets/: {rel}")

    return errors


def main() -> int:
    parser = argparse.ArgumentParser(description="Validate PresenceForge public artwork manifest.")
    parser.add_argument("--manifest", required=True, type=Path, help="Path to manifest.json")
    parser.add_argument("--repo-root", type=Path, default=None, help="Root of PresenceForge-assets repository")
    args = parser.parse_args()

    errs = validate_manifest(args.manifest, args.repo_root)
    if errs:
        print(f"VALIDATION FAILED ({len(errs)} error(s)):", file=sys.stderr)
        for e in errs:
            print(f"  - {e}", file=sys.stderr)
        return 1

    data = json.loads(args.manifest.read_text(encoding="utf-8"))
    total = len(data["assets"])
    gifs = sum(1 for a in data["assets"] if a.get("format") == "gif" and a.get("animated"))
    pngs = sum(1 for a in data["assets"] if a.get("format") == "png")
    print(f"VALIDATION PASSED: {total} assets ({pngs} PNGs, {gifs} animated GIFs)")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())

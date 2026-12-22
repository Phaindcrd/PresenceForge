#!/usr/bin/env python3
"""
Scans Phaindcrd/PresenceForge-assets/assets/ and generates or updates manifest.json
non-destructively while preserving owner-supplied attribution, permission, categories,
originalFilename, and presetIds metadata.
"""

from __future__ import annotations

import argparse
import datetime as dt
import json
import re
from pathlib import Path

from validate_assets_manifest import (
    EXPECTED_BASE_URL,
    inspect_image_file,
    validate_manifest,
)

SUPPORTED_EXTS = {".png": "png", ".gif": "gif", ".webp": "webp"}


def default_id_for_rel_path(rel_path: str) -> str:
    p = Path(rel_path)
    if len(p.parts) == 1:
        return p.stem.lower()
    joined = "_".join(p.with_suffix("").parts).lower()
    return re.sub(r"[^a-z0-9_-]+", "_", joined).strip("_")


def default_categories_for_rel_path(rel_path: str) -> list[str]:
    parts = rel_path.split("/")
    if len(parts) == 3 and parts[0] == "gif":
        return [parts[1]]
    return ["built-in"]


def build_manifest(repo_root: Path, existing_path: Path | None) -> dict:
    existing_by_path: dict[str, dict] = {}
    if existing_path and existing_path.is_file():
        old = json.loads(existing_path.read_text(encoding="utf-8"))
        for entry in old.get("assets", []):
            if isinstance(entry, dict) and isinstance(entry.get("path"), str):
                existing_by_path[entry["path"]] = entry

    assets_dir = repo_root / "assets"
    entries: list[dict] = []
    for file_path in sorted(assets_dir.rglob("*")):
        if not file_path.is_file():
            continue
        ext = file_path.suffix.lower()
        if ext not in SUPPORTED_EXTS:
            continue
        fmt = SUPPORTED_EXTS[ext]
        rel = file_path.relative_to(assets_dir).as_posix()
        width, height, frames, size_bytes, sha256 = inspect_image_file(file_path, fmt)
        prev = existing_by_path.get(rel, {})
        entries.append(
            {
                "id": prev.get("id") or default_id_for_rel_path(rel),
                "path": rel,
                "originalFilename": prev.get("originalFilename") or file_path.name,
                "format": fmt,
                "animated": frames >= 2,
                "frameCount": frames,
                "width": width,
                "height": height,
                "sizeBytes": size_bytes,
                "sha256": sha256,
                "categories": prev.get("categories") or default_categories_for_rel_path(rel),
                "presetIds": prev.get("presetIds") or [],
                "attribution": prev.get("attribution") or "PresenceForge Original (MIT)",
                "permission": prev.get("permission") or "owner-authorized-public",
            }
        )

    return {
        "schemaVersion": 1,
        "baseUrl": EXPECTED_BASE_URL,
        "updatedAt": dt.datetime.now(dt.timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ"),
        "assets": entries,
    }


def main() -> int:
    parser = argparse.ArgumentParser(description="Generate or update PresenceForge-assets manifest.json")
    parser.add_argument("--repo-root", required=True, type=Path, help="Path to local PresenceForge-assets checkout")
    parser.add_argument("--output", required=True, type=Path, help="Path to write manifest.json")
    args = parser.parse_args()

    manifest = build_manifest(args.repo_root, args.output if args.output.is_file() else None)
    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_text(json.dumps(manifest, indent=2) + "\n", encoding="utf-8")

    errs = validate_manifest(args.output, args.repo_root)
    if errs:
        for e in errs:
            print(f"ERROR: {e}")
        return 1
    print(f"Wrote valid manifest to {args.output} ({len(manifest['assets'])} assets)")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())

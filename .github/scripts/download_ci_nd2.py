#!/usr/bin/env python3
"""Download one immutable, attributed FAST ND2 input for cross-platform CI."""

from __future__ import annotations

import argparse
import hashlib
import json
import os
import urllib.parse
import urllib.request
import zipfile
from pathlib import Path


RECORD = "https://zenodo.org/records/18135376"
FILENAME = "hela_data1_x60_4Channel016.nd2"
EXPECTED_BYTES = 21_176_320
EXPECTED_SHA256 = "714d4b9b64203d1cd78cb039b1e5cd02691b4fed6484b1859e7f3fd11e674406"
API_URL = "https://zenodo.org/api/records/18135376"


def download_stream(url: str, destination: Path) -> tuple[int, str]:
    request = urllib.request.Request(
        url, headers={"User-Agent": "FilAdh-native-nd2-parity-ci"}
    )
    digest = hashlib.sha256()
    total = 0
    with urllib.request.urlopen(request, timeout=180) as response, destination.open("wb") as stream:
        while True:
            block = response.read(1024 * 1024)
            if not block:
                break
            stream.write(block)
            digest.update(block)
            total += len(block)
    return total, digest.hexdigest()


def file_url(record_file: dict) -> str:
    links = record_file.get("links", {})
    if links.get("content"):
        return links["content"]
    key = urllib.parse.quote(record_file["key"], safe="")
    return f"{RECORD}/files/{key}?download=1"


def extract_nd2(archive_path: Path, output_part: Path) -> tuple[int, str]:
    digest = hashlib.sha256()
    total = 0
    with zipfile.ZipFile(archive_path) as archive:
        matches = [entry for entry in archive.infolist() if Path(entry.filename).name == FILENAME]
        if len(matches) != 1:
            names = [entry.filename for entry in archive.infolist() if not entry.is_dir()]
            raise RuntimeError(
                f"Expected one {FILENAME} in the sample archive, found {len(matches)}. "
                f"Archive members: {names[:30]}"
            )
        with archive.open(matches[0]) as source, output_part.open("wb") as destination:
            while True:
                block = source.read(1024 * 1024)
                if not block:
                    break
                destination.write(block)
                digest.update(block)
                total += len(block)
    return total, digest.hexdigest()


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--output", required=True, type=Path)
    parser.add_argument("--manifest", required=True, type=Path)
    args = parser.parse_args()

    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.manifest.parent.mkdir(parents=True, exist_ok=True)
    partial = args.output.with_name(args.output.name + ".part")
    archive_path = args.output.with_name("SAMPLE_IMAGES.source.zip")
    source_url = None
    source_archive = None
    try:
        request = urllib.request.Request(
            API_URL, headers={"User-Agent": "FilAdh-native-nd2-parity-ci"}
        )
        with urllib.request.urlopen(request, timeout=60) as response:
            record = json.loads(response.read().decode("utf-8"))
        record_files = record.get("files", [])
        direct = next((entry for entry in record_files if entry.get("key") == FILENAME), None)
        if direct is not None:
            source_url = file_url(direct)
            total, actual = download_stream(source_url, partial)
        else:
            archive = next(
                (
                    entry for entry in record_files
                    if Path(entry.get("key", "")).name.lower() == "sample_images.zip"
                ),
                None,
            )
            if archive is None:
                available = [entry.get("key", "") for entry in record_files]
                raise RuntimeError(
                    f"Zenodo record does not expose {FILENAME} or SAMPLE_IMAGES.zip. "
                    f"Available files: {available}"
                )
            source_url = file_url(archive)
            source_archive = archive["key"]
            archive_bytes, _ = download_stream(source_url, archive_path)
            total, actual = extract_nd2(archive_path, partial)
        if total != EXPECTED_BYTES:
            raise RuntimeError(f"Unexpected ND2 size: expected {EXPECTED_BYTES}, received {total}")
        if actual != EXPECTED_SHA256:
            raise RuntimeError(f"ND2 SHA-256 mismatch: expected {EXPECTED_SHA256}, received {actual}")
        os.replace(partial, args.output)
    except Exception:
        partial.unlink(missing_ok=True)
        raise
    finally:
        archive_path.unlink(missing_ok=True)

    manifest = {
        "source_record": RECORD,
        "source_file_url": source_url,
        "source_archive_filename": source_archive,
        "source_filename": FILENAME,
        "source_file_bytes": EXPECTED_BYTES,
        "source_file_sha256": EXPECTED_SHA256,
        "width": 1600,
        "height": 1600,
        "channels": 4,
        "z_slices": 1,
        "time_frames": 1,
        "pixel_size_um": [0.108333333333333, 0.108333333333333],
        "attribution": "Aljapur V, Gardner A, Carayanniotis J, Harris AR (2026). FAST: Filamentous Actin Segmentation Tool for quantifying cytoskeletal organization. Journal of Cell Science 139(4): jcs264265. https://doi.org/10.1242/jcs.264265",
        "license": "CC-BY-4.0",
        "license_url": "https://creativecommons.org/licenses/by/4.0/",
        "raw_input_uploaded_as_artifact": False,
    }
    args.manifest.write_text(json.dumps(manifest, indent=2) + "\n", encoding="utf-8")
    print(
        f"Downloaded and SHA-256 verified full-resolution {FILENAME}: "
        f"{total} bytes, sha256={actual}; Zenodo source={source_archive or FILENAME}"
    )


if __name__ == "__main__":
    main()


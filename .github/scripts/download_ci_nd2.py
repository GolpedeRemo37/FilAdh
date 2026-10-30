#!/usr/bin/env python3
"""Download one immutable, attributed FAST ND2 input for cross-platform CI."""

from __future__ import annotations

import argparse
import hashlib
import json
import os
import urllib.parse
import urllib.request
from pathlib import Path


RECORD = "https://zenodo.org/records/18135376"
FILENAME = "hela_data1_x60_4Channel016.nd2"
EXPECTED_BYTES = 21_176_320
EXPECTED_SHA256 = "714d4b9b64203d1cd78cb039b1e5cd02691b4fed6484b1859e7f3fd11e674406"
SOURCE_URL = f"{RECORD}/files/{urllib.parse.quote(FILENAME)}?download=1"


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--output", required=True, type=Path)
    parser.add_argument("--manifest", required=True, type=Path)
    args = parser.parse_args()

    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.manifest.parent.mkdir(parents=True, exist_ok=True)
    partial = args.output.with_name(args.output.name + ".part")
    request = urllib.request.Request(
        SOURCE_URL, headers={"User-Agent": "FilAdh-native-nd2-parity-ci"}
    )
    digest = hashlib.sha256()
    total = 0
    try:
        with urllib.request.urlopen(request, timeout=180) as response, partial.open("wb") as stream:
            while True:
                block = response.read(1024 * 1024)
                if not block:
                    break
                stream.write(block)
                digest.update(block)
                total += len(block)
        actual = digest.hexdigest()
        if total != EXPECTED_BYTES:
            raise RuntimeError(f"Unexpected ND2 size: expected {EXPECTED_BYTES}, received {total}")
        if actual != EXPECTED_SHA256:
            raise RuntimeError(f"ND2 SHA-256 mismatch: expected {EXPECTED_SHA256}, received {actual}")
        os.replace(partial, args.output)
    except Exception:
        partial.unlink(missing_ok=True)
        raise

    manifest = {
        "source_record": RECORD,
        "source_file_url": SOURCE_URL,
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
        f"{total} bytes, sha256={actual}"
    )


if __name__ == "__main__":
    main()


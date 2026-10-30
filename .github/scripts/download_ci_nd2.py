#!/usr/bin/env python3
"""Download one immutable, attributed FAST ND2 input for cross-platform CI."""

from __future__ import annotations

import argparse
import hashlib
import io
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


class HTTPRangeReader(io.RawIOBase):
    """Seekable view of a remote ZIP, fetching only requested byte ranges."""

    def __init__(self, url: str, size: int):
        self.url = url
        self.size = size
        self.position = 0

    def readable(self) -> bool:
        return True

    def seekable(self) -> bool:
        return True

    def tell(self) -> int:
        return self.position

    def seek(self, offset: int, whence: int = io.SEEK_SET) -> int:
        if whence == io.SEEK_SET:
            position = offset
        elif whence == io.SEEK_CUR:
            position = self.position + offset
        elif whence == io.SEEK_END:
            position = self.size + offset
        else:
            raise ValueError(f"Unknown seek mode: {whence}")
        if position < 0:
            raise ValueError("Negative seek position")
        self.position = min(position, self.size)
        return self.position

    def read(self, size: int = -1) -> bytes:
        if size == 0 or self.position >= self.size:
            return b""
        if size is None or size < 0:
            size = self.size - self.position
        end = min(self.position + size, self.size) - 1
        start = self.position
        request = urllib.request.Request(
            self.url,
            headers={
                "User-Agent": "FilAdh-native-nd2-parity-ci",
                "Accept-Encoding": "identity",
                "Range": f"bytes={start}-{end}",
            },
        )
        with urllib.request.urlopen(request, timeout=120) as response:
            status = getattr(response, "status", response.getcode())
            content_range = response.headers.get("Content-Range", "")
            if status != 206 or not content_range.startswith(f"bytes {start}-"):
                raise RuntimeError(
                    "Zenodo did not honor HTTP byte-range requests for fast_dataset.zip; "
                    "refusing to download the full 4.2 GB archive on every runner."
                )
            data = response.read()
        expected = end - start + 1
        if len(data) != expected:
            raise RuntimeError(
                f"Short HTTP range response at {start}: expected {expected} bytes, got {len(data)}"
            )
        self.position += len(data)
        return data


def file_url(record_file: dict) -> str:
    links = record_file.get("links", {})
    if links.get("content"):
        return links["content"]
    key = urllib.parse.quote(record_file["key"], safe="")
    return f"{RECORD}/files/{key}?download=1"


def extract_nd2(archive_url: str, archive_size: int, output_part: Path) -> tuple[int, str]:
    digest = hashlib.sha256()
    total = 0
    remote_archive = HTTPRangeReader(archive_url, archive_size)
    with zipfile.ZipFile(remote_archive) as archive:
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
            zip_files = [
                entry for entry in record_files
                if Path(entry.get("key", "")).suffix.lower() == ".zip"
            ]
            archive = next(
                (entry for entry in zip_files
                 if Path(entry.get("key", "")).name.lower() == "sample_images.zip"),
                None,
            )
            if archive is None:
                archive = next(
                    (entry for entry in zip_files
                     if Path(entry.get("key", "")).name.lower() == "fast_dataset.zip"),
                    None,
                )
            if archive is None and len(zip_files) == 1:
                archive = zip_files[0]
            if archive is None:
                available = [entry.get("key", "") for entry in record_files]
                raise RuntimeError(
                    f"Zenodo record does not expose {FILENAME} or one supported source ZIP. "
                    f"Available files: {available}"
                )
            source_url = file_url(archive)
            source_archive = archive["key"]
            archive_size = int(archive.get("size", 0))
            if archive_size <= 0:
                raise RuntimeError("Zenodo record metadata does not include the archive size")
            total, actual = extract_nd2(source_url, archive_size, partial)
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


#!/usr/bin/env python3
"""Fetch the pinned FilAdh weights and matching native engine from its update site."""

from __future__ import annotations

import argparse
import gzip
import hashlib
import io
import json
import urllib.parse
import urllib.request
import zipfile
import xml.etree.ElementTree as ET
from pathlib import Path


SITE = "https://sites.imagej.net/FilAdh/"
MODEL_PREFIX = "models/FilAdhExact/"


def require(condition: bool, message: str) -> None:
    if not condition:
        raise SystemExit(message)


def download(url: str) -> bytes:
    request = urllib.request.Request(url, headers={"User-Agent": "FilAdh-native-parity-ci"})
    with urllib.request.urlopen(request, timeout=120) as response:
        return response.read()


def updater_checksum(filename: str, data: bytes) -> str:
    """Reproduce ImageJ Updater's SHA-1 for regular files and JAR bundles."""
    digest = hashlib.sha1()
    if not filename.lower().endswith(".jar"):
        digest.update(filename.encode("ascii"))
        digest.update(data)
        return digest.hexdigest()

    with zipfile.ZipFile(io.BytesIO(data)) as archive:
        for entry in sorted(archive.infolist(), key=lambda item: item.filename):
            name = entry.filename
            digest.update(name.encode("ascii"))
            contents = archive.read(entry)
            if name.endswith(".properties"):
                # ImageJ ignores generated timestamp comments but retains their line-feed.
                normalized = bytearray()
                at_line_start = True
                index = 0
                while index < len(contents):
                    value = contents[index]
                    if at_line_start and value == ord("#"):
                        while index < len(contents) and contents[index] != ord("\n"):
                            index += 1
                        if index < len(contents):
                            normalized.append(ord("\n"))
                            index += 1
                        at_line_start = True
                        continue
                    normalized.append(value)
                    at_line_start = value == ord("\n")
                    index += 1
                contents = bytes(normalized)
            elif name == "META-INF/MANIFEST.MF":
                # ImageJ's default JAR checksum keeps only Main-Class manifest lines.
                lines = contents.decode("utf-8").splitlines()
                contents = "".join(
                    line + "\n" for line in lines if line.upper().startswith("MAIN-CLASS:")
                ).encode("utf-8")
            digest.update(contents)
    return digest.hexdigest()


def current_files(database: bytes) -> dict[str, dict[str, str]]:
    root = ET.fromstring(gzip.decompress(database))
    files: dict[str, dict[str, str]] = {}
    for plugin in root.findall(".//plugin"):
        filename = plugin.get("filename")
        version = plugin.find("version")
        if not filename or version is None:
            continue
        timestamp = version.get("timestamp")
        checksum = version.get("checksum")
        require(timestamp and checksum, f"Missing version metadata for update-site file {filename}")
        files[filename] = {"timestamp": timestamp, "checksum": checksum}
    return files


def read_model_checksums(path: Path) -> dict[str, str]:
    checksums: dict[str, str] = {}
    for line in path.read_text(encoding="utf-8").splitlines():
        parts = line.split()
        if len(parts) == 2:
            checksums[parts[1]] = parts[0].lower()
    require(len(checksums) == 4, f"Expected four pinned model checksums in {path}")
    return checksums


def fetch_one(
    filename: str,
    metadata: dict[str, str],
    destination_root: Path,
    expected_sha256: str | None = None,
) -> dict[str, str]:
    relative_url = urllib.parse.quote(filename, safe="/") + "-" + metadata["timestamp"]
    url = urllib.parse.urljoin(SITE, relative_url)
    data = download(url)
    require(
        len(metadata["checksum"]) == 40,
        f"Unsupported ImageJ Updater SHA-1 checksum for {filename}: {metadata['checksum']}",
    )
    actual_update_hash = updater_checksum(filename, data)
    actual_sha256 = hashlib.sha256(data).hexdigest()
    if expected_sha256 is not None:
        require(
            actual_sha256 == expected_sha256,
            f"Pinned model SHA-256 mismatch for {filename}: expected {expected_sha256}, "
            f"received {actual_sha256} ({len(data)} bytes from {url})",
        )
    update_site_checksum_matches = actual_update_hash == metadata["checksum"].lower()
    # FilAdh weights have independent, source-controlled SHA-256 pins. Those stronger pins
    # allow a verified model through if the update-site database checksum is stale; all engine
    # files still require the update site's checksum because they are not pinned in the repo.
    require(
        update_site_checksum_matches or expected_sha256 is not None,
        f"Update-site checksum mismatch for {filename}: expected {metadata['checksum']}, "
        f"received {actual_update_hash} ({len(data)} bytes from {url}; prefix={data[:16].hex()})",
    )
    if not update_site_checksum_matches:
        print(
            f"WARNING: update-site checksum metadata did not match {filename}; "
            "the pinned SHA-256 did match."
        )
    if filename.startswith(MODEL_PREFIX):
        relative_name = filename[len(MODEL_PREFIX) :]
    elif filename.startswith("engines/"):
        relative_name = filename[len("engines/") :]
    else:
        raise ValueError(f"Unexpected update-site path: {filename}")
    destination = destination_root.joinpath(*relative_name.split("/"))
    destination.parent.mkdir(parents=True, exist_ok=True)
    destination.write_bytes(data)
    return {
        "filename": filename,
        "url": url,
        "update_site_checksum": actual_update_hash,
        "update_site_checksum_matches": update_site_checksum_matches,
        "sha256": actual_sha256,
        "bytes": str(len(data)),
    }


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--engine-folder", required=True)
    parser.add_argument("--models-dir", required=True, type=Path)
    parser.add_argument("--engines-dir", required=True, type=Path)
    parser.add_argument("--model-checksums", required=True, type=Path)
    parser.add_argument("--manifest", required=True, type=Path)
    args = parser.parse_args()

    records = current_files(download(urllib.parse.urljoin(SITE, "db.xml.gz")))
    model_checksums = read_model_checksums(args.model_checksums)
    engine_prefix = f"engines/{args.engine_folder}/"
    wanted = {
        **{MODEL_PREFIX + name: digest for name, digest in model_checksums.items()},
    }
    # An engine bundle can contain native libraries and metadata beside its JARs.
    # Fetch every active file in the platform directory so the installed bundle is complete.
    engine_files = sorted(name for name in records if name.startswith(engine_prefix))
    require(engine_files, f"No native engine files listed for {args.engine_folder}")
    missing = sorted(set(wanted) - records.keys())
    require(not missing, f"Pinned model files missing from FilAdh update site: {missing}")

    fetched_models = [
        fetch_one(name, records[name], args.models_dir, wanted[name]) for name in sorted(wanted)
    ]
    fetched_engines = [
        fetch_one(name, records[name], args.engines_dir) for name in engine_files
    ]
    manifest = {
        "update_site": SITE,
        "engine_folder": args.engine_folder,
        "models": {item["filename"].rsplit("/", 1)[-1]: item["sha256"] for item in fetched_models},
        "engine_files": fetched_engines,
    }
    args.manifest.parent.mkdir(parents=True, exist_ok=True)
    args.manifest.write_text(json.dumps(manifest, indent=2) + "\n", encoding="utf-8")
    print(
        f"Fetched and verified {len(fetched_models)} pinned models and "
        f"{len(fetched_engines)} native engine files for {args.engine_folder}."
    )


if __name__ == "__main__":
    main()


#!/usr/bin/env python3
"""Require exact scientific-output parity across native FilAdh runners."""

from __future__ import annotations

import argparse
import csv
import hashlib
import json
import re
import sys
import zipfile
from pathlib import Path

import numpy as np
import tifffile

PLATFORMS = ("linux-x64", "macos-arm64", "windows-x64")
SCIENCE_SUFFIXES = {".tif", ".tiff", ".csv", ".zip"}
REQUIRED_SEGMENTATION_OUTPUTS = {
    "FA_labels.tif",
    "SF_labels.tif",
    "SF_classes.tif",
    "Actin_image.tif",
    "Original_with_ROIs.tif",
    "FA_measurements.csv",
    "SF_measurements.csv",
    "SF_classification.csv",
    "All_ROIs.zip",
    "FA_ROIs.zip",
    "SF_ROIs.zip",
}


def read_tiff(path: Path) -> np.ndarray:
    with tifffile.TiffFile(path) as image:
        return np.ascontiguousarray(image.series[0].asarray())


def sha256(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def tiff_signature(path: Path) -> dict:
    pixels = read_tiff(path)
    return {
        "kind": "tiff",
        "shape": list(pixels.shape),
        "dtype": str(pixels.dtype),
        "pixel_sha256": sha256(pixels.tobytes(order="C")),
    }


def csv_signature(path: Path) -> dict:
    with path.open("r", encoding="utf-8-sig", newline="") as stream:
        rows = list(csv.reader(stream))
    payload = json.dumps(rows, ensure_ascii=False, separators=(",", ":")).encode("utf-8")
    return {"kind": "csv", "rows": len(rows), "values_sha256": sha256(payload)}


def zip_signature(path: Path) -> dict:
    with zipfile.ZipFile(path) as archive:
        corrupt = archive.testzip()
        if corrupt is not None:
            raise ValueError(f"{path}: corrupt ZIP entry {corrupt}")
        members = {}
        for entry in archive.infolist():
            if entry.is_dir():
                continue
            if entry.filename in members:
                raise ValueError(f"{path}: duplicate ZIP member {entry.filename}")
            members[entry.filename] = sha256(archive.read(entry))
    return {"kind": "roi-archive", "members": members}


def scientific_signature(path: Path) -> dict:
    suffix = path.suffix.lower()
    if suffix in {".tif", ".tiff"}:
        return tiff_signature(path)
    if suffix == ".csv":
        return csv_signature(path)
    if suffix == ".zip":
        return zip_signature(path)
    raise ValueError(f"Unsupported scientific output: {path}")


def normalize_output_key(real_t3: Path, path: Path) -> str:
    relative = path.relative_to(real_t3)
    parts = []
    for part in relative.parts:
        match = re.fullmatch(r"Work_\d{8}(?:_(\d+))?", part)
        if match:
            parts.append("Work" + ("_" + match.group(1) if match.group(1) else ""))
        else:
            parts.append(part)
    return "/".join(parts)


def locate_one(root: Path, pattern: str, description: str) -> Path:
    found = list(root.rglob(pattern))
    if len(found) != 1:
        raise ValueError(f"Expected one {description} under {root}, found {len(found)}")
    return found[0]


def analyze_platform(platform: str, artifact_root: Path) -> tuple[dict, dict]:
    sample = locate_one(artifact_root, "STACK.tif", "synthetic input stack")
    real_t3 = sample.parent.parent
    runtime_manifest_path = locate_one(
        real_t3, "runtime-manifest.json", "runtime manifest"
    )
    runtime_manifest = json.loads(runtime_manifest_path.read_text(encoding="utf-8"))
    expected_models = runtime_manifest["models"]

    metadata_path = locate_one(
        real_t3 / "segmentation", "run_metadata.json", "segmentation run metadata"
    )
    metadata = json.loads(metadata_path.read_text(encoding="utf-8"))
    if metadata.get("plugin_version") != "4.2.0":
        raise ValueError(f"{platform}: wrong plugin version {metadata.get('plugin_version')}")
    if metadata.get("status") != "completed":
        raise ValueError(f"{platform}: native segmentation status is {metadata.get('status')}")
    if metadata.get("expected_jobs") != 1 or metadata.get("completed_job_records") != 1:
        raise ValueError(f"{platform}: expected one completed inference job")
    if metadata.get("models") != expected_models:
        raise ValueError(f"{platform}: metadata model hashes differ from downloaded weights")
    if metadata.get("fa_channel") != 3 or metadata.get("sf_channel") != 2:
        raise ValueError(f"{platform}: inference used the wrong channels")
    jobs = metadata.get("jobs", [])
    if len(jobs) != 1 or jobs[0].get("z") != 1 or jobs[0].get("t") != 3:
        raise ValueError(f"{platform}: expected inference on Z1/T3")

    classifier_metadata_path = locate_one(
        real_t3 / "classifier", "classifier_run_metadata.json", "classifier run metadata"
    )
    classifier_metadata = json.loads(classifier_metadata_path.read_text(encoding="utf-8"))
    if classifier_metadata.get("version") != "4.2.0":
        raise ValueError(f"{platform}: wrong classifier version {classifier_metadata.get('version')}")
    if classifier_metadata.get("status") != "completed":
        raise ValueError(
            f"{platform}: native classifier status is {classifier_metadata.get('status')}"
        )
    if classifier_metadata.get("planes_saved") != 1 or classifier_metadata.get("planes_classified") != 1:
        raise ValueError(f"{platform}: expected one completed classifier plane")
    if (
        classifier_metadata.get("raw_channel") != 2
        or classifier_metadata.get("sf_label_channel") != 1
        or classifier_metadata.get("fa_label_channel") != 1
    ):
        raise ValueError(f"{platform}: classifier used the wrong input channels")

    results = {}
    found_names = set()
    for section in ("segmentation", "classifier"):
        section_dir = real_t3 / section
        if not section_dir.is_dir():
            raise ValueError(f"{platform}: missing {section} output directory")
        for path in sorted(section_dir.rglob("*")):
            if not path.is_file() or path.suffix.lower() not in SCIENCE_SUFFIXES:
                continue
            key = normalize_output_key(real_t3, path)
            if key in results:
                raise ValueError(f"{platform}: duplicate normalized output path {key}")
            results[key] = scientific_signature(path)
            if section == "segmentation":
                found_names.add(path.name)

    missing = sorted(REQUIRED_SEGMENTATION_OUTPUTS - found_names)
    if missing:
        raise ValueError(f"{platform}: missing segmentation outputs {missing}")
    if not results:
        raise ValueError(f"{platform}: no scientific output files were found")

    input_pixels = read_tiff(sample)
    summary = {
        "status": "completed",
        "synthetic_input": str(sample.relative_to(artifact_root)).replace("\\", "/"),
        "input_shape": list(input_pixels.shape),
        "input_dtype": str(input_pixels.dtype),
        "input_sha256": sha256(input_pixels.tobytes(order="C")),
        "model_sha256": expected_models,
        "engine_folder": runtime_manifest["engine_folder"],
        "engine_sha256": {
            item["filename"].removeprefix(f"engines/{runtime_manifest['engine_folder']}/"): item["sha256"]
            for item in runtime_manifest["engine_files"]
        },
        "fa_count": jobs[0].get("fa_count"),
        "sf_count": jobs[0].get("sf_count"),
        "classifier_planes_saved": classifier_metadata["planes_saved"],
        "classifier_planes_classified": classifier_metadata["planes_classified"],
        "scientific_output_count": len(results),
    }
    return summary, results


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--artifacts-root", required=True, type=Path)
    parser.add_argument("--report", required=True, type=Path)
    args = parser.parse_args()

    report = {"status": "FAIL", "platforms": {}, "differences": []}
    signatures = {}
    for platform in PLATFORMS:
        artifact_root = args.artifacts_root / f"filadh-native-{platform}"
        try:
            if not artifact_root.is_dir():
                raise ValueError(f"Missing native output artifact {artifact_root}")
            summary, signature = analyze_platform(platform, artifact_root)
            report["platforms"][platform] = summary
            signatures[platform] = signature
        except Exception as exc:  # Preserve diagnostics and still package all uploaded outputs.
            report["differences"].append({"platform": platform, "error": str(exc)})

    if len(signatures) == len(PLATFORMS):
        baseline = signatures[PLATFORMS[0]]
        for platform in PLATFORMS[1:]:
            actual = signatures[platform]
            if actual != baseline:
                expected_keys = set(baseline)
                actual_keys = set(actual)
                differing_keys = sorted(
                    key for key in expected_keys & actual_keys if baseline[key] != actual[key]
                )
                report["differences"].append(
                    {
                        "platform": platform,
                        "compared_to": PLATFORMS[0],
                        "missing_files": sorted(expected_keys - actual_keys),
                        "extra_files": sorted(actual_keys - expected_keys),
                        "different_files": differing_keys,
                    }
                )
        input_hashes = {
            values["input_sha256"] for values in report["platforms"].values()
        }
        model_hashes = {
            json.dumps(values["model_sha256"], sort_keys=True)
            for values in report["platforms"].values()
        }
        if len(input_hashes) != 1:
            report["differences"].append({"error": "Synthetic input differs across platforms"})
        if len(model_hashes) != 1:
            report["differences"].append({"error": "Model weights differ across platforms"})

    report["status"] = "PASS" if not report["differences"] else "FAIL"
    args.report.parent.mkdir(parents=True, exist_ok=True)
    args.report.write_text(json.dumps(report, indent=2) + "\n", encoding="utf-8")
    print(json.dumps(report, indent=2))
    return 0 if report["status"] == "PASS" else 1


if __name__ == "__main__":
    sys.exit(main())


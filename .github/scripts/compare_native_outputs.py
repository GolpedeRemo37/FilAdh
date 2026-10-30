#!/usr/bin/env python3
"""Require exact scientific-output parity for full-resolution ND2 inference."""

from __future__ import annotations

import argparse
import csv
import hashlib
import json
import math
import re
import struct
import sys
import zipfile
from pathlib import Path

import numpy as np
import tifffile


PLATFORMS = ("linux-x64", "macos-arm64", "windows-x64")
EXPECTED_INPUT_SHA256 = "714d4b9b64203d1cd78cb039b1e5cd02691b4fed6484b1859e7f3fd11e674406"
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
CSV_ABSOLUTE_TOLERANCES = {
    "Probability_Dorsal": 2e-6,
    "Probability_Ventral": 2e-6,
    "Probability_Peripheral": 2e-6,
    "Winning_class_confidence": 2e-6,
    "Mean_model_probability": 2e-6,
    "Length_px": 1e-9,
    "Length_calibrated": 1e-9,
}


def sha256(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def read_tiff(path: Path) -> np.ndarray:
    with tifffile.TiffFile(path) as image:
        return np.ascontiguousarray(image.series[0].asarray())


def tiff_signature(path: Path) -> dict:
    pixels = read_tiff(path)
    return {
        "kind": "tiff",
        "shape": list(pixels.shape),
        "dtype": str(pixels.dtype),
        "pixel_sha256": sha256(pixels.tobytes(order="C")),
    }


def read_csv_rows(path: Path) -> list[list[str]]:
    with path.open("r", encoding="utf-8-sig", newline="") as stream:
        return list(csv.reader(stream))


def csv_signature(path: Path) -> dict:
    rows = read_csv_rows(path)
    payload = json.dumps(rows, ensure_ascii=False, separators=(",", ":")).encode("utf-8")
    return {"kind": "csv", "rows": len(rows), "values_sha256": sha256(payload)}


def _u16(data: bytes, offset: int) -> int:
    return struct.unpack_from(">H", data, offset)[0]


def _u32(data: bytes, offset: int) -> int:
    return struct.unpack_from(">I", data, offset)[0]


def _minimal_rotation(points: list[tuple[int | float, int | float]]) -> tuple:
    """Return the lexicographically smallest cyclic rotation in linear time."""
    count = len(points)
    if count < 2:
        return tuple(points)
    doubled = points + points
    left, right, offset = 0, 1, 0
    while left < count and right < count and offset < count:
        a = doubled[left + offset]
        b = doubled[right + offset]
        if a == b:
            offset += 1
            continue
        if a > b:
            left += offset + 1
            if left <= right:
                left = right + 1
        else:
            right += offset + 1
            if right <= left:
                right = left + 1
        offset = 0
    start = min(left, right)
    return tuple(doubled[start:start + count])


def _remove_collinear_vertices(points: list[tuple[int, int]]) -> list[tuple[int, int]]:
    """Ignore redundant integer points that lie inside a straight contour edge."""
    points = list(points)
    while len(points) >= 3:
        keep = []
        count = len(points)
        for index, current in enumerate(points):
            previous = points[index - 1]
            following = points[(index + 1) % count]
            ax, ay = current[0] - previous[0], current[1] - previous[1]
            bx, by = following[0] - current[0], following[1] - current[1]
            cross = ax * by - ay * bx
            between = (current[0] - previous[0]) * (current[0] - following[0]) + (
                current[1] - previous[1]
            ) * (current[1] - following[1]) <= 0
            if cross != 0 or not between:
                keep.append(current)
        if len(keep) == len(points) or len(keep) < 3:
            return keep if len(keep) >= 3 else points
        points = keep
    return points


def _canonical_ring(points: list[tuple[int | float, int | float]], allow_reverse: bool = True) -> tuple | None:
    if len(points) > 1 and points[0] == points[-1]:
        points = points[:-1]
    if len(points) < 3 or len(set(points)) < 3:
        return None
    if all(float(value).is_integer() for point in points for value in point):
        points = _remove_collinear_vertices([(int(x), int(y)) for x, y in points])
    if len(points) < 3:
        return None
    forward = _minimal_rotation(points)
    if not allow_reverse:
        return forward
    return min(forward, _minimal_rotation(list(reversed(points))))


def _decode_shape_contours(data: bytes, shape_size: int) -> list[tuple] | None:
    """Decode ImageJ ShapeRoi paths made from straight polygon segments."""
    if shape_size < 0 or 64 + shape_size * 4 > len(data):
        return None
    values = struct.unpack_from(f">{shape_size}f", data, 64)
    contours = []
    points = None
    index = 0
    while index < len(values):
        command_value = values[index]
        command = int(command_value)
        if command_value != command:
            return None
        index += 1
        if command == 0:  # SEG_MOVETO
            if points is not None:
                return None
            if index + 2 > len(values):
                return None
            points = [(values[index], values[index + 1])]
            index += 2
        elif command == 1:  # SEG_LINETO
            if points is None or index + 2 > len(values):
                return None
            points.append((values[index], values[index + 1]))
            index += 2
        elif command == 4:  # SEG_CLOSE
            if points is None:
                return None
            ring = _canonical_ring(points, allow_reverse=False)
            if ring is None:
                return None
            contours.append(ring)
            points = None
        else:
            # Curved path segments need curve-aware normalization.
            return None
    if points is not None or not contours:
        return None
    return contours


def roi_geometry(data: bytes) -> dict:
    """Decode and canonicalize an ImageJ polygon ROI, excluding display metadata."""
    if len(data) < 64 or data[:4] != b"Iout":
        return {"status": "unsupported", "reason": "invalid ImageJ ROI header"}

    version = _u16(data, 4)
    roi_type = data[6]
    shape_size = _u32(data, 36)
    top = struct.unpack_from(">h", data, 8)[0]
    left = struct.unpack_from(">h", data, 10)[0]
    bottom = struct.unpack_from(">h", data, 12)[0]
    right = struct.unpack_from(">h", data, 14)[0]
    options = _u16(data, 50)
    position = struct.unpack_from(">i", data, 56)[0]
    hdr2 = _u32(data, 60)
    czt = (0, 0, 0)
    if hdr2 and hdr2 + 16 <= len(data):
        czt = tuple(struct.unpack_from(">i", data, hdr2 + offset)[0] for offset in (4, 8, 12))

    common = {
        "status": "decoded",
        "position": position,
        "czt_position": list(czt),
        "subpixel": False,
        "draw_offset": False,
        "corner_arc_size": 0,
    }

    if shape_size:
        if roi_type != 1:
            return {"status": "unsupported", "reason": "composite ShapeRoi with unexpected type"}
        contours = _decode_shape_contours(data, shape_size)
        if contours is None:
            return {"status": "unsupported", "reason": "unsupported composite ShapeRoi path"}
        # Keep relative ring winding (important for holes), but ignore path order
        # and a simultaneous reversal of every ring.
        forward = tuple(sorted(contours))
        reversed_all = tuple(sorted(_minimal_rotation(list(reversed(ring))) for ring in contours))
        common["contours"] = [list(map(list, ring)) for ring in min(forward, reversed_all)]
        return common

    subpixel = version >= 222 and (options & 128) != 0
    if roi_type == 1:
        if version >= 223 and subpixel:
            x, y, width, height = struct.unpack_from(">4f", data, 18)
            bounds = (x, y, x + width, y + height)
        else:
            bounds = (left, top, right, bottom)
        arc_size = _u16(data, 54)
        rectangle = _canonical_ring([
            (bounds[0], bounds[1]), (bounds[2], bounds[1]),
            (bounds[2], bounds[3]), (bounds[0], bounds[3]),
        ])
        if rectangle is None:
            return {"status": "unsupported", "reason": "degenerate rectangle ROI"}
        common["contours"] = [list(map(list, rectangle))]
        common["corner_arc_size"] = arc_size
        return common

    if roi_type not in {0, 7, 8}:
        return {"status": "unsupported", "reason": f"non-area ROI type {roi_type}"}

    count = _u16(data, 16)
    if count == 0:
        count = _u32(data, 18)
    if count < 3 or 64 + 4 * count > len(data):
        return {"status": "unsupported", "reason": f"invalid polygon coordinate count {count}"}

    if subpixel:
        x_offset = 64 + 4 * count
        y_offset = x_offset + 4 * count
        if y_offset + 4 * count > len(data):
            return {"status": "unsupported", "reason": "truncated subpixel coordinates"}
        points = [
            (struct.unpack_from(">f", data, x_offset + 4 * i)[0],
             struct.unpack_from(">f", data, y_offset + 4 * i)[0])
            for i in range(count)
        ]
        if any(not math.isfinite(x) or not math.isfinite(y) for x, y in points):
            return {"status": "unsupported", "reason": "non-finite subpixel coordinates"}
    else:
        x_offset = 64
        y_offset = x_offset + 2 * count
        points = []
        for index in range(count):
            x = _u16(data, x_offset + 2 * index)
            y = _u16(data, y_offset + 2 * index)
            points.append((left + x, top + y))
    contour = _canonical_ring(points)
    if contour is None:
        return {"status": "unsupported", "reason": "degenerate polygon contour"}
    common["contours"] = [list(map(list, contour))]
    common["subpixel"] = subpixel
    common["draw_offset"] = subpixel and (options & 256) != 0
    return common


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
            payload = archive.read(entry)
            members[entry.filename] = {
                "sha256": sha256(payload),
                "geometry": roi_geometry(payload),
            }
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


def normalize_output_key(root: Path, path: Path) -> str:
    parts = []
    for part in path.relative_to(root).parts:
        match = re.fullmatch(r"Work_\d{8}(?:_(\d+))?", part)
        if match:
            parts.append("Work" + ("_" + match.group(1) if match.group(1) else ""))
        else:
            parts.append(part)
    return "/".join(parts)


def compact_signature(signature: dict) -> dict:
    if signature["kind"] != "roi-archive":
        return signature
    members = signature["members"]
    byte_hashes = {name: member["sha256"] for name, member in members.items()}
    canonical = json.dumps(byte_hashes, sort_keys=True, separators=(",", ":")).encode("utf-8")
    return {
        "kind": "roi-archive",
        "member_count": len(members),
        "members_sha256": sha256(canonical),
    }


def output_difference_details(
    path: str,
    baseline_path: Path,
    actual_path: Path,
    baseline_signature: dict,
    actual_signature: dict,
) -> dict:
    if path.lower().endswith(".csv"):
        baseline_rows = read_csv_rows(baseline_path)
        actual_rows = read_csv_rows(actual_path)
        header = baseline_rows[0] if baseline_rows else []
        differing_rows = []
        differing_cell_count = 0
        within_tolerance_cell_count = 0
        outside_tolerance_cell_count = 0
        per_column = {}
        for row_index in range(max(len(baseline_rows), len(actual_rows))):
            left = baseline_rows[row_index] if row_index < len(baseline_rows) else []
            right = actual_rows[row_index] if row_index < len(actual_rows) else []
            cells = []
            for column_index in range(max(len(left), len(right))):
                left_value = left[column_index] if column_index < len(left) else None
                right_value = right[column_index] if column_index < len(right) else None
                if left_value != right_value:
                    differing_cell_count += 1
                    column = header[column_index] if column_index < len(header) else f"column_{column_index + 1}"
                    tolerance = CSV_ABSOLUTE_TOLERANCES.get(column)
                    numeric_difference = None
                    if row_index > 0 and left_value is not None and right_value is not None and tolerance is not None:
                        try:
                            left_number = float(left_value)
                            right_number = float(right_value)
                            if math.isfinite(left_number) and math.isfinite(right_number):
                                numeric_difference = abs(left_number - right_number)
                        except ValueError:
                            pass
                    within_tolerance = numeric_difference is not None and numeric_difference <= tolerance
                    if within_tolerance:
                        within_tolerance_cell_count += 1
                    else:
                        outside_tolerance_cell_count += 1
                    if tolerance is not None:
                        stats = per_column.setdefault(column, {
                            "absolute_tolerance": tolerance,
                            "raw_differing_cells": 0,
                            "within_tolerance_cells": 0,
                            "outside_tolerance_cells": 0,
                            "maximum_absolute_difference": 0.0,
                        })
                        stats["raw_differing_cells"] += 1
                        if numeric_difference is None or numeric_difference > tolerance:
                            stats["outside_tolerance_cells"] += 1
                        else:
                            stats["within_tolerance_cells"] += 1
                        if numeric_difference is not None:
                            stats["maximum_absolute_difference"] = max(
                                stats["maximum_absolute_difference"], numeric_difference
                            )
                    if not within_tolerance and len(differing_rows) < 20:
                        cells.append({
                            "column": column,
                            "baseline": left_value,
                            "actual": right_value,
                            "absolute_tolerance": tolerance,
                            "absolute_difference": numeric_difference,
                        })
            if cells and len(differing_rows) < 20:
                differing_rows.append({"row_number": row_index + 1, "cells": cells[:20]})
        headers_match = bool(baseline_rows) and bool(actual_rows) and baseline_rows[0] == actual_rows[0]
        row_counts_match = len(baseline_rows) == len(actual_rows)
        return {
            "kind": "csv-values",
            "baseline_rows": len(baseline_rows),
            "actual_rows": len(actual_rows),
            "headers_match": headers_match,
            "row_counts_match": row_counts_match,
            "differing_row_count": sum(
                1 for index in range(max(len(baseline_rows), len(actual_rows)))
                if (baseline_rows[index] if index < len(baseline_rows) else None)
                != (actual_rows[index] if index < len(actual_rows) else None)
            ),
            "differing_cell_count": differing_cell_count,
            "within_tolerance_cell_count": within_tolerance_cell_count,
            "outside_tolerance_cell_count": outside_tolerance_cell_count,
            "tolerances_by_column": per_column,
            "semantic_equal": headers_match and row_counts_match and outside_tolerance_cell_count == 0,
            "sample_rows": differing_rows,
        }

    if path.lower().endswith(".zip"):
        baseline_members = baseline_signature["members"]
        actual_members = actual_signature["members"]
        baseline_names = set(baseline_members)
        actual_names = set(actual_members)
        missing = sorted(baseline_names - actual_names)
        extra = sorted(actual_names - baseline_names)
        changed = [
            name for name in sorted(baseline_names & actual_names)
        if baseline_members[name]["sha256"] != actual_members[name]["sha256"]
        ]
        geometry_changed = []
        serialization_only = []
        unverified = []
        for name in sorted(baseline_names & actual_names):
            left_geometry = baseline_members[name]["geometry"]
            right_geometry = actual_members[name]["geometry"]
            if left_geometry.get("status") != "decoded" or right_geometry.get("status") != "decoded":
                unverified.append(name)
            elif left_geometry != right_geometry:
                geometry_changed.append(name)
            elif baseline_members[name]["sha256"] != actual_members[name]["sha256"]:
                serialization_only.append(name)
        return {
            "kind": "roi-contour-comparison",
            "missing_member_count": len(missing),
            "extra_member_count": len(extra),
            "changed_member_count": len(changed),
            "changed_contour_count": len(geometry_changed),
            "serialization_only_difference_count": len(serialization_only),
            "unverified_contour_count": len(unverified),
            "semantic_equal": not missing and not extra and not geometry_changed and not unverified,
            "missing_member_sample": missing[:20],
            "extra_member_sample": extra[:20],
            "changed_member_sample": [
                {
                    "name": name,
                    "baseline_sha256": baseline_members[name]["sha256"],
                    "actual_sha256": actual_members[name]["sha256"],
                    "geometry_status": (
                        "same-contour" if name in serialization_only
                        else "changed-contour" if name in geometry_changed
                        else "unverified"
                    ),
                }
                for name in changed[:20]
            ],
            "changed_contour_sample": geometry_changed[:20],
            "serialization_only_sample": serialization_only[:20],
            "unverified_contour_sample": [
                {
                    "name": name,
                    "baseline": baseline_members[name]["geometry"],
                    "actual": actual_members[name]["geometry"],
                }
                for name in unverified[:10]
            ],
        }
    return {"kind": "signature-only"}


def read_json(path: Path, description: str) -> dict:
    if not path.is_file():
        raise ValueError(f"Missing {description}: {path}")
    return json.loads(path.read_text(encoding="utf-8"))


def locate_one(root: Path, pattern: str, description: str) -> Path:
    found = list(root.rglob(pattern))
    if len(found) != 1:
        raise ValueError(f"Expected one {description} under {root}, found {len(found)}")
    return found[0]


def analyze_platform(platform: str, artifact_root: Path) -> tuple[dict, dict, dict]:
    real_nd2_candidates = (
        artifact_root / "target/native-java21/real-ND2",
        artifact_root / "native-java21/real-ND2",
    )
    real_nd2 = next((path for path in real_nd2_candidates if path.is_dir()), real_nd2_candidates[0])
    input_manifest = read_json(real_nd2 / "ci-input/input-manifest.json", "ND2 source manifest")
    input_metadata = read_json(real_nd2 / "ci-input/input-metadata.json", "decoded ND2 metadata")
    runtime_manifest = read_json(real_nd2 / "ci-input/runtime-manifest.json", "runtime manifest")

    expected_file_hash = input_manifest["source_file_sha256"]
    if expected_file_hash != EXPECTED_INPUT_SHA256:
        raise ValueError(f"{platform}: source manifest does not pin the expected FAST ND2")
    if input_metadata.get("source_file_sha256") != expected_file_hash:
        raise ValueError(f"{platform}: tested input file differs from the pinned source hash")
    if input_metadata.get("source_file_bytes") != input_manifest["source_file_bytes"]:
        raise ValueError(f"{platform}: tested input file size differs from the source manifest")
    if input_metadata.get("source_filename") != input_manifest["source_filename"]:
        raise ValueError(f"{platform}: tested input filename differs from the pinned source")
    dimensions = {
        "width": input_metadata.get("width"),
        "height": input_metadata.get("height"),
        "channels": input_metadata.get("channels"),
        "z_slices": input_metadata.get("z_slices"),
        "time_frames": input_metadata.get("time_frames"),
    }
    expected_dimensions = {
        "width": 1600,
        "height": 1600,
        "channels": 4,
        "z_slices": 1,
        "time_frames": 1,
    }
    if dimensions != expected_dimensions:
        raise ValueError(f"{platform}: expected complete image dimensions {expected_dimensions}, got {dimensions}")
    if input_metadata.get("full_resolution") is not True or input_metadata.get("crop_applied") is not False:
        raise ValueError(f"{platform}: input was not confirmed full resolution and uncropped")
    if input_metadata.get("bit_depth") != 16:
        raise ValueError(f"{platform}: expected 16-bit ND2 pixels")

    models = runtime_manifest["models"]
    segmentation_metadata_path = locate_one(
        real_nd2 / "segmentation", "run_metadata.json", "segmentation run metadata"
    )
    segmentation_metadata = read_json(segmentation_metadata_path, "segmentation run metadata")
    if segmentation_metadata.get("plugin_version") != "4.2.0":
        raise ValueError(f"{platform}: wrong plugin version {segmentation_metadata.get('plugin_version')}")
    if segmentation_metadata.get("status") != "completed":
        raise ValueError(f"{platform}: segmentation status is {segmentation_metadata.get('status')}")
    if segmentation_metadata.get("expected_jobs") != 1 or segmentation_metadata.get("completed_job_records") != 1:
        raise ValueError(f"{platform}: expected one completed full-plane inference job")
    if segmentation_metadata.get("models") != models:
        raise ValueError(f"{platform}: segmentation metadata model hashes differ from downloaded weights")
    if segmentation_metadata.get("fa_channel") != 3 or segmentation_metadata.get("sf_channel") != 2:
        raise ValueError(f"{platform}: inference used the wrong channels")
    jobs = segmentation_metadata.get("jobs", [])
    if len(jobs) != 1 or jobs[0].get("z") != 1 or jobs[0].get("t") != 1:
        raise ValueError(f"{platform}: expected segmentation on Z1/T1")

    classifier_metadata_path = locate_one(
        real_nd2 / "classifier", "classifier_run_metadata.json", "classifier run metadata"
    )
    classifier_metadata = read_json(classifier_metadata_path, "classifier run metadata")
    if classifier_metadata.get("version") != "4.2.0":
        raise ValueError(f"{platform}: wrong classifier version {classifier_metadata.get('version')}")
    if classifier_metadata.get("status") != "completed":
        raise ValueError(f"{platform}: classifier status is {classifier_metadata.get('status')}")
    if classifier_metadata.get("planes_saved") != 1 or classifier_metadata.get("planes_classified") != 1:
        raise ValueError(f"{platform}: expected one completed classifier plane")
    if (
        classifier_metadata.get("raw_channel") != 2
        or classifier_metadata.get("sf_label_channel") != 1
        or classifier_metadata.get("fa_label_channel") != 1
    ):
        raise ValueError(f"{platform}: classifier used the wrong input channels")

    results = {}
    result_paths = {}
    segmentation_dir = real_nd2 / "segmentation"
    classifier_dir = real_nd2 / "classifier"
    if not segmentation_dir.is_dir() or not classifier_dir.is_dir():
        raise ValueError(f"{platform}: segmentation or classifier output folder is missing")
    found_segmentation_names = set()
    for section, directory in (("segmentation", segmentation_dir), ("classifier", classifier_dir)):
        for path in sorted(directory.rglob("*")):
            if not path.is_file() or path.suffix.lower() not in SCIENCE_SUFFIXES:
                continue
            key = normalize_output_key(real_nd2, path)
            if key in results:
                raise ValueError(f"{platform}: duplicate normalized output path {key}")
            results[key] = scientific_signature(path)
            result_paths[key] = path
            if section == "segmentation":
                found_segmentation_names.add(path.name)

    missing = sorted(REQUIRED_SEGMENTATION_OUTPUTS - found_segmentation_names)
    if missing:
        raise ValueError(f"{platform}: missing segmentation outputs {missing}")
    if not results:
        raise ValueError(f"{platform}: no scientific output files were found")

    summary = {
        "status": "completed",
        "input_filename": input_manifest["source_filename"],
        "source_record": input_manifest["source_record"],
        "input_file_sha256": input_metadata["source_file_sha256"],
        "decoded_pixel_sha256": input_metadata["pixel_sha256"],
        "input_dimensions": dimensions,
        "input_bit_depth": input_metadata["bit_depth"],
        "pixel_size_um": [input_metadata["pixel_width_um"], input_metadata["pixel_height_um"]],
        "full_resolution": input_metadata["full_resolution"],
        "crop_applied": input_metadata["crop_applied"],
        "model_sha256": models,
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
        "scientific_outputs": {
            key: compact_signature(value) for key, value in sorted(results.items())
        },
    }
    return summary, results, result_paths


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--artifacts-root", required=True, type=Path)
    parser.add_argument("--report", required=True, type=Path)
    args = parser.parse_args()

    report = {
        "status": "FAIL",
        "scientific_parity_status": "FAIL",
        "byte_exact_output_status": "FAIL",
        "comparison_policy": {
            "tiff_pixel_arrays": "exact",
            "roi_members_and_canonical_contours": "exact",
            "csv_text_and_categorical_values": "exact",
            "csv_numeric_absolute_tolerances": CSV_ABSOLUTE_TOLERANCES,
            "relative_tolerance": 0,
        },
        "platforms": {},
        "differences": [],
        "scientific_differences": [],
    }
    signatures = {}
    output_paths = {}
    for platform in PLATFORMS:
        artifact_root = args.artifacts_root / f"filadh-native-{platform}"
        try:
            if not artifact_root.is_dir():
                raise ValueError(f"Missing native output artifact {artifact_root}")
            summary, signature, paths = analyze_platform(platform, artifact_root)
            report["platforms"][platform] = summary
            signatures[platform] = signature
            output_paths[platform] = paths
        except Exception as exc:
            error = {"platform": platform, "error": str(exc)}
            report["differences"].append(error)
            report["scientific_differences"].append(error)

    if len(signatures) == len(PLATFORMS):
        baseline_platform = PLATFORMS[0]
        baseline = signatures[baseline_platform]
        for platform in PLATFORMS[1:]:
            actual = signatures[platform]
            if actual != baseline:
                baseline_keys = set(baseline)
                actual_keys = set(actual)
                differing = []
                scientific_differing = []
                for key in sorted(baseline_keys & actual_keys):
                    if baseline[key] != actual[key]:
                        details = output_difference_details(
                            key,
                            output_paths[baseline_platform][key],
                            output_paths[platform][key],
                            baseline[key],
                            actual[key],
                        )
                        differing.append({
                            "path": key,
                            baseline_platform: compact_signature(baseline[key]),
                            platform: compact_signature(actual[key]),
                            "details": details,
                        })
                        semantically_equal = (
                            details.get("semantic_equal") is True
                            if details["kind"] in {"csv-values", "roi-contour-comparison"}
                            else False
                        )
                        if not semantically_equal:
                            scientific_differing.append({"path": key, "details": details})
                pair = {
                    "platform": platform,
                    "compared_to": baseline_platform,
                    "missing_files": sorted(baseline_keys - actual_keys),
                    "extra_files": sorted(actual_keys - baseline_keys),
                    "different_files": differing,
                }
                if pair["missing_files"] or pair["extra_files"] or differing:
                    report["differences"].append(pair)
                if pair["missing_files"] or pair["extra_files"] or scientific_differing:
                    report["scientific_differences"].append({
                        "platform": platform,
                        "compared_to": baseline_platform,
                        "missing_files": pair["missing_files"],
                        "extra_files": pair["extra_files"],
                        "different_files": scientific_differing,
                    })

        source_hashes = {item["input_file_sha256"] for item in report["platforms"].values()}
        decoded_hashes = {item["decoded_pixel_sha256"] for item in report["platforms"].values()}
        model_hashes = {
            json.dumps(item["model_sha256"], sort_keys=True)
            for item in report["platforms"].values()
        }
        if len(source_hashes) != 1:
            error = {"error": "ND2 source file hash differs across platforms"}
            report["differences"].append(error)
            report["scientific_differences"].append(error)
        if len(decoded_hashes) != 1:
            error = {"error": "Bio-Formats decoded input pixels differ across platforms"}
            report["differences"].append(error)
            report["scientific_differences"].append(error)
        if len(model_hashes) != 1:
            error = {"error": "Model weights differ across platforms"}
            report["differences"].append(error)
            report["scientific_differences"].append(error)

    report["byte_exact_output_status"] = "PASS" if not report["differences"] else "FAIL"
    report["scientific_parity_status"] = "PASS" if not report["scientific_differences"] else "FAIL"
    report["status"] = report["scientific_parity_status"]
    args.report.parent.mkdir(parents=True, exist_ok=True)
    args.report.write_text(json.dumps(report, indent=2) + "\n", encoding="utf-8")
    print(json.dumps(report, indent=2))
    return 0 if report["status"] == "PASS" else 1


if __name__ == "__main__":
    sys.exit(main())


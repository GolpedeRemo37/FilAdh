# Output files

The default destination is `FilAdh-results` beside the source. Each run creates `Work_YYYYMMDD`, using the computer's local date, for example `Work_20261028`. Further runs that day use `Work_20261028_02`, `_03`, etc.; existing results are never overwritten. Both plugins share this naming rule. Image folders use the input filename without its extension. Several positions add `Series_001`, `Series_002`, etc.; colliding stems get a numbered suffix.

```text
FilAdh-results/
  Work_20261028/
    cell01/
      Original_with_ROIs.tif
      Actin_image.tif
      FA_labels.tif
      SF_labels.tif
      SF_classes.tif
      FA_measurements.csv
      SF_measurements.csv
      SF_classification.csv
      All_ROIs.zip
      FA_ROIs.zip
      SF_ROIs.zip
      filadh-inputs.properties
    run_metadata.json
    run.log
```

Classification uses the same `Work_YYYYMMDD` job naming and writes `classifier_run_metadata.json`, with the same image-folder structure. Only outputs for analyses actually run are present. If you accept a missing-segmentation warning, the affected class planes are black and contain no fabricated class measurements. Available masks stay in the output. `black_placeholder_planes` gives the number of such planes, and `missing_segmentation` records each image, S/Z/T coordinate, channel and missing mask.

| File | Content |
|---|---|
| `Original_with_ROIs.tif` | Original data with positioned ROIs and display settings; in the standalone classifier, the supplied actin input |
| `Actin_image.tif` | Selected actin channel with original intensities, resolution and Z/T dimensions; saved with filament analysis |
| `FA_labels.tif`, `SF_labels.tif` | Object IDs on the original grid; at image level, a full Z/T stack |
| `SF_classes.tif` | 0 background, 1 dorsal, 2 ventral, 3 peripheral; per-plane review adds adhesion context as an overlay |
| Measurement CSVs | Selected compatible fields, one row per retained object; image-level tables also include `Source_series`, `Z`, `T` |
| `All_ROIs.zip` | All processed planes' ROIs at original channel coordinates |
| `FA_ROIs.zip`, `SF_ROIs.zip` | All processed planes for that role, at channel 1 for use with its single-channel label stack |
| `filadh-inputs.properties` | Versioned file links, source name/position/channel and exact processed Z/T coordinates for classifier loading |
| `review_status.json` | Revision/status during review edits |
| `review_error.log` | Diagnostics when segmentation review could not open |

Unprocessed planes are zero in the combined label stacks. Their absence from the input record distinguishes them from processed planes with no objects. Keep the record alongside the TIFFs when moving a result.

Display contrast does not replace raw intensity pixels. Permitted edits update the image-level derived outputs, with atomic replacement per file. The complete group of files is not a single filesystem transaction: wait for Saved before passing it to another process. Keep the Log if a save fails.

There are no `Z1_T1`, `Z1_T2`, etc. export subfolders in 4.2. Each image has one canonical output bundle. ROI coordinates and CSV coordinate columns identify individual planes. Existing results from earlier versions are left untouched.

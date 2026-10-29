# Troubleshooting

Keep the first relevant error and output path from the Log. A processing failure differs from a review-opening failure: completed results may already be saved.

| Problem | Action |
|---|---|
| Run is disabled | Check inputs, explicit channel assignments and classifier file matching. |
| Missing classifier partners | Check shared names and endings in Analysis settings. Do not pair by list position. |
| A preview cannot load | Restore or reselect the file; grouped imports retain the previous set on failure. |
| Pixel size is missing | Correct calibration or use an override for that input/position. |
| A model or engine fails | Check model, engine and JDLL components and the full Log. Engine JARs alone do not establish a working native cache. |
| Review could not open | Inspect saved outputs and review_error.log when present. |
| Saving failed | Check destination, disk space and file locks. Wait for a saved revision before copying. |
| Old controls still appear | Restart Fiji and check for a second FilAdh JAR. |

Include version, Java runtime, file format, C/Z/T/position dimensions, selected ranges and channel mapping when reporting a problem. Share relevant Log/metadata without including private image data unless intended.

# Report an analysis

Record the plugin version, model files, channel assignments, calibration, sampling choice, detection settings and selected Z/time/positions. Keep metadata and the Log with your results.

Describe how segmentation was checked and which corrections were made. For classifier-only analysis, record the origin of the masks, whether they were binary or instance labels, and how they were aligned to the actin image.

Filament Length_calibrated is a calibrated major-axis projected extent, not traced centreline arc length. State the definition when reporting length; see [measurement formulas](../reference/measurements.md).

Manual class changes preserve model probabilities. Undo history is session-local. Saved outputs are the lasting record; per-file atomic saving is not a transaction covering the whole result folder.

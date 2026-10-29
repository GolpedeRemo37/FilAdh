# Review and save results

FilAdh writes results automatically to a new job folder named `Work_YYYYMMDD`, for example `Work_20261028`. Additional jobs that day use `_02`, `_03`, etc., so earlier results remain separate. FilAdh Classifier uses the same rule. When review is enabled and the run contains one eligible image, Fiji can open the original with positioned ROIs and separate result viewers. Review is optional; it is not required for outputs to be saved. Independent images and positions are saved without opening one arbitrary final image.

![Classifier review window with selectable filament classes](../assets/current/classifier-review-4120.png)

In segmentation review, inspect the image, label maps, measurement tables and ROI Manager. Click or select an object to identify it. Deleting a selected ROI or drawing an area to delete removes the associated object from the saved analysis. Use Undo/Redo if a correction was accidental. The ROI Manager is Fiji's native manager; closing its window does not remove stored ROIs. Reopen it from Review when needed.

Classifier review is intentionally different: it allows class changes and Undo/Redo, but does not delete the supplied filament or adhesion objects. Click a filament in the class view or select its row, then choose Dorsal, Ventral or Peripheral from the Class column. The class image, CSV and ROI outputs update when the correction is saved. Focal adhesions are shown as context in the classification view; the supplied filament labels are preserved.

When navigating a stack, the existing review viewers update to the selected plane. Measurement tables follow the active plane instead of accumulating a new window for every frame. A plane with no saved segmentation is identified as having no result; missing coverage is not treated as an empty segmentation.

For folder processing, no review window needs to open. Check the progress and Log during processing; inspect the saved outputs once complete. See the [output reference](../reference/outputs.md) for filenames and table contents.

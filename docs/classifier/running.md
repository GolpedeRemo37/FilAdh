# Run and review a classification

Before running, inspect all three previews and confirm that the actin image and masks depict the same field of view. Select the C channel for each viewer. The actin input must contain intensity values; mask inputs must contain binary foreground or nonnegative object labels. These images are not registered automatically.

Open **Analysis settings…**. Choose **Displayed image** to process the triplet currently visible, or **Loaded collection** to process the matched files. Then choose Z, time and positions/series. The range controls use 1-based indices. First and Last are inclusive and Step starts at First. For individual nonconsecutive selections, use **Choose individual slices, frames or positions…**. Selection is checked against the dimensions of the actin image and masks.

One-plane masks can be used for exactly one selected plane on the corresponding axis. They are not repeated across an entire stack. Before starting, the classifier checks the complete requested scope, the channels and dimensions, pixel calibration, mask values and saved-plane coverage. It reports input problems before running the model.

The default results folder is beside the first actin input. You can change the destination in Analysis settings. The **CSV metrics…** control selects the measurements to export. Run starts processing. Pause waits for a safe point; Run resumes. Stop cancels active inference, discards the incomplete plane and retains completed results. The Log records the files, axes and progress.

## Missing segmentation

A FilAdh result can contain only selected planes. If the selected range includes a plane that has no saved segmentation, the classifier lists the image, position, Z, time, actin channel and missing mask channel before inference begins.

![Warning identifying an image plane with a missing filament mask](../assets/current/missing-segmentation-warning-4120.png)

Choose **Cancel** to adjust the selection; no classification output is created. Choose **Continue** to save a black classification plane for each listed coordinate, with no class measurements for those planes. If one mask exists and the other is missing, the available mask is kept. The `classifier_run_metadata.json` record lists the missing masks and distinguishes saved placeholder planes from planes actually classified.

## Review class assignments

When review is requested for one eligible image, the class table lists each filament and its current class. Click the image or a row to select a filament, then change the **Class** value in its row. The class image, classification CSV and ROI archive are saved as the correction is committed. Undo and Redo (Ctrl+Z and Ctrl+Y) reverse or restore class edits. The history lasts for that review session.

The supplied objects cannot be deleted in Classifier review. For segmentation and deletion tools, use the main FilAdh workflow before classifying.

When moving through a stack, the viewer keeps the previous plane visible while it loads the next plane in the background, then updates the same viewer. If the selected plane has no result, the viewer identifies that state instead of presenting a mask from another plane.

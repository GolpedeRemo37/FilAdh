# FilAdh

FilAdh is a Fiji plugin for segmenting focal adhesions and actin filaments in fluorescence microscopy images. The main command runs segmentation from image intensities. **FilAdh Classifier** assigns classes to existing filament masks, using actin intensity and focal adhesion masks as context.

![FilAdh with an image loaded in its two analysis viewers](assets/current/filadh-window-4120.png)

## Choose a starting point

- [Install and run the plugin](getting-started/installation.md)
- [Analyse an image for the first time](getting-started/first-run.md)
- [Process a folder or a stack](guide/batch.md)
- [Set pixel size and model sampling](guide/calibration.md)
- [Classify existing masks](classifier/index.md)
- [Interpret the saved images and tables](reference/outputs.md)

FilAdh does not infer which fluorophore a channel represents. Inspect each viewer and explicitly choose the channels for the acquisition. Segmentation results should be checked against representative images before their measurements are used.

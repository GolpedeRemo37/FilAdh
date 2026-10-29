# Process folders, stacks and series

FilAdh can process a single displayed plane, a multidimensional image, or a finite collection of files. These choices are made in the plugin; users do not need to run a separate script to start a folder run.

## Load and inspect a collection

Click **Load image / folder… → Load image folder…** in a viewer or drop a folder onto it. The first supported image appears in the viewer. Use the arrows to move through the selected files and choose the channels for the acquisition. The plugin processes the selected collection in the background when you choose **Loaded collection** in **Analysis settings…**. **Displayed image** processes only the currently displayed file.

Files directly inside a selected folder are listed in filename order. Folder selections are finite: newly arriving files are not watched, and ordinary input folders are not searched recursively. If several acquisitions have different channel arrangements, process them separately. A channel number is applied consistently across the collection, so check that the files share the same channel order.

For separate actin and adhesion folders, load each collection into its matching viewer. FilAdh pairs samples by their common names and recognized role endings; it does not pair them by their current arrow positions. Review the preview and Log before running. If names cannot be paired, rename files or use the explicit pairing workflow described in the [input reference](../reference/parameters.md).

## Choose the planes

In **Analysis settings…**, choose **Current**, **All** or **Range** for Z slices, time frames and positions/series. Indices start at 1. Range First and Last are both included; Step starts at First. For example, First 1, Last 5, Step 2 processes 1, 3 and 5.

For a nonconsecutive or otherwise custom combination, select **Choose individual slices, frames or positions…** and tick the indices to include. The selections across axes combine: choosing Z 1 and 3 and T 2 and 4 processes all four Z/T pairs. Each selected coordinate is checked against the input dimensions before inference begins.

A series/position is a field stored within a microscopy file. It is separate from Z and time. Multiple positions are processed as separate image sets; Z and time planes from one position remain together in one stack of saved outputs. The order shown in the viewer is for navigation; it does not change the selected processing scope.

## Run in the background

Results are saved as processing completes. The progress bar and Log show the current stage. Pause waits for a safe point and Run resumes. Stop interrupts the active inference, discards an incomplete plane and keeps completed output. **Show results for a single image** controls whether an eligible single-image run opens review windows. Multiple independent images or positions are saved without opening an arbitrary last image. Turn the option off to keep a single-image run in the background as well.

The output directory contains one folder per source image (filename without its extension), with TIFFs, CSVs, ROIs and metadata. A multidimensional source has one combined Z/T stack; it does not create duplicate per-plane export folders. Plane coordinates remain in the CSVs, ROIs and input record. Details are in [output files](../reference/outputs.md).

## Repeat a run with an ImageJ macro

For segmentation, the **Settings → Save macro for these settings…** command writes the current choices as an ImageJ macro. This is the preferred way to reproduce channel assignments, ranges, thresholds, target sampling, selected CSV columns and review preference. Open the saved `.ijm` file in Fiji's Script Editor and run it, or call the recorded `run("FilAdh", …)` command from another macro.

A typical folder run looks like this:

```javascript
run("FilAdh", "input=[D:/Experiment/images] output=[D:/Experiment/results] fa_channel=3 sf_channel=2 classify=true review=false all_series=true all_z=true all_t=true rescale=true target_pixel_um=0.108");
```

Replace the paths and channel numbers with those for the acquisition. `review=false` requests background processing. The generated macro contains additional settings selected in the interface, including overrides when present. Keep that exported macro with the source data and result metadata. The macro command is for **FilAdh segmentation**; this release does not provide an equivalent macro exporter for FilAdh Classifier.

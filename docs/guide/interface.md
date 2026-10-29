# The FilAdh window

Loading one multichannel acquisition in either viewer places it in both viewers automatically, even when a different acquisition was loaded before. Choose the focal-adhesion and actin channels with their C controls. Both viewers then refer to the same X/Y/Z/T grid; an old preview is not retained as a second analysis input. Separate single-channel files or folders can still be loaded independently into the two viewers.

The main window has two persistent viewers: focal adhesions on the left and actin filaments on the right. Each viewer can use the currently active Fiji image, an image or folder opened inside FilAdh, or a dropped file/folder. Images are previewed in place.

![FilAdh showing focal adhesion C3 and actin C2 at T3](../assets/current/filadh-window-4120.png)

## Choose images and channels

Click **Active Image** to use the image selected in Fiji. Click **Load image / folder…** and choose **Load image files…** or **Load image folder…**, or drag a file or folder onto the relevant viewer. A folder opens at its first image; arrows move through the finite file list. In the main interface, select the focal adhesion collection in the left viewer and the actin collection in the right viewer when they are stored separately. To share a multichannel source, use **Load image / folder… → Use this input in both viewers**.

The C slider chooses the channel separately for each analysis. Its readout gives the selected channel and total number of channels. For a shared multichannel image, distinct available channels are shown initially, but the plugin does not identify fluorophores. In the example, C3 contains the adhesion signal and C2 the actin signal. Z selects a slice, T a time frame, and S appears when the file contains several positions. These controls change the preview; the processing scope is selected separately in Analysis settings.

The ON/OFF switch excludes an analysis while leaving its viewer available for inspection. If only one analysis is enabled, only that segmentation is run. Filament classification requires both adhesion and filament analyses.

## Run controls

**Run** starts the selected scope. **Pause** waits at a safe processing boundary; Run resumes. **Stop** cancels active inference, discards the incomplete plane and retains results already saved. The progress bar and Log report the current activity. Hover over controls for their descriptions.

**Parameters…** opens Analysis settings for scope, calibration, pixel sampling, destination and review. **CSV metrics…** chooses exported measurements. The curved arrows undo and redo review corrections; they are separate from image navigation.

## Processing scope

Choose **Displayed image** to process the image currently shown or **Loaded collection** to process the selected finite list. For separate image folders, samples are paired by their names and recognized role endings; arrows then move both viewers together. If pairing is ambiguous, the Log describes the problem before processing. See [folder and stack processing](batch.md).

In the settings, **Current** uses the viewer coordinate, **All** selects every index, and **Range** applies inclusive First and Last bounds with a Step. The numbered selection window handles nonconsecutive choices. Invalid indices are checked against the loaded images before the model starts.

When **Show results for a single image** is enabled, one eligible result can open for review. Collection runs are saved without opening an arbitrary last image. Clear the option to keep a single-image run in the background as well.

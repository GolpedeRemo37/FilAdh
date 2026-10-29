# Your first segmentation

Open **Plugins → FilAdh → FilAdh**. The two viewers correspond to focal adhesions and actin filaments. Click **Load image / folder…** to choose files or a folder, or use **Active Image** to bring in the image already selected in Fiji. Dropping a file or folder onto a viewer also loads it. The image is shown inside the plugin, so you can inspect it without opening another Fiji window.

![The current FilAdh interface, with both analyses enabled](../assets/current/filadh-window-4120.png)

For a multichannel image, inspect the C slider in each viewer and choose the channel containing the relevant signal. The number at the right is the selected channel and total channel count. No stain is identified automatically. A one-channel image uses channel 1. Switch an analysis OFF if you do not need it; its viewer remains available for inspection. Filament classification requires both focal adhesion and actin analyses.

Before running, open **Analysis settings…** and check the output location, pixel calibration, target sampling and planes to process. For one image, **Current** means the plane currently shown; **All** includes every index; **Range** uses inclusive First and Last bounds with a Step. The extra plane-selection window allows nonconsecutive choices. See [choosing planes](../guide/batch.md#choose-the-planes).

Click **Run**. The progress bar and Log report what is happening. Results save automatically. Pause waits for a safe point; Stop cancels processing and leaves completed planes on disk. A single image can open for review when that option is selected. Folder runs can stay in the background.

Start with a representative image and inspect both the label image and overlays before processing a large study. Then [review the output files](../guide/outputs.md) and keep the run metadata with your data.

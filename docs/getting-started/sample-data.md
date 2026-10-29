# Sample images in this guide

The current interface captures use the supplied 4-channel, 5-timepoint `STACK.tif` image at approximately 0.10833 µm/pixel. The FilAdh main-window image shows its **third time frame (T3)**, with **C3 for focal adhesions** and **C2 for actin filaments**.

![The focal adhesion channel C3 and actin channel C2 at T3](../assets/current/filadh-window-4120.png)

The Classifier collection contains the corresponding T3 actin plane, filament labels and focal adhesion labels. The file shown in each viewer is a single-channel extraction, so the individual C sliders read 1/1. In the original acquisition, the actin and adhesion signals came from C2 and C3 respectively. The three sample files share the same field and T3 coordinate.

![The T3 actin image and its corresponding filament and adhesion masks](../assets/current/classifier-next-4120.png)

The class-review capture replays saved assignments on T3; it does not represent a fresh inference run by this package. These captures document the interface and the saved sample data, rather than serve as a performance comparison.

Use the channel and pixel metadata from your own acquisition rather than copying the sample assignments. The sample acquisition is included in the `sample-data/` folder of this package. The 4.2.0 figures in this guide (393 adhesions, 144 filaments, 57/62/25 classes) were produced from `STACK.tif`, so compare your own run against them only if you use the same file.

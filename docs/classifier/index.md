# FilAdh Classifier

Use FilAdh Classifier when the focal adhesion and filament masks already exist. It assigns one of three classes to each supplied filament, using actin intensity and focal adhesion masks as context. It does not run either segmentation model.

![The three Classifier viewers with a matched image and mask set](../assets/current/classifier-next-4120.png)

The three viewers have fixed roles: **Actin image** is the intensity image; **Filament masks** holds the filament labels; **Focal adhesion masks** holds the adhesion labels. Load a file or folder in each viewer, drop files or folders onto them, or use an image already open in Fiji. A FilAdh experiment folder can populate the three viewers from one selection.

Choose the C channel in each viewer and check the displayed images. The slider readout shows the selected channel and channel count. If all inputs come from one multichannel file, distinct channels are suggested when available; the plugin does not infer which channel contains a biological marker. Z and T controls navigate the stack. When collections are matched, the arrows move all three viewers to the same sample.

Open **Analysis settings…** to choose the displayed set or the loaded collection, output folder, axes and pixel calibration. Run processes the selected scope in the background and saves the classification images, tables and ROIs. **Show results for a single image** controls whether Fiji opens review windows after an eligible single-image run.

If you change classes during review, use Undo/Redo to correct mistakes. Classifier does not delete supplied objects. A mask plane that is missing from the saved segmentation triggers a warning before processing; the warning and outputs are described in [Run and review](running.md#missing-segmentation).

Continue with [loading and pairing inputs](inputs.md), [running a classification](running.md), [troubleshooting input mismatches](wrong-image.md), and [understanding saved files](../reference/outputs.md).

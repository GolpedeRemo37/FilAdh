# FilAdh models

Four TorchScript weights are required for inference:

| File | Purpose |
| --- | --- |
| `fa_enhancement_jdll.pt` | Focal adhesion enhancement |
| `fa_segmentation_jdll.pt` | Focal adhesion segmentation |
| `sf_mask_tangent_jdll.pt` | Actin mask and tangent prediction |
| `filament_classifier_jdll.pt` | Filament classification |

The weights are installed automatically by the FilAdh Update Site (https://sites.imagej.net/FilAdh/) into `models/FilAdhExact/` inside the Fiji application directory.

`SHA256SUMS.txt` lists the checksums of the four weight files and `MODEL_MANIFEST.json` records their export metadata. Building the Java sources does not require the weights.

## License and attribution

The four model weights are licensed under **Creative Commons Attribution 4.0 International (CC-BY-4.0)** by the FilAdh authors. See [LICENSE.txt](LICENSE.txt).

Suggested attribution: **FilAdh model weights — FilAdh authors, https://github.com/GolpedeRemo37/FilAdh, licensed under CC-BY-4.0 (https://creativecommons.org/licenses/by/4.0/).** Indicate any changes to the weights. This attribution identifies the software project; it does not replace citation of the associated research publication when available.

The Java plugin is licensed separately under GPL-3.0-or-later. Model export metadata and checksums do not change the declared weight license.

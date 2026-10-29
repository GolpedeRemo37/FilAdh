# Model weights and release assets

FilAdh uses four TorchScript models. They are runtime resources shared by the Fiji installation and are kept outside Git history. The plugin JAR contains the runner code, not the model weights.

| File | Role |
| --- | --- |
| `fa_enhancement_jdll.pt` | Focal adhesion image enhancement |
| `fa_segmentation_jdll.pt` | Focal adhesion segmentation |
| `sf_mask_tangent_jdll.pt` | Actin filament mask and tangent prediction |
| `filament_classifier_jdll.pt` | Filament classification |

## GitHub Releases

Attach `FilAdh-models-4.2.0.zip` and `FilAdh-models-4.2.0.zip.sha256` to the matching GitHub Release. The archive contains the four weights, `MODEL_MANIFEST.json` and the original `SHA256SUMS.txt`, under `models/FilAdhExact/`. Keep the archive hierarchy when extracting into a development Fiji installation.

The manifest records model identity; the inner checksum file verifies the model bytes. The separate archive checksum verifies the downloaded ZIP. The release package preserves the existing weights without retraining or conversion.

Release assets are separate from the Maven source build. Building the Java plugin does not require downloading these weights. Running inference does. Confirm redistribution terms before making model assets public; a private draft release retains the repository's access restrictions.

## ImageJ Update Site

Installations through the Update Site receive the six files individually under `models/FilAdhExact/`, together with the plugin, additional Java libraries and matching platform engine. Do not upload the model ZIP itself as an Updater resource: the runner expects the extracted files.

The generated `publish-files.txt` in the staged Update Site directory lists the complete payload. Use the [publication guide](update-site.md) to register model and platform engine resources explicitly with the Updater.

# FilAdh

**Find adhesions. Trace and classify actin.**

FilAdh is a Fiji/ImageJ plugin for segmenting focal adhesions and actin filaments in fluorescence microscopy images, and classifying filaments as dorsal, ventral or peripheral. It combines model inference, image review and quantitative measurements in Fiji.

![FilAdh interface with two image viewers](docs/assets/current/filadh-window-4120.png)

## Two workflows

| Command | Inputs | Purpose |
| --- | --- | --- |
| **FilAdh** | Fluorescence images | Segment focal adhesions and/or actin filaments, then classify filaments. |
| **FilAdh Classifier** | Actin images, filament object masks and focal adhesion masks | Classify filaments using existing segmentations. |

Load an image or folder directly into a viewer, or use an image already open in Fiji. A multichannel acquisition can supply both FilAdh viewers; separate channels can also be loaded from separate folders. Check the displayed channels before running. The classifier provides three viewers for its image and mask inputs.

Use the C, Z and T controls to inspect the input. **Analysis settings** selects the displayed image or a loaded collection, with current-plane, all-plane, inclusive-range and individual-plane selections. Folder processing runs in the background and saves results as it proceeds. Run, Pause and Stop control processing.

## Sampling and measurements

The model training sampling is approximately **0.108 µm/pixel**. FilAdh can downsample more finely sampled images for inference and map the predicted masks back to the original image grid. This does not add information to coarsely sampled images. Check image calibration before processing; see [pixel size and calibration](docs/guide/calibration.md).

Review the results against the original image, inspect ROIs, and correct filament classes with Undo/Redo support. CSV measurements, label images and ROI archives form a result bundle for each input image or position. Jobs are stored under `Work_YYYYMMDD`, with a numbered suffix when needed. Choose the reported measurements through **CSV metrics**. See [reviewing results](docs/guide/review.md) and [output files](docs/guide/outputs.md).

For classification, use filament **object labels** (`SF_labels.tif`), which identify individual filaments. A class map (`SF_classes.tif`) represents filament categories and is not an object-label mask.

## Installation

The intended distribution is the **FilAdh ImageJ Update Site**, at `https://sites.imagej.net/FilAdh/`. Publication is being prepared; the site is not yet available for installation.

Once published, enable FilAdh in **Help → Update… → Manage update sites**, apply the changes and restart Fiji. Both commands appear under **Plugins → FilAdh**. The site supplies the plugin, model weights and platform engine. End users do not need Maven or Python.

Use Fiji with **Java 21 or later**; the build is checked on JDK 21 and 25. Runtime validation for this distribution has been performed on Windows x86-64 CPU. Other packaged platforms and first-use native downloads are described in the [installation guide](docs/getting-started/installation.md).

## Documentation

- [User guide](docs/index.md): loading images, channel selection, batch processing, calibration and review.
- [FilAdh Classifier](docs/classifier/index.md): image/mask inputs and paired collections.
- [Measurement reference](docs/reference/measurements.md): CSV columns and their definitions.
- [Algorithms and models](docs/algorithms/index.md): processing and classification methods.

## Build from source

The repository contains the Java sources for both plugins and a Maven build using the SciJava parent POM. Use a JDK from 21 through 25:

```powershell
# Windows
.\mvnw.cmd clean verify
```

```sh
# Linux / macOS
./mvnw clean verify
```

The wrapper uses Maven 3.9.11. Build outputs are `target/FilAdh_Fiji.jar` and `target/FilAdh_Fiji-sources.jar`. Model weights and native engines are runtime assets, distributed separately from source control.

| Resource | Location |
| --- | --- |
| Java sources and menu registration | `src/main/java/`, `src/main/resources/` |
| Tests | `src/test/java/` |
| Maven configuration | `pom.xml`, `.mvn/`, `mvnw`, `mvnw.cmd` |
| User and developer documentation | `docs/`, `mkdocs.yml` |
| Update Site packaging and installation checks | `distribution/` |
| Build and Fiji compatibility workflows | `.github/workflows/` |

See [building and testing](docs/developer/build.md), the [dependency inventory](docs/developer/dependencies.md), [model assets](docs/developer/model-assets.md), [compatibility checks](docs/developer/continuous-integration.md), and [Update Site publication](docs/developer/update-site.md).

## Licensing

Licensing and redistribution terms for the code and model weights require confirmation by the authors before public distribution. See [LICENSING.md](LICENSING.md).

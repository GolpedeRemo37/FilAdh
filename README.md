# FilAdh

**Find adhesions. Trace and classify actin.**

FilAdh is a Fiji/ImageJ plugin for focal adhesion and actin filament segmentation, filament classification and quantitative analysis of fluorescence microscopy images.

![FilAdh with focal adhesion and actin channels loaded](images/filadh-ui.png)

*FilAdh's two viewers show the focal adhesion and actin channels. Select channels and planes, review the analysis settings, then run.*

## Commands

| Command | Inputs | Analysis |
| --- | --- | --- |
| **FilAdh** | Fluorescence images | Segment focal adhesions and/or actin filaments; classify filaments as dorsal, ventral or peripheral. |
| **FilAdh Classifier** | Actin images, filament object masks and focal adhesion masks | Classify existing filament segmentations. |

Load an image or folder in the viewers, or use an image open in Fiji. A multichannel acquisition can supply both segmentation viewers. Separate channel folders can be loaded independently. Check the selected channels before running.

Use **Analysis settings** to process the displayed image or a collection, and select Z slices, time frames and positions. Range limits are inclusive. Run, Pause and Stop control processing; progress and messages appear below the viewers.

The training sampling is approximately **0.108 µm/pixel**. Finer images can be downsampled for inference, with labels restored to the original image grid. Check calibration before processing. Upsampling coarsely sampled images cannot recover missing detail.

Results include object labels, CSV measurements, ROI archives and processing metadata. Jobs use `Work_YYYYMMDD` directories with numbered suffixes when needed. Review ROIs against the original images and use Undo/Redo for corrections. Select the reported measurements through **CSV metrics**.

For the classifier, supply filament object labels (`SF_labels.tif`). Class maps (`SF_classes.tif`) encode categories rather than individual objects.

![FilAdh Classifier with an actin image and paired filament and focal adhesion masks](images/classifier-ui.png)

*FilAdh Classifier pairs an actin image with its filament and focal adhesion masks. The arrows browse the loaded collection.*

<details>
<summary>About the interface images</summary>

These images were rendered from the actual 4.2.0 Swing interface using the supplied reference acquisition. FilAdh shows T3, with focal adhesions on C3 and actin on C2. The classifier shows single-channel extractions of that plane and its saved masks. They illustrate loaded inputs; they are not recordings of a new inference run.

</details>

## Installation

FilAdh requires Fiji with Java 21–25 and is distributed through the FilAdh Update Site, https://sites.imagej.net/FilAdh/.

1. In Fiji, open **Help → Update… → Manage update sites**.
2. Enable **FilAdh**. If it is not listed, click **Add unlisted site** and enter the name `FilAdh` and the URL `https://sites.imagej.net/FilAdh/`.
3. Apply the changes and restart Fiji. Both commands appear under **Plugins → FilAdh**.

The Update Site installs the plugin, the four model weights and the matching JDLL/PyTorch CPU engine. End users do not need Maven or Python. Native libraries may be downloaded the first time the plugin runs. FilAdh has been tested on Windows, macOS and Linux.

## Example data

Example images with expected results are available on Zenodo: **DOI_ZENODO**. The package contains a two-channel quick-start image, the original multichannel files and the output of a reference run (393 focal adhesions and 144 stress fibres). Its `README.md` gives step-by-step instructions for FilAdh and FilAdh Classifier.

## Demonstration videos

Five videos covering the main workflows are available at https://www.youtube.com/playlist?list=PLfjHjNL0ek7s.

## Build

Use JDK 21–25. The Maven wrapper selects Maven 3.9.11 and the POM inherits Fiji dependency versions from SciJava.

```powershell
# Windows
.\mvnw.cmd clean verify
```

```sh
# Linux / macOS
./mvnw clean verify
```

The build produces `target/FilAdh_Fiji.jar` and `target/FilAdh_Fiji-sources.jar`. The default source tests do not require weights or a local Fiji installation. Native integration tests are opt-in; provide weights and engines using `-Dfiladh.nativeTests=true`, `-Dfiladh.models=/path/to/models/FilAdhExact` and `-Dfiladh.engines=/path/to/engines`.

The build uses a fixed Maven download with a SHA-256 check, a versioned SciJava parent, and a pinned JDLL release. Maven Enforcer checks the Java and Maven versions; compilation targets Java 21. GitHub Actions runs the source tests on Windows and Linux with JDK 21 and 25 and rejects tracked build outputs or runtime binaries. These checks make builds repeatable; compatibility with a new Fiji release still requires runtime validation with that release.

## Repository layout

```text
.github/workflows/        Source build checks on Java 21 and 25
.mvn/                    Maven wrapper configuration
images/                  Two interface images used in this README
src/main/java/           Plugin source code
src/main/resources/      Fiji menu registration
src/test/java/           Source and integration tests
models/FilAdhExact/      Model manifest, checksums and download instructions
pom.xml                  SciJava Maven build
mvnw, mvnw.cmd           Maven wrapper scripts
LICENSING.md             Code, dependency and model licensing status
```

The four model weights are distributed through the Update Site and are not build dependencies. See the [model instructions](models/FilAdhExact/README.md) for file names and checksums. Compiled plugins, engine binaries, microscopy data and generated results are not stored in this repository.

## License

FilAdh plugin code is licensed under **GPL-3.0-or-later**: you may redistribute and modify it under GNU GPL version 3 or, at your option, any later version. See [LICENSE.txt](LICENSE.txt).

The four FilAdh model weights are licensed under **CC-BY-4.0**. Credit the FilAdh authors, link to the license and indicate changes when sharing adapted weights. See the [model license and attribution](models/FilAdhExact/README.md). Third-party components retain their own licenses; see [LICENSING.md](LICENSING.md).

## Citation

If you use FilAdh, please cite:

Rey-Paniagua G, García-López-de-Haro C, Hernández-Martínez M, Lachowski D, Muñoz-Barrutia A (2026). FilAdh: degradation-aware analysis of focal adhesions and actin stress fibers. *bioRxiv*. https://doi.org/10.64898/2026.09.28.755011

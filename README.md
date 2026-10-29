# FilAdh

Find adhesions. Trace and classify actin.

This is the source project for FilAdh and FilAdh Classifier 4.2.0. Both plugins are built from the Java files in this repository. An older FilAdh JAR is **not** needed to compile them.

## Build

Use a JDK from 21 through 25. On Windows:

```powershell
.\mvnw.cmd clean verify
```

On Linux or macOS, run `./mvnw clean verify`. The wrapper downloads Maven 3.9.11 on its first run. Maven resolves the Java libraries from Maven Central and the SciJava repository. No local Fiji installation, model weights, Python, engine cache or old binary is required for this build.

The plugin is written to `target/FilAdh_Fiji.jar`; the source attachment is `target/FilAdh_Fiji-sources.jar`. Release archives use a fixed build timestamp. Two clean builds on JDK 21 produced byte-identical runtime and source JARs. See [the build guide](docs/developer/build.md) for native integration tests and dependency reports.

## Install through Fiji

The FilAdh Update Site package has been tested locally but **has not been published**. Once the maintainer has uploaded this release:

1. Start an up-to-date Fiji running Java 21 or later, within the tested build range 21–25.
2. Choose **Help → Update… → Manage update sites**. Enable **FilAdh**, or add an unlisted site named `FilAdh` with URL `https://sites.imagej.net/FilAdh/`.
3. Apply the changes and restart Fiji. Open **Plugins → FilAdh → FilAdh** or **FilAdh Classifier**.

The site installs the four original model weights, the required Java libraries and the platform engine. Users do not need Maven, Python, scripts or a GitHub model download. The existing DJL engine may download native LibTorch components on first use; that download requires network access unless its cache is already populated. See [installation and platform status](docs/getting-started/installation.md).

## Prepare and publish a release

Build runtime inputs with `mvnw.cmd -Pupdate-site clean verify` (or `./mvnw`). The separate `distribution/pom.xml` builds maintainer tools using the official ImageJ Updater. These tools register the model and engine resources explicitly, remove libraries already supplied by a clean Fiji, and test installation through a local HTTP site. They are not installed with the plugin.

Follow [the Update Site guide](docs/developer/update-site.md) to stage, test and, when authorized, publish through ImageJ's WebDAV uploader. Builds, tests and staging do not upload anything. The current [distribution report](DISTRIBUTION_REPORT.md) records artifact hashes, installation results and remaining validation limits.

## Check compatibility with updated Fiji

The [compatibility workflow](docs/developer/continuous-integration.md) tests both the current source and the published plugin in separate, freshly updated Fiji installations on Windows CPU / Java 21. It checks the four models, native processing, repeated exports, review and Undo/Redo using synthetic fixtures. It runs weekly and can be started manually once the workflow is on GitHub's default branch. It never uploads a release.

Before the first publication, run `distribution/ci/Test-FijiCompatibility.ps1 -Mode candidate -RuntimePayload <local-runtime-directory>` from PowerShell 7. Public jobs deliberately fail with `not-published` until the complete Update Site is available. See [the compatibility validation record](CI_VALIDATION_REPORT.md) for checks actually executed locally.

## What changed

* Loading a multichannel acquisition in either FilAdh viewer now updates both viewers, including when another input was already loaded. Separate single-channel inputs remain independent.
* TIFF export uses its own stack container and file metadata, preserving live and virtual inputs during save/review. The classifier resolves a selected FilAdh `SF_classes.tif` to its recorded `SF_labels.tif` object masks and logs that correction.
* See [the input/export fix report](INPUT_EXPORT_FIX_REPORT.md) for the current artifact hashes and follow-up regression checks.
* Both plugins save jobs as `Work_YYYYMMDD` (local date). Further jobs that day add `_02`, `_03`, etc.; existing results are preserved.
* Each source image has one output directory, named after the source without its extension. Masks contain the original Z/T grid; tables retain source-series, Z and T coordinates. The extra per-plane export directories have been removed.
* Active Image is a one-time action. It does not remain selected after loading or browsing another input.
* Closing either plugin window requests immediate Stop. Imported images are released after the worker has stopped; imports that complete after closure are discarded.
* Closing or replacing a review releases its masks, tables, viewer listeners and undo history. The final review unregisters its image listener and stops its timer.
* Java 21 is the minimum. The compilation target is Java 21; Java 8 and 17 are no longer supported.

## Dependencies and installation

The dependency baseline is Fiji **2.18.0**, using `pom-scijava:45.0.0`: ImageJ 1.54p, ImgLib2 8.0.0 and Bio-Formats 8.5.0. These dependencies inherit their versions from SciJava. JDLL 0.6.2 is an explicit, released dependency because SciJava does not manage it. The complete [dependency inventory](docs/developer/dependencies.md) includes transitive and native libraries.

For analysis, Fiji must run on Java 21–25 and have the matching libraries, model weights and platform engine installed. The JAR alone does not contain model weights or LibTorch. An existing Fiji bundled with Java 8 cannot load this release. See [installation](docs/getting-started/installation.md).

## Repository contents

| Path | Purpose |
| --- | --- |
| `pom.xml`, `mvnw`, `mvnw.cmd`, `.mvn/` | Maven build and script-only wrapper |
| `src/main/java/` | Complete plugin sources, including legacy processing code |
| `src/main/resources/plugins.config` | Fiji menu registration for both plugins |
| `src/test/java/` | Lifecycle, output, migration and native stress tests |
| `docs/`, `mkdocs.yml` | User and developer documentation |
| `.github/workflows/build.yml` | Build checks for JDK 21 and 25 |
| `distribution/` | Separate maintainer tools and Updater installation tests |

Do not commit `target/`, compiled JARs, native engines, model weights or acquisition data. Distribute binaries as release/update-site assets. The source archive is separate from the runtime artifacts.

The original project licensing has not been established by the supplied files. See [LICENSING.md](LICENSING.md) before publishing a repository as open source. No new license has been assigned on behalf of the authors.

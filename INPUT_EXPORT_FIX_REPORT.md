# Input sharing and TIFF export fixes — 28 October 2026

This report identifies the corrected 4.2.0 artifacts now installed in the separate publisher Fiji and delivered in the runtime release, source ZIP and local Update Site package. Nothing has been uploaded.

| Artifact | SHA-256 |
| --- | --- |
| `FilAdh_Fiji.jar` | `d2c56bb3febb44e1741984180ffb6bf36dac0cc0276f8d10f356f4315195bfc7` |
| `FilAdh_Fiji-sources.jar` | `15f7284d4037c845a34c417c7d38b84393253548cad0bf0960872d8bba4b0b4c` |

## Corrected behavior

Loading a multichannel image in either FilAdh viewer replaces both viewers' source and input-file state, including a previously loaded acquisition with different dimensions. Active Image follows the same rule. The two viewers still select different C coordinates. Separate single-channel inputs remain independent and retain the dimension/calibration checks; incompatible acquisitions are not silently stretched, registered or repeated across time.

For genuine mismatches, the error now identifies both image titles and their X/Y/C/Z/T dimensions. A failed job with no completed planes reports an error-details directory instead of calling it completed output.

TIFF export now owns its stack container and file metadata. It retains the image pixel values without sharing the disposable container with the live/virtual source. Export cleanup can therefore release its own storage without clearing the input needed by subsequent bundle exports or review. Export containers may retain the planes being written for the duration of the save; this is not a claim of constant-memory streaming for arbitrarily large virtual stacks.

The classifier retains full exception traces in its run log. When its filament-mask viewer receives a canonical `SF_classes.tif` from a saved FilAdh experiment, it resolves the experiment's recorded `SF_labels.tif` and logs the correction. A class map without a valid object-label link receives a specific explanation. The three class values must not be treated as three individual filament instances.

Main-source changes: `FilAdhPlugin.java`, `FilAdhClassifierPlugin.java`, `v41/AtomicFiles.java`, `v41/BatchEngine.java`, `v41/ClassifierEngine.java`, `v41/ClassifierSources.java` and `v41/SegmentationSources.java`. Added regressions: `FilAdhInputTest`, `VirtualExportTest` and `ClassifierSourceTest`. No model weights, preprocessing, inference, segmentation, classification algorithm, measurements or thresholds were changed.

## Executed checks

* Maven `-Pupdate-site verify`, JDK 21: **16 tests passed**, 4 optional native/reference tests skipped; no failures. Tests cover file import over a stale preview, active multichannel sharing, independent monochannel inputs, repeated virtual TIFF exports, complete bundle saves with readable inputs, and class-map resolution.
* Both ImageJ and Bio-Formats read the supplied `STACK.tif` as 1600 × 1600, C4, Z1, T5.
* A hidden UI regression first loaded a stale 32 × 32 preview, then opened that real stack in the other viewer. Both viewers referred to the new acquisition automatically. The resulting UI configuration ran **T3, FA C3 and actin C2**, including classification, and saved a completed output bundle.
* The previous distributed JAR reproduced the reported classifier error using the saved experiment: classification finished, then `ImageStack.getProcessor` threw **Pixel array is null** from `OutputBundle.volume` during `ReviewSession.save`. The baseline traceback is retained in the local validation evidence.
* The corrected build completed two classifier runs with review off and two with review on using the saved experiment's actin image, individual filament labels and adhesion labels. Each run classified 249 filament instances and saved its CSV/TIFF/ROI bundle; the review-enabled runs also opened their review session with visible windows suppressed for testing.
* The updated local site installed exactly one changed file (the plugin JAR) into the disposable Fiji. Its installed Updater 2.0.3 then reported all 17 Windows payload files as installed. Model weights and backend libraries were not re-downloaded.

The native tests used Windows x86-64 CPU, Java 21 and the existing DJL/LibTorch cache. Other platforms, GPU and cold-cache bootstrap remain untested. Outputs from these checks are in the workspace test area; the user's image and existing results were not modified. These are focused reproductions, not a new scientific benchmark.

Evidence is retained under `validation/input-export-20261028/`. The earlier [distribution report](DISTRIBUTION_REPORT.md) records the initial packaging checks and its previous artifact hashes. Existing [publishing instructions](docs/developer/update-site.md) still apply; graphical registration of all platform engine files remains a separate preparation requirement before a complete GUI upload.

## Load the corrected version

The publisher's `plugins/FilAdh_Fiji.jar` has been replaced with the corrected artifact. **Exit Fiji completely and restart the publisher Fiji**, then reload the inputs. Closing and reopening only the plugin does not unload the old Java classes. New jobs continue using `Work_YYYYMMDD`, with numbered suffixes for additional jobs that day.

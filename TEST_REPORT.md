# FilAdh 4.2.0 — verification record

Historical record: the artifact hash below identifies the 27 October build. The 28 October reproducible packaging, readable job-folder naming and Update Site checks are recorded separately in [DISTRIBUTION_REPORT.md](DISTRIBUTION_REPORT.md). Scientific processing and model resources were preserved. Both plugins now use `Work_YYYYMMDD` folders, with numbered suffixes for additional jobs that day; the current build has its own artifact hashes and validation record.

Date: 27 October 2026. Platform: Windows x86-64. Build tools: Maven 3.9.11, Temurin 21.0.12.1+1 and Zulu 25.0.2+10. Dependency baseline: SciJava 45.0.0 / Fiji 2.18.0 release tag. All 52 main Java sources compile without an older FilAdh JAR. The source migration reference binary is used only by an optional comparison test.

## Artifact

* Runtime JAR: `FilAdh-4.2.0-release/plugins/FilAdh_Fiji.jar`
* SHA-256: `9e05bfdd88ce50cb8f5346e20d66418d3621b8ad54c56f7f95eefb5d362c3410`
* Class files: 132, all major version **65** (Java 21).
* Both FilAdh and FilAdh Classifier are present in `plugins.config` and in the compiled classes.
* ImageJ, ImgLib2, Bio-Formats and JDLL classes are not copied into the plugin JAR.

## Executed checks

| Check | Result |
| --- | --- |
| Complete Maven source build and default lifecycle tests on JDK 21 | Passed |
| Same build on JDK 25 | Passed |
| Source ZIP extracted into a clean directory and built without a reference core or weights | Passed on JDK 21 |
| Official script-only Maven Wrapper, including distribution checksum | Passed on Windows; workspace TEMP used to accommodate the agent sandbox |
| One canonical image bundle; no `Z…_T…` folders; retained Z/T coordinates and coverage | Passed |
| Twenty review open/replace/close cycles; disposed sessions and masks collected through weak references | Passed |
| Active Image loses its selected state on import; channel is assigned immediately | Passed |
| Twelve repeated composite TIFF exports; both source-channel pixels and saved pixels preserved | Passed |
| Classification review: change class, Undo/Redo, flush pending autosave on close, release labels/history | Passed on JDK 21 and 25 |
| Postprocessing label-array comparison with the old reference core, sixteen deterministic fixtures | Passed on JDK 21 and 25 |
| Five repeated native analyses of one image on each JDK | Passed |
| Three native Stop/restart cycles on each JDK | Passed |
| Two main-plugin close/reopen cycles during real native inference on each JDK | Passed |
| Five-image background train on each JDK | Passed |
| Twenty-image background train on final JDK 25 build, after temporary-export cleanup | Passed; twenty image folders, no duplicate plane folders |
| Full reference STACK.tif, T3, FA C3 and actin C2, with classification | Passed on JDK 25: **393 adhesions, 144 filaments** |
| Reload exported masks and repeat standalone classification twice | Passed on JDK 25 |
| Close FilAdh Classifier during real native classification | Passed on JDK 25 |
| Strict MkDocs documentation build | Passed |

Reference T3 classification counts: Dorsal: 57, Peripheral: 25, Ventral: 62. Counts are specific to this acquisition and these settings; they are not general accuracy estimates.

The native stress run observed active worker inference tasks before cancellation. Stop returned in **28–77 ms on JDK 21** and **76–117 ms on JDK 25** in these runs. This measures the selected fixtures and machine, not a universal cancellation-time guarantee. Completed planes are retained; incomplete planes are discarded.

## Memory results

The files in `validation/java21/memory.csv` and `validation/java25/memory.csv` record Java heap after a requested GC, Windows working set/private bytes, native children, threads and registered reviews. Samples are taken after comparable cycles finish. The last twenty-image-train samples come from separate JVM invocations and should not be interpreted as a continuation of the earlier JVM's memory curve.

| Stress JVM | Live heap over repeated runs (MiB) | Live heap after run/stop/close sequence (MiB) | Working set at that point (MiB) | Surviving native workers |
| --- | --- | --- | --- | --- |
| Java 21 | 12.3–13.3 | 15.7 | 536.6 | 0 |
| Java 25 | 12.3–14.3 | 13.7 | 552.5 | 0 |

After the real T3 workflow and closing the classifier, the JDK 25 process retained **14.5 MiB of live heap**; its working set was about **758.5 MiB**. The large raw/mask images were released, while JVM/native allocators kept reserved or committed pages. Every sampled completed or stopped phase had **zero live native child processes** and **zero registered review sessions**. Thread counts settled after initialization rather than growing by one full worker set per run.

These checks found no retained-review/mask accumulation or continuing live-heap growth in the exercised cycles. They do not establish that all formats, all image sizes or arbitrary hours-long sessions are leak-free. Closing the plugin window during inference was tested; closing a separately owned Fiji source window during inference was not part of the native stress sequence. Linux/macOS native execution, GPUs, JDK 22–24 and a clean-machine native-cache download were not tested. CI configuration is provided but was not executed on GitHub.

## Final-build follow-up

After profiling the main lifecycle fixes, temporary metadata export views and assembled output stacks were given explicit ImageJ `flush()` cleanup. The final build was checked with the new repeated-composite-export regression on JDK 21 and 25 and a further native twenty-image train. This distinguishes the original stress measurements from the final export-resource follow-up.

The native tests used the unchanged FilAdh weights and the existing working DJL/LibTorch CPU cache. The engine folder identifies itself as TorchScript 2.0.0; the actual cache reports LibTorch 1.13.1 CPU with DJL 0.22.1. See `docs/developer/runtime-assets.json` for model hashes.

## Deployment and publication

The installed local Fiji still has Java 8, ImgLib2 7.1.4 and Bio-Formats 8.0.0-SNAPSHOT. It was not overwritten. This release requires a Java 21+ Fiji with the documented dependency baseline. The release directory includes the new JAR and fourteen Maven runtime JARs, while the original models/engine assets are reused. It is not a replacement Fiji distribution and no update site has been published.

The original 4.1.20 source/package and the user's example output directories were not modified. Old duplicated output folders were not deleted. New runs use the corrected layout. GitHub-ready sources exclude compiled artifacts, model weights and native engines. Project licensing remains to be confirmed by the copyright holders; see `LICENSING.md`.

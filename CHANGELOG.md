# 4.2.0

* Automatically show a newly loaded multichannel acquisition in both FilAdh viewers, replacing stale input state. Keep separate monochannel inputs independent.
* Give TIFF exports independent stack containers and file metadata so export cleanup cannot invalidate live/virtual images. Retain full classifier error traces in the run log.
* Resolve a known `SF_classes.tif` selection to the experiment's recorded `SF_labels.tif` object masks. Report both image titles and X/Y/C/Z/T dimensions for genuinely incompatible split inputs.
* Name jobs `Work_YYYYMMDD` in both plugins, with `_02`, `_03`, etc. for subsequent jobs that day. Allocate folders atomically to preserve existing results across concurrent Fiji processes.
* Prepare an explicit ImageJ Update Site resource manifest, platform-specific engine records and local installation/update tests. Make release JAR and source JAR packaging reproducible.
* Replace the layered binary-core build with a complete Maven source project.
* Require Java 21 and target class-file version 65. Validate the build and native workflow on JDK 21 and 25.
* Adopt the dependency baseline of the released Fiji 2.18.0 tag, using SciJava 45.0.0. Replace the JDLL snapshot with released 0.6.2.
* Export one canonical result bundle per image/position. Remove duplicate `Z…_T…` directories while keeping the original Z/T grid, ROI positions, CSV coordinate columns and classifier input records.
* Make Active Image a one-time action rather than a persistent selected state.
* Cancel native inference when either plugin window closes. Dispose preview buffers and imported images after the worker stops, including imports that finish after closure.
* Dispose replaced/closed reviews, their mask images, history, tables and canvas listeners. Stop the global review timer and unregister its image listener when the final review closes.
* Remove cancelled autosave tasks from the scheduler queue and unregister the correction key dispatcher when no review uses it.
* Restore the worker thread's original context classloader after model operations. Clear native-runner ownership in a finally block, including cancellation and failed model loading.
* Flush temporary TIFF metadata views and assembled export stacks after saving without releasing the source's pixels.
* Add lifecycle, export, source-migration, native cancellation, repeated-run, 20-image-train and T3/classifier checks. Record the executed tests and measured memory separately from compatibility claims.

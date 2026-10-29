# Limits and interpretation

- A folder selection is a finite list. FilAdh does not monitor the folder for new files, and ordinary image folders are read directly rather than recursively.
- Channel numbers are selected by the user. FilAdh does not identify fluorophores or confirm the biological marker.
- Classifier inputs must already correspond in position and spatial coordinates. Filename matching does not register the masks to the actin image.
- Binary masks make connected foreground into objects; touching filaments can therefore become one object. Instance labels preserve identity where they do not overlap.
- Coarse acquisition sampling can reduce model performance. Downscaling a finer acquisition and restoring labels to its original grid cannot recover detail lost during resampling.
- Very small labelled objects may not survive classifier downscaling. Disable downscaling if every input object must be retained.
- Stop terminates the active native worker and discards the incomplete plane. Completed planes are retained. Closing the plugin window requests the same cancellation and releases its imported inputs after the worker has stopped.
- Undo/Redo history is session-local. Individual files are saved atomically, but the whole result folder is not a single transaction.
- Runtime compatibility and native-library provisioning depend on the Fiji distribution and operating system. The included verification record states the environments actually checked for this package.

Inspect representative images and consult the [measurement definitions](../reference/measurements.md) before interpreting quantities.

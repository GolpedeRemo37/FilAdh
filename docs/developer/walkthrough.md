# From input to result

1. Load sources and assign channels. Preview contrast and binary mask display use processor copies.
2. Plan segmentation jobs, or match classifier collections and validate label planes.
3. Sample calibrated planes onto the model grid as needed, then invoke JDLL. Classifier-only runs skip segmentation.
4. Measure and save labels on the original grid, with tables and ROIs.
5. Open one eligible review when requested; independent multi-source collections do not display a final arbitrary item.
6. Highlight objects and apply permitted corrections. Classifier edits change classes; segmentation review also supports deletion. Both use session history and autosave.

Preview imports run on a worker and commit together on the Swing event thread. Native inference runs on its worker; progress and Log are delivered to the UI. A shared lock permits only one active FilAdh inference run.

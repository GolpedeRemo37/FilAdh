# Source inventory

| Class | Role |
|---|---|
| FilAdhPlugin | Segmentation UI and macro entry |
| FilAdhClassifierPlugin | Three viewers, collection navigation and classifier controls |
| ImageSelectionPanel | Previews, native open controls, C/Z/T/S and optional arrows |
| ClassifierSources | Finite file/folder expansion, ordering and path deduplication |
| ClassifierEngine | Matching, validation, classification and saving |
| BatchEngine, RunConfig | Segmentation execution, scope and configuration |
| ScaleSpace | Sampling and original-grid restoration |
| PlaneResult | Canonical objects, measurement tables and owned mask lifetime |
| ReviewSession, ReviewEditor | Native review, class edits, deletion policy and history |
| AtomicFiles | Atomic file replacement |
| ParametersPanel, MeasurementSelectionDialog | Settings and CSV fields |

FocalPipeline, ActinPipeline, FilamentClassifier, ScientificMeasurements, FaWatershed, ImageOps and the actin graph postprocessor are all present as Java sources. There is no retained binary core in the Maven project. See [building and source provenance](build.md).

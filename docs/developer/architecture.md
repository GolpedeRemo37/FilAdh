# Architecture

FilAdhPlugin provides segmentation UI and macros. BatchEngine plans files/positions/planes, validates mappings/calibration, runs the retained pipelines and saves results. RunConfig carries explicit channels, inclusive ranges, scoped pixel overrides and review preferences.

FilAdhClassifierPlugin owns three input collections. ClassifierSources expands files/folders; ClassifierEngine.pairs resolves shared names. A grouped preview import commits only after all affected files load. Source navigation is separate from review history. Inference uses the retained FilamentClassifier on supplied labels and actin intensity.

ScaleSpace handles model sampling and original-grid restoration. PlaneResult holds canonical labels, tables and identities. ReviewSession owns its native Fiji displays and tables. allowDeletion is true for segmentation and false for classifier review. ReviewEditor records permitted edits. Native-manager reconciliation restores externally removed classifier ROIs rather than deleting their masks.

AtomicFiles writes outputs through temporary files and replacement. Display ROIs are copies of canonical geometry.

## Build and dependencies

The standard Maven build compiles every plugin class from `src/main/java`, targeting Java 21. SciJava manages Fiji library versions. The build never reads an older FilAdh core JAR. Model weights are unchanged.

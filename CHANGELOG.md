# Releases

## 4.2.0

### Image analysis

- Focal adhesion and actin filament segmentation, with dorsal, ventral and peripheral filament classification.
- A separate FilAdh Classifier command for actin images and existing object masks.
- Multichannel acquisitions, separate channel inputs and paired image collections.
- Selection of Z slices, time frames and positions through current, all, inclusive range or individual selections.
- Calibration-aware resampling to the model training sampling, with label outputs on the original image grid.

### Processing and review

- Background collection processing with Run, Pause, Stop and progress reporting.
- Image and mask viewers with channel, slice and time controls.
- ROI review and class correction with Undo/Redo and synchronized saved results.
- One result bundle per source image/position, including label images, selected CSV measurements, ROI archives and processing metadata.
- Dated job directories using `Work_YYYYMMDD` and numbered suffixes.

### Build and distribution

- Complete Java source project with a SciJava Maven build, Java 21 compilation target and checks on JDK 21 and 25.
- Separate source, runtime and model assets.
- ImageJ Update Site resource manifests and platform-specific engine packages.
- Automated build checks and compatibility checks against freshly updated Fiji installations.

The user guide describes the workflows and their limits. Executed tests, platform coverage and artifact identities are recorded in the developer documentation and validation reports.

# Run records

Segmentation writes run_metadata.json and run.log in each new run folder. The current schema is 2. Status values include running, completed, stopped and failed.

| Field | Meaning |
|---|---|
| plugin_version, schema_version | Software and record format |
| status, error | Outcome and failure detail |
| expected_jobs, completed_job_records | Selected and completed plane jobs |
| fa_channel, sf_channel, classify | Analysis mapping and classification choice |
| show_results | Review request; several independent sources still do not open automatic review |
| target_pixel_um, rescale_finer_images | Sampling configuration |
| fa_threshold, sf_threshold | Detection thresholds |
| sf_length_method | Reported filament-length definition |
| models | Model identities and integrity information |
| jobs | Source/position/Z/T, counts, input pixel sizes and model dimensions per completed plane |

The classifier writes `classifier_run_metadata.json`. It records version, status/error, saved and classified plane counts, review request, role channels, selected files/folders and filename endings. If missing segmentation is accepted, `black_placeholder_planes` counts the saved black planes, `missing_segmentation_accepted` records that choice, and `missing_segmentation` lists each missing role with its image, S/Z/T coordinate and channel. `object_deletion_allowed` is false and `raw_intensity_reference` is actin.

These records complement selected CSV parameter columns and the Log. They do not replay interactive history. Retain source inputs and an exported segmentation macro when exact rerunning is needed.

Each image folder also has `filadh-inputs.properties` (schema 1). It records relative `raw`, `sf`, `fa` TIFF paths when available; `source_name`, `source_path`, `source_series`, `source_series_count`, `raw_channel`; and `processed_planes` as semicolon-separated `z,t` coordinates. The classifier uses these links and checks selected planes against the mask coverage before inference. The record is written after the linked outputs. Paths must stay within the image folder.

For separate fluorescence inputs, the saved original has selected FA intensity at C1 and actin intensity at C2. The handoff record additionally keeps `fa_source_path`, `sf_source_path`, `fa_input_channel` and `sf_input_channel`. Run-level channel numbers refer to the original selected input channels; the separate output coordinates are recorded by the ROI positions and saved stack.

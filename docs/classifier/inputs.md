# Images, masks and matching

Use `SF_labels.tif` for individual filament objects. `SF_classes.tif` stores the three class values and is not an instance mask. When a selected `SF_classes.tif` belongs to a saved FilAdh experiment, the viewer loads the linked `SF_labels.tif` instead and records this in the Log. Without that saved link, choose the object-label file explicitly. Class colours must not be interpreted as three individual filaments.

## Continue from FilAdh

Load or drop a result folder from FilAdh 4.2.0 into any classifier viewer. You can select one image folder, the folder for a complete run, or an experiment folder containing several runs. FilAdh looks for its saved input records and fills all three viewers together: actin intensity, filament labels and adhesion labels.

![One experiment folder fills the three viewers](../assets/current/classifier-next-4120.png)

Each saved image needs both segmentations for a complete classifier set. If only one segmentation was run, load that folder into its matching mask viewer and supply the missing inputs separately. A result containing only adhesions does not provide an actin intensity image.

The input record, `filadh-inputs.properties`, links the files to their source image and position. It also lists the Z/time planes that were processed. Analysis settings starts with that saved range. If you select an unprocessed plane, Classifier warns you before starting; see [missing segmentations](running.md#missing-segmentation) for the choices. A saved nonconsecutive Cartesian selection is retained. If the saved Z/time combinations do not form a complete Cartesian selection, the preview starts on one saved plane; choose saved planes in Analysis settings.

Keep the small input record beside its TIFF files when moving a result. If several runs contain the same sample, choose the intended run. Duplicate identities are reported instead of choosing one for you. Saved result folders are searched up to four directory levels below the selected folder; unrelated image folders are not searched recursively.

## Bring your own inputs

**Actin image** needs intensity values, not a segmentation. Pixel size is read from this image. The mask viewers accept object labels or binary masks. The sample T3 channels are extracted into single-channel files, so their C sliders read 1/1; these were C2 (actin) and C3 (focal adhesions) in the original `STACK.tif` acquisition.

A label image uses 0 for background and positive integer IDs, up to 65,535. In a binary mask, foreground shares one value; touching pixels form 8-connected objects. Crossing filaments can merge into one object. Use separate labels when filament identity matters.

Use TIFF or PNG to keep mask values intact; JPEG is unsuitable for object IDs. Choose `SF_labels.tif`, not `SF_classes.tif`: class values describe types, not individual objects. Mask previews show foreground in white. Original IDs and files are unchanged.

Click **Load image / folder…**, then **Load image files…** or **Load image folder…**. The image chooser accepts several files. You can also drop files or folders onto a viewer. For ordinary folders, files directly inside the selected folders are included, in filename order. Drop several folders together to combine them.

**Active Image** takes the image selected in Fiji. Unsaved images can be used for one set at a time; a collection needs saved inputs in all three viewers. If one multichannel file contains intensity and both mask channels, open it in each viewer and check the displayed channels; distinct channels are initially shown when available. Raw fluorescence channels cannot replace segmentation masks.

## How names are matched

With exactly one file in each viewer, the three inputs are your chosen set, even when they came from folders and have different names. For example, `hela_data1.nd2`, `SF_labels.tif` and `FA_labels.tif` can be used together. Their dimensions and mask values are checked before inference.

Collections are matched by sample identity, never by list position. Saved FilAdh results use their input records. Other files use the filename without its extension, including `.ome.tif`. Common role endings and prefixes are recognized automatically:

| Actin image | Filament masks | Adhesion masks | Shared identity |
|---|---|---|---|
| `cell01.tif` | `cell01.tif` | `cell01.tif` | `cell01` |
| `cell01_actin.tif` | `cell01_SF.tif` | `cell01_FA.tif` | `cell01` |
| `cell01_raw.tif` | `cell01_SF_labels.tif` | `cell01_FA_labels.tif` | `cell01` |

A generic filename such as `SF_labels.tif` uses its containing sample folder as the identity. For less common conventions, enter the filename ending for each role in **Analysis settings**. Explicit endings take precedence; files without that ending are excluded. Sample identities remain case-sensitive. Missing partners and duplicate identities stop processing before inference.

![Optional filename endings](../assets/current/classifier-parameters-4120.png)

## Browse before running

Use the arrows beside the filename. Once matching is complete, either arrow moves all three viewers to the corresponding sample. The counter identifies the shown set. The actin collection determines the browsing order; mask inputs follow by identity.

![The next sample stays paired](../assets/current/classifier-next-4120.png)

Before matching is complete, arrows browse each viewer independently. Failed imports keep the previous previews. Hover over a shortened filename for its full path.

Z, T and S previews stay synchronized where the corresponding position exists. S selects a position inside a file; position n pairs with position n in the other inputs. All three inputs must match in X/Y. A mask with a single Z slice, frame or position can be used when the corresponding selection contains exactly one index: it is associated with that selected original plane or position. Otherwise mask Z/T and position counts must match the original. The classifier does not register masks or repeat a single-plane mask over multiple frames.

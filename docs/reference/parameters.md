# Parameter reference

The retained core supplies these scientific settings. The current layer adds explicit channels, model sampling, per-input calibration overrides, inclusive ranges and review policy.

## Scientific settings

Detection controls are in Analysis settings in the main window. Marker spacing is internal. Classifier-only runs do not use detection thresholds.

| Setting | Field | Default | Effect of increasing | Effect of decreasing |
|---|---|---:|---|---|
| FA probability threshold | `faThreshold` | `0.5` | Fewer foreground pixels; smaller and possibly fractured objects | More foreground; merging and noise |
| FA minimum area | `faMinimumAreaMicron2` | `0.1 µm²` | Removes more small objects | Retains smaller objects and noise |
| FA watershed spacing | `faMarkerDistanceMicron` | `0.432 µm` | Fewer seeds → more merging | More seeds → more splitting |
| Filament probability threshold | `sfThreshold` | `0.975` | Thinner, fragmented or empty masks | Thicker masks; spurious bridges |
| Filament minimum length | `sfMinimumSkeletonLengthMicron` | `1.5 µm` | Removes more short and curved candidates | Retains more short fragments |
| Manual XY override | `useManualPixelSize` | `false` | Replaces metadata scale entirely | Uses the calibration resolver |
| Manual pixel width | `manualPixelWidthMicron` | `1.0` (inactive) | Larger physical areas/lengths, smaller resolved pixel cutoffs | Opposite |
| Manual pixel height | `manualPixelHeightMicron` | `1.0` (inactive) | As above | Opposite |

!!! warning "The filament threshold default is 0.975"
    Not 0.99. Some earlier documentation, including material describing pre-3.5 builds, gives
    0.99. The value compiled into this build is `0.975`, and it is what
    `run_metadata.json` records for an untouched run.

!!! warning "The watershed spacing is physical, not a pixel count"
    In this build the field is `faMarkerDistanceMicron` and holds **micrometres**. The
    default `0.432 µm` is `4 × 0.108` — "four pixels at a 0.108 µm acquisition", expressed
    physically so it behaves consistently across pixel sizes.<br>
    Older builds had an integer `faMarkerDistance` in pixels, defaulting to 4. If you are
    reading documentation that says "FA marker distance, 4 px", it describes a build before
    this one.

### Validation and clamping

| Input | Rule |
|---|---|
| Probability thresholds | Clamped to `[0, 1]` |
| Physical cutoffs | Forced to at least `1e-9` |
| Manual pixel size | Both values must be finite and `> 0`, or the run is rejected |
| Decimal separator | A period. `0,975` is not parsed as `0.975`. |

Thresholds are edited with a 0–1 slider plus an exact-value text field; the two stay in
sync. **Cancel** leaves every setting unchanged.

Do not use NaN or Infinity as sentinel values anywhere.

### How physical values resolve to pixels

| Quantity | Formula | At `sx = sy = 0.10833 µm` |
|---|---|---:|
| Minimum FA area | `max(1, ceil(A_min / (sx·sy)))` | 9 px |
| Minimum filament skeleton | `max(1, ceil(L_min / sqrt(sx·sy)))` | 14 px |
| Watershed marker spacing | `max(1, round(0.432 / sqrt(sx·sy)))` | 4 px |

The defaults are the values of the companion study (Methods and Supplemental Table S1 of the companion study).
At the coarser MRC-5 sampling (0.122 µm/px) they resolve to 7 px, 13 px and 4 px.

!!! info "Changed in 4.0"
    The marker spacing is rounded to the nearest pixel (4 px at 0.108 µm/px); earlier
    builds floored it to 3 px. The FA area and SF length defaults follow the companion
    study (`0.1 µm²`, `1.5 µm`).

---

## Run and display settings

No biological channel is assigned by default. Segmentation macros use 0 to disable an analysis. Sampling defaults to 0.108 um/pixel with finer-input downscaling enabled; measurements and restored labels use the original grid.

Saving is automatic. The single-image checkbox requests review; several independent sources do not open automatic review. Pixel overrides are keyed to one source/position. CSV selection retains compatible fields for each table family.

Classifier settings add filename endings and disable deletion. Supplied masks bypass segmentation thresholds and filters. See [classifier inputs](../classifier/inputs.md).

## Internal postprocessor constants

These are the `Config` values that `ActinPipeline` passes to the compiled V3 postprocessor.
They are **fixed in this build and not exposed in the UI**. They follow Supplemental
Table S1 of the companion study. Table S1 gives one geometric-direction limit (30°) and one
tangent-orientation limit (20°); in this implementation the first is
`junctionOppositeDirDeg` and the second is `junctionSameAngleDeg`, which also bounds the
undirected geometric mismatch of a pair.

!!! note "Not the defaults of `postprocess_tangent_v3.py`"
    The study's script defaults (tangent jump 30°, junction protection 4 px, 3 arms,
    bridge 30 px, 20°/12°, cut gaps kept) differ from Table S1. FilAdh uses the Table S1
    values.

They are listed here so you can report what was used and so a developer modifying them knows
the surface area. The `Config` constructor may declare different defaults — **the overrides
below are what this pipeline actually uses.**

!!! danger "These are pixel-based, not physical"
    These pixel-based constants act on the model grid. Without resampling, their physical extent depends on calibration. Their
    effective behaviour changes with pixel size even when your explicit settings do not.
    Keep resolution constant within a study, or test resolution dependence explicitly.

### Skeleton and pruning

| Field | Value | Role |
|---|---:|---|
| `maxBranchLengthPx` | `10` | Prune a terminal path into its junction if the edge count is below this |
| `minSkeletonPixels` | `ceil(L/sqrt(sx·sy))`, ≥ 1 | Early and repeated skeleton-pixel cutoff |
| `finalMinSkeletonPixels` | same resolved cutoff | Final per-label skeleton count |
| `minSize` | `8` | Pixel-area cutoff on seeds and final labels |
| `connectivity` | `2` | 8-neighbour initial seed components |
| `finalConnectivity` | `2` | 8-neighbour final connectivity (`1` would be 4-neighbour) |

### Path-angle cuts

| Field | Value | Role |
|---|---:|---|
| `pathAngleJumpDeg` | `40°` | Minimum geometric/tangent discontinuity to accept a cut |
| `angleWindowPx` | `6` | Path-index half-window for direction and tangent neighbourhoods |
| `minCutSpacingPx` | `10` | Suppress cuts closer than this in path-index distance |
| `cutRadiusPx` | `1` | Radius of the disk deleted at a cut point |
| `suppressPathCutsNearJunctionPx` | `2` | Dilations of the junction core excluded from path cutting |

### Junctions and bridges

| Field | Value | Role |
|---|---:|---|
| `junctionMinArms` | `2` | Minimum neighbouring components to consider splitting |
| `junctionArmLengthPx` | `10` | Number of nearest arm pixels sampled for direction — a **count**, not an arc length |
| `junctionCutRadiusPx` | `1` | Radius of the disk deleted at junction core pixels |
| `junctionReconnectOppositeArms` | `true` | Enable pair selection and bridging |
| `junctionSameAngleDeg` | `20°` | Maximum tangent-orientation (and undirected geometry) mismatch for a pair |
| `junctionOppositeDirDeg` | `30°` | Maximum geometric-direction deviation from exactly opposite arms |
| `junctionMaxBridgePx` | `45` | Maximum Euclidean anchor separation for a bridge |
| `junctionBridgeRadiusPx` | `0` | Bresenham line only; larger would thicken the bridge within the mask |
| `keepCutGaps` | `false` | Cut pixels may be regrown during final dilation (cut-gap policy disabled) |
| `cutGapRadiusPx` | `-1` | Sentinel — use `max(path cut radius, junction cut radius)` = 1 px |
| `finalJunctionCleanup` | `true` | Re-skeletonise labels and cut remaining within-label junctions |
| `finalJunctionCutRadiusPx` | `1` | Radius of the cleanup deletion |

### Tangent sampling

| Field | Value | Role |
|---|---:|---|
| `tangentSampleRadiusPx` | `1` | Euclidean disk radius for sampling valid tangents |
| `minValidTangentPx` | `2` | Minimum **gathered samples** (duplicates count) for tangent support |

### Growth

| Field | Value | Role |
|---|---:|---|
| `initialDilationIterations` | `1` | Mandatory unmasked 4-neighbour growth. **Can add pixels outside the semantic mask.** |
| `maxAdaptiveDilationIterations` | `10` | Upper bound on subsequent strict masked whole-label growth |

### If a developer changes these

Expect: crossings merging or fragmenting, path fragmentation, gaps inside labels, and growth
outside the mask. A single label image cannot encode two objects at the same pixel, so
merging is destructive.

Any change requires a **new build identifier** and a regression suite over crossings, loops,
image edges, and anisotropic images — plus a re-check of every result produced with the old
constants.

### Image-bounded ranges

Range spinners use `1..loaded dimension`, not an arbitrary large integer limit. First/Last stay ordered; Step uses `1..Last-First+1`. Single-plane axes remain on Current with range controls disabled. Invalid typed values cannot be applied. Previously stored out-of-bounds ranges block Run until reviewed. Full-collection preflight also validates dimensions, channels and calibration of separate inputs before starting a model.


Individual selections can also be supplied in macros, for example `t_indices=1,3,5`, `z_indices=1,3` or `series_indices=2,4`. Indices are one-based, distinct and increasing. They override the corresponding Current/All/Range choice and are validated for each file.

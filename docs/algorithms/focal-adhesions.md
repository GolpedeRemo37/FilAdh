# Focal adhesion pipeline

Two degradation-aware networks and the watershed of the published pipeline. The job is to
turn a fluorescence plane into a set of individually labelled adhesions.

```mermaid
graph TD
  A["Raw FA plane + physical XY scale"] --> B["Normalise using full-plane finite extrema"]
  B --> C["Reflection-pad to a multiple of 16"]
  C --> D["Enhancement network"]
  D --> E["Clamp output to 0…1"]
  C --> F["Stack 2 channels:<br/>0 = normalised raw<br/>1 = enhanced"]
  E --> F
  F --> G["Segmentation network → 1 logit channel"]
  G --> H["Crop, stable sigmoid,<br/>keep p above threshold"]
  H --> I["Exact Euclidean distance transform"]
  I --> J["peak_local_max markers<br/>→ 4-connected priority flood"]
  J --> K["Minimum-area filter"]
  K --> L["Instance labels · binary mask<br/>measurements · ROIs"]
```

![Adhesion result on the sample cell](../assets/example-fa-result.png)

*An example result on the bundled sample cell: 393 adhesions, with touching adhesions kept
apart.*

## Stage 1 — Enhancement

The normalised plane goes through `fa_enhancement_jdll.pt`, the NAFNet-GAN generator of the
Poisson-50 degradation-aware model (trained on 50 % Poisson–Gaussian noise and 1/6 each of
PSF blur, Gaussian defocus and clean images).

Its output is continuous and **can leave the 0–1 range**, so Java clamps it to `[0, 1]`.

!!! note
    The clamped output is **not renormalised** before the segmentation network. Whatever
    dynamic range survives the clamp is what stage 2 receives.

Diagnostic window: `_FA_Enhanced` (float32).

## Stage 2 — Segmentation

The segmentation network `fa_segmentation_jdll.pt` takes **two channels**:

| Channel | Content |
|---:|---|
| 0 | the normalised raw plane |
| 1 | the clamped enhancement output |

It returns a single logit channel — foreground logits, not a terminal sigmoid.

Java crops to the original size, applies the stable sigmoid, and keeps pixels where
`p > faThreshold` (default `0.5`), comparing strictly.

Diagnostic window: `_FA_Probability` (float32):

![The FA probability diagnostic window](../assets/fiji-result-fa-probability.png)

*Bright where the network is confident a pixel is adhesion. If your result looks wrong, look
here first — if this map is already wrong, no threshold will rescue it.*

## Stage 3 — Instance separation

This is where touching adhesions become separate objects. FilAdh reproduces the published
Python procedure:

```python
distance = scipy.ndimage.distance_transform_edt(mask)
peaks    = skimage.feature.peak_local_max(distance, labels=mask,
                                         min_distance=d_px, exclude_border=False)
labels   = skimage.segmentation.watershed(-distance, markers, mask=mask)
```

### 3a. Distance map

An exact Euclidean distance transform of the thresholded mask (two-pass
Felzenszwalb–Huttenlocher), identical to `scipy.ndimage.distance_transform_edt`.

### 3b. Markers

A pixel is a candidate peak where it equals the maximum of its `(2·d_px + 1)²` neighbourhood
(nearest-edge border handling) and its distance is above zero. Candidates are sorted by
distance, descending, with ties kept in row-major order, and a candidate is rejected if an
already accepted peak lies within Chebyshev distance `< d_px`. The spacing is

```text
d_px = max(1, round(faMarkerDistanceMicron / sqrt(sx · sy)))
```

The `0.432 µm` default resolves to **4 px** on all three test datasets, the value of the
published pipeline.

### 3c. Priority flood

Markers seed a flood over `−distance` with 4-connectivity, ordered by value and then by
insertion age, using the same binary heap as scikit-image. There is no watershed line.

!!! note "Equivalence"
    On the test images the Java implementation gives 99.85–99.999 % identical labels to
    scikit-image 0.24 (mask Dice ≥ 0.9992). The residual ±1 object per image comes from
    ties between equal distance values.

## Stage 4 — Filtering

Regions are removed when their area is below the physical minimum:

```text
keep if  N · sx · sy ≥ faMinimumAreaMicron2        (default 0.1 µm²)
```

At 0.108 µm/px this keeps objects of **9 px** or more; at the coarser MRC-5 sampling
(0.122 µm/px) it keeps 7 px or more. The value is the one given in the companion study. Surviving labels are renumbered.

## Saved results

FA_labels.tif stores retained IDs on the original grid, with selected measurements in FA_measurements.csv. The original with positioned ROIs is saved once per source/position. Model intermediates are not normal outputs. See [output files](../reference/outputs.md).

## Diagnosing common outcomes

| What you see | Likely cause | What to look at |
|---|---|---|
| Adhesions merged into blobs | Marker spacing too large, or threshold too permissive | `_FA_Probability`; then try a smaller spacing |
| A single adhesion split into pieces | Spacing too small | `_FA_Binary_Mask` vs the source; try a larger spacing |
| Very few objects | Threshold too high, area cutoff too high, wrong channel, or bad calibration | `_FA_Probability` first — is the map itself empty? |
| Many tiny objects | Threshold too low, area cutoff too low | The resolved pixel cutoff in the log |
| Plausible count, wrong objects | Over-splitting in one region cancelling over-merging in another | Overlay ROIs on the source and look, region by region |

A count that looks right is the least reliable evidence available. Always inspect the
overlay.

# Actin filament pipeline

This is the most involved part of FilAdh, and the reason is a single hard problem:
**filaments cross each other.** A plain connected-components labelling of a stress-fibre mask
merges every crossing fibre into one enormous object.

FilAdh's answer is to predict a local *direction* alongside the mask, then use that direction
to decide which arms of a junction belong to the same fibre — cutting the rest apart.

```mermaid
graph TD
  A["Raw actin plane"] --> B["Normalise + reflection-pad to a multiple of 16"]
  B --> C["Network → 3 channels:<br/>0 = mask logit<br/>1, 2 = cos2θ, sin2θ"]
  C --> D["Sigmoid + strict threshold → semantic mask<br/>Half-angle decode → tangent field"]
  D --> E["Zhang–Suen LUT skeletonisation"]
  E --> F["Prune short terminal branches (under 10 edges)"]
  F --> G["Cluster junctions · sample arm directions and tangents"]
  G --> H["Pair opposite arms · cut unpaired junctions and high-angle path points"]
  H --> I["Bridge paired arms with in-mask Bresenham lines"]
  I --> J["Label seeds · skeleton-count and area filters"]
  J --> K["Within-label junction cleanup"]
  K --> L["1 unmasked growth step + up to 10 masked adaptive steps"]
  L --> M["Relabel · re-filter"]
  M --> O["Instance labels · measurements · ROIs"]
```

![Filament result on the sample cell](../assets/example-sf-result.png)

*An example result on the bundled sample cell: 144 fibres. In the raw image (middle) the fibres overlap into a continuous mesh; the separation
on the right is what the rest of this page describes.*

## Stage 1 — Mask and tangent

`sf_mask_tangent_jdll.pt` returns **three** channels:

| Channel | Content |
|---:|---|
| 0 | filament mask logit |
| 1 | cos 2θ |
| 2 | sin 2θ |

The tangent head is divided by its channel-wise L2 norm (clamped at ≥ 1e-6) before output.

Channel 0 goes through the stable sigmoid and a strict threshold (default **`0.975`**) to
give the *semantic mask*.

The angle is decoded from the doubled-angle representation:

```text
θ = ½ · atan2(channel2, channel1),   wrapped into [0, π)
```

Doubled angles are used because a filament's direction is **undirected** — pointing "up" and
"down" along a fibre are the same thing. Averaging raw angles would put the mean of 179° and
1° at 90°, which is exactly wrong; averaging doubled angles puts it at 0°, which is right.

A tangent is **valid** only where the semantic mask is true *and*
`|cos2θ| + |sin2θ| > 1e-6`. A zero-magnitude prediction stores an angle of 0 but is marked
invalid.

Diagnostic windows: `_SF_Probability` (float32), `_SF_Semantic_Mask` (uint8 0/255),
`_SF_Tangent` (RGB).

!!! warning "`_SF_Tangent` is a picture, not data"
    It encodes angle/π as **hue**, black where invalid. It is **not** a float angle array.
    Do not measure angles from it — the quantisation to RGB has already destroyed the
    precision you would be measuring.

## Stage 2 — The V3 skeleton-graph postprocessor

Everything below happens inside `ActinAngleGraphSectionDilateV3`, compiled into the plugin.
Its settings are fixed in this build; they are listed in the
[parameter reference](../reference/parameters.md#internal-postprocessor-constants).

### 2a. Skeletonisation

A Zhang–Suen thinning implemented as a 256-entry lookup table over the 8-neighbourhood
(bit order NW, N, NE, E, SE, S, SW, W). Two deletion subpasses run repeatedly, each applying
its deletions **simultaneously**, stopping only when both subpasses make no change.

The mask is padded with a one-pixel false border first, so image-edge pixels are handled
consistently.

### 2b. Pruning terminal branches

Compute each skeleton pixel's 8-neighbour degree: endpoints have degree 1, junction pixels
degree ≥ 3.

Follow each terminal path in fixed neighbour order and delete it — excluding its junction
pixel — if its edge count is **strictly below 10**.

!!! note
    This is one pass in a fixed order, not repeated generic spur pruning, and the threshold
    is in skeleton edges, not physical length. At a small pixel size, 10 edges is a shorter
    physical distance than at a large one.

### 2c. Junction analysis

1. Cluster degree ≥ 3 pixels with 8-connectivity into junction cores. A core is treated as
   a junction only if it has at least **2 arms**.
2. Remove the cores; the remaining connected pieces touching each core are its **arms**.
3. Sort each arm's pixels by distance to the junction centroid. The nearest 10 give the
   arm's direction (geometric) and a disk-sampled tangent statistic.

The sampling disks overlap, so the same pixel can contribute more than once. If both
doubled-angle resultant components fall below 1e-12, geometry supplies the fallback
direction.

### 2d. Pairing arms

For each candidate pair of arms at a junction, three conditions must all hold:

| Condition | Limit |
|---|---:|
| Deviation from exactly opposite directions (geometric direction) | ≤ 30° |
| Undirected geometric angle mismatch | ≤ 20° |
| Tangent (or fallback) angle mismatch | ≤ 20° |

Valid pairs are sorted by summed error and chosen **greedily**, taking disjoint pairs.

!!! note
    Greedy, not globally optimal. At a busy junction with four or more arms, a different
    pairing might have lower total error. This is a deliberate simplicity/robustness
    trade-off, but it means the result at complex junctions is order-dependent.

### 2e. Cutting

Two kinds of cut:

**Junction cuts** — radius-1 disks at junction core pixels, breaking apart junctions whose
arms were not paired.

**Path cuts** — walk each undirected skeleton path (starting from non-degree-2 nodes, then
remaining paths and loops). A path must have at least `2 × 6 + 2 = 14` pixels. At each
candidate point, compare directions ±6 path indices away, and compare doubled-angle means
from the neighbouring windows. The score is the larger of the geometric and tangent
discrepancies.

Cuts are accepted at scores **≥ 40°**, excluding points within 2 px of a junction (the
junction core dilated twice), ranked strongest-first, and suppressed within 10 path-index positions of an
accepted cut.

This is what separates two fibres that merely touch along their length, or that cross at a
shallow angle without forming a clean junction.

### 2f. Bridging

After cutting, each paired arm contributes an anchor. A bridge is added only if:

- the two anchors are within **45 px** Euclidean distance, **and**
- **every pixel** of the Bresenham line between them lies inside the original semantic mask

The bridge is one pixel wide (radius 0).

The mask constraint is the important one: a bridge can only reconnect through actual
predicted filament signal, never across empty background.

With `keepCutGaps = false` (the companion study's "cut-gap policy disabled"), cut pixels
are not reserved: they can be regrown during the final constrained dilation when a label
claims them.

### 2g. Seeds, cleanup, and growth

Label the remaining connected skeleton pieces. Re-skeletonise each label to count its
pixels, and drop labels below the resolved skeleton threshold or below 8 pixels of area.

Optional final junction cleanup re-skeletonises each label, cuts any junctions remaining
*within* a single label, splits the resulting pieces, and re-applies the filters.

Then the skeleton is grown back into a mask:

| Step | Behaviour |
|---|---|
| **One mandatory unmasked step** | Simultaneous 4-neighbour growth, **not constrained by the semantic mask** |
| **Up to 10 adaptive masked steps** | Whole-label expansion, admitted only if the label's full disk-1 expansion fits inside the allowed mask |

In the unmasked step, if two different labels compete for the same vacant pixel, **both are
cancelled** and the pixel stays background.

!!! warning "Filament objects can extend outside the semantic mask"
    The first growth step is deliberately unconstrained. If you compare
    `_SF_Semantic_Mask` against `_SF_Reconstructed_Mask` and find pixels in the latter that
    are not in the former — that is expected behaviour, not a bug.<br>
    The statistics reported in the log include an outside-mask pixel count.

### 2h. Final filters

Split any label that has become disconnected, re-apply the skeleton-count (14 px at
0.108 µm/px, from `sfMinimumSkeletonLengthMicron` = 1.5 µm) and 8-px area filters, and
compact the labels. Inclusion is decided by these filters only, as in the published
pipeline.

!!! info "Changed in 4.0"
    Earlier builds applied a second filter that projected each object onto its mean model
    tangent and removed objects whose extent was below the minimum length. That filter is
    not part of the published pipeline and has been removed. The parameters above are those
    of Supplemental Table S1 of the companion study. With the same parameters, the Java
    postprocessor gives labels identical to the study's Python implementation.

The CSV `Length_calibrated` is the extent along the covariance major axis φ, not arc length.
See [meanings of filament length](../reference/measurements.md#meanings-of-filament-length).

![The SF ROI review image on the sample cell](../assets/fiji-result-sf-rois.png)

*The filament review image: the actin channel with every detected fibre outlined.*

## Saved results

SF_labels.tif stores retained IDs on the original grid, with selected measurements in SF_measurements.csv. The original with positioned ROIs is saved once per source/position. Model intermediates are not normal outputs. See [output files](../reference/outputs.md).

## Diagnosing common outcomes

| What you see | Likely cause | What to look at |
|---|---|---|
| Crossing fibres merged into one object | Threshold too low → fused mask → single junction blob | `_SF_Semantic_Mask` at the crossing |
| One fibre broken into several | Path-angle cuts firing on a genuine bend | The cut count in the log; is the fibre genuinely straighter than 40° over 6 px? |
| Curved fibres missing | They pass the skeleton filter but fail the projected-extent filter | Lower the minimum length, and read the length-definition warning |
| Filaments thicker than the fibre | The unmasked growth step | Compare semantic vs reconstructed mask |
| Almost nothing detected | Threshold too high, wrong channel, or bad calibration | `_SF_Probability` — is the map itself empty? |
| Spurious short connections | Threshold too low → bridges through noise | Raise the threshold; check the bridge count in the log |

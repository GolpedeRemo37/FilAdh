# Filament classification

Once both segmentations are done, a fourth network sorts each retained filament into
**Dorsal**, **Ventral**, or **Peripheral**.

Classification runs when both analyses are ON in FilAdh. The [classifier](../classifier/index.md) uses existing masks and actin intensity.

```mermaid
graph TD
  A["Retained SF labels above 0<br/>→ binary"] --> D["Edge-pad all three channels"]
  B["Final retained FA binary mask"] --> D
  C["Raw actin, scaled between the<br/>1st and 99.7th percentiles"] --> D
  D --> E["Channel order:<br/>0 = SF binary<br/>1 = FA binary<br/>2 = normalised actin"]
  E --> F["Classifier → 4 pixel logits"]
  F --> G["4-class softmax<br/>(background included)"]
  G --> H["Average foreground probabilities<br/>within each SF instance"]
  H --> I["Argmax over classes 1, 2, 3 only<br/>ties favour the lower class"]
  I --> J["Paint one class across<br/>the whole object"]
  B -. "display overlay only" .-> J
```

![Classification result on the sample cell](../assets/example-classification.png)

*All 144 fibres of the sample cell, coloured by assigned type (57 dorsal, 62 ventral, 25
peripheral).*

!!! tip "A sanity check you can run on your own data"
    The three classes make a spatial prediction: peripheral fibres should lie at the cell
    margin, ventral ones deeper in the cell body. Measuring that on the sample cell:

    | Class | Median distance from the cell edge |
    |---|---:|
    | Peripheral | 2.2 px |
    | Dorsal | 40.4 px |
    | Ventral | 67.6 px |

    The ordering is what the biology predicts, which is reassuring — though it is one cell,
    and agreeing with expectation is not the same as being right. (These distances were
    measured for this documentation; FilAdh does not compute them.)

## The three inputs

| Channel | Content |
|---:|---|
| 0 | Binary mask of retained filaments |
| 1 | Binary mask of retained adhesions |
| 2 | Raw actin plane, scaled between its 1st and 99.7th percentiles and clipped to [0, 1] |

The biological logic is that the three stress-fibre types differ in how they relate to
adhesions: ventral fibres terminate in adhesions at both ends, dorsal fibres at one end,
peripheral fibres run along the cell edge. So the adhesion mask is genuinely informative,
not decoration.

Two implementation points:

- The actin channel uses the **percentile normalisation of the training code**
  (`normalize_grayscale` in `classification/data.py`), not the min–max normalisation of the
  segmentation stages. With it, the plugin assigns the same class as the Python pipeline to
  100 % of reference fibres (changed in 4.0; earlier builds used min–max).
- All three channels are padded by **edge replication**, unlike the segmentation stages
  which use reflection. This matches the training code.
- If there are no retained filaments, classification returns an empty result **without
  running inference at all**.

!!! note "No size cutoff at this stage"
    This build applies **no additional size filter** before classification. Every filament
    that survived the segmentation filters is classified. Filaments are not filtered twice.<br>
    (Builds before 3.5.2 had a secondary 15-pixel cutoff here.)

## From pixels to a class

### Per-pixel softmax

The network gives four logits per pixel. FilAdh subtracts the per-pixel maximum for
numerical stability, exponentiates, and divides by the sum of **all four** exponentials plus
`1e-12`:

```text
p_c = exp(z_c − max z) / (Σ_{k=0..3} exp(z_k − max z) + 1e-12)
```

Class 0 is background; classes 1, 2, 3 are dorsal, ventral, peripheral.

### Per-object averaging

For each filament instance, FilAdh accumulates `p₁`, `p₂`, `p₃` over the object's pixels and
divides by the pixel count:

```text
P_c = (1/N) · Σ_{pixels in object} p_c     for c ∈ {1, 2, 3}
```

These three means are what appear in the CSV as `Probability_Dorsal`,
`Probability_Ventral`, `Probability_Peripheral`.

!!! warning "They do not sum to 1"
    Background stays in the denominator but is excluded from the choice. The shortfall
    `1 − (P₁ + P₂ + P₃)` is the mean background probability over the object.<br>
    Do not renormalise these silently. If you need renormalised values, define the derived
    quantity explicitly in your methods and report it as such.

### Choosing

The class is `argmax(P₁, P₂, P₃)`. Ties favour the lower class number — Dorsal, then
Ventral.

The chosen class is then painted across **every pixel of the object**, regardless of what
each individual pixel's own argmax was. A filament is one class, end to end.

!!! danger "There is no abstention"
    Every retained filament receives one of the three classes. Even when background
    dominates all three foreground probabilities — say `P₁ = 0.05, P₂ = 0.03, P₃ = 0.02`,
    with background at 0.90 — the filament is labelled Dorsal with a confidence of 0.05.<br>
    **Always inspect the `Winning_class_confidence` distribution.** Class counts alone will
    hide a population of near-arbitrary assignments. Consider setting and reporting your own
    confidence floor for downstream analysis.

## What the classifier is not

There is no object-level learned pooling after the pixel network. The architecture *contains*
internal softmax operations and sigmoid attention gates for spatial and graph aggregation,
but those are internal features — the object-level decision is the simple pixel-average and
argmax described above.

## Results and corrections

SF_classes.tif uses 0 background, 1 dorsal, 2 ventral and 3 peripheral. Adhesions are green overlay context. See [output files](../reference/outputs.md).

The current table has a dropdown per filament. A correction updates class pixels and annotations while retaining model probabilities. Confidence uses the chosen class's probability. A confidence below the maximum can indicate a lower-probability manual choice; it does not identify every correction.

![Current class review](../assets/current/classifier-review-4120.png)

Classifier review keeps supplied masks intact. Segmentation review also permits reversible deletion. See [reviewing results](../guide/review.md).

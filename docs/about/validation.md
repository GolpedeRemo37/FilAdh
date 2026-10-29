# Validation

See the project root's `TEST_REPORT.md` for the checks executed for this release, measured memory values and their limits. The default Maven build checks source compilation and lifecycle/export behaviour; native integration checks additionally use the original model weights.

Earlier documentation images illustrate the same viewer layout and review controls. Their object counts are examples from the reference acquisition; they are not acceptance limits for other images or parameter settings.

The separate `DISTRIBUTION_REPORT.md` records the initial 28 October packaging check. `INPUT_EXPORT_FIX_REPORT.md` records subsequent input-sharing and export fixes. The 29 October compatibility automation and first-use native-cache check are recorded in `CI_VALIDATION_REPORT.md`: Windows CPU was exercised against a freshly updated Fiji with generated fixtures. Model weights and scientific algorithms were preserved. Other operating systems and GPU native behavior remain untested; these checks do not replace a scientific benchmark.

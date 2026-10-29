# Licensing status

The supplied FilAdh folders did not establish a project-wide license. This revision does not assign one on behalf of the authors. Public source availability alone does not grant the rights required by an open-source license.

Before publishing, the copyright holders need to approve a project license and confirm the provenance of the recovered legacy code. The neural-network weights and example microscopy data also need their own redistribution terms. This cannot be inferred from the license of Fiji or from the fact that files were supplied for local development.

Bio-Formats includes BSD and GPL components; the plugin directly uses the Bio-Formats importer, not only its BSD format API. A proposed FilAdh distribution must account for the GPL component. JDLL declares Apache-2.0; ImgLib2 declares BSD-2-Clause; ImageJ 1.x is public domain. Maven Wrapper scripts retain Apache's license header. Native engines have additional third-party notices, including DJL and LibTorch/PyTorch. Do not remove their notices from a runtime distribution.

A practical next step is for the authors/institution to confirm a GPL-compatible project license and explicit model/data terms. The final license choice and any institutional approval remain the copyright holders' decision. The POM deliberately omits an invented project license; its build metadata check is limited to name and description while retaining Java, Maven, bytecode and duplicate-class checks.

References: [Open Source Definition](https://opensource.org/osd), [Bio-Formats licensing](https://www.openmicroscopy.org/bio-formats/), [JDLL source and license](https://github.com/bioimage-io/JDLL), [ImgLib2](https://github.com/imglib/imglib2), [ImageJ license](https://imagej.net/licensing).

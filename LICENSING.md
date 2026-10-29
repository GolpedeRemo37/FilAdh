# Licensing

## FilAdh code

The FilAdh authors license the plugin code under **GPL-3.0-or-later**. You may redistribute and modify it under GNU GPL version 3 or, at your option, any later version; see [LICENSE.txt](LICENSE.txt). The project author selected these terms on 29 October 2026.

The plugin directly uses Bio-Formats' GPL-2.0-or-later importer and JDLL under Apache-2.0. GPL version 3 accommodates these two dependency licenses. Third-party code retains its own license and attribution; the FilAdh grant applies only to rights held by its authors. Apache-2.0 is the license of SAMJ-IJ, not the license selected for FilAdh.

An older supplied `DeepFilAdh-ij-plugin/fiji/pom.xml` declares Simplified BSD, but identifies `deep-filoc` and DeepImageJ. That metadata is not enough to establish the license of every current FilAdh source or model. Any reused code remains subject to its original terms and attribution.

Some processing sources were reconstructed from the supplied 4.0 core binary to make this source build self-contained. Those reconstructed files are not represented as verbatim originals. Their underlying authorship and any third-party notices must be preserved in redistributed source.

## Direct Java dependencies

| Component | Version/baseline | Declared terms |
| --- | --- | --- |
| ImageJ 1.x | 1.54p | Public domain |
| ImgLib2 | 8.0.0 | BSD-2-Clause |
| Bio-Formats importer | 8.5.0 | GPL-2.0-or-later |
| JDLL / dl-modelrunner | 0.6.2 | Apache-2.0 |

`provided` Maven scope does not remove licensing obligations when the plugin links to Fiji's Bio-Formats importer. The runtime engines include further dependencies and notices, including DJL and LibTorch/PyTorch; preserve the notices accompanying those packages. Maven Wrapper scripts retain their Apache license headers. This table covers the direct application dependencies, not a complete runtime notice bundle.

## Model weights

The FilAdh authors license the four weights under **CC-BY-4.0**, as selected by the project author on 29 October 2026. See [model license](models/FilAdhExact/LICENSE.txt) and [attribution instructions](models/FilAdhExact/README.md). This grant covers the four named FilAdh weight files, not third-party code, engines, microscopy images or training datasets. The existing model bytes and export metadata are preserved.

## References

- [SAMJ-IJ license](https://github.com/segment-anything-models-java/SAMJ-IJ/blob/main/LICENSE.txt)
- [OME licensing](https://www.openmicroscopy.org/licensing/)
- [Bio-Formats importer source and GPL notice, 8.5.0](https://github.com/ome/bioformats/blob/v8.5.0/components/bio-formats-plugins/src/loci/plugins/BF.java)
- [JDLL](https://github.com/bioimage-io/JDLL)
- [Apache Software Foundation: GPL compatibility](https://www.apache.org/licenses/GPL-compatibility.html)
- [CC-BY-4.0](https://creativecommons.org/licenses/by/4.0/)
- [ImgLib2](https://github.com/imglib/imglib2)
- [ImageJ licensing](https://imagej.net/licensing)

# Licensing

## FilAdh code

The FilAdh plugin code is licensed under **GPL-3.0-or-later**: you may redistribute and modify it under the GNU General Public License version 3 or, at your option, any later version. See [LICENSE.txt](LICENSE.txt).

Third-party components keep their own licences and attribution. The plugin uses the Bio-Formats importer (GPL-2.0-or-later) and JDLL (Apache-2.0), both compatible with GPL-3.0.

## Direct Java dependencies

| Component | Version | Licence |
| --- | --- | --- |
| ImageJ 1.x | 1.54p | Public domain |
| ImgLib2 | 8.0.0 | BSD-2-Clause |
| Bio-Formats importer | 8.5.0 | GPL-2.0-or-later |
| JDLL / dl-modelrunner | 0.6.2 | Apache-2.0 |

The deep-learning engines installed at runtime include further components, such as DJL and LibTorch/PyTorch, which are distributed with their own licence notices. The Maven Wrapper scripts keep their Apache-2.0 headers.

## Model weights

The four FilAdh model weights are licensed under **CC-BY-4.0**. See the [model licence](models/FilAdhExact/LICENSE.txt) and [attribution instructions](models/FilAdhExact/README.md). This licence covers the four weight files only, not third-party code, runtime engines, microscopy images or training datasets.

## References

- [OME licensing](https://www.openmicroscopy.org/licensing/)
- [JDLL](https://github.com/bioimage-io/JDLL)
- [ImgLib2](https://github.com/imglib/imglib2)
- [ImageJ licensing](https://imagej.net/licensing)
- [Apache Software Foundation: GPL compatibility](https://www.apache.org/licenses/GPL-compatibility.html)
- [CC-BY-4.0](https://creativecommons.org/licenses/by/4.0/)

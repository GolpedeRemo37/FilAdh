# Dependency inventory

## Fiji baseline

The latest release tag checked on 27 October 2026 is [Fiji 2.18.0](https://github.com/fiji/fiji/tree/fiji-2.18.0). Its POM inherits [pom-scijava 45.0.0](https://repo.maven.apache.org/maven2/org/scijava/pom-scijava/45.0.0/pom-scijava-45.0.0.pom). FilAdh uses that same released baseline. Fiji's current development branch instead declares 2.18.1-SNAPSHOT and pom-scijava 45.1.0; a development branch is not the selected release baseline. Fiji is also updated through update sites, so a locally updated installation can differ from either tag.

The direct analysis dependencies are ImageJ 1.54p, ImgLib2 8.0.0, Bio-Formats importer 8.5.0 and JDLL 0.6.2. Fiji supplies the first three (`provided` scope). JDLL is explicitly pinned because it is absent from the SciJava dependency catalog. The old local Fiji installation contains ImageJ 1.54p, ImgLib2 7.1.4 and Bio-Formats importer 8.0.0-SNAPSHOT; it should be updated before using this baseline.

No independent versions are specified for ImageJ, ImgLib2, Bio-Formats or the test framework. Managed transitive versions are also taken from the parent. Third-party dependencies absent from the catalog retain their upstream POM version; they are identified below rather than incorrectly described as managed by SciJava.

## Complete resolved Java dependency set

This table was generated from Maven's resolved tree and effective POM. It includes the transitive dependencies, not just imports in FilAdh's Java files. `provided` libraries are supplied by Fiji, `compile` libraries are runtime dependencies, and `test` libraries are only needed for tests. The plugin JAR does not embed these libraries.

| Maven coordinate | Version | Scope | Version source |
| --- | --- | --- | --- |
| net.imagej:ij | 1.54p | provided | SciJava management |
| net.imglib2:imglib2 | 8.0.0 | provided | SciJava management |
| ome:bio-formats_plugins | 8.5.0 | provided | SciJava management |
| org.openmicroscopy:ome-common | 6.2.1 | provided | SciJava management |
| io.minio:minio | 5.0.2 | provided | Upstream dependency POM |
| com.google.http-client:google-http-client-xml | 1.47.1 | provided | SciJava management |
| com.google.http-client:google-http-client | 1.47.1 | provided | SciJava management |
| org.apache.httpcomponents:httpcore | 4.4.16 | provided | SciJava management |
| io.grpc:grpc-context | 1.75.0 | provided | SciJava management |
| io.grpc:grpc-api | 1.75.0 | provided | SciJava management |
| xpp3:xpp3 | 1.1.4c | provided | Upstream dependency POM |
| com.squareup.okhttp3:okhttp | 4.12.0 | provided | SciJava management |
| org.jetbrains.kotlin:kotlin-stdlib-jdk8 | 1.9.22 | provided | SciJava management |
| org.jetbrains.kotlin:kotlin-stdlib | 1.9.22 | provided | SciJava management |
| org.jetbrains:annotations | 13.0 | provided | Upstream dependency POM |
| org.jetbrains.kotlin:kotlin-stdlib-jdk7 | 1.9.22 | provided | Upstream dependency POM |
| com.squareup.okio:okio | 3.16.0 | provided | SciJava management |
| com.squareup.okio:okio-jvm | 3.16.0 | provided | SciJava management |
| com.fasterxml.jackson.core:jackson-databind | 2.19.2 | compile | SciJava management |
| com.fasterxml.jackson.core:jackson-core | 2.19.2 | compile | SciJava management |
| com.fasterxml.jackson.core:jackson-annotations | 2.19.2 | compile | SciJava management |
| com.esotericsoftware:kryo | 5.6.2 | provided | SciJava management |
| com.esotericsoftware:reflectasm | 1.11.9 | provided | SciJava management |
| org.objenesis:objenesis | 3.4 | provided | SciJava management |
| com.esotericsoftware:minlog | 1.3.1 | provided | SciJava management |
| joda-time:joda-time | 2.14.0 | provided | SciJava management |
| com.google.guava:guava | 33.4.8-jre | provided | SciJava management |
| com.google.guava:failureaccess | 1.0.3 | provided | SciJava management |
| com.google.guava:listenablefuture | 9999.0-empty-to-avoid-conflict-with-guava | provided | Upstream dependency POM |
| org.jspecify:jspecify | 1.0.0 | provided | Upstream dependency POM |
| com.google.errorprone:error_prone_annotations | 2.41.0 | provided | SciJava management |
| com.google.j2objc:j2objc-annotations | 3.1 | provided | SciJava management |
| org.openmicroscopy:ome-xml | 6.5.3 | provided | SciJava management |
| org.openmicroscopy:specification | 6.5.3 | provided | SciJava management |
| ome:formats-api | 8.5.0 | provided | SciJava management |
| org.openmicroscopy:ome-codecs | 1.1.3 | provided | SciJava management |
| io.airlift:aircompressor | 2.0.3 | provided | Upstream dependency POM |
| ome:formats-bsd | 8.5.0 | provided | SciJava management |
| ome:turbojpeg | 8.5.0 | provided | Upstream dependency POM |
| org.scijava:native-lib-loader | 2.5.0 | provided | SciJava management |
| org.apache.commons:commons-lang3 | 3.18.0 | compile | SciJava management |
| org.perf4j:perf4j | 0.9.16 | provided | Upstream dependency POM |
| cisd:jhdf5 | 19.04.1 | provided | SciJava management |
| cisd:base | 18.09.0 | provided | Upstream dependency POM |
| com.drewnoakes:metadata-extractor | 2.18.0 | provided | Upstream dependency POM |
| com.adobe.xmp:xmpcore | 6.1.11 | provided | Upstream dependency POM |
| ome:jxrlib-all | 0.2.4 | provided | SciJava management |
| org.json:json | 20250517 | provided | SciJava management |
| xerces:xercesImpl | 2.12.2 | provided | Upstream dependency POM |
| xml-apis:xml-apis | 1.4.01 | provided | Upstream dependency POM |
| ome:formats-gpl | 8.5.0 | provided | SciJava management |
| org.openmicroscopy:ome-mdbtools | 5.3.4 | provided | Upstream dependency POM |
| org.openmicroscopy:metakit | 5.3.10 | provided | SciJava management |
| org.openmicroscopy:ome-poi | 5.3.11 | provided | SciJava management |
| commons-logging:commons-logging | 1.3.5 | provided | SciJava management |
| edu.ucar:cdm-core | 5.6.0 | provided | Upstream dependency POM |
| edu.ucar:httpservices | 5.6.0 | provided | Upstream dependency POM |
| org.apache.httpcomponents:httpclient | 4.5.14 | provided | SciJava management |
| org.apache.httpcomponents:httpmime | 4.5.14 | provided | SciJava management |
| com.google.re2j:re2j | 1.8 | provided | SciJava management |
| commons-math:commons-math | 1.2 | provided | Upstream dependency POM |
| com.google.code.findbugs:jsr305 | 3.0.2 | provided | Upstream dependency POM |
| org.xerial:sqlite-jdbc | 3.49.1.0 | provided | Upstream dependency POM |
| com.jgoodies:jgoodies-forms | 1.7.2 | provided | Upstream dependency POM |
| com.jgoodies:jgoodies-common | 1.7.0 | provided | Upstream dependency POM |
| org.slf4j:slf4j-api | 2.0.17 | provided | SciJava management |
| io.bioimage:dl-modelrunner | 0.6.2 | compile | Upstream dependency POM |
| com.google.code.gson:gson | 2.10.1 | compile | SciJava management |
| org.yaml:snakeyaml | 2.5 | compile | SciJava management |
| org.msgpack:jackson-dataformat-msgpack | 0.9.5 | compile | Upstream dependency POM |
| org.msgpack:msgpack-core | 0.9.5 | compile | Upstream dependency POM |
| net.java.dev.jna:jna-platform | 5.14.0 | compile | SciJava management |
| net.java.dev.jna:jna | 5.14.0 | compile | SciJava management |
| org.apache.commons:commons-compress | 1.28.0 | compile | SciJava management |
| commons-codec:commons-codec | 1.19.0 | compile | SciJava management |
| commons-io:commons-io | 2.20.0 | compile | SciJava management |
| org.junit.jupiter:junit-jupiter-api | 5.13.4 | test | SciJava management |
| org.opentest4j:opentest4j | 1.3.0 | test | Upstream dependency POM |
| org.junit.platform:junit-platform-commons | 1.13.4 | test | Upstream dependency POM |
| org.apiguardian:apiguardian-api | 1.1.2 | test | Upstream dependency POM |
| org.junit.jupiter:junit-jupiter-engine | 5.13.4 | test | SciJava management |
| org.junit.platform:junit-platform-engine | 1.13.4 | test | Upstream dependency POM |

The full parent-child graph is in [dependencies-tree.txt](../dependencies-tree.txt). Regenerate it with `mvn dependency:tree -DoutputFile=docs/dependencies-tree.txt` after changing the baseline. The effective POM includes every resolved version and build-plugin configuration.

## Native runtime assets

### What the Update Site adds

The clean Fiji Latest portable archive checked on 28 October 2026 supplies eleven of the fourteen resolved JDLL runtime libraries, as well as ImageJ, ImgLib2 and Bio-Formats. The site therefore adds only `dl-modelrunner-0.6.2.jar`, `jackson-dataformat-msgpack-0.9.5.jar` and `msgpack-core-0.9.5.jar` to the application `jars/` directory. Exact installed Fiji filenames are recorded in the staged package's `fiji-provided.txt`.

Fiji supplies Gson 2.14.0, while SciJava 45.0.0 resolves 2.10.1 for this Maven build. The installation test deliberately retained Fiji's version; all four models loaded and executed, and the example-image smoke run generated outputs. No duplicate Gson was installed. Other baseline libraries matched their Maven versions and semantic JAR checksums.

The separate maintainer project resolves ImageJ Updater 2.0.1 and WebDAV uploader 0.3.3. Installation was also rescanned with the fresh Fiji's own Updater 2.0.3. These distribution tools are not plugin dependencies.

### Isolated engine libraries

The selected legacy TorchScript engine directory is `pytorch-2.0.0-2.0.0-windows-x86_64-cpu-gpu`. This is a JDLL engine identifier; it is not proof of the actual LibTorch version loaded by DJL. The validated Windows cache reports LibTorch **1.13.1 CPU**, with DJL 0.22.1. The engine is loaded through its isolated engine classloader and launches a separate Java worker. Its JAR versions are deliberately recorded separately from Fiji's application classpath.

| Engine JAR | Role |
| --- | --- |
| `dl-modelrunner-pytorch-0.4.4.jar` | JDLL TorchScript bridge |
| `api-0.22.1.jar` | DJL API |
| `pytorch-engine-0.22.1.jar` | DJL PyTorch engine |
| `pytorch-jni-2.0.0-0.22.1.jar` | DJL JNI bridge distribution |
| `jna-5.13.0.jar` | Native calls inside the isolated engine |
| `commons-compress-1.22.jar` | Engine archive support |
| `slf4j-api-2.0.6.jar` | Engine logging API |

The native cache also contains the DJL JNI and LibTorch DLLs. Those and the four `.pt` weights are external runtime assets; Maven source compilation does not need them. Other platform-engine folders are retained in the original distribution but have not been validated by the Windows tests in this revision.

The weights' hashes are listed in [runtime-assets.json](runtime-assets.json). Licensing and redistribution terms are discussed in the repository's `LICENSING.md`.

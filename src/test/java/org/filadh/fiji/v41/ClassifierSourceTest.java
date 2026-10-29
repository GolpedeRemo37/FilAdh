package org.filadh.fiji.v41;
import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class ClassifierSourceTest {
 @Test void classMapResolvesToRecordedObjectMasks()throws Exception{
  Path root=Files.createTempDirectory(Files.createDirectories(Path.of("target/test-output")),"class-mask-");
  Path classes=Files.write(root.resolve("SF_classes.tif"),new byte[0]),labels=Files.write(root.resolve("SF_labels.tif"),new byte[0]);
  Files.writeString(root.resolve(OutputBundle.MANIFEST),"schema=1\nsf=SF_labels.tif\nsource_series=1\nsource_series_count=1\n");
  assertEquals(List.of(labels.toFile().getAbsoluteFile()),ClassifierSources.filamentMasks(List.of(classes.toFile(),labels.toFile().getAbsoluteFile())));
 }
 @Test void classMapWithoutObjectMasksGivesSpecificExplanation()throws Exception{
  Path root=Files.createTempDirectory(Files.createDirectories(Path.of("target/test-output")),"missing-mask-");
  var classes=Files.write(root.resolve("SF_classes.tif"),new byte[0]).toFile();
  var error=assertThrows(IllegalArgumentException.class,()->ClassifierSources.filamentMasks(List.of(classes)));
  assertTrue(error.getMessage().contains("SF_labels.tif"));
 }
}

package org.filadh.fiji.v41;

import static org.junit.jupiter.api.Assertions.*;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class JobFoldersTest {
    @TempDir Path root;

    @Test void repeatedJobsPreserveEarlierResultsAndUseCalendarDates() throws Exception {
        LocalDate date = LocalDate.of(2026, 1, 4);
        Path first = JobFolders.create(root, date);
        Files.writeString(first.resolve("result.csv"), "previous result");
        assertEquals("Work_20260104", first.getFileName().toString());
        assertEquals("Work_20260104_02", JobFolders.create(root, date).getFileName().toString());
        assertEquals("previous result", Files.readString(first.resolve("result.csv")));
        assertEquals("Work_20260105", JobFolders.create(root, date.plusDays(1)).getFileName().toString());
    }

    @Test void simultaneousJobsAndExistingFilesCannotCollide() throws Exception {
        LocalDate date = LocalDate.of(2026, 10, 28);
        Path occupied = root.resolve("Work_20261028");
        Files.writeString(occupied, "keep this file");
        try (var executor = Executors.newFixedThreadPool(6)) {
            var tasks = IntStream.range(0, 24)
                .mapToObj(i -> (Callable<Path>) () -> JobFolders.create(root, date)).toList();
            var allocated = new HashSet<Path>();
            for (var future : executor.invokeAll(tasks)) {
                Path directory = future.get();
                assertTrue(Files.isDirectory(directory));
                assertTrue(allocated.add(directory));
            }
            assertEquals(24, allocated.size());
        }
        assertEquals("keep this file", Files.readString(occupied));
    }

    @Test void invalidDestinationReportsAnError() throws Exception {
        Path occupied = root.resolve("not-a-directory");
        Files.writeString(occupied, "keep");
        assertThrows(IOException.class, () -> JobFolders.create(occupied, LocalDate.of(2026, 10, 28)));
    }
}

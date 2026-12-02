package com.dsla.dataset;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DatasetGeneratorTest {

    @TempDir
    Path tempDirectory;

    private final DatasetGenerator generator =
            new DatasetGenerator();

    @Test
    void generatesCorrectNumberOfRecords()
            throws IOException {

        Path file = tempDirectory.resolve("logs.csv");

        generator.generate(file, 1000, 42);

        List<String> lines =
                Files.readAllLines(file);

        assertEquals(1001, lines.size());
    }

    @Test
    void includesCorrectHeader()
            throws IOException {

        Path file = tempDirectory.resolve("logs.csv");

        generator.generate(file, 100, 42);

        assertEquals(
            "timestamp,ip,username,status",
            Files.readAllLines(file).get(0)
        );
    }

    @Test
    void generatesCorrectSuccessFailureRatio()
            throws IOException {

        Path file = tempDirectory.resolve("logs.csv");

        generator.generate(file, 1000, 42);

        List<String> lines =
                Files.readAllLines(file);

        long successes = lines.stream()
                .skip(1)
                .filter(s -> s.endsWith(",SUCCESS"))
                .count();

        long failures = lines.stream()
                .skip(1)
                .filter(s -> s.endsWith(",FAILED"))
                .count();

        assertEquals(800, successes);

        assertEquals(200, failures);
    }

    @Test
    void sameSeedProducesSameDataset()
            throws IOException {

        Path first = tempDirectory.resolve("first.csv");

        Path second = tempDirectory.resolve("second.csv");

        generator.generate(first, 1000, 42);

        generator.generate(second, 1000, 42);

        assertArrayEquals(
            Files.readAllBytes(first),
            Files.readAllBytes(second)
        );
    }

    @Test
    void generatesChronologicalValidTimestamps()
            throws IOException {

        Path file = tempDirectory.resolve("logs.csv");

        generator.generate(file, 100, 42);

        List<String> lines =
                Files.readAllLines(file);

        DateTimeFormatter format =
                DateTimeFormatter.ofPattern(
                    "uuuu-MM-dd HH:mm:ss"
                );

        LocalDateTime previous = null;

        for (String line : lines.subList(1, lines.size())) {

            String[] columns = line.split(",", -1);

            assertEquals(4, columns.length);

            LocalDateTime current =
                    LocalDateTime.parse(
                        columns[0],
                        format
                    );

            if (previous != null) {

                assertEquals(
                    previous.plusSeconds(1),
                    current
                );
            }

            previous = current;
        }
    }

    @Test
    void rejectsInvalidRecordCount() {

        Path file = tempDirectory.resolve("logs.csv");

        assertThrows(
            IllegalArgumentException.class,
            () -> generator.generate(file, 0, 42)
        );
    }
}
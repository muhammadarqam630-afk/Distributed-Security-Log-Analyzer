package com.dsla.streaming;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.FileTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.fail;

class LogFileFollowerTest {
    @TempDir Path directory;

    @Test
    void followsAppendsAndResetsOnTruncation() throws Exception {
        Path path = directory.resolve("auth.log");
        var lines = new ArrayList<String>();
        try (var follower = new LogFileFollower(path, 3, 64)) {
            assertEquals(0, follower.poll(lines::add, () -> fail("rejected line")));
            Files.writeString(path, "first\npartial");
            drain(follower, lines);
            assertEquals(List.of("first"), lines);
            Files.writeString(path, "-line\n", StandardOpenOption.APPEND);
            drain(follower, lines);
            Files.writeString(path, "new\n");
            drain(follower, lines);
            assertEquals(List.of("first", "partial-line", "new"), lines);
        }
    }

    @Test
    void neverCombinesPartialRecordsAcrossRotation() throws Exception {
        Path path = directory.resolve("auth.log");
        Files.writeString(path, "before\npartial");
        var lines = new ArrayList<String>();
        try (var follower = new LogFileFollower(path, 4, 64)) {
            drain(follower, lines);
            Files.move(path, directory.resolve("auth.log.1"));
            Files.writeString(path, "replacement-record\n");
            Files.setAttribute(path, "creationTime", FileTime.fromMillis(1_700_000_000_000L));
            drain(follower, lines);
            assertEquals(List.of("before", "replacement-record"), lines);
        }
    }

    @Test
    void startsAtEndWithoutParsingAnExistingPartialRecord() throws Exception {
        Path path = directory.resolve("auth.log");
        Files.writeString(path, "old\npartial");
        var lines = new ArrayList<String>();
        try (var follower = new LogFileFollower(path, 8, 64, MonitorConfiguration.StartPosition.END)) {
            drain(follower, lines);
            Files.writeString(path, "-old\nnew\n", StandardOpenOption.APPEND);
            drain(follower, lines);
            assertEquals(List.of("new"), lines);
        }
    }

    @Test
    void drainsUnreadBytesFromTheRenamedFileBeforeReadingItsReplacement() throws Exception {
        Path path = directory.resolve("auth.log");
        Files.writeString(path, "one\ntwo\n");
        var lines = new ArrayList<String>();
        try (var follower = new LogFileFollower(path, 4, 64)) {
            follower.poll(lines::add, () -> fail("rejected line"));
            Path old = directory.resolve("auth.log.1");
            Files.move(path, old);
            follower.poll(lines::add, () -> fail("rejected line"));
            Files.writeString(old, "three\n", StandardOpenOption.APPEND);
            Files.writeString(path, "four\n");
            Files.setAttribute(path, "creationTime", FileTime.fromMillis(1_700_000_000_000L));
            drain(follower, lines);
            assertEquals(List.of("one", "two", "three", "four"), lines);
        }
    }

    @Test
    void detectsCopyTruncationWhenReplacementHasAlreadyGrownPastTheOffset() throws Exception {
        Path path = directory.resolve("auth.log");
        Files.writeString(path, "old\n");
        var lines = new ArrayList<String>();
        try (var follower = new LogFileFollower(path, 4, 64)) {
            drain(follower, lines);
            Files.writeString(path, "replacement\nsecond\n");
            drain(follower, lines);
            assertEquals(List.of("old", "replacement", "second"), lines);
        }
    }

    private static void drain(LogFileFollower follower, List<String> lines) throws Exception {
        while (follower.poll(lines::add, () -> fail("rejected line")) > 0) {
            // Keep polling until the follower reaches the current end of the file.
        }
    }
}

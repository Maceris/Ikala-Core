package com.ikalagaming.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Files are replaced whole, and damaged ones are kept. */
class SafeFilesTest {

    @TempDir Path folder;

    @Test
    void writesAndReplaces() throws IOException {
        final Path file = folder.resolve("made/for/it/notes.txt");
        SafeFiles.write(file, "a long first version");
        SafeFiles.write(file, "second");
        assertEquals("second", Files.readString(file));
        assertFalse(Files.exists(file.resolveSibling("notes.txt" + SafeFiles.TEMPORARY)));
    }

    @Test
    void aFailedWriteLeavesTheOldFile() throws IOException {
        final Path file = folder.resolve("notes.txt");
        SafeFiles.write(file, "old");
        assertThrows(
                IOException.class,
                () ->
                        SafeFiles.write(
                                file,
                                out -> {
                                    out.write('n');
                                    throw new IOException("The disk is full");
                                }));
        assertEquals("old", Files.readString(file));
        assertFalse(Files.exists(file.resolveSibling("notes.txt" + SafeFiles.TEMPORARY)));
    }

    @Test
    void everyFileSetAsideIsKept() throws IOException {
        final Path file = folder.resolve("notes.txt");
        for (String text : List.of("one", "two", "three")) {
            Files.writeString(file, text);
            assertEquals(text, Files.readString(SafeFiles.setAside(file)));
            assertFalse(Files.exists(file));
        }
        assertEquals("one", Files.readString(folder.resolve("notes.txt.broken")));
        assertEquals("three", Files.readString(folder.resolve("notes.txt.broken3")));
    }
}

package com.ikalagaming.util;

import lombok.NonNull;

import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.channels.Channels;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;

/**
 * Replaces files without risking what they held. A file is written whole or not at all: the new
 * contents go to a file beside it, which then takes its place, so a failure part way (a full disk,
 * a crash) leaves the old file as it was. A file that turns out to be damaged can be set aside
 * under another name, so what is saved next doesn't destroy what could still be rescued from it.
 */
public final class SafeFiles {
    /** The ending of the file written before it replaces the target. */
    public static final String TEMPORARY = ".tmp";

    /** What is added to the name of a damaged file that is set aside. */
    public static final String BROKEN = ".broken";

    /** Writes a file's contents. */
    @FunctionalInterface
    public interface Contents {
        /**
         * Write the contents.
         *
         * @param out Where to write them. It is closed by the caller.
         * @throws IOException If they can't be written.
         */
        void writeTo(OutputStream out) throws IOException;
    }

    /**
     * Write a file, replacing it at once when everything is on disk. Its folder is made if needed.
     * Two threads mustn't write the same file at the same time.
     *
     * @param file The file.
     * @param contents Writes the new contents.
     * @throws IOException If it couldn't be written; the file is then as it was.
     */
    public static void write(@NonNull Path file, @NonNull Contents contents) throws IOException {
        final Path parent = file.toAbsolutePath().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        final Path temporary = file.resolveSibling(file.getFileName() + TEMPORARY);
        try {
            try (FileChannel channel =
                            FileChannel.open(
                                    temporary,
                                    StandardOpenOption.CREATE,
                                    StandardOpenOption.TRUNCATE_EXISTING,
                                    StandardOpenOption.WRITE);
                    OutputStream out =
                            new BufferedOutputStream(Channels.newOutputStream(channel))) {
                contents.writeTo(out);
                out.flush();
                // Otherwise a power cut could leave the new name on contents that never arrived
                channel.force(true);
            }
            try {
                Files.move(
                        temporary,
                        file,
                        StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    /**
     * Write a text file as UTF-8, see {@link #write(Path, Contents)}.
     *
     * @param file The file.
     * @param text Its new text.
     * @throws IOException If it couldn't be written; the file is then as it was.
     */
    public static void write(@NonNull Path file, @NonNull String text) throws IOException {
        final byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        write(file, out -> out.write(bytes));
    }

    /**
     * Rename a damaged file, so that a new one can be saved in its place. Files set aside before
     * are kept.
     *
     * @param file The file.
     * @return Where it is now, beside where it was.
     * @throws IOException If it couldn't be renamed; the file is then as it was.
     */
    public static Path setAside(@NonNull Path file) throws IOException {
        Path aside = file.resolveSibling(file.getFileName() + BROKEN);
        for (int i = 2; Files.exists(aside); ++i) {
            aside = file.resolveSibling(file.getFileName() + BROKEN + i);
        }
        return Files.move(file, aside);
    }

    /** Private constructor so that this class is not instantiated. */
    private SafeFiles() {
        throw new UnsupportedOperationException("This utility class should not be instantiated");
    }
}

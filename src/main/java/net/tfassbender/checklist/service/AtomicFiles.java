package net.tfassbender.checklist.service;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * Writes go to a temp file first and are then moved over the target, so neither a crash nor a parallel read
 * can see a half-written file.
 */
final class AtomicFiles {

    private AtomicFiles() {
    }

    static void write(Path path, byte[] content) throws IOException {
        Files.createDirectories(path.getParent());
        // ends with .tmp, so a leftover file is never read as a list
        Path tempFile = Files.createTempFile(path.getParent(), "." + path.getFileName(), ".tmp");
        try {
            Files.write(tempFile, content);
            try {
                Files.move(tempFile, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(tempFile, path, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(tempFile);
        }
    }
}

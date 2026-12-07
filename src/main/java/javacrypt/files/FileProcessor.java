package javacrypt.files;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** Writes the result of an operation on a file so that a failed run never leaves a partial or foreign file. */
public final class FileProcessor {

    @FunctionalInterface
    public interface StreamOperation {
        void apply(InputStream in, OutputStream out) throws Exception;
    }

    private FileProcessor() {
    }

    /**
     * Runs the operation from the source to a temporary file next to the target, readable by its owner only where the
     * system supports that, and moves it to the target after the operation has succeeded. On any error the target
     * keeps its old content and the temporary file is removed.
     */
    public static void process(Path source, Path target, StreamOperation operation) throws Exception {
        Path absoluteTarget = target.toAbsolutePath();
        Path directory = absoluteTarget.getParent();

        try (InputStream in = new BufferedInputStream(Files.newInputStream(source))) {
            if (!Files.isDirectory(directory)) {
                throw new IOException("The directory " + directory + " does not exist");
            }
            Path temp = Files.createTempFile(directory, ".javacrypt", ".tmp");
            try {
                try (OutputStream out = new BufferedOutputStream(Files.newOutputStream(temp))) {
                    operation.apply(in, out);
                }
                Files.move(temp, absoluteTarget, StandardCopyOption.REPLACE_EXISTING);
            } finally {
                Files.deleteIfExists(temp);
            }
        }
    }
}

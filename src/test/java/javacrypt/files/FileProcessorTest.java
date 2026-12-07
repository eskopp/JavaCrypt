package javacrypt.files;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FileProcessorTest {

    @TempDir
    Path dir;

    private List<String> fileNames() throws IOException {
        try (Stream<Path> files = Files.list(dir)) {
            return files.map(f -> f.getFileName().toString()).sorted().collect(Collectors.toList());
        }
    }

    @Test
    void resultReplacesTheTarget() throws Exception {
        Files.write(dir.resolve("in"), new byte[]{1, 2, 3});
        Files.write(dir.resolve("out"), new byte[]{9});

        FileProcessor.process(dir.resolve("in"), dir.resolve("out"), (in, out) -> in.transferTo(out));

        assertArrayEquals(new byte[]{1, 2, 3}, Files.readAllBytes(dir.resolve("out")));
        assertEquals(List.of("in", "out"), fileNames());
    }

    @Test
    void failingOperationKeepsTheTargetAndRemovesTheTemporaryFile() throws Exception {
        Files.write(dir.resolve("in"), new byte[]{1, 2, 3});
        Files.write(dir.resolve("out"), new byte[]{9});

        assertThrows(IllegalStateException.class, () -> FileProcessor.process(dir.resolve("in"), dir.resolve("out"),
            (in, out) -> {
                out.write(in.readAllBytes());
                throw new IllegalStateException("stop");
            }));

        assertArrayEquals(new byte[]{9}, Files.readAllBytes(dir.resolve("out")));
        assertEquals(List.of("in", "out"), fileNames());
    }

    @Test
    void failingOperationCreatesNoTargetThatDidNotExist() throws Exception {
        Files.write(dir.resolve("in"), new byte[]{1});

        assertThrows(IllegalStateException.class, () -> FileProcessor.process(dir.resolve("in"), dir.resolve("out"),
            (in, out) -> {
                throw new IllegalStateException("stop");
            }));

        assertEquals(List.of("in"), fileNames());
    }

    @Test
    void missingSourceCreatesNoTemporaryFile() throws Exception {
        assertThrows(NoSuchFileException.class, () -> FileProcessor.process(dir.resolve("missing"),
            dir.resolve("out"), (in, out) -> in.transferTo(out)));

        assertEquals(List.of(), fileNames());
    }

    @Test
    void missingTargetDirectoryIsReported() throws Exception {
        Files.write(dir.resolve("in"), new byte[]{1});

        IOException e = assertThrows(IOException.class, () -> FileProcessor.process(dir.resolve("in"),
            dir.resolve("missing").resolve("out"), (in, out) -> in.transferTo(out)));

        assertTrue(e.getMessage().contains("does not exist"));
    }

    @Test
    void temporaryFileIsReadableByTheOwnerOnlyWhileItIsWritten() throws Exception {
        assumeTrue(FileSystems.getDefault().supportedFileAttributeViews().contains("posix"));
        Files.write(dir.resolve("in"), new byte[]{1});
        String[] seen = new String[1];

        FileProcessor.process(dir.resolve("in"), dir.resolve("out"), (in, out) -> {
            Path temp = Files.list(dir).filter(p -> p.getFileName().toString().endsWith(".tmp")).findFirst().get();
            seen[0] = PosixFilePermissions.toString(Files.getPosixFilePermissions(temp));
            in.transferTo(out);
        });

        assertEquals("rw-------", seen[0]);
    }
}

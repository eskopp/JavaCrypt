package javacrypt.files;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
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

        FileProcessor.process(dir.resolve("in"), dir.resolve("out"), true, (in, out) -> in.transferTo(out));

        assertArrayEquals(new byte[]{1, 2, 3}, Files.readAllBytes(dir.resolve("out")));
        assertEquals(List.of("in", "out"), fileNames());
    }

    @Test
    void existingTargetIsKeptWithoutOverwrite() throws Exception {
        Files.write(dir.resolve("in"), new byte[]{1, 2, 3});
        Files.write(dir.resolve("out"), new byte[]{9});
        boolean[] ran = {false};

        assertThrows(FileAlreadyExistsException.class, () -> FileProcessor.process(dir.resolve("in"),
            dir.resolve("out"), false, (in, out) -> {
                ran[0] = true;
                in.transferTo(out);
            }));

        assertFalse(ran[0]);
        assertArrayEquals(new byte[]{9}, Files.readAllBytes(dir.resolve("out")));
        assertEquals(List.of("in", "out"), fileNames());
    }

    @Test
    void newTargetIsCreatedWithoutOverwrite() throws Exception {
        Files.write(dir.resolve("in"), new byte[]{1, 2, 3});

        FileProcessor.process(dir.resolve("in"), dir.resolve("out"), false, (in, out) -> in.transferTo(out));

        assertArrayEquals(new byte[]{1, 2, 3}, Files.readAllBytes(dir.resolve("out")));
    }

    @Test
    void theSourceIsNeverReplacedByItself() throws Exception {
        Files.write(dir.resolve("in"), new byte[]{1, 2, 3});

        for (boolean overwrite : new boolean[]{false, true}) {
            IOException e = assertThrows(IOException.class, () -> FileProcessor.process(dir.resolve("in"),
                dir.resolve("in"), overwrite, (in, out) -> out.write(new byte[]{7})));

            assertTrue(e.getMessage().contains("the same file") || e instanceof FileAlreadyExistsException);
            assertArrayEquals(new byte[]{1, 2, 3}, Files.readAllBytes(dir.resolve("in")));
        }
        assertEquals(List.of("in"), fileNames());
    }

    @Test
    void aLinkToTheSourceIsNotReplacedEither() throws Exception {
        assumeTrue(FileSystems.getDefault().supportedFileAttributeViews().contains("posix"));
        Files.write(dir.resolve("in"), new byte[]{1, 2, 3});
        Files.createSymbolicLink(dir.resolve("link"), dir.resolve("in"));

        IOException e = assertThrows(IOException.class, () -> FileProcessor.process(dir.resolve("in"),
            dir.resolve("link"), true, (in, out) -> out.write(new byte[]{7})));

        assertTrue(e.getMessage().contains("the same file"));
        assertArrayEquals(new byte[]{1, 2, 3}, Files.readAllBytes(dir.resolve("in")));
    }

    @Test
    void failingOperationKeepsTheTargetAndRemovesTheTemporaryFile() throws Exception {
        Files.write(dir.resolve("in"), new byte[]{1, 2, 3});
        Files.write(dir.resolve("out"), new byte[]{9});

        assertThrows(IllegalStateException.class, () -> FileProcessor.process(dir.resolve("in"), dir.resolve("out"), true,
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

        assertThrows(IllegalStateException.class, () -> FileProcessor.process(dir.resolve("in"), dir.resolve("out"), true,
            (in, out) -> {
                throw new IllegalStateException("stop");
            }));

        assertEquals(List.of("in"), fileNames());
    }

    @Test
    void missingSourceCreatesNoTemporaryFile() throws Exception {
        assertThrows(NoSuchFileException.class, () -> FileProcessor.process(dir.resolve("missing"),
            dir.resolve("out"), true, (in, out) -> in.transferTo(out)));

        assertEquals(List.of(), fileNames());
    }

    @Test
    void missingTargetDirectoryIsReported() throws Exception {
        Files.write(dir.resolve("in"), new byte[]{1});

        IOException e = assertThrows(IOException.class, () -> FileProcessor.process(dir.resolve("in"),
            dir.resolve("missing").resolve("out"), true, (in, out) -> in.transferTo(out)));

        assertTrue(e.getMessage().contains("does not exist"));
    }

    @Test
    void temporaryFileIsReadableByTheOwnerOnlyWhileItIsWritten() throws Exception {
        assumeTrue(FileSystems.getDefault().supportedFileAttributeViews().contains("posix"));
        Files.write(dir.resolve("in"), new byte[]{1});
        String[] seen = new String[1];

        FileProcessor.process(dir.resolve("in"), dir.resolve("out"), true, (in, out) -> {
            Path temp = Files.list(dir).filter(p -> p.getFileName().toString().endsWith(".tmp")).findFirst().get();
            seen[0] = PosixFilePermissions.toString(Files.getPosixFilePermissions(temp));
            in.transferTo(out);
        });

        assertEquals("rw-------", seen[0]);
    }
}

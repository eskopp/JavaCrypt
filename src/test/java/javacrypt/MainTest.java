package javacrypt;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.List;
import java.util.Random;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MainTest {

    @TempDir
    Path dir;

    private final PrintStream originalOut = System.out;
    private final PrintStream originalErr = System.err;
    private final ByteArrayOutputStream out = new ByteArrayOutputStream();
    private final ByteArrayOutputStream err = new ByteArrayOutputStream();

    @BeforeEach
    void captureOutput() {
        System.setOut(new PrintStream(out, true, StandardCharsets.UTF_8));
        System.setErr(new PrintStream(err, true, StandardCharsets.UTF_8));
    }

    @AfterEach
    void restoreOutput() {
        System.setOut(originalOut);
        System.setErr(originalErr);
    }

    private String outText() {
        return out.toString(StandardCharsets.UTF_8);
    }

    private String errText() {
        return err.toString(StandardCharsets.UTF_8);
    }

    private int run(String... args) {
        return JavaCryptMain.execute(args);
    }

    private String file(String name) {
        return dir.resolve(name).toString();
    }

    private List<String> fileNames() throws Exception {
        try (Stream<Path> files = Files.list(dir)) {
            return files.map(f -> f.getFileName().toString()).sorted().collect(Collectors.toList());
        }
    }

    private void generateKeys() {
        assertEquals(0, run("-genkeys", file("priv.key"), file("pub.key")));
    }

    @Test
    void noArgumentsPrintsUsageAndFails() {
        assertEquals(1, run());
        assertTrue(errText().contains("Usage:"));
    }

    @Test
    void helpPrintsUsageToStdoutAndSucceeds() {
        assertEquals(0, run("--help"));
        assertTrue(outText().contains("Commands:"));
        assertTrue(outText().contains("-genkeys"));
        assertEquals("", errText());
    }

    @Test
    void unknownCommandNamesTheCommand() {
        assertEquals(1, run("-bogus"));
        assertTrue(errText().contains("unknown command '-bogus'"));
        assertTrue(errText().contains("Usage:"));
    }

    @Test
    void tooManyArgumentsAreRejected() {
        assertEquals(1, run("-copy", "a", "b", "c"));
        assertTrue(errText().contains("-copy takes at most 2 arguments"));
    }

    @Test
    void genKeysWritesPemFilesAndTellsWhere() {
        generateKeys();

        assertTrue(outText().contains("Generated a 3072-bit RSA key pair."));
        assertTrue(outText().contains("(keep this secret)"));
        assertTrue(file("priv.key").length() > 0 && Files.exists(dir.resolve("priv.key")));
        assertTrue(Files.exists(dir.resolve("pub.key")));
    }

    @Test
    void genKeysDoesNotOverwriteExistingKeys() throws Exception {
        generateKeys();
        byte[] privateBefore = Files.readAllBytes(dir.resolve("priv.key"));

        assertEquals(2, run("-genkeys", file("priv.key"), file("pub.key")));

        assertTrue(errText().contains("already exists"));
        assertArrayEquals(privateBefore, Files.readAllBytes(dir.resolve("priv.key")));
    }

    @Test
    void genKeysWithAnExistingPublicFileCreatesNoPrivateFile() throws Exception {
        Files.writeString(dir.resolve("pub.key"), "keep me");

        assertEquals(2, run("-genkeys", file("priv.key"), file("pub.key")));

        assertFalse(Files.exists(dir.resolve("priv.key")));
        assertEquals("keep me", Files.readString(dir.resolve("pub.key")));
    }

    @Test
    void fullCycleThroughMain() throws Exception {
        generateKeys();
        byte[] plain = new byte[200000];
        new Random(7).nextBytes(plain);
        Files.write(dir.resolve("in.dat"), plain);

        assertEquals(0, run("-encrypt", file("pub.key"), file("in.dat"), file("enc.dat")));
        assertEquals(0, run("-decrypt", file("priv.key"), file("enc.dat"), file("dec.dat")));

        assertArrayEquals(plain, Files.readAllBytes(dir.resolve("dec.dat")));
        assertTrue(outText().contains("Encrypted " + file("in.dat") + " -> " + file("enc.dat")
            + " (200000 bytes in, "));
        assertTrue(outText().contains("Decrypted " + file("enc.dat") + " -> " + file("dec.dat")));
    }

    @Test
    void emptyFileSurvivesTheCycle() throws Exception {
        generateKeys();
        Files.write(dir.resolve("in.dat"), new byte[0]);

        assertEquals(0, run("-encrypt", file("pub.key"), file("in.dat"), file("enc.dat")));
        assertEquals(0, run("-decrypt", file("priv.key"), file("enc.dat"), file("dec.dat")));

        assertEquals(0, Files.size(dir.resolve("dec.dat")));
    }

    @Test
    void copyThroughMain() throws Exception {
        Files.write(dir.resolve("in.txt"), new byte[]{1, 2, 3});

        assertEquals(0, run("-copy", file("in.txt"), file("out.txt")));

        assertArrayEquals(new byte[]{1, 2, 3}, Files.readAllBytes(dir.resolve("out.txt")));
        assertTrue(outText().contains("(3 bytes)"));
    }

    @Test
    void existingOutputIsNotOverwrittenWithoutForce() throws Exception {
        Files.write(dir.resolve("in.txt"), new byte[]{1, 2, 3});
        Files.write(dir.resolve("out.txt"), new byte[]{9});

        assertEquals(2, run("-copy", file("in.txt"), file("out.txt")));

        assertTrue(errText().contains(file("out.txt") + " already exists, use -f to overwrite it"));
        assertArrayEquals(new byte[]{9}, Files.readAllBytes(dir.resolve("out.txt")));
    }

    @Test
    void forceOverwritesAnExistingOutput() throws Exception {
        Files.write(dir.resolve("in.txt"), new byte[]{1, 2, 3});
        Files.write(dir.resolve("out.txt"), new byte[]{9});

        assertEquals(0, run("-copy", "-f", file("in.txt"), file("out.txt")));
        Files.write(dir.resolve("out.txt"), new byte[]{9});
        assertEquals(0, run("-copy", file("in.txt"), file("out.txt"), "--force"));

        assertArrayEquals(new byte[]{1, 2, 3}, Files.readAllBytes(dir.resolve("out.txt")));
    }

    @Test
    void encryptAndDecryptDoNotOverwriteWithoutForce() throws Exception {
        generateKeys();
        Files.writeString(dir.resolve("in.txt"), "secret");
        Files.writeString(dir.resolve("enc.dat"), "keep");
        Files.writeString(dir.resolve("dec.txt"), "keep too");

        assertEquals(2, run("-encrypt", file("pub.key"), file("in.txt"), file("enc.dat")));
        assertEquals(0, run("-encrypt", file("pub.key"), file("in.txt"), file("enc2.dat")));
        assertEquals(2, run("-decrypt", file("priv.key"), file("enc2.dat"), file("dec.txt")));

        assertEquals("keep", Files.readString(dir.resolve("enc.dat")));
        assertEquals("keep too", Files.readString(dir.resolve("dec.txt")));
    }

    @Test
    void inputIsNeverOverwrittenEvenWithForce() throws Exception {
        generateKeys();
        Files.writeString(dir.resolve("in.txt"), "precious");

        assertEquals(2, run("-encrypt", "-f", file("pub.key"), file("in.txt"), file("in.txt")));
        assertEquals(2, run("-copy", "--force", file("in.txt"), file("in.txt")));

        assertTrue(errText().contains("the same file"));
        assertEquals("precious", Files.readString(dir.resolve("in.txt")));
    }

    @Test
    void forceReplacesKeysAndKeepsThePrivateKeyOwnerOnly() throws Exception {
        generateKeys();
        byte[] before = Files.readAllBytes(dir.resolve("priv.key"));

        assertEquals(0, run("-genkeys", "-f", file("priv.key"), file("pub.key")));

        assertFalse(java.util.Arrays.equals(before, Files.readAllBytes(dir.resolve("priv.key"))));
        if (FileSystems.getDefault().supportedFileAttributeViews().contains("posix")) {
            assertEquals("rw-------",
                PosixFilePermissions.toString(Files.getPosixFilePermissions(dir.resolve("priv.key"))));
        }
    }

    @Test
    void versionNamesTheFileFormat() {
        assertEquals(0, run("--version"));

        assertTrue(outText().startsWith("JavaCrypt "));
        assertTrue(outText().contains("(file format 1)"));
        assertEquals("", errText());
    }

    @Test
    void progressIsShownOnATerminalForLargeFiles() throws Exception {
        boolean original = Ansi.terminal;
        Ansi.terminal = true;
        try {
            Files.write(dir.resolve("big.dat"), new byte[9 * 1024 * 1024]);

            assertEquals(0, run("-copy", file("big.dat"), file("copy.dat")));
        } finally {
            Ansi.terminal = original;
        }

        assertTrue(errText().contains("\rCopying 50%"));
        assertTrue(errText().contains("\rCopying 100%"));
        assertTrue(errText().endsWith("\r"));
        assertFalse(outText().contains("%"));
    }

    @Test
    void noProgressWithoutATerminalOrForSmallFiles() throws Exception {
        Files.write(dir.resolve("big.dat"), new byte[9 * 1024 * 1024]);
        Files.write(dir.resolve("small.dat"), new byte[100]);

        assertEquals(0, run("-copy", file("big.dat"), file("copy1.dat")));
        boolean original = Ansi.terminal;
        Ansi.terminal = true;
        try {
            assertEquals(0, run("-copy", file("small.dat"), file("copy2.dat")));
        } finally {
            Ansi.terminal = original;
        }

        assertEquals("", errText());
    }

    @Test
    void progressLineIsClearedWhenTheCommandFails() throws Exception {
        boolean original = Ansi.terminal;
        Ansi.terminal = true;
        try {
            Files.write(dir.resolve("big.dat"), new byte[9 * 1024 * 1024]);
            Files.write(dir.resolve("copy.dat"), new byte[]{1});

            assertEquals(2, run("-copy", file("big.dat"), file("copy.dat")));
        } finally {
            Ansi.terminal = original;
        }

        assertFalse(errText().contains("Copying"));
        assertTrue(errText().contains("already exists"));
    }

    @Test
    void helpNamesTheForceOption() {
        assertEquals(0, run("-h"));

        assertTrue(outText().contains("-f, --force"));
        assertTrue(outText().contains("Overwrite existing files"));
    }

    @Test
    void missingInputIsReportedAndLeavesNothingBehind() throws Exception {
        assertEquals(2, run("-copy", file("missing.txt"), file("out.txt")));

        assertTrue(errText().contains(file("missing.txt") + " does not exist"));
        assertEquals(List.of(), fileNames());
    }

    @Test
    void failedRunKeepsAnExistingOutputFile() throws Exception {
        Files.write(dir.resolve("out.txt"), new byte[]{9});

        assertEquals(2, run("-copy", file("missing.txt"), file("out.txt")));

        assertArrayEquals(new byte[]{9}, Files.readAllBytes(dir.resolve("out.txt")));
        assertEquals(List.of("out.txt"), fileNames());
    }

    @Test
    void missingOutputDirectoryIsReported() throws Exception {
        Files.write(dir.resolve("in.txt"), new byte[]{1});

        assertEquals(2, run("-copy", file("in.txt"), file("no-such-dir/out.txt")));

        assertTrue(errText().contains("does not exist"));
    }

    @Test
    void decryptingWithAnotherKeyFailsWithoutOutput() throws Exception {
        generateKeys();
        Files.writeString(dir.resolve("in.txt"), "secret");
        assertEquals(0, run("-encrypt", file("pub.key"), file("in.txt"), file("enc.dat")));
        assertEquals(0, run("-genkeys", file("other.key"), file("other.pub")));

        assertEquals(2, run("-decrypt", file("other.key"), file("enc.dat"), file("dec.txt")));

        assertTrue(errText().contains("does not match this file, or the file is damaged"));
        assertFalse(Files.exists(dir.resolve("dec.txt")));
    }

    @Test
    void tamperedFileFailsWithoutOutput() throws Exception {
        generateKeys();
        Files.write(dir.resolve("in.dat"), new byte[1000]);
        assertEquals(0, run("-encrypt", file("pub.key"), file("in.dat"), file("enc.dat")));
        byte[] encrypted = Files.readAllBytes(dir.resolve("enc.dat"));
        encrypted[encrypted.length - 5] ^= 1;
        Files.write(dir.resolve("enc.dat"), encrypted);

        assertEquals(2, run("-decrypt", file("priv.key"), file("enc.dat"), file("dec.dat")));

        assertFalse(Files.exists(dir.resolve("dec.dat")));
        assertFalse(fileNames().stream().anyMatch(n -> n.endsWith(".tmp")));
    }

    @Test
    void plainFileIsNotAJavaCryptFile() throws Exception {
        generateKeys();
        Files.writeString(dir.resolve("plain.txt"), "just some plain text that is long enough");

        assertEquals(2, run("-decrypt", file("priv.key"), file("plain.txt"), file("dec.txt")));

        assertTrue(errText().contains("not a JavaCrypt file"));
    }

    @Test
    void swappedKeyFilesAreExplained() throws Exception {
        generateKeys();
        Files.writeString(dir.resolve("in.txt"), "secret");

        assertEquals(2, run("-encrypt", file("priv.key"), file("in.txt"), file("enc.dat")));
        assertTrue(errText().contains("contains a private key, but a public key is needed"));

        assertEquals(2, run("-decrypt", file("pub.key"), file("in.txt"), file("dec.txt")));
        assertTrue(errText().contains("contains a public key, but a private key is needed"));
    }

    @Test
    void decryptedFileIsReadableByTheOwnerOnly() throws Exception {
        assumeTrue(FileSystems.getDefault().supportedFileAttributeViews().contains("posix"));
        generateKeys();
        Files.writeString(dir.resolve("in.txt"), "secret");
        assertEquals(0, run("-encrypt", file("pub.key"), file("in.txt"), file("enc.dat")));
        assertEquals(0, run("-decrypt", file("priv.key"), file("enc.dat"), file("dec.txt")));

        assertEquals("rw-------",
            PosixFilePermissions.toString(Files.getPosixFilePermissions(dir.resolve("dec.txt"))));
    }
}

package javacrypt;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ErrorPathTest {

    @TempDir
    Path dir;

    @Test
    void encryptWithMissingKeyFileThrowsAndWritesNothing() {
        Path out = dir.resolve("out.dat");

        assertThrows(IOException.class, () -> new RunEncrypt().run(Arrays.asList(
            dir.resolve("missing.key").toString(), dir.resolve("in.dat").toString(), out.toString())));

        assertFalse(Files.exists(out));
    }

    @Test
    void decryptWithMissingInputThrows() throws Exception {
        Path priv = dir.resolve("priv.key");
        new RunGenKeys().run(Arrays.asList(priv.toString(), dir.resolve("pub.key").toString()));

        assertThrows(IOException.class, () -> new RunDecrypt().run(Arrays.asList(
            priv.toString(), dir.resolve("missing.dat").toString(), dir.resolve("out.dat").toString())));
    }

    @Test
    void decryptWithWrongKeyThrowsAndLeavesNoOutput() throws Exception {
        Path priv1 = dir.resolve("priv1.key");
        Path pub1 = dir.resolve("pub1.key");
        Path priv2 = dir.resolve("priv2.key");
        Path pub2 = dir.resolve("pub2.key");
        new RunGenKeys().run(Arrays.asList(priv1.toString(), pub1.toString()));
        new RunGenKeys().run(Arrays.asList(priv2.toString(), pub2.toString()));
        Path in = dir.resolve("in.txt");
        Path enc = dir.resolve("enc.dat");
        Path dec = dir.resolve("dec.txt");
        Files.write(in, "secret".getBytes(StandardCharsets.UTF_8));
        new RunEncrypt().run(Arrays.asList(pub1.toString(), in.toString(), enc.toString()));

        assertThrows(GeneralSecurityException.class, () -> new RunDecrypt().run(
            Arrays.asList(priv2.toString(), enc.toString(), dec.toString())));

        assertFalse(Files.exists(dec));
        assertEquals(List.of("enc.dat", "in.txt", "priv1.key", "priv2.key", "pub1.key", "pub2.key"), fileNames());
    }

    @Test
    void decryptWithPublicKeyFileSaysSo() throws Exception {
        Path pub = dir.resolve("pub.key");
        new RunGenKeys().run(Arrays.asList(dir.resolve("priv.key").toString(), pub.toString()));

        IOException e = assertThrows(IOException.class, () -> new RunDecrypt().run(
            Arrays.asList(pub.toString(), dir.resolve("in.dat").toString(), dir.resolve("out.dat").toString())));

        assertTrue(e.getMessage().contains("does not contain a private key"));
    }

    @Test
    void encryptWithPrivateKeyFileSaysSo() throws Exception {
        Path priv = dir.resolve("priv.key");
        new RunGenKeys().run(Arrays.asList(priv.toString(), dir.resolve("pub.key").toString()));

        IOException e = assertThrows(IOException.class, () -> new RunEncrypt().run(
            Arrays.asList(priv.toString(), dir.resolve("in.dat").toString(), dir.resolve("out.dat").toString())));

        assertTrue(e.getMessage().contains("does not contain a public key"));
    }

    @Test
    void keyFileThatIsNoKeyIsRejected() throws Exception {
        Path notAKey = dir.resolve("notes.txt");
        Files.write(notAKey, "just some text".getBytes(StandardCharsets.UTF_8));

        IOException e = assertThrows(IOException.class, () -> new RunEncrypt().run(
            Arrays.asList(notAKey.toString(), notAKey.toString(), dir.resolve("out.dat").toString())));

        assertTrue(e.getMessage().contains("is not a JavaCrypt key file"));
    }

    @Test
    void failedRunKeepsExistingOutputFile() throws Exception {
        Path out = dir.resolve("out.dat");
        Files.write(out, new byte[]{1, 2, 3});

        assertThrows(IOException.class, () -> new RunCopy().run(
            Arrays.asList(dir.resolve("missing").toString(), out.toString())));

        assertArrayEquals(new byte[]{1, 2, 3}, Files.readAllBytes(out));
    }

    @Test
    void genKeysToUnwritablePathThrows() {
        Path bad = dir.resolve("no-such-dir").resolve("priv.key");

        assertThrows(IOException.class, () -> new RunGenKeys().run(
            Arrays.asList(bad.toString(), dir.resolve("pub.key").toString())));

        assertFalse(Files.exists(dir.resolve("pub.key")));
    }

    @Test
    void copyWithMissingInputThrows() {
        assertThrows(IOException.class, () -> new RunCopy().run(
            Arrays.asList(dir.resolve("missing").toString(), dir.resolve("out").toString())));
    }

    private List<String> fileNames() throws IOException {
        try (Stream<Path> files = Files.list(dir)) {
            return files.map(f -> f.getFileName().toString()).sorted().collect(Collectors.toList());
        }
    }

    @Test
    void genKeysDoesNotSupportCrypt() {
        RunGenKeys genKeys = new RunGenKeys();

        assertThrows(UnsupportedOperationException.class, () -> genKeys.crypt(new byte[0], null, null));
        assertEquals(100, genKeys.getCryptoBufSize());
    }
}

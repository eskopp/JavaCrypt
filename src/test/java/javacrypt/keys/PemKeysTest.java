package javacrypt.keys;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.util.List;
import javacrypt.crypto.HybridCipher;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PemKeysTest {

    private static KeyPair keys;

    @TempDir
    Path dir;

    @BeforeAll
    static void generateKeys() throws Exception {
        keys = PemKeys.generate();
    }

    private static boolean posix() {
        return FileSystems.getDefault().supportedFileAttributeViews().contains("posix");
    }

    private Path write(String name, String content) throws IOException {
        return Files.write(dir.resolve(name), content.getBytes(StandardCharsets.ISO_8859_1));
    }

    private String pem(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.US_ASCII);
    }

    @Test
    void generatesRsaKeysOfTheDocumentedSize() {
        assertEquals(3072, ((RSAPublicKey) keys.getPublic()).getModulus().bitLength());
        assertEquals(3072, ((RSAPrivateKey) keys.getPrivate()).getModulus().bitLength());
    }

    @Test
    void keysSurviveWritingAndReading() throws Exception {
        Path priv = dir.resolve("priv.pem");
        Path pub = dir.resolve("pub.pem");

        PemKeys.writePrivate(keys.getPrivate(), priv, false);
        PemKeys.writePublic(keys.getPublic(), pub, false);

        assertArrayEquals(keys.getPrivate().getEncoded(), PemKeys.readPrivate(priv).getEncoded());
        assertArrayEquals(keys.getPublic().getEncoded(), PemKeys.readPublic(pub).getEncoded());
    }

    @Test
    void filesFollowThePemFormat() throws Exception {
        Path priv = dir.resolve("priv.pem");
        Path pub = dir.resolve("pub.pem");
        PemKeys.writePrivate(keys.getPrivate(), priv, false);
        PemKeys.writePublic(keys.getPublic(), pub, false);

        assertTrue(pem(priv).startsWith("-----BEGIN PRIVATE KEY-----\n"));
        assertTrue(pem(priv).endsWith("\n-----END PRIVATE KEY-----\n"));
        assertTrue(pem(pub).startsWith("-----BEGIN PUBLIC KEY-----\n"));
        assertTrue(pem(pub).endsWith("\n-----END PUBLIC KEY-----\n"));
        for (String line : pem(priv).split("\n")) {
            assertTrue(line.length() <= 64, line);
        }
    }

    @Test
    void privateKeyFileIsReadableByTheOwnerOnly() throws Exception {
        assumeTrue(posix());
        Path priv = dir.resolve("priv.pem");

        PemKeys.writePrivate(keys.getPrivate(), priv, false);

        assertEquals("rw-------", PosixFilePermissions.toString(Files.getPosixFilePermissions(priv)));
    }

    @Test
    void overwritingGivesAnOpenOldFileOwnerOnlyPermissions() throws Exception {
        assumeTrue(posix());
        Path priv = dir.resolve("priv.pem");
        Files.writeString(priv, "old");
        Files.setPosixFilePermissions(priv, PosixFilePermissions.fromString("rw-r--r--"));

        PemKeys.writePrivate(keys.getPrivate(), priv, true);

        assertEquals("rw-------", PosixFilePermissions.toString(Files.getPosixFilePermissions(priv)));
        assertArrayEquals(keys.getPrivate().getEncoded(), PemKeys.readPrivate(priv).getEncoded());
    }

    @Test
    void existingFileIsNotOverwrittenByDefault() throws Exception {
        Path priv = dir.resolve("priv.pem");
        Files.writeString(priv, "keep me");

        assertThrows(FileAlreadyExistsException.class, () -> PemKeys.writePrivate(keys.getPrivate(), priv, false));
        assertThrows(FileAlreadyExistsException.class, () -> PemKeys.writePublic(keys.getPublic(), priv, false));

        assertEquals("keep me", Files.readString(priv));
    }

    @Test
    void windowsLineEndingsAndSpacesAreAccepted() throws Exception {
        Path pub = dir.resolve("pub.pem");
        PemKeys.writePublic(keys.getPublic(), pub, false);
        Path crlf = write("crlf.pem", pem(pub).replace("\n", "\r\n") + "\r\n\r\n");

        assertArrayEquals(keys.getPublic().getEncoded(), PemKeys.readPublic(crlf).getEncoded());
    }

    @Test
    void publicKeyWhereAPrivateKeyIsNeededIsExplained() throws Exception {
        Path pub = dir.resolve("pub.pem");
        PemKeys.writePublic(keys.getPublic(), pub, false);

        IOException e = assertThrows(InvalidKeyFileException.class, () -> PemKeys.readPrivate(pub));

        assertTrue(e.getMessage().contains("contains a public key, but a private key is needed"));
    }

    @Test
    void privateKeyWhereAPublicKeyIsNeededIsExplained() throws Exception {
        Path priv = dir.resolve("priv.pem");
        PemKeys.writePrivate(keys.getPrivate(), priv, false);

        IOException e = assertThrows(InvalidKeyFileException.class, () -> PemKeys.readPublic(priv));

        assertTrue(e.getMessage().contains("contains a private key, but a public key is needed"));
    }

    @Test
    void pkcs1KeyGetsAConversionHint() throws Exception {
        Path file = write("old.pem", "-----BEGIN RSA PRIVATE KEY-----\nAAAA\n-----END RSA PRIVATE KEY-----\n");

        IOException e = assertThrows(InvalidKeyFileException.class, () -> PemKeys.readPrivate(file));

        assertTrue(e.getMessage().contains("PKCS#1"));
        assertTrue(e.getMessage().contains("openssl pkcs8 -topk8 -nocrypt"));
    }

    @Test
    void passphraseProtectedKeyIsNamed() throws Exception {
        Path file = write("enc.pem",
            "-----BEGIN ENCRYPTED PRIVATE KEY-----\nAAAA\n-----END ENCRYPTED PRIVATE KEY-----\n");

        IOException e = assertThrows(InvalidKeyFileException.class, () -> PemKeys.readPrivate(file));

        assertTrue(e.getMessage().contains("protected by a passphrase"));
    }

    @Test
    void textIsNotAPemFile() throws Exception {
        Path file = write("notes.txt", "just some text\n");

        IOException e = assertThrows(InvalidKeyFileException.class, () -> PemKeys.readPrivate(file));

        assertTrue(e.getMessage().contains("is not a PEM key file"));
    }

    @Test
    void textAfterTheEndLineIsRejected() throws Exception {
        Path pub = dir.resolve("pub.pem");
        PemKeys.writePublic(keys.getPublic(), pub, false);
        Path file = write("extra.pem", pem(pub) + "more text\n");

        assertThrows(InvalidKeyFileException.class, () -> PemKeys.readPublic(file));
    }

    @Test
    void damagedBase64IsRejected() throws Exception {
        Path file = write("bad.pem", "-----BEGIN PUBLIC KEY-----\nAAAAA\n-----END PUBLIC KEY-----\n");

        IOException e = assertThrows(InvalidKeyFileException.class, () -> PemKeys.readPublic(file));

        assertTrue(e.getMessage().contains("damaged"));
    }

    @Test
    void validBase64ThatIsNoKeyIsRejected() throws Exception {
        Path file = write("nokey.pem", "-----BEGIN PUBLIC KEY-----\nAAAAAAAA\n-----END PUBLIC KEY-----\n");

        IOException e = assertThrows(InvalidKeyFileException.class, () -> PemKeys.readPublic(file));

        assertTrue(e.getMessage().contains("does not contain an RSA public key"));
    }

    @Test
    void keyOfAnotherAlgorithmIsRejected() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
        generator.initialize(256);
        KeyPair ec = generator.generateKeyPair();
        Path file = dir.resolve("ec.pem");
        PemKeys.writePublic(ec.getPublic(), file, false);

        IOException e = assertThrows(InvalidKeyFileException.class, () -> PemKeys.readPublic(file));

        assertTrue(e.getMessage().contains("does not contain an RSA public key"));
    }

    @Test
    void hugeFileIsRejectedWithoutBeingRead() throws Exception {
        Path file = write("huge.pem", "x".repeat(70000));

        IOException e = assertThrows(InvalidKeyFileException.class, () -> PemKeys.readPrivate(file));

        assertTrue(e.getMessage().contains("too large"));
    }

    @Test
    void missingFileIsAnIoError() {
        assertThrows(IOException.class, () -> PemKeys.readPrivate(dir.resolve("missing.pem")));
    }

    @Test
    void keysFromFilesWorkWithTheCipher() throws Exception {
        Path priv = dir.resolve("priv.pem");
        Path pub = dir.resolve("pub.pem");
        PemKeys.writePrivate(keys.getPrivate(), priv, false);
        PemKeys.writePublic(keys.getPublic(), pub, false);
        byte[] plain = "read the keys from files".getBytes(StandardCharsets.UTF_8);
        ByteArrayOutputStream encrypted = new ByteArrayOutputStream();
        ByteArrayOutputStream decrypted = new ByteArrayOutputStream();

        HybridCipher.encrypt(new ByteArrayInputStream(plain), encrypted, PemKeys.readPublic(pub));
        HybridCipher.decrypt(new ByteArrayInputStream(encrypted.toByteArray()), decrypted, PemKeys.readPrivate(priv));

        assertArrayEquals(plain, decrypted.toByteArray());
    }

    @Test
    void failedPrivateKeyWriteLeavesNoFileBehind() {
        Path inMissingDirectory = dir.resolve("missing-directory").resolve("priv.pem");

        assertThrows(IOException.class, () -> PemKeys.writePrivate(keys.getPrivate(), inMissingDirectory, false));

        assertEquals(List.of(), List.of(dir.toFile().list((d, n) -> n.endsWith(".pem"))));
    }
}

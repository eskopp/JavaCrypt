package javacrypt;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.util.Base64;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javacrypt.crypto.HybridCipher;
import javacrypt.keys.PemKeys;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FormatCompatibilityTest {

    @TempDir
    Path dir;

    private static Path compatDirectory() throws URISyntaxException {
        return Path.of(FormatCompatibilityTest.class.getResource("/compat").toURI());
    }

    private static List<Path> versionDirectories() throws Exception {
        try (Stream<Path> versions = Files.list(compatDirectory())) {
            return versions.filter(Files::isDirectory).sorted().collect(Collectors.toList());
        }
    }

    private static List<Path> encryptedFiles(Path version) throws Exception {
        try (Stream<Path> files = Files.list(version)) {
            return files.filter(f -> f.getFileName().toString().endsWith(".jcrypt")).sorted()
                .collect(Collectors.toList());
        }
    }

    // the private key is stored as plain Base64 without the PEM lines, see the README in the folder
    private static PrivateKey privateKey(Path version) throws Exception {
        byte[] der = Base64.getMimeDecoder().decode(Files.readString(version.resolve("private.pkcs8.b64")));
        return KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(der));
    }

    private static Path plainFor(Path encrypted) {
        String name = encrypted.getFileName().toString().replace(".jcrypt", ".plain");
        return encrypted.resolveSibling(name);
    }

    @Test
    void everyFormatVersionHasExampleFiles() throws Exception {
        List<String> names = versionDirectories().stream().map(v -> v.getFileName().toString())
            .collect(Collectors.toList());

        for (int version = 1; version <= HybridCipher.FORMAT_VERSION; version++) {
            assertTrue(names.contains("v" + version),
                "No example files for format version " + version + " in src/test/resources/compat");
        }
    }

    @Test
    void everyVersionHasFilesForTheEdgeCases() throws Exception {
        for (Path version : versionDirectories()) {
            List<String> names = encryptedFiles(version).stream().map(f -> f.getFileName().toString())
                .collect(Collectors.toList());

            assertTrue(names.containsAll(List.of("empty.jcrypt", "short.jcrypt", "chunks.jcrypt", "exact.jcrypt")),
                version.getFileName() + " " + names);
        }
    }

    @Test
    void everyExampleFileStillDecrypts() throws Exception {
        for (Path version : versionDirectories()) {
            PrivateKey key = privateKey(version);

            for (Path encrypted : encryptedFiles(version)) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();

                HybridCipher.decrypt(new ByteArrayInputStream(Files.readAllBytes(encrypted)), out, key);

                assertArrayEquals(Files.readAllBytes(plainFor(encrypted)), out.toByteArray(),
                    version.getFileName() + "/" + encrypted.getFileName());
            }
        }
    }

    @Test
    void everyExampleFileStillDecryptsThroughTheCommandLine() throws Exception {
        PrintStream originalOut = System.out;
        System.setOut(new PrintStream(new ByteArrayOutputStream(), true, StandardCharsets.UTF_8));
        try {
            for (Path version : versionDirectories()) {
                Path keyFile = dir.resolve(version.getFileName() + ".pem");
                PemKeys.writePrivate(privateKey(version), keyFile, false);
                for (Path encrypted : encryptedFiles(version)) {
                    Path output = dir.resolve(version.getFileName() + "-" + plainFor(encrypted).getFileName());

                    int exit = JavaCryptMain.execute(new String[]{"-decrypt", keyFile.toString(),
                        encrypted.toString(), output.toString()});

                    assertEquals(0, exit, version.getFileName() + "/" + encrypted.getFileName());
                    assertArrayEquals(Files.readAllBytes(plainFor(encrypted)), Files.readAllBytes(output));
                }
            }
        } finally {
            System.setOut(originalOut);
        }
    }
}

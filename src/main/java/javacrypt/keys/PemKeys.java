package javacrypt.keys;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.spec.InvalidKeySpecException;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Creates RSA keys and reads and writes them as PEM files: PKCS#8 for private keys, X.509 for public keys. */
public final class PemKeys {
    public static final int KEY_BITS = 3072;

    private static final String PRIVATE_LABEL = "PRIVATE KEY";
    private static final String PUBLIC_LABEL = "PUBLIC KEY";
    private static final int MAX_FILE_BYTES = 65536;
    private static final Pattern PEM = Pattern.compile(
        "\\A-----BEGIN ([A-Z0-9 ]+)-----\\s*([A-Za-z0-9+/=\\s]*?)\\s*-----END \\1-----\\s*\\z");

    private PemKeys() {
    }

    public static KeyPair generate() throws GeneralSecurityException {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(KEY_BITS);
        return generator.generateKeyPair();
    }

    /** The file can be read by its owner only, where the system supports that. */
    public static void writePrivate(PrivateKey key, Path file, boolean overwrite) throws IOException {
        write(file, PRIVATE_LABEL, key.getEncoded(), overwrite, true);
    }

    public static void writePublic(PublicKey key, Path file, boolean overwrite) throws IOException {
        write(file, PUBLIC_LABEL, key.getEncoded(), overwrite, false);
    }

    public static PrivateKey readPrivate(Path file) throws IOException {
        byte[] der = readPem(file, PRIVATE_LABEL);
        try {
            return KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(der));
        } catch (InvalidKeySpecException e) {
            throw new InvalidKeyFileException(file + " does not contain an RSA private key", e);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    public static PublicKey readPublic(Path file) throws IOException {
        byte[] der = readPem(file, PUBLIC_LABEL);
        try {
            return KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(der));
        } catch (InvalidKeySpecException e) {
            throw new InvalidKeyFileException(file + " does not contain an RSA public key", e);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void write(Path file, String label, byte[] der, boolean overwrite, boolean ownerOnly)
            throws IOException {
        byte[] pem = encode(label, der);
        if (overwrite) {
            // a new file, so the permissions of an old and more open file are not kept
            Files.deleteIfExists(file);
        }
        if (ownerOnly && file.getFileSystem().supportedFileAttributeViews().contains("posix")) {
            Files.createFile(file, PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")));
        } else {
            Files.createFile(file);
        }
        try {
            Files.write(file, pem, StandardOpenOption.WRITE);
        } catch (IOException e) {
            Files.deleteIfExists(file);
            throw e;
        }
    }

    private static byte[] encode(String label, byte[] der) {
        String body = Base64.getMimeEncoder(64, "\n".getBytes(StandardCharsets.US_ASCII)).encodeToString(der);
        return ("-----BEGIN " + label + "-----\n" + body + "\n-----END " + label + "-----\n")
            .getBytes(StandardCharsets.US_ASCII);
    }

    private static byte[] readPem(Path file, String expectedLabel) throws IOException {
        if (Files.size(file) > MAX_FILE_BYTES) {
            throw new InvalidKeyFileException(file + " is too large for a key file");
        }
        String text = new String(Files.readAllBytes(file), StandardCharsets.ISO_8859_1);
        Matcher matcher = PEM.matcher(text);
        if (!matcher.matches()) {
            throw new InvalidKeyFileException(file + " is not a PEM key file");
        }

        String label = matcher.group(1);
        if (!label.equals(expectedLabel)) {
            throw new InvalidKeyFileException(file + " " + describeWrongLabel(label, expectedLabel));
        }
        try {
            return Base64.getDecoder().decode(matcher.group(2).replaceAll("\\s", ""));
        } catch (IllegalArgumentException e) {
            throw new InvalidKeyFileException(file + " is damaged (invalid Base64 data)", e);
        }
    }

    private static String describeWrongLabel(String label, String expectedLabel) {
        boolean wantsPrivate = expectedLabel.equals(PRIVATE_LABEL);
        return switch (label) {
            case PUBLIC_LABEL -> "contains a public key, but a private key is needed";
            case PRIVATE_LABEL -> "contains a private key, but a public key is needed";
            case "RSA PRIVATE KEY" -> "is in the PKCS#1 format, which is not supported. Convert it with: "
                + "openssl pkcs8 -topk8 -nocrypt";
            case "ENCRYPTED PRIVATE KEY" -> "is protected by a passphrase, which is not supported";
            default -> "contains a " + label.toLowerCase() + ", not a " + (wantsPrivate ? "private" : "public") + " key";
        };
    }
}

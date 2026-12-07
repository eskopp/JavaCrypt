package javacrypt.crypto;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.math.BigInteger;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.MGF1ParameterSpec;
import java.security.spec.RSAPublicKeySpec;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.Random;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.OAEPParameterSpec;
import javax.crypto.spec.PSource;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class HybridCipherTest {

    private static final int HEADER_BYTES = 6 + 1 + 4 + 2 + 384 + 7;
    private static final int TAG_BYTES = 16;

    private static KeyPair keys;
    private static KeyPair otherKeys;

    @BeforeAll
    static void generateKeys() throws Exception {
        keys = generate(3072);
        otherKeys = generate(3072);
    }

    private static KeyPair generate(int bits) throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(bits);
        return generator.generateKeyPair();
    }

    private static byte[] randomBytes(int length) {
        byte[] data = new byte[length];
        new Random(length).nextBytes(data);
        return data;
    }

    private static byte[] encrypt(byte[] plain, int chunkSize) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        HybridCipher.encrypt(new ByteArrayInputStream(plain), out, keys.getPublic(), chunkSize);
        return out.toByteArray();
    }

    private static byte[] decrypt(byte[] encrypted, PrivateKey key) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        HybridCipher.decrypt(new ByteArrayInputStream(encrypted), out, key);
        return out.toByteArray();
    }

    private static byte[] decrypt(byte[] encrypted) throws Exception {
        return decrypt(encrypted, keys.getPrivate());
    }

    private static InvalidFileException rejected(byte[] encrypted) {
        return assertThrows(InvalidFileException.class, () -> decrypt(encrypted));
    }

    @Test
    void smallChunksSurviveRoundtrip() throws Exception {
        for (int size : new int[]{0, 1, 63, 64, 65, 128, 129, 1000}) {
            byte[] plain = randomBytes(size);

            assertArrayEquals(plain, decrypt(encrypt(plain, 64)), "size " + size);
        }
    }

    @Test
    void defaultChunkSizeSurvivesRoundtrip() throws Exception {
        for (int size : new int[]{0, 1, 65535, 65536, 65537, 200000}) {
            byte[] plain = randomBytes(size);
            ByteArrayOutputStream encrypted = new ByteArrayOutputStream();
            HybridCipher.encrypt(new ByteArrayInputStream(plain), encrypted, keys.getPublic());

            assertArrayEquals(plain, decrypt(encrypted.toByteArray()), "size " + size);
        }
    }

    @Test
    void largerStreamSurvivesRoundtrip() throws Exception {
        byte[] plain = randomBytes(8 * 1024 * 1024);
        ByteArrayOutputStream encrypted = new ByteArrayOutputStream();
        HybridCipher.encrypt(new ByteArrayInputStream(plain), encrypted, keys.getPublic());

        assertArrayEquals(plain, decrypt(encrypted.toByteArray()));
    }

    @Test
    void sizeFollowsTheFormat() throws Exception {
        assertEquals(HEADER_BYTES + TAG_BYTES, encrypt(new byte[0], 64).length);
        assertEquals(HEADER_BYTES + 100 + 2 * TAG_BYTES, encrypt(randomBytes(100), 64).length);
        assertEquals(HEADER_BYTES + 128 + 2 * TAG_BYTES, encrypt(randomBytes(128), 64).length);
    }

    @Test
    void sameInputGivesDifferentOutput() throws Exception {
        byte[] plain = "the same text".getBytes(StandardCharsets.UTF_8);

        assertFalse(Arrays.equals(encrypt(plain, 64), encrypt(plain, 64)));
    }

    @Test
    void plaintextIsNotVisibleInTheOutput() throws Exception {
        byte[] plain = new byte[200];
        Arrays.fill(plain, (byte) 'A');

        String encrypted = new String(encrypt(plain, 64), StandardCharsets.ISO_8859_1);

        assertFalse(encrypted.contains("AAAAAAAAAAAAAAAA"));
    }

    @Test
    void everySingleChangedByteIsDetected() throws Exception {
        byte[] encrypted = encrypt(randomBytes(100), 32);

        for (int i = 0; i < encrypted.length; i++) {
            byte[] changed = encrypted.clone();
            changed[i] ^= 1;
            int position = i;

            assertThrows(InvalidFileException.class, () -> decrypt(changed), "byte " + position);
        }
    }

    @Test
    void everyTruncationIsDetected() throws Exception {
        byte[] encrypted = encrypt(randomBytes(100), 32);

        for (int length = 0; length < encrypted.length; length++) {
            byte[] cut = Arrays.copyOf(encrypted, length);
            int kept = length;

            assertThrows(InvalidFileException.class, () -> decrypt(cut), "length " + kept);
        }
    }

    @Test
    void appendedDataIsDetected() throws Exception {
        byte[] encrypted = encrypt(randomBytes(100), 32);
        int firstChunk = HEADER_BYTES;
        byte[] oneByte = Arrays.copyOf(encrypted, encrypted.length + 1);
        byte[] copiedChunk = new byte[encrypted.length + 32 + TAG_BYTES];
        System.arraycopy(encrypted, 0, copiedChunk, 0, encrypted.length);
        System.arraycopy(encrypted, firstChunk, copiedChunk, encrypted.length, 32 + TAG_BYTES);

        rejected(oneByte);
        rejected(copiedChunk);
    }

    @Test
    void dataAfterAFullLastChunkIsDetected() throws Exception {
        byte[] encrypted = encrypt(randomBytes(96), 32);
        int size = 32 + TAG_BYTES;
        byte[] oneByte = Arrays.copyOf(encrypted, encrypted.length + 1);
        byte[] copiedChunk = Arrays.copyOf(encrypted, encrypted.length + size);
        System.arraycopy(encrypted, HEADER_BYTES, copiedChunk, encrypted.length, size);

        rejected(oneByte);
        rejected(copiedChunk);
    }

    @Test
    void chunkSizeInTheHeaderIsAuthenticated() throws Exception {
        byte[] encrypted = encrypt(randomBytes(10), 64);
        ByteBuffer.wrap(encrypted).putInt(7, 128);

        rejected(encrypted);
    }

    @Test
    void swappedChunksAreDetected() throws Exception {
        byte[] encrypted = encrypt(randomBytes(100), 32);
        int size = 32 + TAG_BYTES;
        byte[] swapped = encrypted.clone();
        System.arraycopy(encrypted, HEADER_BYTES + size, swapped, HEADER_BYTES, size);
        System.arraycopy(encrypted, HEADER_BYTES, swapped, HEADER_BYTES + size, size);

        rejected(swapped);
    }

    @Test
    void wrongKeyIsRejectedWithoutOutput() throws Exception {
        byte[] encrypted = encrypt(randomBytes(100), 32);
        ByteArrayOutputStream out = new ByteArrayOutputStream();

        InvalidFileException e = assertThrows(InvalidFileException.class, () -> HybridCipher.decrypt(
            new ByteArrayInputStream(encrypted), out, otherKeys.getPrivate()));

        assertTrue(e.getMessage().contains("does not match this file, or the file is damaged"));
        assertEquals(0, out.size());
    }

    @Test
    void keyOfAnotherSizeIsRejectedWithoutOutput() throws Exception {
        byte[] encrypted = encrypt(randomBytes(100), 32);
        PrivateKey smaller = generate(2048).getPrivate();
        ByteArrayOutputStream out = new ByteArrayOutputStream();

        InvalidFileException e = assertThrows(InvalidFileException.class, () -> HybridCipher.decrypt(
            new ByteArrayInputStream(encrypted), out, smaller));

        assertTrue(e.getMessage().contains("does not match this file, or the file is damaged"));
        assertEquals(0, out.size());
    }

    @Test
    void shortRsaKeyIsRefused() throws Exception {
        KeyPair small = generate(2048);

        assertThrows(InvalidKeyException.class, () -> HybridCipher.encrypt(
            new ByteArrayInputStream(new byte[1]), new ByteArrayOutputStream(), small.getPublic()));
    }

    private static RSAPublicKey publicKeyOfBits(int bits) throws Exception {
        BigInteger modulus = BigInteger.ONE.shiftLeft(bits - 1).setBit(0);
        return (RSAPublicKey) KeyFactory.getInstance("RSA")
            .generatePublic(new RSAPublicKeySpec(modulus, BigInteger.valueOf(65537)));
    }

    @Test
    void keyAboveTheLimitOfTheReaderIsRefused() throws Exception {
        RSAPublicKey tooLong = publicKeyOfBits(HybridCipher.MAX_RSA_BITS + 1);

        InvalidKeyException e = assertThrows(InvalidKeyException.class, () -> HybridCipher.encrypt(
            new ByteArrayInputStream(new byte[1]), new ByteArrayOutputStream(), tooLong));

        assertTrue(e.getMessage().contains("3072 to 8192 bits"));
    }

    @Test
    void keyOfExactlyTheLimitIsAcceptedAndTheWrappedKeyHasThe1024BytesTheReaderAllows() throws Exception {
        RSAPublicKey limit = publicKeyOfBits(HybridCipher.MAX_RSA_BITS);
        ByteArrayOutputStream out = new ByteArrayOutputStream();

        HybridCipher.encrypt(new ByteArrayInputStream(new byte[1]), out, limit);

        assertEquals(1024, ByteBuffer.wrap(out.toByteArray()).getShort(11) & 0xFFFF);
    }

    @Test
    void oddKeySizeGetsARoundedUpWrappedKey() throws Exception {
        KeyPair odd = generate(3073);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] plain = randomBytes(10);

        HybridCipher.encrypt(new ByteArrayInputStream(plain), out, odd.getPublic());

        assertEquals(385, ByteBuffer.wrap(out.toByteArray()).getShort(11) & 0xFFFF);
        assertArrayEquals(plain, decrypt(out.toByteArray(), odd.getPrivate()));
    }

    // a file written by hand after the specification, so that files can be made that the writer never makes
    private static byte[] handMadeFile(int chunkSize, byte[]... chunks) throws Exception {
        byte[] aesKey = new byte[32];
        byte[] prefix = new byte[7];
        new Random(5).nextBytes(aesKey);
        new Random(6).nextBytes(prefix);
        Cipher rsa = Cipher.getInstance("RSA/ECB/OAEPWithSHA-256AndMGF1Padding");
        rsa.init(Cipher.ENCRYPT_MODE, keys.getPublic(), new OAEPParameterSpec("SHA-256", "MGF1",
            MGF1ParameterSpec.SHA256, PSource.PSpecified.DEFAULT));
        byte[] wrapped = rsa.doFinal(aesKey);
        ByteBuffer header = ByteBuffer.allocate(20 + wrapped.length);
        header.put("JCRYPT".getBytes(StandardCharsets.US_ASCII)).put((byte) 1).putInt(chunkSize)
            .putShort((short) wrapped.length).put(wrapped).put(prefix);

        ByteArrayOutputStream file = new ByteArrayOutputStream();
        file.write(header.array());
        for (int i = 0; i < chunks.length; i++) {
            Cipher gcm = Cipher.getInstance("AES/GCM/NoPadding");
            gcm.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(aesKey, "AES"),
                new GCMParameterSpec(128, HybridCipher.nonce(prefix, i, i == chunks.length - 1)));
            gcm.updateAAD(header.array());
            file.write(gcm.doFinal(chunks[i]));
        }
        return file.toByteArray();
    }

    @Test
    void handMadeFilesFollowingTheSpecificationDecrypt() throws Exception {
        byte[] block = randomBytes(64);

        assertArrayEquals(block, decrypt(handMadeFile(64, block)));
        assertArrayEquals(new byte[0], decrypt(handMadeFile(64, new byte[0])));
    }

    @Test
    void emptyLastChunkAfterAFullChunkIsRejected() throws Exception {
        byte[] file = handMadeFile(64, randomBytes(64), new byte[0]);

        assertTrue(rejected(file).getMessage().contains("empty last chunk"));
    }

    @Test
    void shortChunkInTheMiddleIsRejected() throws Exception {
        byte[] file = handMadeFile(64, randomBytes(64), randomBytes(5), randomBytes(64));

        assertTrue(rejected(file).getMessage().contains("damaged"));
    }

    @Test
    void nonceFollowsTheSpecification() {
        byte[] prefix = {1, 2, 3, 4, 5, 6, 7};

        assertEquals("01020304050607" + "00000000" + "00", HexFormat.of().formatHex(HybridCipher.nonce(prefix, 0, false)));
        assertEquals("01020304050607" + "00000001" + "00", HexFormat.of().formatHex(HybridCipher.nonce(prefix, 1, false)));
        assertEquals("01020304050607" + "00000102" + "01", HexFormat.of().formatHex(HybridCipher.nonce(prefix, 258, true)));
        assertEquals("01020304050607" + "80000000" + "00",
            HexFormat.of().formatHex(HybridCipher.nonce(prefix, 2147483648L, false)));
        assertEquals("01020304050607" + "ffffffff" + "01",
            HexFormat.of().formatHex(HybridCipher.nonce(prefix, 4294967295L, true)));
    }

    @Test
    void textIsNotAJavaCryptFile() {
        InvalidFileException e = rejected("This is just some text, long enough to fill a header.".getBytes(StandardCharsets.UTF_8));

        assertTrue(e.getMessage().contains("not a JavaCrypt file"));
    }

    @Test
    void emptyInputIsTruncated() {
        assertTrue(rejected(new byte[0]).getMessage().contains("truncated"));
    }

    @Test
    void newerFormatVersionIsNamed() throws Exception {
        byte[] encrypted = encrypt(randomBytes(10), 64);
        encrypted[6] = 2;

        assertTrue(rejected(encrypted).getMessage().contains("newer JavaCrypt (format version 2)"));
    }

    @Test
    void unknownFormatVersionIsRejected() throws Exception {
        byte[] encrypted = encrypt(randomBytes(10), 64);
        encrypted[6] = 0;

        assertTrue(rejected(encrypted).getMessage().contains("Unsupported format version 0"));
    }

    @Test
    void invalidChunkSizesAreRejectedBeforeAnythingIsAllocated() throws Exception {
        for (int chunkSize : new int[]{0, -1, 2 * 1048576, Integer.MAX_VALUE}) {
            byte[] encrypted = encrypt(randomBytes(10), 64);
            ByteBuffer.wrap(encrypted).putInt(7, chunkSize);

            assertTrue(rejected(encrypted).getMessage().contains("chunk size"), "chunk size " + chunkSize);
        }
    }

    @Test
    void invalidWrappedKeyLengthIsRejected() throws Exception {
        for (int length : new int[]{0, 1025, 65535}) {
            byte[] encrypted = encrypt(randomBytes(10), 64);
            ByteBuffer.wrap(encrypted).putShort(11, (short) length);

            assertTrue(rejected(encrypted).getMessage().contains("key length"), "length " + length);
        }
    }
}

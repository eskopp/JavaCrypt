package javacrypt.crypto;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.util.Arrays;
import java.util.Random;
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

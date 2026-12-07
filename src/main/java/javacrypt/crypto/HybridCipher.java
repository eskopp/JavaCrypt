package javacrypt.crypto;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.InvalidKeyException;
import java.security.Key;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.SecureRandom;
import java.security.interfaces.RSAKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.MGF1ParameterSpec;
import java.util.Arrays;
import javax.crypto.AEADBadTagException;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.OAEPParameterSpec;
import javax.crypto.spec.PSource;
import javax.crypto.spec.SecretKeySpec;

/**
 * Encrypts and decrypts a stream in the format described in docs/FORMAT.md: a random AES-256 key wrapped with
 * RSA-OAEP, and the data in chunks of AES-256-GCM.
 *
 * Decrypted data is written while it is checked, so the caller must discard the output when an exception is thrown.
 */
public final class HybridCipher {
    public static final int DEFAULT_CHUNK_SIZE = 65536;
    public static final int MIN_RSA_BITS = 3072;
    // the wrapped key is as long as the modulus, and a reader accepts at most 1024 bytes of it
    public static final int MAX_RSA_BITS = 8192;

    private static final byte[] MAGIC = "JCRYPT".getBytes(StandardCharsets.US_ASCII);
    public static final int FORMAT_VERSION = 1;
    private static final int MAX_CHUNK_SIZE = 1048576;
    private static final int MAX_WRAPPED_KEY_BYTES = 1024;
    private static final int NONCE_PREFIX_BYTES = 7;
    private static final int AES_KEY_BYTES = 32;
    private static final int TAG_BYTES = 16;
    private static final long MAX_CHUNKS = 1L << 32;
    private static final String KEY_MISMATCH = "The key does not match this file, or the file is damaged";

    private static final SecureRandom RANDOM = new SecureRandom();

    private HybridCipher() {
    }

    public static void encrypt(InputStream in, OutputStream out, PublicKey publicKey)
            throws IOException, GeneralSecurityException {
        encrypt(in, out, publicKey, DEFAULT_CHUNK_SIZE);
    }

    static void encrypt(InputStream in, OutputStream out, PublicKey publicKey, int chunkSize)
            throws IOException, GeneralSecurityException {
        if (!(publicKey instanceof RSAPublicKey rsaKey) || rsaKey.getModulus().bitLength() < MIN_RSA_BITS
                || rsaKey.getModulus().bitLength() > MAX_RSA_BITS) {
            throw new InvalidKeyException("An RSA key of " + MIN_RSA_BITS + " to " + MAX_RSA_BITS + " bits is needed");
        }

        byte[] aesKey = new byte[AES_KEY_BYTES];
        RANDOM.nextBytes(aesKey);
        byte[] noncePrefix = new byte[NONCE_PREFIX_BYTES];
        RANDOM.nextBytes(noncePrefix);

        Cipher rsa = Cipher.getInstance("RSA/ECB/OAEPWithSHA-256AndMGF1Padding");
        rsa.init(Cipher.WRAP_MODE, publicKey, oaepParameters());
        byte[] wrappedKey = rsa.wrap(new SecretKeySpec(aesKey, "AES"));

        ByteBuffer header = ByteBuffer.allocate(MAGIC.length + 1 + 4 + 2 + wrappedKey.length + NONCE_PREFIX_BYTES);
        header.put(MAGIC).put((byte) FORMAT_VERSION).putInt(chunkSize).putShort((short) wrappedKey.length);
        header.put(wrappedKey).put(noncePrefix);
        byte[] headerBytes = header.array();
        out.write(headerBytes);

        SecretKeySpec key = new SecretKeySpec(aesKey, "AES");
        Cipher gcm = Cipher.getInstance("AES/GCM/NoPadding");
        byte[] current = in.readNBytes(chunkSize);
        long index = 0;

        while (true) {
            // a chunk shorter than the chunk size can only be the end of the input
            byte[] next = current.length == chunkSize ? in.readNBytes(chunkSize) : new byte[0];
            boolean last = next.length == 0;
            out.write(runChunk(gcm, Cipher.ENCRYPT_MODE, key, noncePrefix, index, last, headerBytes, current));
            if (last) {
                return;
            }
            current = next;
            index++;
            if (index >= MAX_CHUNKS) {
                throw new IOException("The input is too large");
            }
        }
    }

    public static void decrypt(InputStream in, OutputStream out, PrivateKey privateKey)
            throws IOException, GeneralSecurityException {
        ByteArrayOutputStream headerBytes = new ByteArrayOutputStream();

        byte[] magic = readHeaderField(in, MAGIC.length, headerBytes);
        if (!Arrays.equals(magic, MAGIC)) {
            throw new InvalidFileException("This is not a JavaCrypt file");
        }

        int version = readHeaderField(in, 1, headerBytes)[0] & 0xFF;
        if (version > FORMAT_VERSION) {
            throw new InvalidFileException(
                "This file was written by a newer JavaCrypt (format version " + version + ")");
        }
        if (version != FORMAT_VERSION) {
            throw new InvalidFileException("Unsupported format version " + version);
        }

        int chunkSize = ByteBuffer.wrap(readHeaderField(in, 4, headerBytes)).getInt();
        if (chunkSize < 1 || chunkSize > MAX_CHUNK_SIZE) {
            throw new InvalidFileException("The file header is invalid (chunk size)");
        }

        int wrappedKeyLength = ByteBuffer.wrap(readHeaderField(in, 2, headerBytes)).getShort() & 0xFFFF;
        if (wrappedKeyLength < 1 || wrappedKeyLength > MAX_WRAPPED_KEY_BYTES) {
            throw new InvalidFileException("The file header is invalid (key length)");
        }

        byte[] wrappedKey = readHeaderField(in, wrappedKeyLength, headerBytes);
        byte[] noncePrefix = readHeaderField(in, NONCE_PREFIX_BYTES, headerBytes);
        byte[] header = headerBytes.toByteArray();

        if (privateKey instanceof RSAKey rsaKey && wrappedKeyLength != (rsaKey.getModulus().bitLength() + 7) / 8) {
            throw new InvalidFileException(KEY_MISMATCH);
        }
        SecretKeySpec key = unwrapKey(privateKey, wrappedKey);
        Cipher gcm = Cipher.getInstance("AES/GCM/NoPadding");
        int storedChunkSize = chunkSize + TAG_BYTES;
        byte[] current = in.readNBytes(storedChunkSize);
        long index = 0;

        while (true) {
            if (current.length < TAG_BYTES) {
                throw new InvalidFileException("The file is truncated");
            }
            byte[] next = current.length == storedChunkSize ? in.readNBytes(storedChunkSize) : new byte[0];
            boolean last = next.length == 0;
            if (last && index > 0 && current.length == TAG_BYTES) {
                throw new InvalidFileException("The file is invalid (an empty last chunk after other chunks)");
            }
            try {
                out.write(runChunk(gcm, Cipher.DECRYPT_MODE, key, noncePrefix, index, last, header, current));
            } catch (AEADBadTagException e) {
                throw new InvalidFileException(KEY_MISMATCH, e);
            }
            if (last) {
                return;
            }
            current = next;
            index++;
            if (index >= MAX_CHUNKS) {
                throw new InvalidFileException("The file has too many chunks");
            }
        }
    }

    private static OAEPParameterSpec oaepParameters() {
        return new OAEPParameterSpec("SHA-256", "MGF1", MGF1ParameterSpec.SHA256, PSource.PSpecified.DEFAULT);
    }

    private static SecretKeySpec unwrapKey(PrivateKey privateKey, byte[] wrappedKey)
            throws IOException, GeneralSecurityException {
        try {
            Cipher rsa = Cipher.getInstance("RSA/ECB/OAEPWithSHA-256AndMGF1Padding");
            rsa.init(Cipher.UNWRAP_MODE, privateKey, oaepParameters());
            Key unwrapped = rsa.unwrap(wrappedKey, "AES", Cipher.SECRET_KEY);
            if (unwrapped.getEncoded().length != AES_KEY_BYTES) {
                throw new InvalidKeyException("Unexpected key length");
            }
            return new SecretKeySpec(unwrapped.getEncoded(), "AES");
        } catch (InvalidKeyException e) {
            throw new InvalidFileException(KEY_MISMATCH, e);
        }
    }

    private static byte[] readHeaderField(InputStream in, int length, ByteArrayOutputStream headerBytes)
            throws IOException {
        byte[] field = in.readNBytes(length);
        if (field.length < length) {
            throw new InvalidFileException("The file is truncated");
        }
        headerBytes.write(field);
        return field;
    }

    static byte[] nonce(byte[] noncePrefix, long index, boolean last) {
        return ByteBuffer.allocate(NONCE_PREFIX_BYTES + 4 + 1)
            .put(noncePrefix).putInt((int) index).put((byte) (last ? 1 : 0)).array();
    }

    private static byte[] runChunk(Cipher gcm, int mode, SecretKeySpec key, byte[] noncePrefix, long index,
            boolean last, byte[] header, byte[] data) throws GeneralSecurityException {
        gcm.init(mode, key, new GCMParameterSpec(TAG_BYTES * 8, nonce(noncePrefix, index, last)));
        gcm.updateAAD(header);
        return gcm.doFinal(data);
    }
}

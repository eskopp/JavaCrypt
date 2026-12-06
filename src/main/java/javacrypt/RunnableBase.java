/*
 * File: RunnableBase.java
 * Package: javacrypt
 * Author: Erik Skopp
 * Created: 10.06.2018
 * Modified: 16.07.2026
 * Version: 1.0.4
 */

package javacrypt;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.*;
import java.util.Arrays;
import javax.crypto.Cipher;

/**
 * This abstract class serves as the base class for the other Run classes.
 * It implements the RunnableInterface interface.
 */
public abstract class RunnableBase implements RunnableInterface {

    // Fixed crypto algorithm
    public static final String CRYPTO_ALGORITHMUS = "RSA";

    /**
     * Key length
     */
    public static final int KEY_LENGTH = 1024;

    /**
     * Abstract method to encrypt or decrypt the given text using the provided key and cipher.
     *
     * @param text   The text to encrypt or decrypt.
     * @param key    The key.
     * @param cipher The cipher.
     * @return The encrypted or decrypted text.
     * @throws Exception If an error occurs during encryption or decryption.
     */
    abstract public byte[] crypt(byte[] text, Key key, Cipher cipher) throws Exception;

    /**
     * Returns the buffer size used for RSA encryption or decryption.
     *
     * @return The buffer size.
     */
    abstract public int getCryptoBufSize();

    /**
     * Returns the cipher for the given key.
     *
     * @param key The key.
     * @return The cipher.
     */
    abstract protected Cipher getCipher(Key key);

    /**
     * Reads the key object from the given key file.
     *
     * @param keyFile The key file.
     * @return The key object.
     * @throws IOException            If an I/O error occurs.
     * @throws ClassNotFoundException If the class of the serialized object cannot be found.
     */
    protected Object getKeyObjectFromFile(File keyFile) throws IOException, ClassNotFoundException {
        try (ObjectInputStream ois = new ObjectInputStream(new FileInputStream(keyFile))) {
            return ois.readObject();
        }
    }

    /**
     * Encrypts or decrypts the source file using the provided key and writes the result to the destination file.
     *
     * @param key     The key. For encryption, this is the private key, and for decryption, this is the public key.
     * @param srcFile The source file.
     * @param dstFile The destination file.
     * @return The number of bytes transferred.
     * @throws Exception If an error occurs during encryption or decryption.
     */
    public int encryptDecryptFile(Key key, File srcFile, File dstFile) throws Exception {
        int size = 0;

        Cipher cipher = getCipher(key);
        byte[] buf = new byte[getCryptoBufSize()];
        Path target = dstFile.toPath().toAbsolutePath();
        Path tmp = Files.createTempFile(target.getParent(), ".javacrypt", ".tmp");

        try {
            try (InputStream in = new FileInputStream(srcFile);
                 OutputStream out = Files.newOutputStream(tmp)) {
                int bufl;
                while ((bufl = in.read(buf)) != -1) {
                    byte[] chunk = (bufl == buf.length) ? buf : Arrays.copyOf(buf, bufl);
                    out.write(crypt(chunk, key, cipher));
                    size += bufl;
                }
            }
            Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(tmp);
        }

        return size;
    }
}

package javacrypt;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.*;
import java.util.Arrays;
import javax.crypto.Cipher;

/** Shared file handling for all commands: reads in blocks, transforms each block, writes the result. */
public abstract class RunnableBase implements RunnableInterface {
    public static final String CRYPTO_ALGORITHMUS = "RSA";
    public static final int KEY_LENGTH = 1024;

    abstract public byte[] crypt(byte[] text, Key key, Cipher cipher) throws Exception;

    abstract public int getCryptoBufSize();

    abstract protected Cipher getCipher(Key key);

    protected <T extends Key> T readKey(File keyFile, Class<T> type) throws IOException, ClassNotFoundException {
        Object key;
        try (FileInputStream in = new FileInputStream(keyFile);
             ObjectInputStream ois = new ObjectInputStream(in)) {
            key = ois.readObject();
        } catch (StreamCorruptedException e) {
            throw new IOException(keyFile + " is not a JavaCrypt key file", e);
        }
        if (!type.isInstance(key)) {
            String kind = type == PrivateKey.class ? "private" : "public";
            throw new IOException(keyFile + " does not contain a " + kind + " key");
        }
        return type.cast(key);
    }

    public int encryptDecryptFile(Key key, File srcFile, File dstFile) throws Exception {
        int size = 0;

        Cipher cipher = getCipher(key);
        byte[] buf = new byte[getCryptoBufSize()];
        // write to a temp file first so a failed run leaves no partial output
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

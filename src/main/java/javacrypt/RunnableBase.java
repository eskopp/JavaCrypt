package javacrypt;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.*;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.util.Arrays;
import javax.crypto.Cipher;

/** Shared file handling for all commands: reads in blocks, transforms each block, writes the result. */
public abstract class RunnableBase implements RunnableInterface {
    public static final String CRYPTO_ALGORITHMUS = "RSA";
    public static final int KEY_LENGTH = 1024;

    private static final int MAX_KEY_FILE_BYTES = 65536;

    // a serialized RSA key is a KeyRep holding byte arrays and, once resolved, an RSA key; nothing else may be built
    private static ObjectInputFilter.Status checkKeyClass(ObjectInputFilter.FilterInfo info) {
        Class<?> type = info.serialClass();
        if (info.streamBytes() > MAX_KEY_FILE_BYTES) {
            return ObjectInputFilter.Status.REJECTED;
        }
        if (type == null) {
            return ObjectInputFilter.Status.UNDECIDED;
        }
        boolean allowed = type == KeyRep.class
            || type == KeyRep.Type.class
            || type == Enum.class
            || type == String.class
            || type == byte[].class
            || RSAPublicKey.class.isAssignableFrom(type)
            || RSAPrivateKey.class.isAssignableFrom(type);
        return allowed ? ObjectInputFilter.Status.ALLOWED : ObjectInputFilter.Status.REJECTED;
    }

    abstract public byte[] crypt(byte[] text, Key key, Cipher cipher) throws Exception;

    abstract public int getCryptoBufSize();

    abstract protected Cipher getCipher(Key key);

    protected <T extends Key> T readKey(File keyFile, Class<T> type) throws IOException, ClassNotFoundException {
        Object key;
        try (FileInputStream in = new FileInputStream(keyFile);
             ObjectInputStream ois = new ObjectInputStream(in)) {
            ois.setObjectInputFilter(RunnableBase::checkKeyClass);
            key = ois.readObject();
        } catch (StreamCorruptedException | InvalidClassException e) {
            throw new IOException(keyFile + " is not a JavaCrypt key file", e);
        }
        if (!type.isInstance(key)) {
            String kind = type == PrivateKey.class ? "private" : "public";
            throw new IOException(keyFile + " does not contain a " + kind + " key");
        }
        return type.cast(key);
    }

    public long encryptDecryptFile(Key key, File srcFile, File dstFile) throws Exception {
        Cipher cipher = getCipher(key);
        // write to a temp file first so a failed run leaves no partial output
        Path target = dstFile.toPath().toAbsolutePath();
        Path tmp = Files.createTempFile(target.getParent(), ".javacrypt", ".tmp");
        long size;

        try {
            try (InputStream in = new FileInputStream(srcFile);
                 OutputStream out = Files.newOutputStream(tmp)) {
                size = transfer(in, out, key, cipher);
            }
            Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(tmp);
        }

        return size;
    }

    long transfer(InputStream in, OutputStream out, Key key, Cipher cipher) throws Exception {
        byte[] buf = new byte[getCryptoBufSize()];
        long size = 0;
        int bufl;

        while ((bufl = in.read(buf)) != -1) {
            byte[] chunk = (bufl == buf.length) ? buf : Arrays.copyOf(buf, bufl);
            out.write(crypt(chunk, key, cipher));
            size += bufl;
        }

        return size;
    }
}

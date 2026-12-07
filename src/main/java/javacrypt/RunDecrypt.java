package javacrypt;

import java.util.List;
import java.io.File;
import java.security.InvalidKeyException;
import java.security.Key;
import java.security.NoSuchAlgorithmException;
import java.security.PrivateKey;
import javax.crypto.Cipher;
import javax.crypto.NoSuchPaddingException;

/** Decrypts a file with a private key. Arguments: [privkeyfile] [ifile] [ofile] */
public class RunDecrypt extends RunnableBase {
    public static final String DEFAULT_KEY_FILE = "priv.key";
    public static final String DEFAULT_IFILE = "decrypt_inp.dat";
    public static final String DEFAULT_OFILE = "decrypt_outp.dat";
    // every encrypted block is as long as the key: 1024 bits = 128 bytes
    public static final int RSA_DECRYPT_BUFSIZE = 128;

    public int getCryptoBufSize() {
        return RSA_DECRYPT_BUFSIZE;
    }

    public byte[] crypt(byte[] text, Key key, Cipher cipher) throws Exception {
        return cipher.doFinal(text);
    }

    @Override
    public void run(List<String> args) throws Exception {
        long size = 0;
        File privateKeyFile = null;
        File inputFile = null;
        File outputFile = null;

        if (!args.isEmpty()) {
            privateKeyFile = new File(args.get(0));
        } else {
            privateKeyFile = new File(DEFAULT_KEY_FILE);
        }

        if (args.size() > 1) {
            inputFile = new File(args.get(1));
        } else {
            inputFile = new File(DEFAULT_IFILE);
        }

        if (args.size() > 2) {
            outputFile = new File(args.get(2));
        } else {
            outputFile = new File(DEFAULT_OFILE);
        }

        PrivateKey privateKey = readKey(privateKeyFile, PrivateKey.class);
        size = encryptDecryptFile(privateKey, inputFile, outputFile);

        System.out.println(Ansi.green("Decrypted") + " " + inputFile + " -> " + outputFile
            + " (" + size + " bytes in, " + outputFile.length() + " bytes out)");
    }

    @Override
    protected Cipher getCipher(Key key) {
        try {
            Cipher cipher = Cipher.getInstance(CRYPTO_ALGORITHMUS);
            cipher.init(Cipher.DECRYPT_MODE, (PrivateKey) key);
            return cipher;
        } catch (NoSuchAlgorithmException | NoSuchPaddingException | InvalidKeyException ex) {
            throw new IllegalStateException("Cannot create cipher: " + ex.getMessage(), ex);
        }
    }
}

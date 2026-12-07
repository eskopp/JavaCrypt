package javacrypt;

import java.io.File;
import java.security.InvalidKeyException;
import java.security.Key;
import java.security.NoSuchAlgorithmException;
import java.security.PublicKey;
import java.util.List;
import javax.crypto.Cipher;
import javax.crypto.NoSuchPaddingException;

/** Encrypts a file with a public key. Arguments: [pubkeyfile] [ifile] [ofile] */
public class RunEncrypt extends RunnableBase {
    public static final String DEFAULT_KEY_FILE = "pub.key";
    public static final String DEFAULT_IFILE = "encr_inp.dat";
    public static final String DEFAULT_OFILE = "encr_outp.dat";
    // 1024-bit RSA with PKCS#1 padding takes at most 117 bytes per block
    public static final int RSA_ENCRYPT_BUFSIZE = 100;

    public int getCryptoBufSize() {
        return RSA_ENCRYPT_BUFSIZE;
    }

    public byte[] crypt(byte[] text, Key key, Cipher cipher) throws Exception {
        return cipher.doFinal(text);
    }

    @Override
    protected Cipher getCipher(Key key) {
        try {
            PublicKey pubKey = (PublicKey) key;
            Cipher cipher = Cipher.getInstance(CRYPTO_ALGORITHMUS);
            cipher.init(Cipher.ENCRYPT_MODE, pubKey);
            return cipher;
        } catch (NoSuchAlgorithmException | NoSuchPaddingException | InvalidKeyException ex) {
            throw new IllegalStateException("Cannot create cipher: " + ex.getMessage(), ex);
        }
    }

    @Override
    public void run(List<String> args) throws Exception {
        long size = 0;

        File publicKeyFile = null;
        File inputFile = null;
        File outputFile = null;

        if (!args.isEmpty()) {
            publicKeyFile = new File(args.get(0));
        } else {
            publicKeyFile = new File(DEFAULT_KEY_FILE);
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

        PublicKey pubKey = readKey(publicKeyFile, PublicKey.class);
        size = encryptDecryptFile(pubKey, inputFile, outputFile);

        System.out.println(Ansi.green("Encrypted") + " " + inputFile + " -> " + outputFile
            + " (" + size + " bytes in, " + outputFile.length() + " bytes out)");
    }
}

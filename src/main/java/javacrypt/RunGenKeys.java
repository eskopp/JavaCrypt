package javacrypt;

import java.io.*;
import java.security.*;
import java.util.List;
import javax.crypto.Cipher;

/** Generates an RSA key pair. Arguments: [privkeyfile] [pubkeyfile] */
public class RunGenKeys extends RunnableBase {
    public static final String DEFAULT_FILE_PRIV = "priv.key";
    public static final String DEFAULT_FILE_PUB = "pub.key";

    @Override
    public void run(List<String> args) throws Exception {
        File privateKeyFile;
        File publicKeyFile;

        if (!args.isEmpty()) {
            privateKeyFile = new File(args.get(0));
        } else {
            privateKeyFile = new File(DEFAULT_FILE_PRIV);
        }

        if (args.size() > 1) {
            publicKeyFile = new File(args.get(1));
        } else {
            publicKeyFile = new File(DEFAULT_FILE_PUB);
        }

        KeyPairGenerator keyPairGenerator = KeyPairGenerator.getInstance(CRYPTO_ALGORITHMUS);
        keyPairGenerator.initialize(KEY_LENGTH);
        KeyPair keyPair = keyPairGenerator.generateKeyPair();

        writeKeyToFile(keyPair.getPrivate(), privateKeyFile);
        writeKeyToFile(keyPair.getPublic(), publicKeyFile);

        System.out.println(Ansi.green("Generated") + " a " + KEY_LENGTH + "-bit RSA key pair.");
        System.out.println("  Private key: " + privateKeyFile.getCanonicalPath() + "  " + Ansi.yellow("(keep this secret)"));
        System.out.println("  Public key:  " + publicKeyFile.getCanonicalPath());
    }

    private void writeKeyToFile(Key key, File file) throws IOException {
        try (FileOutputStream fos = new FileOutputStream(file);
             ObjectOutputStream oos = new ObjectOutputStream(fos)) {
            oos.writeObject(key);
        }
    }

    @Override
    protected Cipher getCipher(Key key) {
        return null;
    }

    @Override
    public byte[] crypt(byte[] text, Key key, Cipher cipher) throws Exception {
        throw new UnsupportedOperationException("Not supported.");
    }

    @Override
    public int getCryptoBufSize() {
        return 100;
    }
}

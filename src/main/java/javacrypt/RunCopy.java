package javacrypt;

import java.io.File;
import java.security.Key;
import java.util.List;

/** Copies a file without encryption. Arguments: [ifile] [ofile] */
public class RunCopy extends RunnableBase {
    public static final String DEFAULT_IFILE = "copy_inp.dat";
    public static final String DEFAULT_OFILE = "copy_outp.dat";
    public static final int RSA_COPY_BUFSIZE = 32768;

    public int getCryptoBufSize() {
        return RSA_COPY_BUFSIZE;
    }

    @Override
    public byte[] crypt(byte[] text, Key key, javax.crypto.Cipher cipher) throws Exception {
        return text;
    }

    @Override
    protected javax.crypto.Cipher getCipher(Key key) {
        return null;
    }

    @Override
    public void run(List<String> args) throws Exception {
        long size = 0;

        File inputFile;
        File outputFile;

        if (!args.isEmpty()) {
            inputFile = new File(args.get(0));
        } else {
            inputFile = new File(DEFAULT_IFILE);
        }

        if (args.size() > 1) {
            outputFile = new File(args.get(1));
        } else {
            outputFile = new File(DEFAULT_OFILE);
        }

        size = encryptDecryptFile(null, inputFile, outputFile);
        System.out.println(Ansi.green("Copied") + " " + inputFile + " -> " + outputFile + " (" + size + " bytes)");
    }
}

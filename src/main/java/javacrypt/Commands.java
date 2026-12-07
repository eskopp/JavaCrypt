package javacrypt;

import java.io.InputStream;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.util.List;
import javacrypt.crypto.HybridCipher;
import javacrypt.files.FileProcessor;
import javacrypt.keys.PemKeys;

/** The four commands. Each one runs with the arguments after the command name and prints one result line. */
final class Commands {
    static final String PRIVATE_KEY = "priv.key";
    static final String PUBLIC_KEY = "pub.key";
    static final String ENCRYPT_INPUT = "encr_inp.dat";
    static final String ENCRYPT_OUTPUT = "encr_outp.dat";
    static final String DECRYPT_INPUT = "decrypt_inp.dat";
    static final String DECRYPT_OUTPUT = "decrypt_outp.dat";
    static final String COPY_INPUT = "copy_inp.dat";
    static final String COPY_OUTPUT = "copy_outp.dat";

    private Commands() {
    }

    private static Path path(List<String> args, int index, String defaultName) {
        return Path.of(index < args.size() ? args.get(index) : defaultName);
    }

    static void genKeys(List<String> args, boolean force) throws Exception {
        Path privateFile = path(args, 0, PRIVATE_KEY);
        Path publicFile = path(args, 1, PUBLIC_KEY);
        for (Path file : List.of(privateFile, publicFile)) {
            if (!force && Files.exists(file)) {
                throw new FileAlreadyExistsException(file.toString());
            }
        }

        KeyPair pair = PemKeys.generate();
        PemKeys.writePrivate(pair.getPrivate(), privateFile, force);
        try {
            PemKeys.writePublic(pair.getPublic(), publicFile, force);
        } catch (Exception e) {
            Files.deleteIfExists(privateFile);
            throw e;
        }

        System.out.println(Ansi.green("Generated") + " a " + PemKeys.KEY_BITS + "-bit RSA key pair.");
        System.out.println("  Private key: " + privateFile.toRealPath() + "  " + Ansi.yellow("(keep this secret)"));
        System.out.println("  Public key:  " + publicFile.toRealPath());
    }

    static void encrypt(List<String> args, boolean force) throws Exception {
        Path input = path(args, 1, ENCRYPT_INPUT);
        Path output = path(args, 2, ENCRYPT_OUTPUT);
        PublicKey key = PemKeys.readPublic(path(args, 0, PUBLIC_KEY));

        FileProcessor.process(input, output, force, (in, out) -> HybridCipher.encrypt(in, out, key));

        report("Encrypted", input, output);
    }

    static void decrypt(List<String> args, boolean force) throws Exception {
        Path input = path(args, 1, DECRYPT_INPUT);
        Path output = path(args, 2, DECRYPT_OUTPUT);
        PrivateKey key = PemKeys.readPrivate(path(args, 0, PRIVATE_KEY));

        FileProcessor.process(input, output, force, (in, out) -> HybridCipher.decrypt(in, out, key));

        report("Decrypted", input, output);
    }

    static void copy(List<String> args, boolean force) throws Exception {
        Path input = path(args, 0, COPY_INPUT);
        Path output = path(args, 1, COPY_OUTPUT);

        FileProcessor.process(input, output, force, InputStream::transferTo);

        System.out.println(Ansi.green("Copied") + " " + input + " -> " + output + " (" + Files.size(output) + " bytes)");
    }

    private static void report(String verb, Path input, Path output) throws Exception {
        System.out.println(Ansi.green(verb) + " " + input + " -> " + output
            + " (" + Files.size(input) + " bytes in, " + Files.size(output) + " bytes out)");
    }
}

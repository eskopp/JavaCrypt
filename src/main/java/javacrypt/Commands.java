package javacrypt;

import java.io.IOException;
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
import javacrypt.files.ProgressInputStream;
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

    private static final long PROGRESS_MIN_BYTES = 8L * 1024 * 1024;

    private Commands() {
    }

    // shown on stderr and only in a terminal, so redirected output stays clean
    private static boolean showsProgress(long size) {
        return Ansi.terminal && size >= PROGRESS_MIN_BYTES;
    }

    private static InputStream withProgress(String label, long size, InputStream in) {
        if (!showsProgress(size)) {
            return in;
        }
        return new ProgressInputStream(in, size, percent -> {
            System.err.print("\r" + label + " " + percent + "%");
            System.err.flush();
        });
    }

    private static void clearProgress(long size) {
        if (showsProgress(size)) {
            System.err.print("\r" + " ".repeat(30) + "\r");
            System.err.flush();
        }
    }

    private static void process(String label, Path input, Path output, boolean force, FileProcessor.StreamOperation operation)
            throws Exception {
        long size = Files.size(input);
        try {
            FileProcessor.process(input, output, force, (in, out) -> operation.apply(withProgress(label, size, in), out));
        } finally {
            clearProgress(size);
        }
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

        process("Encrypting", input, output, force, (in, out) -> HybridCipher.encrypt(in, out, key));

        report("Encrypted", input, output);
    }

    static void decrypt(List<String> args, boolean force) throws Exception {
        Path input = path(args, 1, DECRYPT_INPUT);
        Path output = path(args, 2, DECRYPT_OUTPUT);
        PrivateKey key = PemKeys.readPrivate(path(args, 0, PRIVATE_KEY));

        process("Decrypting", input, output, force, (in, out) -> HybridCipher.decrypt(in, out, key));

        report("Decrypted", input, output);
    }

    static void copy(List<String> args, boolean force) throws Exception {
        Path input = path(args, 0, COPY_INPUT);
        Path output = path(args, 1, COPY_OUTPUT);

        process("Copying", input, output, force, InputStream::transferTo);

        System.out.println(Ansi.green("Copied") + " " + input + " -> " + output + " (" + Files.size(output) + " bytes)");
    }

    private static void report(String verb, Path input, Path output) throws Exception {
        System.out.println(Ansi.green(verb) + " " + input + " -> " + output
            + " (" + Files.size(input) + " bytes in, " + Files.size(output) + " bytes out)");
    }
}

package javacrypt;

import java.nio.file.AccessDeniedException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.NoSuchFileException;
import javacrypt.crypto.HybridCipher;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Entry point: runs the command named by the first argument and returns the exit code. */
public class JavaCryptMain {
    private static final String JAR = "java -jar JavaCrypt.jar";

    @FunctionalInterface
    private interface Action {
        void run(List<String> args, boolean force) throws Exception;
    }

    private record Command(String name, String arguments, int maxArguments, String description, String defaults,
            Action action) {
    }

    private static final List<Command> COMMANDS = List.of(
        new Command("-genkeys", "[priv_keyfile] [pub_keyfile]", 2, "Generate an RSA key pair",
            Commands.PRIVATE_KEY + " " + Commands.PUBLIC_KEY, Commands::genKeys),
        new Command("-encrypt", "[pub_keyfile] [ifile] [ofile]", 3, "Encrypt a file with a public key",
            Commands.PUBLIC_KEY + " " + Commands.ENCRYPT_INPUT + " " + Commands.ENCRYPT_OUTPUT, Commands::encrypt),
        new Command("-decrypt", "[priv_keyfile] [ifile] [ofile]", 3, "Decrypt a file with a private key",
            Commands.PRIVATE_KEY + " " + Commands.DECRYPT_INPUT + " " + Commands.DECRYPT_OUTPUT, Commands::decrypt),
        new Command("-copy", "[ifile] [ofile]", 2, "Copy a file without encryption",
            Commands.COPY_INPUT + " " + Commands.COPY_OUTPUT, Commands::copy)
    );

    private static boolean isHelp(String arg) {
        return arg.equals("-h") || arg.equals("--help") || arg.equals("help");
    }

    private static String helpText() {
        int width = COMMANDS.stream().mapToInt(c -> (c.name() + " " + c.arguments()).length()).max().getAsInt();
        StringBuilder text = new StringBuilder();

        text.append(Ansi.bold("JavaCrypt")).append(" - encrypts files with AES-GCM and RSA. A demo, not a secure tool.\n\n");
        text.append(Ansi.bold("Usage:")).append("\n  ").append(JAR).append(" <command> [arguments]\n\n");

        text.append(Ansi.bold("Commands:")).append("\n");
        for (Command c : COMMANDS) {
            int padding = width - (c.name() + " " + c.arguments()).length();
            text.append("  ").append(Ansi.cyan(c.name())).append(" ").append(c.arguments())
                .append(" ".repeat(padding)).append("  ").append(c.description()).append("\n");
        }

        text.append("\n").append(Ansi.bold("Options:")).append("\n");
        text.append("  ").append(Ansi.cyan("-f, --force")).append(" ".repeat(width - "-f, --force".length()))
            .append("  Overwrite existing files, the default is to stop\n");
        text.append("  ").append(Ansi.cyan("-h, --help")).append(" ".repeat(width - "-h, --help".length()))
            .append("  Show this help\n");
        text.append("  ").append(Ansi.cyan("--version")).append(" ".repeat(width - "--version".length()))
            .append("  Show the version\n");

        text.append("\n").append(Ansi.bold("Arguments you leave out fall back to these file names:")).append("\n");
        for (Command c : COMMANDS) {
            text.append("  ").append(Ansi.cyan(String.format("%-9s", c.name()))).append(" ").append(c.defaults()).append("\n");
        }

        text.append("\n").append(Ansi.bold("Example:")).append("\n");
        text.append("  ").append(JAR).append(" -genkeys priv.key pub.key\n");
        text.append("  ").append(JAR).append(" -encrypt pub.key secret.txt secret.enc\n");
        text.append("  ").append(JAR).append(" -decrypt priv.key secret.enc secret.txt\n");

        text.append("\n").append(Ansi.bold("Exit codes:")).append(" 0 success, 1 wrong usage, 2 the command failed.");
        return text.toString();
    }

    private static String versionText() {
        String version = JavaCryptMain.class.getPackage().getImplementationVersion();
        return "JavaCrypt " + (version != null ? version : "unknown") + " (file format " + HybridCipher.FORMAT_VERSION + ")";
    }

    private static String describe(Exception e) {
        if (e instanceof NoSuchFileException missing) {
            return missing.getFile() + " does not exist";
        }
        if (e instanceof FileAlreadyExistsException existing) {
            return existing.getFile() + " already exists, use -f to overwrite it";
        }
        if (e instanceof AccessDeniedException denied) {
            return denied.getFile() + ": permission denied";
        }
        return e.getMessage() != null ? e.getMessage() : e.toString();
    }

    public static void main(String[] args) {
        int exitCode = execute(args);
        if (exitCode != 0) {
            System.exit(exitCode);
        }
    }

    /** Returns 0 on success, 1 for wrong usage and 2 if the command failed. */
    static int execute(String[] args) {
        if (args.length > 0 && isHelp(args[0])) {
            System.out.println(helpText());
            return 0;
        }

        if (args.length > 0 && args[0].equals("--version")) {
            System.out.println(versionText());
            return 0;
        }

        Command command = args.length == 0 ? null
            : COMMANDS.stream().filter(c -> c.name().equals(args[0])).findFirst().orElse(null);
        if (command == null) {
            if (args.length > 0) {
                System.err.println(Ansi.red("Error:") + " unknown command '" + args[0] + "'\n");
            }
            System.err.println(helpText());
            return 1;
        }

        List<String> commandArgs = new ArrayList<>(Arrays.asList(args).subList(1, args.length));
        boolean force = commandArgs.removeIf(arg -> arg.equals("-f") || arg.equals("--force"));
        if (commandArgs.size() > command.maxArguments()) {
            System.err.println(Ansi.red("Error:") + " " + command.name() + " takes at most " + command.maxArguments()
                + " arguments: " + command.name() + " " + command.arguments());
            return 1;
        }

        try {
            command.action().run(commandArgs, force);
        } catch (Exception e) {
            System.err.println(Ansi.red("Error:") + " " + describe(e));
            return 2;
        }

        return 0;
    }
}

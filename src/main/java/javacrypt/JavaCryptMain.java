package javacrypt;

import java.util.Arrays;
import java.util.List;

/** Entry point: maps the command-line switch to a command and returns the exit code. */
public class JavaCryptMain {
    private static final String JAR = "java -jar JavaCrypt.jar";

    private record Command(String name, String arguments, String description, String className, String defaults) {
    }

    private static final List<Command> COMMANDS = List.of(
        new Command("-genkeys", "[priv_keyfile] [pub_keyfile]", "Generate an RSA key pair",
            "javacrypt.RunGenKeys", RunGenKeys.DEFAULT_FILE_PRIV + " " + RunGenKeys.DEFAULT_FILE_PUB),
        new Command("-encrypt", "[pub_keyfile] [ifile] [ofile]", "Encrypt a file with a public key",
            "javacrypt.RunEncrypt",
            RunEncrypt.DEFAULT_KEY_FILE + " " + RunEncrypt.DEFAULT_IFILE + " " + RunEncrypt.DEFAULT_OFILE),
        new Command("-decrypt", "[priv_keyfile] [ifile] [ofile]", "Decrypt a file with a private key",
            "javacrypt.RunDecrypt",
            RunDecrypt.DEFAULT_KEY_FILE + " " + RunDecrypt.DEFAULT_IFILE + " " + RunDecrypt.DEFAULT_OFILE),
        new Command("-copy", "[ifile] [ofile]", "Copy a file without encryption",
            "javacrypt.RunCopy", RunCopy.DEFAULT_IFILE + " " + RunCopy.DEFAULT_OFILE)
    );

    private static boolean isHelp(String arg) {
        return arg.equals("-h") || arg.equals("--help") || arg.equals("help");
    }

    private static String helpText() {
        int width = COMMANDS.stream().mapToInt(c -> (c.name() + " " + c.arguments()).length()).max().getAsInt();
        String row = "  %-" + width + "s  %s%n";
        StringBuilder text = new StringBuilder();

        text.append("JavaCrypt - encrypts files with RSA. A demo, not a secure tool.\n\n");
        text.append("Usage:\n  ").append(JAR).append(" <command> [arguments]\n\n");

        text.append("Commands:\n");
        for (Command c : COMMANDS) {
            text.append(String.format(row, c.name() + " " + c.arguments(), c.description()));
        }
        text.append(String.format(row, "-h, --help", "Show this help"));

        text.append("\nArguments you leave out fall back to these file names:\n");
        for (Command c : COMMANDS) {
            text.append(String.format("  %-9s %s%n", c.name(), c.defaults()));
        }

        text.append("\nExample:\n");
        text.append("  ").append(JAR).append(" -genkeys priv.key pub.key\n");
        text.append("  ").append(JAR).append(" -encrypt pub.key secret.txt secret.enc\n");
        text.append("  ").append(JAR).append(" -decrypt priv.key secret.enc secret.txt\n");

        text.append("\nExit codes: 0 success, 1 wrong usage, 2 the command failed.");
        return text.toString();
    }

    public static void main(String[] args) throws Exception {
        int exitCode = execute(args);
        if (exitCode != 0) {
            System.exit(exitCode);
        }
    }

    /** Returns 0 on success, 1 for wrong usage and 2 if the command failed. */
    static int execute(String[] args) throws Exception {
        if (args.length > 0 && isHelp(args[0])) {
            System.out.println(helpText());
            return 0;
        }

        RunnableKeyValueFactory factory = new RunnableKeyValueFactory(
            COMMANDS.stream().map(c -> new String[]{c.name(), c.className()}).toArray(String[][]::new));

        if (args.length == 0 || !factory.containsKey(args[0])) {
            if (args.length > 0) {
                System.err.println("Error: unknown command '" + args[0] + "'\n");
            }
            System.err.println(helpText());
            return 1;
        }

        List<String> commandArgs = Arrays.asList(args).subList(1, args.length);
        RunnableInterface command = factory.getInstanceFromKey(args[0]);

        try {
            command.run(commandArgs);
        } catch (Exception e) {
            System.err.println("Error: " + (e.getMessage() != null ? e.getMessage() : e));
            return 2;
        }

        return 0;
    }
}

package javacrypt;

import java.util.Arrays;
import java.util.List;

/** Entry point: maps the command-line switch to a command and returns the exit code. */
public class JavaCryptMain {
    private static final String PROG_NAME = "JavaCrypt";
    private static final List<String[]> MY_ARRAY = Arrays.asList(
        new String[]{"-genkeys", "javacrypt.RunGenKeys"},
        new String[]{"-encrypt", "javacrypt.RunEncrypt"},
        new String[]{"-decrypt", "javacrypt.RunDecrypt"},
        new String[]{"-copy", "javacrypt.RunCopy"}
    );

    private static void usage() {
        String[] msg = {
            "Program '" + PROG_NAME + "'",
            "Usage:",
            "\t" + PROG_NAME + " " + MY_ARRAY.get(0)[0] + " [priv_keyfile] [pub_keyfile]",
            "\t" + PROG_NAME + " " + MY_ARRAY.get(1)[0] + " [pub_keyfile] [ifile] [ofile] ",
            "\t" + PROG_NAME + " " + MY_ARRAY.get(2)[0] + " [privkeyfile] [ifile] [ofile] ",
            "\t" + PROG_NAME + " " + MY_ARRAY.get(3)[0] + " [ifile] [ofile] ",
            ""
        };

        Arrays.stream(msg).forEach(System.err::println);
    }

    public static void main(String[] args) throws Exception {
        int exitCode = execute(args);
        if (exitCode != 0) {
            System.exit(exitCode);
        }
    }

    /** Returns 0 on success, 1 for wrong usage and 2 if the command failed. */
    static int execute(String[] args) throws Exception {
        RunnableKeyValueFactory runnableKeyValueFactory = new RunnableKeyValueFactory(MY_ARRAY.toArray(new String[0][]));

        if (args.length == 0 || !runnableKeyValueFactory.containsKey(args[0])) {
            usage();
            return 1;
        }

        String cmdKey = args[0];

        List<String> optArgList = Arrays.asList(args).subList(1, args.length);

        RunnableInterface myRun = runnableKeyValueFactory.getInstanceFromKey(cmdKey);

        try {
            myRun.run(optArgList);
        } catch (Exception e) {
            System.err.println("Error: " + (e.getMessage() != null ? e.getMessage() : e));
            return 2;
        }

        System.out.println("End of the program.");
        return 0;
    }
}

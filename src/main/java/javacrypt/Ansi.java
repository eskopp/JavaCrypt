package javacrypt;

import java.io.Console;
import java.util.Map;

/** Colours for terminal output. Plain text when output is redirected or the terminal cannot show colours. */
final class Ansi {
    private static final String RESET = "\u001b[0m";

    static boolean terminal = isTerminal();
    static boolean enabled = shouldColor(terminal, System.getProperty("os.name", ""), System.getenv());

    private Ansi() {
    }

    static boolean shouldColor(boolean terminal, String osName, Map<String, String> env) {
        if (!terminal || env.containsKey("NO_COLOR") || "dumb".equals(env.get("TERM"))) {
            return false;
        }
        if (osName.startsWith("Windows")) {
            return env.containsKey("WT_SESSION") || env.containsKey("ANSICON") || "ON".equals(env.get("ConEmuANSI"));
        }
        return true;
    }

    // Java 22 returns a console even when output is piped, so ask it directly where possible
    private static boolean isTerminal() {
        Console console = System.console();
        if (console == null) {
            return false;
        }
        try {
            return (boolean) Console.class.getMethod("isTerminal").invoke(console);
        } catch (ReflectiveOperationException e) {
            return true;
        }
    }

    static String bold(String text) {
        return style("1", text);
    }

    static String green(String text) {
        return style("32", text);
    }

    static String red(String text) {
        return style("1;31", text);
    }

    static String yellow(String text) {
        return style("33", text);
    }

    static String cyan(String text) {
        return style("36", text);
    }

    private static String style(String code, String text) {
        return enabled ? "\u001b[" + code + "m" + text + RESET : text;
    }
}

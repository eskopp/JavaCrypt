package javacrypt;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class AnsiTest {

    private final boolean originalEnabled = Ansi.enabled;

    @AfterEach
    void restore() {
        Ansi.enabled = originalEnabled;
    }

    @Test
    void textStaysPlainWhenDisabled() {
        Ansi.enabled = false;

        assertEquals("Error:", Ansi.red("Error:"));
    }

    @Test
    void textIsWrappedInCodesWhenEnabled() {
        Ansi.enabled = true;

        assertEquals("\u001b[32mdone\u001b[0m", Ansi.green("done"));
        assertEquals("\u001b[1;31mError:\u001b[0m", Ansi.red("Error:"));
    }

    @Test
    void helpKeepsItsColumnsWhenColoured() throws Exception {
        Ansi.enabled = true;
        PrintStream original = System.out;
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        System.setOut(new PrintStream(out, true, StandardCharsets.UTF_8));
        try {
            JavaCryptMain.execute(new String[]{"-h"});
        } finally {
            System.setOut(original);
        }

        String plain = out.toString(StandardCharsets.UTF_8).replaceAll("\u001b\\[[0-9;]*m", "");
        assertTrue(plain.contains("-genkeys [priv_keyfile] [pub_keyfile]    Generate an RSA key pair"));
        assertTrue(plain.contains("-copy [ifile] [ofile]                    Copy a file without encryption"));
    }

    @Test
    void noColourWithoutTerminal() {
        assertFalse(Ansi.shouldColor(false, "Linux", Map.of("TERM", "xterm")));
    }

    @Test
    void noColourWhenNoColorIsSet() {
        assertFalse(Ansi.shouldColor(true, "Linux", Map.of("NO_COLOR", "1", "TERM", "xterm")));
    }

    @Test
    void noColourOnDumbTerminal() {
        assertFalse(Ansi.shouldColor(true, "Linux", Map.of("TERM", "dumb")));
    }

    @Test
    void colourOnUnixTerminal() {
        assertTrue(Ansi.shouldColor(true, "Linux", Map.of("TERM", "xterm-256color")));
        assertTrue(Ansi.shouldColor(true, "Mac OS X", Map.of()));
    }

    @Test
    void windowsNeedsATerminalThatSupportsColours() {
        assertFalse(Ansi.shouldColor(true, "Windows 11", Map.of()));
        assertTrue(Ansi.shouldColor(true, "Windows 11", Map.of("WT_SESSION", "abc")));
    }
}

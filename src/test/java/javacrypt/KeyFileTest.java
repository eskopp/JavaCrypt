package javacrypt;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.Serializable;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class KeyFileTest {

    static class Trap implements Serializable {
        private static final long serialVersionUID = 1L;
        static boolean triggered;

        private void readObject(ObjectInputStream in) {
            triggered = true;
        }
    }

    @TempDir
    Path dir;

    private Path serialize(Object object) throws IOException {
        Path file = dir.resolve("foreign.key");
        try (ObjectOutputStream out = new ObjectOutputStream(Files.newOutputStream(file))) {
            out.writeObject(object);
        }
        return file;
    }

    private void assertRejected(Object object) throws IOException {
        Path file = serialize(object);

        IOException e = assertThrows(IOException.class, () -> new RunEncrypt().run(
            Arrays.asList(file.toString(), file.toString(), dir.resolve("out.dat").toString())));

        assertTrue(e.getMessage().contains("is not a JavaCrypt key file"));
    }

    @Test
    void foreignObjectIsRejectedBeforeItRuns() throws Exception {
        Trap.triggered = false;

        assertRejected(new Trap());

        assertFalse(Trap.triggered);
    }

    @Test
    void ordinaryJavaObjectIsRejected() throws Exception {
        assertRejected(new ArrayList<>(List.of("not", "a", "key")));
    }

    @Test
    void generatedKeysStillLoad() throws Exception {
        Path priv = dir.resolve("priv.key");
        Path pub = dir.resolve("pub.key");
        new RunGenKeys().run(Arrays.asList(priv.toString(), pub.toString()));

        assertTrue(new RunEncrypt().readKey(pub.toFile(), PublicKey.class) != null);
        assertTrue(new RunDecrypt().readKey(priv.toFile(), PrivateKey.class) != null);
    }
}

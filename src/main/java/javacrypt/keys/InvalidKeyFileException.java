package javacrypt.keys;

import java.io.IOException;

/** A key file cannot be read as the key that was asked for. */
public class InvalidKeyFileException extends IOException {
    private static final long serialVersionUID = 1L;

    public InvalidKeyFileException(String message) {
        super(message);
    }

    public InvalidKeyFileException(String message, Throwable cause) {
        super(message, cause);
    }
}

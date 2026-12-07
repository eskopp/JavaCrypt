package javacrypt.crypto;

import java.io.IOException;

/** The input is not a valid encrypted JavaCrypt file, or it does not match the key. */
public class InvalidFileException extends IOException {
    private static final long serialVersionUID = 1L;

    public InvalidFileException(String message) {
        super(message);
    }

    public InvalidFileException(String message, Throwable cause) {
        super(message, cause);
    }
}

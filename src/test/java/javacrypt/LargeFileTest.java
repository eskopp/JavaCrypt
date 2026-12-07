package javacrypt;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.InputStream;
import java.io.OutputStream;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

class LargeFileTest {

    private static final long THREE_GIB = 3L * 1024 * 1024 * 1024;

    private static InputStream zeros(long length) {
        return new InputStream() {
            private long remaining = length;

            @Override
            public int read() {
                return remaining-- > 0 ? 0 : -1;
            }

            @Override
            public int read(byte[] buffer, int offset, int count) {
                if (remaining <= 0) {
                    return -1;
                }
                int read = (int) Math.min(count, remaining);
                Arrays.fill(buffer, offset, offset + read, (byte) 0);
                remaining -= read;
                return read;
            }
        };
    }

    @Test
    void countsMoreThanTwoGibWithoutOverflow() throws Exception {
        long counted = new RunCopy().transfer(zeros(THREE_GIB), OutputStream.nullOutputStream(), null, null);

        assertEquals(THREE_GIB, counted);
    }
}

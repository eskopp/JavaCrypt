package javacrypt.files;

import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.function.IntConsumer;

/** Reports the share of the input that has been read, as a whole percent, each time it grows. */
public final class ProgressInputStream extends FilterInputStream {
    private final long total;
    private final IntConsumer onPercent;
    private long read;
    private int lastPercent = -1;

    public ProgressInputStream(InputStream in, long total, IntConsumer onPercent) {
        super(in);
        this.total = total;
        this.onPercent = onPercent;
    }

    @Override
    public int read() throws IOException {
        int value = super.read();
        update(value < 0 ? 0 : 1);
        return value;
    }

    @Override
    public int read(byte[] buffer, int offset, int length) throws IOException {
        int count = super.read(buffer, offset, length);
        update(Math.max(count, 0));
        return count;
    }

    private void update(int count) {
        if (total <= 0 || count == 0) {
            return;
        }
        read += count;
        int percent = (int) Math.min(100, read * 100 / total);
        if (percent > lastPercent) {
            lastPercent = percent;
            onPercent.accept(percent);
        }
    }
}

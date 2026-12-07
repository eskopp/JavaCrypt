package javacrypt.files;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class ProgressInputStreamTest {

    @Test
    void reportsGrowingPercentsUpToHundredOnce() throws Exception {
        List<Integer> percents = new ArrayList<>();
        ProgressInputStream in = new ProgressInputStream(new ByteArrayInputStream(new byte[1000]), 1000, percents::add);

        in.readAllBytes();

        assertEquals(100, percents.get(percents.size() - 1));
        assertEquals(1, percents.stream().filter(p -> p == 100).count());
        for (int i = 1; i < percents.size(); i++) {
            assertTrue(percents.get(i) > percents.get(i - 1));
        }
    }

    @Test
    void readsOneByteAtATime() throws Exception {
        List<Integer> percents = new ArrayList<>();
        ProgressInputStream in = new ProgressInputStream(new ByteArrayInputStream(new byte[4]), 4, percents::add);

        while (in.read() >= 0) {
            // read everything
        }

        assertEquals(List.of(25, 50, 75, 100), percents);
    }

    @Test
    void passesTheDataThrough() throws Exception {
        byte[] data = {1, 2, 3, 4, 5};
        ProgressInputStream in = new ProgressInputStream(new ByteArrayInputStream(data), data.length, p -> { });

        assertEquals(List.of((byte) 1, (byte) 2, (byte) 3, (byte) 4, (byte) 5), toList(in.readAllBytes()));
    }

    @Test
    void reportsNothingWithoutAKnownSize() throws Exception {
        List<Integer> percents = new ArrayList<>();
        ProgressInputStream in = new ProgressInputStream(new ByteArrayInputStream(new byte[10]), 0, percents::add);

        in.readAllBytes();

        assertEquals(List.of(), percents);
    }

    @Test
    void neverReportsMoreThanHundredPercent() throws Exception {
        List<Integer> percents = new ArrayList<>();
        ProgressInputStream in = new ProgressInputStream(new ByteArrayInputStream(new byte[200]), 100, percents::add);

        in.readAllBytes();

        assertEquals(100, percents.get(percents.size() - 1));
    }

    private static List<Byte> toList(byte[] data) {
        List<Byte> list = new ArrayList<>();
        for (byte b : data) {
            list.add(b);
        }
        return list;
    }
}

package br.com.francoscorporation.loteria.engine;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

final class TestFixtures {
    static final Lottery TOY = new Lottery("toy", "Fixture", 1, 6, 2, 3);
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private TestFixtures() {}

    static DrawRecord record(int index, int... drawn) {
        String date = LocalDate.of(2020, 1, 1).plusDays(index - 1).format(DATE);
        return new DrawRecord(index, date, drawn);
    }

    static List<DrawRecord> fixture(int length) {
        List<DrawRecord> records = new ArrayList<>();
        for (int offset = 0; offset < length; offset++) {
            int first = offset % TOY.getPopulation() + TOY.getMinNumber();
            int second = (offset * 2 + 1) % TOY.getPopulation() + TOY.getMinNumber();
            int fallback = first == TOY.getMaxNumber() ? first - 1 : first + 1;
            records.add(record(offset + 1,
                    first == second ? new int[]{first, fallback} : new int[]{first, second}));
        }
        return records;
    }
}

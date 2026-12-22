package br.com.francoscorporation.loteria.engine;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public final class Lotteries {
    private static final List<Lottery> ALL = Collections.unmodifiableList(Arrays.asList(
            new Lottery("megasena", "Mega-Sena", 1, 60, 6, 6),
            new Lottery("lotofacil", "Lotofácil", 1, 25, 15, 15),
            new Lottery("lotomania", "Lotomania", 0, 99, 20, 50),
            new Lottery("diadesorte", "Dia de Sorte", 1, 31, 7, 7)
    ));

    private Lotteries() {}

    public static List<Lottery> all() { return ALL; }

    public static Lottery get(String id) {
        for (Lottery lottery : ALL) {
            if (lottery.getId().equals(id)) return lottery;
        }
        throw new IllegalArgumentException("Loteria desconhecida: " + id + ".");
    }
}

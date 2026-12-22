package br.com.francoscorporation.loteria.engine;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.Set;

/** Sorteia jogos sem repetição interna usando as estatísticas como pesos. */
public final class GameGenerator {
    private GameGenerator() {}

    public static List<int[]> generate(double[] weights, Lottery lottery, int count, Random random) {
        Objects.requireNonNull(lottery, "lottery");
        Objects.requireNonNull(random, "random");
        if (weights == null || weights.length != lottery.getPopulation() || count < 1) {
            throw new IllegalArgumentException("Pesos ou quantidade de jogos inválidos.");
        }
        double[] source = weights.clone();
        double total = 0;
        for (double weight : source) {
            if (!Double.isFinite(weight) || weight < 0) {
                throw new IllegalArgumentException("Os pesos devem ser finitos e não negativos.");
            }
            total += weight;
        }
        if (!(total > 0)) throw new IllegalArgumentException("Ao menos um peso deve ser positivo.");

        List<int[]> games = new ArrayList<>(count);
        Set<String> uniqueGames = new HashSet<>();
        int attempts = 0;
        while (games.size() < count) {
            if (++attempts > count * 100) {
                throw new IllegalStateException("Não há combinações suficientes para jogos diferentes.");
            }
            int[] game = drawGame(source, lottery, random);
            if (uniqueGames.add(Arrays.toString(game))) games.add(game);
        }
        return games;
    }

    private static int[] drawGame(double[] source, Lottery lottery, Random random) {
        double[] remaining = source.clone();
        boolean[] used = new boolean[remaining.length];
        int[] game = new int[lottery.getReferenceSize()];
        for (int slot = 0; slot < game.length; slot++) {
            double total = 0;
            for (double weight : remaining) total += weight;
            int selected = selectIndex(remaining, total, random, used);
            game[slot] = lottery.getMinNumber() + selected;
            used[selected] = true;
            remaining[selected] = 0;
        }
        Arrays.sort(game);
        return game;
    }

    private static int selectIndex(double[] remaining, double total, Random random, boolean[] used) {
        if (!(total > 0)) {
            int selected = random.nextInt(remaining.length);
            while (used[selected]) selected = (selected + 1) % remaining.length;
            return selected;
        }
        double target = random.nextDouble() * total;
        double cumulative = 0;
        int fallback = -1;
        for (int index = 0; index < remaining.length; index++) {
            if (remaining[index] > 0) fallback = index;
            cumulative += remaining[index];
            if (target < cumulative && remaining[index] > 0) return index;
        }
        if (fallback < 0) throw new IllegalStateException("Não há dezenas disponíveis.");
        return fallback;
    }
}

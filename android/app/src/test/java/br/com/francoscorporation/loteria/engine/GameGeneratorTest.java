package br.com.francoscorporation.loteria.engine;

import org.junit.Test;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

public class GameGeneratorTest {
    @Test
    public void geraTresJogosOrdenadosSemDezenasRepetidas() {
        double[] weights = new double[60];
        Arrays.fill(weights, 1.0);

        List<int[]> games = GameGenerator.generate(weights,
                Lotteries.get("megasena"), 3, new Random(1234));

        assertEquals(3, games.size());
        Set<String> differentGames = new HashSet<>();
        for (int[] game : games) {
            assertEquals(6, game.length);
            Set<Integer> numbers = new HashSet<>();
            for (int index = 0; index < game.length; index++) {
                assertTrue(game[index] >= 1 && game[index] <= 60);
                if (index > 0) assertTrue(game[index] > game[index - 1]);
                numbers.add(game[index]);
            }
            assertEquals(6, numbers.size());
            differentGames.add(Arrays.toString(game));
        }
        assertEquals(3, differentGames.size());
    }

    @Test
    public void novasChamadasProduzemOutrosJogos() {
        double[] weights = new double[60];
        Arrays.fill(weights, 1.0);
        Random random = new Random(99);
        Lottery lottery = Lotteries.get("megasena");

        List<int[]> first = GameGenerator.generate(weights, lottery, 3, random);
        List<int[]> second = GameGenerator.generate(weights, lottery, 3, random);

        assertFalse(signature(first).equals(signature(second)));
    }

    @Test
    public void dezenasComMaiorPesoAparecemMaisVezes() {
        double[] weights = {20, 15, 10, 1, 1, 1};
        Random random = new Random(4321);
        int hottest = 0;
        int coldest = 0;

        for (int round = 0; round < 2000; round++) {
            int[] game = GameGenerator.generate(weights, TestFixtures.TOY, 1, random).get(0);
            for (int number : game) {
                if (number == 1) hottest++;
                if (number == 6) coldest++;
            }
        }

        assertTrue(hottest > coldest * 2);
    }

    @Test
    public void completaJogoSemRepeticaoQuandoPesosPositivosAcabam() {
        double[] weights = {1, 0, 0, 0, 0, 0};
        Random random = new Random(2026);

        for (int round = 0; round < 50; round++) {
            int[] game = GameGenerator.generate(weights, TestFixtures.TOY, 1, random).get(0);
            Set<Integer> unique = new HashSet<>();
            for (int number : game) unique.add(number);
            assertEquals(3, unique.size());
        }
    }

    @Test
    public void pesosInvalidosSaoRecusados() {
        assertThrows(IllegalArgumentException.class, () -> GameGenerator.generate(
                new double[]{1, 2}, TestFixtures.TOY, 3, new Random(1)));
        assertThrows(IllegalArgumentException.class, () -> GameGenerator.generate(
                new double[]{1, 2, 3, 4, 5, Double.NaN}, TestFixtures.TOY, 3, new Random(1)));
        assertThrows(IllegalArgumentException.class, () -> GameGenerator.generate(
                new double[]{1, 2, 3, 4, 5, -1}, TestFixtures.TOY, 3, new Random(1)));
        assertThrows(IllegalArgumentException.class, () -> GameGenerator.generate(
                new double[6], TestFixtures.TOY, 3, new Random(1)));
    }

    private static String signature(List<int[]> games) {
        StringBuilder result = new StringBuilder();
        for (int[] game : games) result.append(Arrays.toString(game));
        return result.toString();
    }
}

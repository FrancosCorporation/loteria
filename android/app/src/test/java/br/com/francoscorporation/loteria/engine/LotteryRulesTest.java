package br.com.francoscorporation.loteria.engine;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class LotteryRulesTest {
    @Test
    public void quatroModalidadesTemAsMesmasRegrasDoMotorJs() {
        assertLottery("megasena", 1, 60, 6, 6);
        assertLottery("lotofacil", 1, 25, 15, 15);
        assertLottery("lotomania", 0, 99, 20, 50);
        assertLottery("diadesorte", 1, 31, 7, 7);
        assertEquals(4, Lotteries.all().size());
    }

    private static void assertLottery(String id, int min, int max, int draw, int reference) {
        Lottery lottery = Lotteries.get(id);
        assertEquals(min, lottery.getMinNumber());
        assertEquals(max, lottery.getMaxNumber());
        assertEquals(draw, lottery.getDrawSize());
        assertEquals(reference, lottery.getReferenceSize());
        assertEquals(max - min + 1, lottery.getPopulation());
        assertEquals("historicos/" + id + ".txt", lottery.getAssetPath());
    }
}

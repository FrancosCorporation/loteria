package br.com.francoscorporation.loteria.engine;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.Collection;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/** Paridade com os relatórios JS de estrategias-run-a, usando os assets reais. */
@RunWith(Parameterized.class)
public class AssetParityTest {
    private static final double TOLERANCE = 1e-12;

    @Parameterized.Parameters(name = "{0}")
    public static Collection<Object[]> expectations() {
        return Arrays.asList(new Object[][]{
                {"megasena", 2945, "decaimento_200", 0.631578947368421,
                        0.6689303904923599, 0.568760611205433, 0.6,
                        new int[]{10, 11, 34, 38, 46, 56}},
                {"lotofacil", 3629, "markov", 9.107438016528926,
                        9.03168044077135, 9.044077134986226, 9.0,
                        new int[]{1, 2, 3, 4, 9, 10, 11, 12, 13, 14, 18, 20, 21, 24, 25}},
                {"lotomania", 2855, "pares_anterior", 10.134851138353765,
                        9.90367775831874, 9.93169877408056, 10.0,
                        new int[]{3, 4, 5, 6, 8, 11, 13, 17, 19, 24, 26, 28, 29, 30, 31,
                                38, 41, 42, 43, 44, 45, 47, 48, 49, 50, 51, 53, 54, 61,
                                62, 64, 65, 66, 67, 68, 73, 74, 76, 78, 82, 83, 85, 86,
                                87, 90, 91, 92, 93, 95, 99}},
                {"diadesorte", 1140, "frequencia_historica", 1.644736842105263,
                        1.6271929824561404, 1.5043859649122806, 1.5806451612903225,
                        new int[]{4, 7, 10, 11, 17, 20, 24}}
        });
    }

    private final String id;
    private final int contests;
    private final String champion;
    private final double validationMean;
    private final double testMean;
    private final double uniformMean;
    private final double theoreticalMean;
    private final int[] combination;

    public AssetParityTest(String id, int contests, String champion, double validationMean,
                           double testMean, double uniformMean, double theoreticalMean,
                           int[] combination) {
        this.id = id;
        this.contests = contests;
        this.champion = champion;
        this.validationMean = validationMean;
        this.testMean = testMean;
        this.uniformMean = uniformMean;
        this.theoreticalMean = theoreticalMean;
        this.combination = combination;
    }

    @Test
    public void motorJavaReproduzCampeaoMediasECombinacaoDoJs() throws Exception {
        Lottery lottery = Lotteries.get(id);
        Path path = Paths.get("src/main/assets/historicos", id + ".txt");
        HistoryParser.ParsedHistory history;
        try (InputStreamReader reader = new InputStreamReader(
                Files.newInputStream(path), StandardCharsets.UTF_8)) {
            history = HistoryParser.parse(reader, lottery);
        }
        assertEquals(contests, history.getRecords().size());
        assertEquals(0, history.getInvalidLines());
        assertEquals(0, history.getDuplicates());

        AnalysisReport report = PredictionEngine.evaluate(history.getRecords(), lottery);
        assertTrue(report.isConcluded());
        assertEquals(champion, report.getSelectedId());
        assertEquals(validationMean, report.getSelectedValidation().getMediaAcertos(), TOLERANCE);
        assertEquals(testMean, report.getSelectedTest().getMediaAcertos(), TOLERANCE);
        assertEquals(uniformMean, report.getUniformTest().getMediaAcertos(), TOLERANCE);
        assertEquals(theoreticalMean, report.getMediaTeoricaUniforme(), TOLERANCE);
        assertEquals(testMean - uniformMean, report.getComparacaoAcertos().getMedia(), TOLERANCE);
        assertArrayEquals(combination, report.getCombinacaoSeguinte());

        int distributionTotal = 0;
        int weightedHits = 0;
        int[] distribution = report.getSelectedTest().getDistribuicaoAcertos();
        for (int hits = 0; hits < distribution.length; hits++) {
            distributionTotal += distribution[hits];
            weightedHits += hits * distribution[hits];
        }
        assertEquals(report.getTeste().getConcursos(), distributionTotal);
        assertEquals(testMean, (double) weightedHits / distributionTotal, TOLERANCE);
    }
}

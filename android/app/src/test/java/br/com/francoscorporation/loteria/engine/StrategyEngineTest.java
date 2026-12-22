package br.com.francoscorporation.loteria.engine;

import org.junit.Test;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CancellationException;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

public class StrategyEngineTest {
    @Test
    public void dezesseisEstrategiasSaoValidasEDeterministicas() {
        List<String> expected = Arrays.asList("uniforme", "frequencia_historica",
                "frequencia_20", "frequencia_50", "frequencia_100", "frequencia_200",
                "frequencia_500", "decaimento_50", "decaimento_200", "frio_historico",
                "atraso", "repetir_anterior", "markov", "pares_anterior",
                "coocorrencia_gulosa", "ensemble");
        assertEquals(expected, Strategies.ids());
        for (String id : expected) {
            StrategyModel model = Strategies.create(TestFixtures.TOY, id);
            for (DrawRecord record : TestFixtures.fixture(12)) model.observe(record);
            Prediction first = model.predict();
            Prediction second = model.predict();
            assertArrayEquals(id, first.getDezenas(), second.getDezenas());
            assertEquals(id, TestFixtures.TOY.getReferenceSize(), first.getDezenas().length);
            Set<Integer> unique = new HashSet<>();
            int previous = Integer.MIN_VALUE;
            for (int number : first.getDezenas()) {
                assertTrue(number >= 1 && number <= 6);
                assertTrue(number >= previous);
                previous = number;
                unique.add(number);
            }
            assertEquals(3, unique.size());
            if (first.getProbabilidades() != null) {
                assertEquals(6, first.getProbabilidades().length);
                assertTrue(Double.isFinite(PredictionEngine.brierScore(
                        first.getProbabilidades(), new int[]{1, 2}, TestFixtures.TOY)));
            }
        }
    }

    @Test
    public void uniformeEFrequenciaAprendemSomenteComObservacoes() {
        StrategyModel uniform = Strategies.create(TestFixtures.TOY, "uniforme");
        assertArrayEquals(new int[]{1, 2, 3}, uniform.predict().getDezenas());
        uniform.observe(TestFixtures.record(1, 5, 6));
        assertArrayEquals(new int[]{1, 2, 3}, uniform.predict().getDezenas());

        StrategyModel frequency = Strategies.create(TestFixtures.TOY, "frequencia_historica");
        for (int index = 1; index <= 10; index++) {
            frequency.observe(TestFixtures.record(index, 4, 5));
        }
        Set<Integer> game = new HashSet<>();
        for (int number : frequency.predict().getDezenas()) game.add(number);
        assertTrue(game.contains(4));
        assertTrue(game.contains(5));
    }

    @Test
    public void walkForwardNaoUsaConcursosPosteriores() {
        List<DrawRecord> completeRecords = TestFixtures.fixture(30);
        List<Evaluation> complete = PredictionEngine.runWalkForward(completeRecords,
                TestFixtures.TOY, 10, 20, Strategies.ids());
        List<Evaluation> truncated = PredictionEngine.runWalkForward(
                completeRecords.subList(0, 20), TestFixtures.TOY, 10, 20, Strategies.ids());
        assertEquals(16, complete.size());
        for (int index = 0; index < complete.size(); index++) {
            Evaluation left = complete.get(index);
            Evaluation right = truncated.get(index);
            assertEquals(left.getId(), right.getId());
            assertEquals(left.getHits(), right.getHits());
            assertEquals(left.getBrierScores(), right.getBrierScores());
            assertEquals(10, left.getHits().size());
            assertEquals(10, left.getGames().size());
            for (int game = 0; game < left.getGames().size(); game++) {
                assertArrayEquals(left.getGames().get(game), right.getGames().get(game));
            }
            for (int hits : left.getHits()) assertTrue(hits >= 0 && hits <= 2);
        }
    }

    @Test
    public void selecaoUsaAcertosBrierNoDesempateEOrdemPorFim() {
        Evaluation uniform = new Evaluation("uniforme",
                Arrays.asList(1, 1), Arrays.asList(0.4, 0.4));
        Evaluation historical = new Evaluation("frequencia_historica",
                Arrays.asList(2, 0), Arrays.asList(0.3, 0.3));
        Evaluation recent = new Evaluation("frequencia_20",
                Arrays.asList(0, 2), Arrays.asList(0.2, 0.2));
        assertEquals("frequencia_20", PredictionEngine.selectChampion(
                Arrays.asList(uniform, historical, recent)));
        recent = new Evaluation("frequencia_20", Arrays.asList(2, 1), Arrays.asList(0.2, 0.2));
        assertEquals("frequencia_20", PredictionEngine.selectChampion(
                Arrays.asList(uniform, historical, recent)));
        historical = new Evaluation("frequencia_historica",
                Arrays.asList(3, 1), Arrays.asList(0.3, 0.3));
        assertEquals("frequencia_historica", PredictionEngine.selectChampion(
                Arrays.asList(uniform, historical, recent)));
    }

    @Test
    public void avaliacaoDivide60_20_20ETestaSomenteCampeaoEUniforme() {
        AnalysisReport report = PredictionEngine.evaluate(TestFixtures.fixture(120), TestFixtures.TOY);
        assertTrue(report.isConcluded());
        assertEquals(72, report.getTreino().getConcursos());
        assertEquals(24, report.getValidacao().getConcursos());
        assertEquals(24, report.getTeste().getConcursos());
        assertEquals(16, report.getValidacaoModelos().size());
        assertNotNull(Strategies.get(report.getSelectedId()));
        assertTrue(report.getTesteModelos().size() <= 2);
        assertNotNull(report.getSelectedTest());
        assertNotNull(report.getUniformTest());
        assertEquals(24, report.getSelectedTest().getConcursos());
        assertEquals(3, report.getCombinacaoSeguinte().length);
        assertEquals(1.0, report.getMediaTeoricaUniforme(), 0);
        assertTrue(Double.isFinite(report.getComparacaoAcertos().getMedia()));
        for (AnalysisReport.ModelSummary row : report.getValidacaoModelos()) {
            assertTrue(report.getSelectedValidation().getMediaAcertos()
                    >= row.getMediaAcertos() - 1e-12);
        }
    }

    @Test
    public void avaliacaoRespeitaCancelamentoCooperativo() {
        Thread.currentThread().interrupt();
        try {
            assertThrows(CancellationException.class, () -> PredictionEngine.evaluate(
                    TestFixtures.fixture(120), TestFixtures.TOY));
        } finally {
            assertTrue(Thread.interrupted());
        }
    }

    @Test
    public void historicoCurtoEParametrosInvalidosSaoRecusados() {
        AnalysisReport report = PredictionEngine.evaluate(TestFixtures.fixture(99), TestFixtures.TOY);
        assertEquals("dados_insuficientes", report.getStatus());
        assertEquals(100, report.getMinimoConcursos());
        assertEquals(99, report.getConcursosDisponiveis());
        assertThrows(IllegalArgumentException.class, () -> PredictionEngine.runWalkForward(
                TestFixtures.fixture(10), TestFixtures.TOY, 9, 9, Strategies.ids()));
        assertThrows(IllegalArgumentException.class,
                () -> Strategies.create(TestFixtures.TOY, "inexistente"));
    }
}

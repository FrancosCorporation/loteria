package br.com.francoscorporation.loteria;

import org.json.JSONException;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.Locale;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
public class ConfirmationFormatterTest {
    private static final Locale PORTUGUESE = new Locale("pt", "BR");

    @Test
    public void semConcursosNovosNaoExigeMetricasInexistentes() throws Exception {
        JSONObject confirmation = new JSONObject()
                .put("modelo", "decaimento_200")
                .put("status", "sem_novos_concursos");

        ConfirmationFormatter.Content content = ConfirmationFormatter.format(
                wrap(confirmation), "megasena", PORTUGUESE);

        assertEquals("Confirmação independente ainda sem concursos novos.", content.getHeadline());
        assertTrue(content.getBody().contains("campeão permanece congelado"));
    }

    @Test
    public void umConcursoNovoEPreliminarSemIntervalo() throws Exception {
        ConfirmationFormatter.Content content = ConfirmationFormatter.format(
                wrap(concluded(1, null)), "megasena", PORTUGUESE);

        assertEquals("Confirmação independente preliminar.", content.getHeadline());
        assertTrue(content.getBody().contains("1 novo concurso (nº 101 a 101)."));
        assertTrue(content.getBody().contains("intervalo pareado não é calculado"));
        assertFalse(content.getBody().contains("não houve confirmação de vantagem"));
    }

    @Test
    public void intervaloPositivoNaoEhApresentadoComoAusenciaDeVantagem() throws Exception {
        JSONObject comparison = new JSONObject()
                .put("media", 0.25)
                .put("intervalo95Aproximado", new JSONObject()
                        .put("inferior", 0.10)
                        .put("superior", 0.40));

        ConfirmationFormatter.Content content = ConfirmationFormatter.format(
                wrap(concluded(20, comparison)), "megasena", PORTUGUESE);

        assertEquals("Vantagem observada nesta confirmação.", content.getHeadline());
        assertTrue(content.getBody().contains("limite inferior foram positivos"));
        assertTrue(content.getBody().contains("não garante desempenho futuro"));
        assertFalse(content.getBody().contains("Não houve confirmação estatística"));
        assertFalse(content.getHeadline().contains("Nenhuma vantagem"));
    }

    @Test
    public void intervaloComZeroInformaAusenciaDeConfirmacao() throws Exception {
        JSONObject comparison = new JSONObject()
                .put("media", 0.05)
                .put("intervalo95Aproximado", new JSONObject()
                        .put("inferior", -0.10)
                        .put("superior", 0.20));

        ConfirmationFormatter.Content content = ConfirmationFormatter.format(
                wrap(concluded(20, comparison)), "megasena", PORTUGUESE);

        assertEquals("Nenhuma vantagem confirmada.", content.getHeadline());
        assertTrue(content.getBody().contains("O intervalo inclui zero"));
    }

    private static JSONObject wrap(JSONObject confirmation) throws JSONException {
        return new JSONObject().put("megasena", confirmation);
    }

    private static JSONObject concluded(int contests, JSONObject comparison) throws JSONException {
        return new JSONObject()
                .put("modelo", "decaimento_200")
                .put("status", "concluido")
                .put("primeiroConcursoNovo", 101)
                .put("ultimoConcursoNovo", 100 + contests)
                .put("campeao", new JSONObject()
                        .put("concursos", contests)
                        .put("mediaAcertos", 1.25))
                .put("uniforme", new JSONObject()
                        .put("concursos", contests)
                        .put("mediaAcertos", 1.0))
                .put("comparacaoAcertos", comparison == null ? JSONObject.NULL : comparison);
    }
}

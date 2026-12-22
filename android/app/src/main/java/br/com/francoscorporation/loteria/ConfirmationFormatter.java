package br.com.francoscorporation.loteria;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.Locale;

/** Formata todas as saídas válidas do confirmador, sem alterar o estudo congelado. */
final class ConfirmationFormatter {
    private ConfirmationFormatter() {}

    static Content format(JSONObject modalities, String lotteryId, Locale locale)
            throws JSONException {
        JSONObject confirmation = modalities.getJSONObject(lotteryId);
        String status = confirmation.getString("status");
        if (status.equals("sem_novos_concursos")) {
            return new Content("Confirmação independente ainda sem concursos novos.",
                    "O campeão permanece congelado. A confirmação será exibida quando houver "
                            + "concursos posteriores à base original.");
        }
        if (!status.equals("concluido")) {
            return new Content("Confirmação independente indisponível.",
                    "O estado informado não contém uma confirmação utilizável.");
        }

        JSONObject champion = confirmation.getJSONObject("campeao");
        JSONObject uniform = confirmation.getJSONObject("uniforme");
        JSONObject comparison = confirmation.optJSONObject("comparacaoAcertos");
        int contests = champion.getInt("concursos");
        long first = confirmation.getLong("primeiroConcursoNovo");
        long last = confirmation.getLong("ultimoConcursoNovo");
        String model = confirmation.getString("modelo");
        double championMean = champion.getDouble("mediaAcertos");
        double uniformMean = uniform.getDouble("mediaAcertos");

        StringBuilder text = new StringBuilder();
        text.append(contests).append(contests == 1 ? " novo concurso (nº " : " novos concursos (nº ")
                .append(first).append(" a ").append(last).append(").\n")
                .append("Média do campeão congelado (").append(model).append("): ")
                .append(number(championMean, locale)).append("\n")
                .append("Média uniforme: ").append(number(uniformMean, locale)).append("\n");

        if (comparison == null) {
            text.append("Há somente um concurso novo; o intervalo pareado não é calculado.\n")
                    .append("Uma observação isolada não confirma nem descarta uma vantagem.");
            return new Content("Confirmação independente preliminar.", text.toString());
        }

        JSONObject interval = comparison.getJSONObject("intervalo95Aproximado");
        double difference = comparison.getDouble("media");
        double lower = interval.getDouble("inferior");
        double upper = interval.getDouble("superior");
        boolean confirmedAdvantage = difference > 0 && lower > 0;
        text.append("Diferença (campeão − uniforme): ")
                .append(number(difference, locale)).append("\n")
                .append("Intervalo aproximado de 95%: [")
                .append(number(lower, locale)).append("; ")
                .append(number(upper, locale)).append("]\n");

        if (confirmedAdvantage) {
            text.append("A diferença e o limite inferior foram positivos neste período. ")
                    .append("Isso não garante desempenho futuro nem prêmio.");
            return new Content("Vantagem observada nesta confirmação.", text.toString());
        }

        if (lower <= 0 && upper >= 0) {
            text.append("O intervalo inclui zero; não houve confirmação de vantagem.");
        } else {
            text.append("A diferença não demonstrou vantagem do campeão neste período.");
        }
        if (lotteryId.equals("megasena")) {
            text.append("\nNão houve confirmação estatística do ganho retrospectivo da Mega-Sena.");
        }
        return new Content("Nenhuma vantagem confirmada.", text.toString());
    }

    private static String number(double value, Locale locale) {
        return String.format(locale, "%.4f", value);
    }

    static final class Content {
        private final String headline;
        private final String body;

        Content(String headline, String body) {
            this.headline = headline;
            this.body = body;
        }

        String getHeadline() { return headline; }
        String getBody() { return body; }
    }
}

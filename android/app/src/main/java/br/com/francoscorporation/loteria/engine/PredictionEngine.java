package br.com.francoscorporation.loteria.engine;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CancellationException;

/** Avaliação walk-forward 60/20/20, fiel a lib/prediction.js. */
public final class PredictionEngine {
    private PredictionEngine() {}

    public static List<Evaluation> runWalkForward(List<DrawRecord> records, Lottery config,
                                                  int start, int end, List<String> strategyIds) {
        if (start < 0 || start >= end || end > records.size()) {
            throw new IllegalArgumentException("Intervalo cronológico de avaliação inválido.");
        }
        List<String> ids = strategyIds == null ? Strategies.ids() : strategyIds;
        List<Evaluation> evaluations = new ArrayList<>();
        List<StrategyModel> models = new ArrayList<>();
        for (String id : ids) {
            evaluations.add(new Evaluation(id));
            models.add(Strategies.create(config, id));
        }

        for (int index = 0; index < end; index++) {
            checkCancellation();
            DrawRecord record = records.get(index);
            for (int modelIndex = 0; modelIndex < models.size(); modelIndex++) {
                StrategyModel model = models.get(modelIndex);
                Evaluation evaluation = evaluations.get(modelIndex);
                if (index >= start) {
                    Prediction predicted = model.predict();
                    int[] game = predicted.getDezenas();
                    int hits = countHits(game, record.dezenasInternal(), config);
                    evaluation.add(predicted, predicted.probabilidadesInternal(), hits,
                            record.dezenasInternal(), config);
                }
                // O concurso corrente entra no estado somente após prever e pontuar.
                model.observe(record);
            }
        }
        return evaluations;
    }

    public static String selectChampion(List<Evaluation> validation) {
        if (validation.isEmpty()) {
            throw new IllegalArgumentException("A seleção exige ao menos uma estratégia avaliada.");
        }
        Evaluation selected = validation.get(0);
        for (int index = 1; index < validation.size(); index++) {
            Evaluation candidate = validation.get(index);
            double hitDifference = mean(candidate.getHits()) - mean(selected.getHits());
            if (hitDifference > 1e-12) {
                selected = candidate;
            } else if (Math.abs(hitDifference) <= 1e-12
                    && !candidate.getBrierScores().isEmpty()
                    && !selected.getBrierScores().isEmpty()
                    && meanDoubles(candidate.getBrierScores())
                    < meanDoubles(selected.getBrierScores()) - 1e-12) {
                selected = candidate;
            }
        }
        return selected.getId();
    }

    public static AnalysisReport evaluate(List<DrawRecord> records, Lottery config) {
        if (records.size() < 100) return AnalysisReport.insufficient(records.size());

        int trainingEnd = (int) Math.floor(records.size() * 0.6);
        int validationEnd = (int) Math.floor(records.size() * 0.8);
        List<Evaluation> validation = runWalkForward(records, config,
                trainingEnd, validationEnd, null);
        String selectedId = selectChampion(validation);

        Set<String> uniqueTestIds = new LinkedHashSet<>();
        uniqueTestIds.add("uniforme");
        uniqueTestIds.add(selectedId);
        List<Evaluation> test = runWalkForward(records, config, validationEnd,
                records.size(), new ArrayList<>(uniqueTestIds));
        Evaluation selectedTest = find(test, selectedId);
        Evaluation uniformTest = find(test, "uniforme");
        AnalysisReport.PairedComparison comparison = pairedDifference(
                selectedTest.getHits(), uniformTest.getHits());

        StrategyModel finalModel = Strategies.create(config, selectedId);
        for (DrawRecord record : records) {
            checkCancellation();
            finalModel.observe(record);
        }

        String conclusion;
        if (selectedId.equals("uniforme")) {
            conclusion = "A validação selecionou a referência uniforme; não foi demonstrada vantagem preditiva.";
        } else if (comparison.getMedia() <= 0) {
            conclusion = "O campeão da validação não superou a referência uniforme em acertos no teste final.";
        } else if (comparison.getInferior() <= 0) {
            conclusion = "A diferença de acertos a favor do campeão é compatível com flutuação no intervalo aproximado; não foi demonstrada vantagem preditiva.";
        } else {
            conclusion = "O campeão teve mais acertos neste teste histórico, inclusive no intervalo aproximado. A confirmação exige concursos futuros independentes; isso não garante desempenho nem prêmio.";
        }

        List<AnalysisReport.ModelSummary> validationSummaries = new ArrayList<>();
        for (Evaluation evaluation : validation) validationSummaries.add(summarize(evaluation, config));
        Map<String, AnalysisReport.ModelSummary> testSummaries = new LinkedHashMap<>();
        for (Evaluation evaluation : test) {
            testSummaries.put(evaluation.getId(), summarize(evaluation, config));
        }

        return AnalysisReport.completed(records.size(), selectedId,
                segment(records, 0, trainingEnd),
                segment(records, trainingEnd, validationEnd),
                segment(records, validationEnd, records.size()),
                validationSummaries, testSummaries,
                (double) config.getReferenceSize() * config.getDrawSize() / config.getPopulation(),
                comparison, finalModel.predict().getDezenas(), conclusion);
    }

    public static double brierScore(double[] probabilities, int[] drawn, Lottery config) {
        if (probabilities.length != config.getPopulation()) {
            throw new IllegalArgumentException("Vetor de probabilidades inválido.");
        }
        boolean[] present = new boolean[config.getPopulation()];
        for (int number : drawn) present[number - config.getMinNumber()] = true;
        double sum = 0;
        for (int index = 0; index < probabilities.length; index++) {
            double probability = probabilities[index];
            if (!Double.isFinite(probability) || probability < 0 || probability > 1) {
                throw new IllegalArgumentException("Vetor de probabilidades inválido.");
            }
            int actual = present[index] ? 1 : 0;
            double difference = probability - actual;
            sum += difference * difference;
        }
        return sum / config.getPopulation();
    }

    private static int countHits(int[] game, int[] drawn, Lottery config) {
        boolean[] present = new boolean[config.getPopulation()];
        for (int number : drawn) present[number - config.getMinNumber()] = true;
        int hits = 0;
        for (int number : game) if (present[number - config.getMinNumber()]) hits++;
        return hits;
    }

    private static Evaluation find(List<Evaluation> evaluations, String id) {
        for (Evaluation evaluation : evaluations) {
            if (evaluation.getId().equals(id)) return evaluation;
        }
        throw new IllegalStateException("Avaliação ausente: " + id);
    }

    private static AnalysisReport.ModelSummary summarize(Evaluation evaluation, Lottery config) {
        int[] distribution = new int[config.getDrawSize() + 1];
        for (int hits : evaluation.getHits()) distribution[hits]++;
        Double brier = evaluation.getBrierScores().size() == evaluation.getHits().size()
                && !evaluation.getHits().isEmpty()
                ? meanDoubles(evaluation.getBrierScores()) : null;
        return new AnalysisReport.ModelSummary(evaluation.getId(),
                Strategies.get(evaluation.getId()).getName(), evaluation.getHits().size(),
                mean(evaluation.getHits()), brier, distribution);
    }

    private static AnalysisReport.PairedComparison pairedDifference(List<Integer> candidate,
                                                                     List<Integer> reference) {
        if (candidate.size() != reference.size() || candidate.size() < 2) {
            throw new IllegalArgumentException(
                    "A comparação pareada exige pelo menos dois concursos comuns.");
        }
        double[] differences = new double[candidate.size()];
        for (int index = 0; index < differences.length; index++) {
            differences[index] = candidate.get(index) - reference.get(index);
        }
        double average = mean(differences);
        double squared = 0;
        for (double difference : differences) {
            double centered = difference - average;
            squared += centered * centered;
        }
        double variance = squared / (differences.length - 1);
        double standardError = Math.sqrt(variance / differences.length);
        return new AnalysisReport.PairedComparison(average, standardError,
                average - 1.96 * standardError, average + 1.96 * standardError);
    }

    private static AnalysisReport.Segment segment(List<DrawRecord> records, int start, int end) {
        return new AnalysisReport.Segment(end - start, records.get(start).getNumero(),
                records.get(end - 1).getNumero());
    }

    private static double mean(List<Integer> values) {
        double sum = 0;
        for (int value : values) sum += value;
        return sum / values.size();
    }

    private static double meanDoubles(List<Double> values) {
        double sum = 0;
        for (double value : values) sum += value;
        return sum / values.size();
    }

    private static double mean(double[] values) {
        double sum = 0;
        for (double value : values) sum += value;
        return sum / values.length;
    }

    private static void checkCancellation() {
        if (Thread.currentThread().isInterrupted()) {
            throw new CancellationException("Análise cancelada.");
        }
    }
}

package br.com.francoscorporation.loteria.engine;

import java.util.Arrays;
import java.util.Comparator;

/** Port Java de createStrategy, incluindo a ordem exata de atualização online. */
public final class StrategyModel {
    private final Lottery config;
    private final Strategies.Spec spec;
    private final double base;
    private final FrequencyModel historical;
    private final FrequencyModel recent;
    private final int population;
    private final double[] decayWeights;
    private final int[] lastSeen;
    private final int[][] transitionWins;
    private final int[][] transitionTotals;
    private final int[][] pairWins;
    private final int[] pairTotals;
    private final Double decay;
    private double effectiveObservations;
    private int observations;
    private boolean[] previous;

    StrategyModel(Lottery config, Strategies.Spec spec) {
        this.config = config;
        this.spec = spec;
        this.population = config.getPopulation();
        this.base = (double) config.getDrawSize() / population;
        this.historical = new FrequencyModel(config, null, Strategies.PRIOR);
        this.recent = spec.getWindow() != null || spec.getId().equals("ensemble")
                ? new FrequencyModel(config,
                        spec.getWindow() != null ? spec.getWindow() : 100, Strategies.PRIOR)
                : null;
        this.decayWeights = new double[population];
        this.lastSeen = new int[population];
        Arrays.fill(lastSeen, -1);
        this.transitionWins = new int[2][population];
        this.transitionTotals = new int[2][population];
        boolean needsPairs = spec.getId().equals("pares_anterior")
                || spec.getId().equals("coocorrencia_gulosa");
        this.pairWins = needsPairs ? new int[population][population] : null;
        this.pairTotals = new int[population];
        this.decay = spec.getHalfLife() == null
                ? null : Math.pow(0.5, 1.0 / spec.getHalfLife());
    }

    public Prediction predict() {
        if (spec.getId().equals("uniforme")) {
            double[] probabilities = new double[population];
            Arrays.fill(probabilities, base);
            return prediction(probabilities, false, true);
        }
        if (spec.getWindow() != null) return prediction(recent.predict(), false, true);

        double[] marginal = historical.predict();
        switch (spec.getId()) {
            case "frequencia_historica":
                return prediction(marginal, false, true);
            case "decaimento_50":
            case "decaimento_200": {
                if (effectiveObservations == 0) {
                    double[] probabilities = new double[population];
                    Arrays.fill(probabilities, base);
                    return prediction(probabilities, false, true);
                }
                double[] probabilities = new double[population];
                for (int index = 0; index < population; index++) {
                    probabilities[index] = (decayWeights[index] + Strategies.PRIOR * base)
                            / (effectiveObservations + Strategies.PRIOR);
                }
                return prediction(probabilities, false, true);
            }
            case "frio_historico":
                return prediction(marginal, true, false);
            case "atraso": {
                double[] delays = new double[population];
                for (int index = 0; index < population; index++) {
                    delays[index] = observations - lastSeen[index];
                }
                return prediction(delays, false, false);
            }
            case "repetir_anterior": {
                double[] scores = marginal.clone();
                if (previous != null) {
                    for (int index = 0; index < population; index++) {
                        if (previous[index]) scores[index] += 2;
                    }
                }
                return prediction(scores, false, false);
            }
            case "markov": {
                if (previous == null) return prediction(marginal, false, true);
                double[] probabilities = new double[population];
                for (int index = 0; index < population; index++) {
                    int state = previous[index] ? 1 : 0;
                    probabilities[index] = (transitionWins[state][index]
                            + Strategies.PRIOR * marginal[index])
                            / (transitionTotals[state][index] + Strategies.PRIOR);
                }
                return prediction(probabilities, false, true);
            }
            case "pares_anterior":
                return prediction(conditionalFromPrevious(marginal), false, true);
            case "coocorrencia_gulosa":
                return greedyPrediction(marginal);
            case "ensemble": {
                double[] recentProbabilities = recent.predict();
                double[] probabilities = new double[population];
                for (int index = 0; index < population; index++) {
                    probabilities[index] = (marginal[index] + recentProbabilities[index]) / 2;
                }
                return prediction(probabilities, false, true);
            }
            default:
                throw new IllegalArgumentException("Estratégia desconhecida: " + spec.getId() + ".");
        }
    }

    public void observe(DrawRecord record) {
        if (spec.getId().equals("uniforme")) return;

        boolean[] current = new boolean[population];
        for (int number : record.dezenasInternal()) current[number - config.getMinNumber()] = true;

        if (spec.getId().equals("markov") && previous != null) {
            for (int index = 0; index < population; index++) {
                int state = previous[index] ? 1 : 0;
                transitionTotals[state][index]++;
                if (current[index]) transitionWins[state][index]++;
            }
        }
        if (spec.getId().equals("pares_anterior") && previous != null) {
            for (int source = 0; source < population; source++) {
                if (!previous[source]) continue;
                pairTotals[source]++;
                for (int target : record.dezenasInternal()) {
                    pairWins[source][target - config.getMinNumber()]++;
                }
            }
        }
        if (spec.getId().equals("coocorrencia_gulosa")) {
            for (int sourceNumber : record.dezenasInternal()) {
                int source = sourceNumber - config.getMinNumber();
                pairTotals[source]++;
                for (int targetNumber : record.dezenasInternal()) {
                    if (sourceNumber != targetNumber) {
                        pairWins[source][targetNumber - config.getMinNumber()]++;
                    }
                }
            }
        }
        if (decay != null) {
            effectiveObservations = effectiveObservations * decay + 1;
            for (int index = 0; index < population; index++) decayWeights[index] *= decay;
            for (int number : record.dezenasInternal()) {
                decayWeights[number - config.getMinNumber()]++;
            }
        }
        for (int number : record.dezenasInternal()) {
            lastSeen[number - config.getMinNumber()] = observations;
        }
        historical.observe(record);
        if (recent != null) recent.observe(record);
        previous = current;
        observations++;
    }

    private double[] conditionalFromPrevious(double[] marginal) {
        if (previous == null) return marginal;
        double[] probabilities = new double[population];
        for (int target = 0; target < population; target++) {
            double sum = 0;
            int count = 0;
            for (int source = 0; source < population; source++) {
                if (!previous[source]) continue;
                double estimate = (pairWins[source][target]
                        + Strategies.PRIOR * marginal[target])
                        / (pairTotals[source] + Strategies.PRIOR);
                sum += estimate;
                count++;
            }
            probabilities[target] = count == 0 ? marginal[target] : sum / count;
        }
        return probabilities;
    }

    private Prediction greedyPrediction(double[] marginal) {
        int[] selected = new int[config.getReferenceSize()];
        boolean[] available = new boolean[population];
        Arrays.fill(available, true);
        int selectedCount = 0;
        while (selectedCount < selected.length) {
            int best = -1;
            double bestScore = Double.NEGATIVE_INFINITY;
            for (int candidate = 0; candidate < population; candidate++) {
                if (!available[candidate]) continue;
                double score = marginal[candidate];
                if (selectedCount > 0) {
                    double sum = 0;
                    for (int index = 0; index < selectedCount; index++) {
                        int source = selected[index];
                        sum += (pairWins[source][candidate]
                                + Strategies.PRIOR * marginal[candidate])
                                / (pairTotals[source] + Strategies.PRIOR);
                    }
                    score += sum / selectedCount;
                }
                if (score > bestScore || (score == bestScore && candidate < best)) {
                    best = candidate;
                    bestScore = score;
                }
            }
            selected[selectedCount++] = best;
            available[best] = false;
        }
        int[] numbers = new int[selected.length];
        for (int index = 0; index < selected.length; index++) {
            numbers[index] = selected[index] + config.getMinNumber();
        }
        Arrays.sort(numbers);
        return new Prediction(numbers, null);
    }

    private Prediction prediction(double[] scores, boolean ascending, boolean exposeProbabilities) {
        Integer[] indices = new Integer[population];
        for (int index = 0; index < population; index++) indices[index] = index;
        Arrays.sort(indices, new Comparator<Integer>() {
            @Override
            public int compare(Integer first, Integer second) {
                int byScore = ascending
                        ? Double.compare(scores[first], scores[second])
                        : Double.compare(scores[second], scores[first]);
                return byScore != 0 ? byScore : Integer.compare(first, second);
            }
        });
        int[] numbers = new int[config.getReferenceSize()];
        for (int index = 0; index < numbers.length; index++) {
            numbers[index] = indices[index] + config.getMinNumber();
        }
        Arrays.sort(numbers);
        return new Prediction(numbers, exposeProbabilities ? scores : null);
    }
}

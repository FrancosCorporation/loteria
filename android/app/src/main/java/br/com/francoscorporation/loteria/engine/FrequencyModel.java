package br.com.francoscorporation.loteria.engine;

import java.util.ArrayDeque;
import java.util.Arrays;

/** Frequência suavizada, equivalente a createModel de lib/evaluation.js. */
final class FrequencyModel {
    private final Lottery config;
    private final Integer window;
    private final double prior;
    private final int[] counts;
    private final ArrayDeque<DrawRecord> queue = new ArrayDeque<>();
    private final double base;
    private int observations;

    FrequencyModel(Lottery config, Integer window, double prior) {
        this.config = config;
        this.window = window;
        this.prior = prior;
        this.counts = new int[config.getPopulation()];
        this.base = (double) config.getDrawSize() / config.getPopulation();
    }

    double[] predict() {
        double[] probabilities = new double[config.getPopulation()];
        if (observations == 0) {
            Arrays.fill(probabilities, base);
            return probabilities;
        }
        for (int index = 0; index < probabilities.length; index++) {
            probabilities[index] = (counts[index] + prior * base) / (observations + prior);
        }
        return probabilities;
    }

    void observe(DrawRecord record) {
        for (int number : record.dezenasInternal()) counts[number - config.getMinNumber()]++;
        observations++;
        if (window != null) {
            queue.addLast(record);
            if (queue.size() > window) {
                DrawRecord removed = queue.removeFirst();
                for (int number : removed.dezenasInternal()) {
                    counts[number - config.getMinNumber()]--;
                }
                observations--;
            }
        }
    }
}

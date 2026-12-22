package br.com.francoscorporation.loteria.engine;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class Evaluation {
    private final String id;
    private final List<Integer> hits;
    private final List<Double> brierScores;
    private final List<int[]> games;

    Evaluation(String id) {
        this(id, new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
    }

    public Evaluation(String id, List<Integer> hits, List<Double> brierScores) {
        this(id, new ArrayList<>(hits), new ArrayList<>(brierScores), new ArrayList<>());
    }

    private Evaluation(String id, List<Integer> hits, List<Double> brierScores,
                       List<int[]> games) {
        this.id = id;
        this.hits = hits;
        this.brierScores = brierScores;
        this.games = games;
    }

    public String getId() { return id; }
    public List<Integer> getHits() { return Collections.unmodifiableList(hits); }
    public List<Double> getBrierScores() { return Collections.unmodifiableList(brierScores); }
    public List<int[]> getGames() { return Collections.unmodifiableList(games); }

    void add(Prediction prediction, double[] probabilities, int hits, int[] drawn,
             Lottery config) {
        int[] game = prediction.getDezenas();
        games.add(game);
        this.hits.add(hits);
        if (probabilities != null) brierScores.add(PredictionEngine.brierScore(probabilities, drawn, config));
    }
}

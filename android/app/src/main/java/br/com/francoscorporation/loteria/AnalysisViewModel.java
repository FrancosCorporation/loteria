package br.com.francoscorporation.loteria;

import android.app.Application;

import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import java.io.File;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.concurrent.CancellationException;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import br.com.francoscorporation.loteria.engine.GameGenerator;
import br.com.francoscorporation.loteria.engine.HistoryParser;
import br.com.francoscorporation.loteria.engine.Lottery;
import br.com.francoscorporation.loteria.engine.Strategies;
import br.com.francoscorporation.loteria.engine.StrategyModel;

/** Mantém os jogos e os pesos históricos durante recriações de configuração. */
public final class AnalysisViewModel extends AndroidViewModel {
    private final MutableLiveData<AnalysisState> state =
            new MutableLiveData<>(AnalysisState.idle());
    private final AtomicInteger generation = new AtomicInteger();
    private final Map<String, double[]> weightsByLottery = new HashMap<>();
    private final Map<String, String> weightVersions = new HashMap<>();
    private HistoryRepository repository;
    private Executor executor = Executors.newSingleThreadExecutor();
    private Random random = new SecureRandom();
    private String selectedLotteryId = "megasena";

    public AnalysisViewModel(Application application) {
        super(application);
        repository = new HistoryRepository(application.getApplicationContext().getAssets(),
                new File(application.getFilesDir(), "historicos"));
    }

    public LiveData<AnalysisState> getState() {
        return state;
    }

    public String getSelectedLotteryId() {
        return selectedLotteryId;
    }

    public void setSelectedLotteryId(String selectedLotteryId) {
        if (this.selectedLotteryId.equals(selectedLotteryId)) return;
        this.selectedLotteryId = selectedLotteryId;
        generation.incrementAndGet();
        state.setValue(AnalysisState.idle());
    }

    public void analyze(Lottery lottery) {
        selectedLotteryId = lottery.getId();
        int request = generation.incrementAndGet();
        state.setValue(AnalysisState.running(lottery.getId()));
        executor.execute(() -> {
            try {
                String version = repository.getVersion(lottery);
                double[] weights = weightsByLottery.get(lottery.getId());
                if (weights == null || !version.equals(weightVersions.get(lottery.getId()))) {
                    weights = loadHistoricalWeights(lottery);
                    weightsByLottery.put(lottery.getId(), weights);
                    weightVersions.put(lottery.getId(), version);
                }
                List<int[]> games = GameGenerator.generate(weights, lottery, 3, random);
                if (request == generation.get()) {
                    state.postValue(AnalysisState.success(lottery.getId(), games));
                }
            } catch (Exception error) {
                if (request == generation.get()) {
                    String message = error.getMessage();
                    state.postValue(AnalysisState.failure(lottery.getId(),
                            message == null ? error.getClass().getSimpleName() : message));
                }
            }
        });
    }

    private double[] loadHistoricalWeights(Lottery lottery) throws Exception {
        HistoryParser.ParsedHistory history = repository.read(lottery);
        StrategyModel model = Strategies.create(lottery, "frequencia_historica");
        for (br.com.francoscorporation.loteria.engine.DrawRecord record : history.getRecords()) {
            if (Thread.currentThread().isInterrupted()) {
                throw new CancellationException("Geração cancelada.");
            }
            model.observe(record);
        }
        double[] weights = model.predict().getProbabilidades();
        if (weights == null) throw new IllegalStateException("Estatísticas indisponíveis.");
        return weights;
    }

    void setRepositoryForTests(HistoryRepository replacement) {
        repository = Objects.requireNonNull(replacement);
        weightsByLottery.clear();
        weightVersions.clear();
    }

    String weightsVersionForTests(String lotteryId) {
        return weightVersions.get(lotteryId);
    }

    void setExecutorForTests(Executor replacement) {
        shutdownExecutor();
        executor = replacement;
    }

    void setRandomForTests(Random replacement) {
        random = Objects.requireNonNull(replacement);
    }

    private void shutdownExecutor() {
        if (executor instanceof ExecutorService) {
            ((ExecutorService) executor).shutdownNow();
        }
    }

    @Override
    protected void onCleared() {
        generation.incrementAndGet();
        shutdownExecutor();
        super.onCleared();
    }

    public static final class AnalysisState {
        private final boolean running;
        private final String lotteryId;
        private final List<int[]> games;
        private final String error;

        private AnalysisState(boolean running, String lotteryId, List<int[]> games, String error) {
            this.running = running;
            this.lotteryId = lotteryId;
            this.games = copyGames(games);
            this.error = error;
        }

        static AnalysisState idle() {
            return new AnalysisState(false, null, null, null);
        }

        static AnalysisState running(String lotteryId) {
            return new AnalysisState(true, lotteryId, null, null);
        }

        static AnalysisState success(String lotteryId, List<int[]> games) {
            return new AnalysisState(false, lotteryId, games, null);
        }

        static AnalysisState failure(String lotteryId, String error) {
            return new AnalysisState(false, lotteryId, null, error);
        }

        public boolean isRunning() { return running; }
        public String getLotteryId() { return lotteryId; }
        public List<int[]> getGames() { return copyGames(games); }
        public String getError() { return error; }

        private static List<int[]> copyGames(List<int[]> source) {
            if (source == null) return null;
            List<int[]> copy = new ArrayList<>(source.size());
            for (int[] game : source) copy.add(game.clone());
            return Collections.unmodifiableList(copy);
        }
    }
}

package br.com.francoscorporation.loteria;

import android.content.Context;
import android.content.SharedPreferences;

import java.io.File;
import java.io.IOException;
import java.util.Objects;
import java.util.concurrent.CancellationException;
import java.util.function.LongSupplier;

import br.com.francoscorporation.loteria.engine.Lotteries;
import br.com.francoscorporation.loteria.engine.Lottery;

/** Atualiza todas as modalidades e registra apenas verificações totalmente concluídas. */
public final class HistoryUpdateCoordinator {
    static final String KEY_LAST_SUCCESS = "last_success";
    private static final String PREFERENCES = "history_updates";
    private static final Object SYNC_LOCK = new Object();

    interface HistorySync {
        int update(Lottery lottery) throws IOException, InterruptedException;
    }

    private final HistorySync sync;
    private final SharedPreferences preferences;
    private final LongSupplier clock;

    public HistoryUpdateCoordinator(Context context) {
        this(new HistoryUpdater(new HistoryRepository(context.getAssets(),
                        new File(context.getFilesDir(), "historicos"))),
                preferences(context), System::currentTimeMillis);
    }

    HistoryUpdateCoordinator(HistorySync sync, SharedPreferences preferences, LongSupplier clock) {
        this.sync = Objects.requireNonNull(sync);
        this.preferences = Objects.requireNonNull(preferences);
        this.clock = Objects.requireNonNull(clock);
    }

    public void updateAll() throws IOException, InterruptedException {
        synchronized (SYNC_LOCK) {
            Exception firstFailure = null;
            for (Lottery lottery : Lotteries.all()) {
                try {
                    sync.update(lottery);
                } catch (CancellationException error) {
                    throw error;
                } catch (IOException | RuntimeException error) {
                    if (firstFailure == null) firstFailure = error;
                }
            }
            if (firstFailure instanceof IOException) throw (IOException) firstFailure;
            if (firstFailure != null) throw (RuntimeException) firstFailure;
            if (!preferences.edit().putLong(KEY_LAST_SUCCESS, clock.getAsLong()).commit()) {
                throw new IOException("Não foi possível registrar a atualização concluída.");
            }
        }
    }

    static SharedPreferences preferences(Context context) {
        return context.getApplicationContext()
                .getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE);
    }
}

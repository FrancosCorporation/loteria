package br.com.francoscorporation.loteria;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.work.Data;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import java.io.IOException;

/** Execução em segundo plano; dados inválidos não substituem o último histórico válido. */
public final class HistoryUpdateWorker extends Worker {
    public HistoryUpdateWorker(@NonNull Context context, @NonNull WorkerParameters parameters) {
        super(context, parameters);
    }

    @NonNull
    @Override
    public Result doWork() {
        try {
            new HistoryUpdateCoordinator(getApplicationContext()).updateAll();
            return Result.success();
        } catch (HistoryUpdater.HttpStatusException error) {
            return error.isRetryable() ? temporaryResult(getInputData()) : Result.failure();
        } catch (IOException error) {
            return temporaryResult(getInputData());
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            return temporaryResult(getInputData());
        } catch (RuntimeException error) {
            return Result.failure();
        }
    }

    static Result temporaryResult(Data input) {
        return input.getBoolean(HistoryUpdateScheduler.RETRY_WITH_BACKOFF, true)
                ? Result.retry() : Result.failure();
    }
}

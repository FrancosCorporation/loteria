package br.com.francoscorporation.loteria;

import androidx.work.Data;
import androidx.work.ListenableWorker.Result;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class HistoryUpdateWorkerTest {
    @Test
    public void verificacaoDaAberturaFalhaSemCriarBackoffQueBloqueieNovaAbertura() {
        Data input = new Data.Builder()
                .putBoolean(HistoryUpdateScheduler.RETRY_WITH_BACKOFF, false)
                .build();

        assertEquals(Result.failure(), HistoryUpdateWorker.temporaryResult(input));
    }

    @Test
    public void verificacaoSemanalMantemRetryComBackoff() {
        Data input = new Data.Builder()
                .putBoolean(HistoryUpdateScheduler.RETRY_WITH_BACKOFF, true)
                .build();

        assertEquals(Result.retry(), HistoryUpdateWorker.temporaryResult(input));
    }
}

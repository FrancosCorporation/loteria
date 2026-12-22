package br.com.francoscorporation.loteria;

import android.content.Context;

import androidx.test.core.app.ApplicationProvider;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.ExistingWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.OneTimeWorkRequest;
import androidx.work.PeriodicWorkRequest;

import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
public class HistoryUpdateSchedulerTest {
    @After
    public void tearDown() {
        HistoryUpdateScheduler.resetBackendForTests();
    }

    @Test
    public void aberturaUsaTrabalhoUnicoSemDuplicarExecucao() {
        AtomicReference<String> name = new AtomicReference<>();
        AtomicReference<ExistingWorkPolicy> policy = new AtomicReference<>();
        AtomicReference<OneTimeWorkRequest> request = new AtomicReference<>();
        HistoryUpdateScheduler.setBackendForTests(new HistoryUpdateScheduler.Backend() {
            @Override
            public void enqueueNow(Context context, String workName, ExistingWorkPolicy workPolicy,
                                   OneTimeWorkRequest workRequest) {
                name.set(workName);
                policy.set(workPolicy);
                request.set(workRequest);
            }

            @Override
            public void enqueueWeekly(Context context, String workName,
                                      ExistingPeriodicWorkPolicy workPolicy,
                                      PeriodicWorkRequest workRequest) { }
        });

        HistoryUpdateScheduler.scheduleOnOpen(ApplicationProvider.getApplicationContext());

        assertEquals(HistoryUpdateScheduler.WORK_NOW, name.get());
        assertEquals(ExistingWorkPolicy.KEEP, policy.get());
        assertEquals(NetworkType.CONNECTED,
                request.get().getWorkSpec().constraints.getRequiredNetworkType());
        assertFalse(request.get().getWorkSpec().input.getBoolean("retry_with_backoff", true));
    }

    @Test
    public void semanalTemSeteDiasRedeEPoliticaDeManutencao() {
        AtomicReference<String> name = new AtomicReference<>();
        AtomicReference<ExistingPeriodicWorkPolicy> policy = new AtomicReference<>();
        AtomicReference<PeriodicWorkRequest> request = new AtomicReference<>();
        HistoryUpdateScheduler.setBackendForTests(new HistoryUpdateScheduler.Backend() {
            @Override
            public void enqueueNow(Context context, String workName, ExistingWorkPolicy workPolicy,
                                   OneTimeWorkRequest workRequest) { }

            @Override
            public void enqueueWeekly(Context context, String workName,
                                      ExistingPeriodicWorkPolicy workPolicy,
                                      PeriodicWorkRequest workRequest) {
                name.set(workName);
                policy.set(workPolicy);
                request.set(workRequest);
            }
        });

        HistoryUpdateScheduler.scheduleWeekly(ApplicationProvider.getApplicationContext());

        assertEquals(HistoryUpdateScheduler.WORK_WEEKLY, name.get());
        assertEquals(ExistingPeriodicWorkPolicy.KEEP, policy.get());
        assertEquals(TimeUnit.DAYS.toMillis(7), request.get().getWorkSpec().intervalDuration);
        assertEquals(NetworkType.CONNECTED,
                request.get().getWorkSpec().constraints.getRequiredNetworkType());
        assertTrue(request.get().getWorkSpec().input.getBoolean("retry_with_backoff", false));
    }
}

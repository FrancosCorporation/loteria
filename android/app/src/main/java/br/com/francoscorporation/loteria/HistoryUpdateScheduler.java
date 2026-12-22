package br.com.francoscorporation.loteria;

import android.content.Context;

import androidx.work.Constraints;
import androidx.work.Data;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.ExistingWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.OneTimeWorkRequest;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;

import java.util.Objects;
import java.util.concurrent.TimeUnit;

/** Agenda uma verificação por abertura e mantém uma rotina semanal com rede disponível. */
public final class HistoryUpdateScheduler {
    static final String WORK_NOW = "history-update-now";
    static final String WORK_WEEKLY = "history-update-weekly";
    static final String RETRY_WITH_BACKOFF = "retry_with_backoff";

    interface Backend {
        void enqueueNow(Context context, String name, ExistingWorkPolicy policy,
                        OneTimeWorkRequest request);
        void enqueueWeekly(Context context, String name, ExistingPeriodicWorkPolicy policy,
                           PeriodicWorkRequest request);
    }

    private static final Backend WORK_MANAGER_BACKEND = new Backend() {
        @Override
        public void enqueueNow(Context context, String name, ExistingWorkPolicy policy,
                               OneTimeWorkRequest request) {
            WorkManager.getInstance(context).enqueueUniqueWork(name, policy, request);
        }

        @Override
        public void enqueueWeekly(Context context, String name, ExistingPeriodicWorkPolicy policy,
                                  PeriodicWorkRequest request) {
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(name, policy, request);
        }
    };

    private static Backend backend = WORK_MANAGER_BACKEND;

    private HistoryUpdateScheduler() {}

    public static void scheduleOnOpen(Context context) {
        backend.enqueueNow(context.getApplicationContext(), WORK_NOW,
                ExistingWorkPolicy.KEEP, nowRequest());
    }

    public static void scheduleWeekly(Context context) {
        backend.enqueueWeekly(context.getApplicationContext(), WORK_WEEKLY,
                ExistingPeriodicWorkPolicy.KEEP, weeklyRequest());
    }

    private static OneTimeWorkRequest nowRequest() {
        return new OneTimeWorkRequest.Builder(HistoryUpdateWorker.class)
                .setConstraints(networkConstraints())
                .setInputData(new Data.Builder().putBoolean(RETRY_WITH_BACKOFF, false).build())
                .build();
    }

    private static PeriodicWorkRequest weeklyRequest() {
        return new PeriodicWorkRequest.Builder(HistoryUpdateWorker.class, 7, TimeUnit.DAYS)
                .setConstraints(networkConstraints())
                .setInputData(new Data.Builder().putBoolean(RETRY_WITH_BACKOFF, true).build())
                .build();
    }

    private static Constraints networkConstraints() {
        return new Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build();
    }

    static void setBackendForTests(Backend replacement) {
        backend = Objects.requireNonNull(replacement);
    }

    static void resetBackendForTests() {
        backend = WORK_MANAGER_BACKEND;
    }
}

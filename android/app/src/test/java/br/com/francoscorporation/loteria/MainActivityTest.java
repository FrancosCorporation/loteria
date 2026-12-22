package br.com.francoscorporation.loteria;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Insets;
import android.os.Bundle;
import android.os.Looper;
import android.view.View;
import android.view.WindowInsets;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Button;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;
import androidx.core.view.ViewCompat;
import androidx.lifecycle.Lifecycle;
import androidx.test.core.app.ActivityScenario;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.ExistingWorkPolicy;
import androidx.work.OneTimeWorkRequest;
import androidx.work.PeriodicWorkRequest;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import br.com.francoscorporation.loteria.engine.Lotteries;
import br.com.francoscorporation.loteria.engine.Lottery;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
public class MainActivityTest {
    @Before
    public void setUp() {
        HistoryUpdateScheduler.setBackendForTests(new HistoryUpdateScheduler.Backend() {
            @Override
            public void enqueueNow(Context context, String name, ExistingWorkPolicy policy,
                                   OneTimeWorkRequest request) { }

            @Override
            public void enqueueWeekly(Context context, String name,
                                      ExistingPeriodicWorkPolicy policy,
                                      PeriodicWorkRequest request) { }
        });
    }

    @After
    public void tearDown() {
        HistoryUpdateScheduler.resetBackendForTests();
    }

    @Test
    public void telaInicialNaoTemEstatisticasNemConfirmacao() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                assertEquals(View.GONE, activity.findViewById(R.id.resultsContainer).getVisibility());
                assertEquals(0, resourceId(activity, "progressBar"));
                assertEquals(0, resourceId(activity, "statusText"));
                assertEquals(activity.getString(R.string.analyze),
                        ((Button) activity.findViewById(R.id.analyzeButton)).getText().toString());
                assertEquals(0, resourceId(activity, "confirmationContainer"));
                assertEquals(0, resourceId(activity, "championText"));
                assertEquals(0, resourceId(activity, "metricsText"));
                assertEquals(0, resourceId(activity, "distributionText"));
                assertEquals(0, resourceId(activity, "conclusionText"));
            });
        }
    }

    @Test
    public void recriacaoPreservaOsTresJogos() {
        AtomicReference<AnalysisViewModel> retained = new AtomicReference<>();
        AtomicReference<AnalysisViewModel.AnalysisState> generated = new AtomicReference<>();
        AtomicBoolean accessibilityFocusRequested = new AtomicBoolean();

        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                interceptAccessibilityFocus(activity, accessibilityFocusRequested);
                AnalysisViewModel viewModel = activity.getAnalysisViewModelForTests();
                viewModel.setExecutorForTests(Runnable::run);
                viewModel.setRandomForTests(new Random(1234));
                activity.findViewById(R.id.analyzeButton).performClick();
            });
            shadowOf(Looper.getMainLooper()).idle();
            scenario.onActivity(activity -> {
                retained.set(activity.getAnalysisViewModelForTests());
                generated.set(retained.get().getState().getValue());
                assertResultVisible(activity);
                assertTrue(accessibilityFocusRequested.get());
            });

            scenario.recreate();
            shadowOf(Looper.getMainLooper()).idle();

            scenario.onActivity(activity -> {
                assertSame(retained.get(), activity.getAnalysisViewModelForTests());
                assertSame(generated.get(), activity.getAnalysisViewModelForTests()
                        .getState().getValue());
                assertResultVisible(activity);
            });
        }
    }

    @Test
    public void recriacaoMantemGeracaoEmAndamentoEPublicaNoNovoDestino() {
        AtomicReference<AnalysisViewModel> retained = new AtomicReference<>();
        List<Runnable> work = new ArrayList<>();

        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                AnalysisViewModel viewModel = activity.getAnalysisViewModelForTests();
                retained.set(viewModel);
                viewModel.setExecutorForTests(work::add);
                activity.findViewById(R.id.analyzeButton).performClick();
                assertRunning(activity);
            });
            assertEquals(1, work.size());

            scenario.recreate();
            shadowOf(Looper.getMainLooper()).idle();
            assertEquals(1, work.size());

            scenario.onActivity(activity -> {
                assertSame(retained.get(), activity.getAnalysisViewModelForTests());
                assertRunning(activity);
                work.get(0).run();
            });
            shadowOf(Looper.getMainLooper()).idle();

            scenario.onActivity(MainActivityTest::assertResultVisible);
        }
    }

    @Test
    public void cadaToqueGeraOutrosTresJogos() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                AnalysisViewModel viewModel = activity.getAnalysisViewModelForTests();
                viewModel.setExecutorForTests(Runnable::run);
                viewModel.setRandomForTests(new Random(5678));
                activity.findViewById(R.id.analyzeButton).performClick();
            });
            shadowOf(Looper.getMainLooper()).idle();
            AtomicReference<String> first = new AtomicReference<>();
            scenario.onActivity(activity -> first.set(displayedGames(activity)));

            scenario.onActivity(activity -> activity.findViewById(R.id.analyzeButton).performClick());
            shadowOf(Looper.getMainLooper()).idle();

            scenario.onActivity(activity -> {
                assertResultVisible(activity);
                assertNotEquals(first.get(), displayedGames(activity));
            });
        }
    }

    @Test
    public void todasAsModalidadesGeramTresJogosComTamanhoCorreto() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                AnalysisViewModel viewModel = activity.getAnalysisViewModelForTests();
                viewModel.setExecutorForTests(Runnable::run);
                viewModel.setRandomForTests(new Random(9876));
            });
            List<Lottery> lotteries = Lotteries.all();
            for (int position = 0; position < lotteries.size(); position++) {
                int selected = position;
                scenario.onActivity(activity -> {
                    ((Spinner) activity.findViewById(R.id.lotterySpinner)).setSelection(selected);
                    activity.findViewById(R.id.analyzeButton).performClick();
                });
                shadowOf(Looper.getMainLooper()).idle();
                scenario.onActivity(activity -> {
                    AnalysisViewModel.AnalysisState state = activity.getAnalysisViewModelForTests()
                            .getState().getValue();
                    assertEquals(lotteries.get(selected).getId(), state.getLotteryId());
                    List<int[]> games = state.getGames();
                    assertEquals(3, games.size());
                    Set<String> differentGames = new HashSet<>();
                    Lottery lottery = lotteries.get(selected);
                    for (int[] game : games) {
                        assertEquals(lottery.getReferenceSize(), game.length);
                        for (int index = 0; index < game.length; index++) {
                            assertTrue(game[index] >= lottery.getMinNumber());
                            assertTrue(game[index] <= lottery.getMaxNumber());
                            if (index > 0) assertTrue(game[index] > game[index - 1]);
                        }
                        differentGames.add(Arrays.toString(game));
                    }
                    assertEquals(3, differentGames.size());
                    assertResultVisible(activity);
                });
            }
        }
    }

    @Test
    public void voltarParaModalidadeNaoReexibeJogosAntigos() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                AnalysisViewModel viewModel = activity.getAnalysisViewModelForTests();
                viewModel.setExecutorForTests(Runnable::run);
                viewModel.setRandomForTests(new Random(1111));
                activity.findViewById(R.id.analyzeButton).performClick();
            });
            shadowOf(Looper.getMainLooper()).idle();
            scenario.onActivity(MainActivityTest::assertResultVisible);

            scenario.onActivity(activity ->
                    ((Spinner) activity.findViewById(R.id.lotterySpinner)).setSelection(1));
            shadowOf(Looper.getMainLooper()).idle();
            scenario.onActivity(activity -> assertEquals(View.GONE,
                    activity.findViewById(R.id.resultsContainer).getVisibility()));

            scenario.onActivity(activity ->
                    ((Spinner) activity.findViewById(R.id.lotterySpinner)).setSelection(0));
            shadowOf(Looper.getMainLooper()).idle();
            scenario.onActivity(activity -> {
                assertEquals(View.GONE, activity.findViewById(R.id.resultsContainer).getVisibility());
                assertEquals(null, activity.getAnalysisViewModelForTests()
                        .getState().getValue().getGames());
            });
        }
    }

    @Test
    public void cartoesApresentamBolasColoridasENumerosParaLeitoresDeTela() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                AnalysisViewModel viewModel = activity.getAnalysisViewModelForTests();
                viewModel.setExecutorForTests(Runnable::run);
                viewModel.setRandomForTests(new Random(1234));
                activity.findViewById(R.id.analyzeButton).performClick();
            });
            shadowOf(Looper.getMainLooper()).idle();
            scenario.onActivity(activity -> {
                GameCardView card = activity.findViewById(R.id.game1Card);
                assertEquals(6, card.getBallCountForTests());
                assertEquals(6, card.getNumbersForTests().length);
                assertEquals(ContextCompat.getColor(activity, R.color.megasena),
                        card.getAccentColorForTests());
                assertTrue(card.getContentDescription().toString().startsWith("Jogo 1: "));
                for (int number : card.getNumbersForTests()) {
                    assertTrue(card.getContentDescription().toString()
                            .contains(String.format("%02d", number)));
                }
            });
        }
    }

    @Test
    public void ultimaAtualizacaoMudaNaTelaQuandoVerificacaoConclui() {
        Context context = androidx.test.core.app.ApplicationProvider.getApplicationContext();
        HistoryUpdateCoordinator.preferences(context).edit().clear().commit();
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            AtomicReference<String> initial = new AtomicReference<>();
            scenario.onActivity(activity -> initial.set(((TextView)
                    activity.findViewById(R.id.lastUpdateText)).getText().toString()));
            scenario.onActivity(activity -> HistoryUpdateCoordinator.preferences(activity).edit()
                    .putLong(HistoryUpdateCoordinator.KEY_LAST_SUCCESS, System.currentTimeMillis())
                    .commit());
            shadowOf(Looper.getMainLooper()).idle();
            scenario.onActivity(activity -> {
                String current = ((TextView) activity.findViewById(R.id.lastUpdateText))
                        .getText().toString();
                assertNotEquals(initial.get(), current);
                assertTrue(current.contains("/"));
            });
        }
    }

    @Test
    public void abrirAgendaVerificacaoImediataESemanal() {
        AtomicInteger immediate = new AtomicInteger();
        AtomicInteger weekly = new AtomicInteger();
        HistoryUpdateScheduler.setBackendForTests(new HistoryUpdateScheduler.Backend() {
            @Override
            public void enqueueNow(Context context, String name, ExistingWorkPolicy policy,
                                   OneTimeWorkRequest request) {
                immediate.incrementAndGet();
            }

            @Override
            public void enqueueWeekly(Context context, String name,
                                      ExistingPeriodicWorkPolicy policy,
                                      PeriodicWorkRequest request) {
                weekly.incrementAndGet();
            }
        });

        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            assertEquals(1, immediate.get());
            assertEquals(1, weekly.get());
        }
    }

    @Test
    public void voltarDoSegundoPlanoAgendaNovaVerificacao() {
        AtomicInteger immediate = new AtomicInteger();
        HistoryUpdateScheduler.setBackendForTests(new HistoryUpdateScheduler.Backend() {
            @Override
            public void enqueueNow(Context context, String name, ExistingWorkPolicy policy,
                                   OneTimeWorkRequest request) {
                immediate.incrementAndGet();
            }

            @Override
            public void enqueueWeekly(Context context, String name,
                                      ExistingPeriodicWorkPolicy policy,
                                      PeriodicWorkRequest request) { }
        });

        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            assertEquals(1, immediate.get());
            scenario.moveToState(Lifecycle.State.CREATED);
            scenario.moveToState(Lifecycle.State.RESUMED);
            assertEquals(2, immediate.get());
        }
    }

    @Test
    public void coresDasModalidadesTemContrasteComNumerosBrancos() {
        Context context = androidx.test.core.app.ApplicationProvider.getApplicationContext();
        int[] colors = {R.color.megasena, R.color.lotofacil, R.color.lotomania,
                R.color.diadesorte};
        for (int color : colors) {
            assertTrue(ColorUtils.calculateContrast(Color.WHITE,
                    ContextCompat.getColor(context, color)) >= 4.5);
        }
    }

    @Test
    public void insetsDasBarrasECorteSaoSomadosAoPaddingRolavel() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                ScrollView root = activity.findViewById(R.id.rootScroll);
                WindowInsets insets = new WindowInsets.Builder()
                        .setInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout(),
                                Insets.of(11, 22, 33, 44))
                        .build();

                root.dispatchApplyWindowInsets(insets);

                assertEquals(11, root.getPaddingLeft());
                assertEquals(22, root.getPaddingTop());
                assertEquals(33, root.getPaddingRight());
                assertEquals(44, root.getPaddingBottom());
                assertFalse(root.getClipToPadding());
            });
        }
    }

    @Test
    @Config(sdk = {26, 27, 35})
    public void tituloFuncionaComoHeadingNasApisSuportadas() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> assertTrue(ViewCompat.isAccessibilityHeading(
                    activity.findViewById(R.id.screenTitle))));
        }
    }

    private static void interceptAccessibilityFocus(MainActivity activity, AtomicBoolean called) {
        activity.findViewById(R.id.game1Card).setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override
            public boolean performAccessibilityAction(View host, int action, Bundle args) {
                if (action == AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS) called.set(true);
                return super.performAccessibilityAction(host, action, args);
            }
        });
    }

    private static int resourceId(MainActivity activity, String name) {
        return activity.getResources().getIdentifier(name, "id", activity.getPackageName());
    }

    private static String displayedGames(MainActivity activity) {
        return activity.findViewById(R.id.game1Card).getContentDescription().toString()
                + activity.findViewById(R.id.game2Card).getContentDescription().toString()
                + activity.findViewById(R.id.game3Card).getContentDescription().toString();
    }

    private static void assertRunning(MainActivity activity) {
        Button button = activity.findViewById(R.id.analyzeButton);
        assertTrue(activity.getAnalysisViewModelForTests().getState().getValue().isRunning());
        assertFalse(button.isEnabled());
        assertFalse(activity.findViewById(R.id.lotterySpinner).isEnabled());
        assertEquals(View.GONE, activity.findViewById(R.id.resultsContainer).getVisibility());
        assertEquals(0, resourceId(activity, "progressBar"));
        assertEquals(0, resourceId(activity, "statusText"));
    }

    private static void assertResultVisible(MainActivity activity) {
        assertEquals(View.VISIBLE, activity.findViewById(R.id.resultsContainer).getVisibility());
        assertEquals(0, resourceId(activity, "progressBar"));
        assertEquals(0, resourceId(activity, "statusText"));
        assertTrue(activity.findViewById(R.id.analyzeButton).isEnabled());
        assertEquals(activity.getString(R.string.analyze),
                ((Button) activity.findViewById(R.id.analyzeButton)).getText().toString());
        assertTrue(activity.findViewById(R.id.game1Card).getContentDescription().length() > 0);
        assertTrue(activity.findViewById(R.id.game2Card).getContentDescription().length() > 0);
        assertTrue(activity.findViewById(R.id.game3Card).getContentDescription().length() > 0);
        assertTrue(activity.findViewById(R.id.game1Card).hasFocus());
    }
}

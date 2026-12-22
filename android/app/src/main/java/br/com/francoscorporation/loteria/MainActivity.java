package br.com.francoscorporation.loteria;

import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.WindowInsets;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.activity.ComponentActivity;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.lifecycle.ViewModelProvider;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import br.com.francoscorporation.loteria.engine.Lotteries;
import br.com.francoscorporation.loteria.engine.Lottery;

public final class MainActivity extends ComponentActivity {
    private static final Locale PORTUGUESE = new Locale("pt", "BR");

    private AnalysisViewModel analysisViewModel;
    private ScrollView rootScroll;
    private Spinner lotterySpinner;
    private Button analyzeButton;
    private LinearLayout resultsContainer;
    private GameCardView[] gameCards;
    private TextView lastUpdateText;
    private SharedPreferences updatePreferences;
    private boolean resultFocusRequested;
    private final SharedPreferences.OnSharedPreferenceChangeListener updateListener =
            (preferences, key) -> {
                if (HistoryUpdateCoordinator.KEY_LAST_SUCCESS.equals(key) && lastUpdateText != null) {
                    lastUpdateText.post(this::renderLastUpdate);
                }
            };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        bindViews();
        applyWindowInsets();
        analysisViewModel = new ViewModelProvider(this).get(AnalysisViewModel.class);

        ArrayAdapter<Lottery> adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, Lotteries.all());
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        lotterySpinner.setAdapter(adapter);
        selectRetainedLottery();
        lotterySpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                analysisViewModel.setSelectedLotteryId(selectedLottery().getId());
                updateModalityAppearance();
                renderAnalysisState(analysisViewModel.getState().getValue());
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
                showReadyState();
            }
        });
        analyzeButton.setOnClickListener(view -> startGeneration());
        analysisViewModel.getState().observe(this, this::renderAnalysisState);
        updateModalityAppearance();

        updatePreferences = HistoryUpdateCoordinator.preferences(this);
        updatePreferences.registerOnSharedPreferenceChangeListener(updateListener);
        renderLastUpdate();
        HistoryUpdateScheduler.scheduleWeekly(this);
        if (savedInstanceState == null) HistoryUpdateScheduler.scheduleOnOpen(this);
    }

    private void bindViews() {
        rootScroll = findViewById(R.id.rootScroll);
        lotterySpinner = findViewById(R.id.lotterySpinner);
        analyzeButton = findViewById(R.id.analyzeButton);
        resultsContainer = findViewById(R.id.resultsContainer);
        lastUpdateText = findViewById(R.id.lastUpdateText);
        gameCards = new GameCardView[]{
                findViewById(R.id.game1Card),
                findViewById(R.id.game2Card),
                findViewById(R.id.game3Card)
        };
        ViewCompat.setAccessibilityHeading(findViewById(R.id.screenTitle), true);
        ViewCompat.setAccessibilityHeading(findViewById(R.id.resultsTitle), true);
    }

    private void applyWindowInsets() {
        int left = rootScroll.getPaddingLeft();
        int top = rootScroll.getPaddingTop();
        int right = rootScroll.getPaddingRight();
        int bottom = rootScroll.getPaddingBottom();
        rootScroll.setOnApplyWindowInsetsListener((view, windowInsets) -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                android.graphics.Insets bars = windowInsets.getInsets(
                        WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                view.setPadding(left + bars.left, top + bars.top,
                        right + bars.right, bottom + bars.bottom);
            } else {
                view.setPadding(left + windowInsets.getSystemWindowInsetLeft(),
                        top + windowInsets.getSystemWindowInsetTop(),
                        right + windowInsets.getSystemWindowInsetRight(),
                        bottom + windowInsets.getSystemWindowInsetBottom());
            }
            return windowInsets;
        });
        rootScroll.requestApplyInsets();
    }

    private void selectRetainedLottery() {
        List<Lottery> lotteries = Lotteries.all();
        String selectedId = analysisViewModel.getSelectedLotteryId();
        for (int index = 0; index < lotteries.size(); index++) {
            if (lotteries.get(index).getId().equals(selectedId)) {
                lotterySpinner.setSelection(index);
                return;
            }
        }
    }

    private Lottery selectedLottery() {
        return (Lottery) lotterySpinner.getSelectedItem();
    }

    private void startGeneration() {
        Lottery lottery = selectedLottery();
        if (lottery != null) analysisViewModel.analyze(lottery);
    }

    private void renderAnalysisState(AnalysisViewModel.AnalysisState state) {
        if (state == null || selectedLottery() == null) return;
        setBusy(state.isRunning());
        if (state.isRunning()) {
            resultsContainer.setVisibility(View.GONE);
            return;
        }
        if (!selectedLottery().getId().equals(state.getLotteryId())) {
            showReadyState();
            return;
        }
        if (state.getError() != null) {
            showReadyState();
            return;
        }
        if (state.getGames() != null) {
            showGames(state.getGames());
            return;
        }
        showReadyState();
    }

    private void showReadyState() {
        resultsContainer.setVisibility(View.GONE);
    }

    private void setBusy(boolean busy) {
        analyzeButton.setEnabled(!busy);
        lotterySpinner.setEnabled(!busy);
        if (busy) resultFocusRequested = false;
    }

    private void showGames(List<int[]> games) {
        if (games.size() != gameCards.length) {
            showReadyState();
            return;
        }
        int accentColor = accentColor(selectedLottery());
        for (int gameIndex = 0; gameIndex < games.size(); gameIndex++) {
            gameCards[gameIndex].setGame(gameIndex + 1, games.get(gameIndex), accentColor);
        }
        boolean focusResult = !resultFocusRequested;
        resultsContainer.setVisibility(View.VISIBLE);
        if (focusResult) {
            resultFocusRequested = true;
            gameCards[0].post(() -> {
                gameCards[0].requestFocus();
                ViewCompat.performAccessibilityAction(gameCards[0],
                        AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS, null);
            });
        }
    }

    private void updateModalityAppearance() {
        int color = selectedLottery() == null
                ? ContextCompat.getColor(this, R.color.purple_700) : accentColor(selectedLottery());
        ViewCompat.setBackgroundTintList(analyzeButton, ColorStateList.valueOf(color));
    }

    private int accentColor(Lottery lottery) {
        int resource;
        switch (lottery.getId()) {
            case "lotofacil":
                resource = R.color.lotofacil;
                break;
            case "lotomania":
                resource = R.color.lotomania;
                break;
            case "diadesorte":
                resource = R.color.diadesorte;
                break;
            default:
                resource = R.color.megasena;
                break;
        }
        return ContextCompat.getColor(this, resource);
    }

    private void renderLastUpdate() {
        long timestamp = updatePreferences.getLong(HistoryUpdateCoordinator.KEY_LAST_SUCCESS, 0L);
        if (timestamp == 0L) {
            lastUpdateText.setText(R.string.update_pending);
            return;
        }
        String date = new SimpleDateFormat("dd/MM/yyyy HH:mm", PORTUGUESE).format(new Date(timestamp));
        lastUpdateText.setText(getString(R.string.last_update, date));
    }

    @Override
    protected void onRestart() {
        super.onRestart();
        HistoryUpdateScheduler.scheduleOnOpen(this);
    }

    @Override
    protected void onDestroy() {
        if (updatePreferences != null) {
            updatePreferences.unregisterOnSharedPreferenceChangeListener(updateListener);
        }
        super.onDestroy();
    }

    AnalysisViewModel getAnalysisViewModelForTests() {
        return analysisViewModel;
    }
}

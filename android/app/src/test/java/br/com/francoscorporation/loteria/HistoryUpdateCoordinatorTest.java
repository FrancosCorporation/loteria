package br.com.francoscorporation.loteria;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.test.core.app.ApplicationProvider;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
public class HistoryUpdateCoordinatorTest {
    private SharedPreferences preferences;

    @Before
    public void setUp() {
        Context context = ApplicationProvider.getApplicationContext();
        preferences = context.getSharedPreferences("history-update-test", Context.MODE_PRIVATE);
        preferences.edit().clear().commit();
    }

    @Test
    public void registraDataSomenteDepoisDeAtualizarAsQuatroModalidades() throws Exception {
        List<String> updated = new ArrayList<>();
        HistoryUpdateCoordinator coordinator = new HistoryUpdateCoordinator(lottery -> {
            updated.add(lottery.getId());
            return 1;
        }, preferences, () -> 1_763_000_000_000L);

        coordinator.updateAll();

        assertEquals(Arrays.asList("megasena", "lotofacil", "lotomania", "diadesorte"), updated);
        assertEquals(1_763_000_000_000L,
                preferences.getLong(HistoryUpdateCoordinator.KEY_LAST_SUCCESS, 0L));
    }

    @Test
    public void falhaNoMeioNaoMarcaVerificacaoComoConcluida() {
        List<String> attempts = new ArrayList<>();
        HistoryUpdateCoordinator coordinator = new HistoryUpdateCoordinator(lottery -> {
            attempts.add(lottery.getId());
            if (lottery.getId().equals("lotofacil")) throw new IOException("sem rede");
            return 0;
        }, preferences, () -> 1_763_000_000_000L);

        assertThrows(IOException.class, coordinator::updateAll);

        assertEquals(Arrays.asList("megasena", "lotofacil", "lotomania", "diadesorte"), attempts);
        assertEquals(0L, preferences.getLong(HistoryUpdateCoordinator.KEY_LAST_SUCCESS, 0L));
    }

    @Test
    public void interrupcaoAbortaSemConsultarAsModalidadesSeguintes() {
        List<String> attempts = new ArrayList<>();
        HistoryUpdateCoordinator coordinator = new HistoryUpdateCoordinator(lottery -> {
            attempts.add(lottery.getId());
            throw new InterruptedException("interrompido");
        }, preferences, () -> 1_763_000_000_000L);

        assertThrows(InterruptedException.class, coordinator::updateAll);

        assertEquals(Arrays.asList("megasena"), attempts);
        assertEquals(0L, preferences.getLong(HistoryUpdateCoordinator.KEY_LAST_SUCCESS, 0L));
    }
}

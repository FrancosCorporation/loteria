package br.com.francoscorporation.loteria;

import android.app.Application;
import android.os.Looper;

import androidx.test.core.app.ApplicationProvider;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.Arrays;
import java.util.Random;

import br.com.francoscorporation.loteria.engine.DrawRecord;
import br.com.francoscorporation.loteria.engine.Lottery;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
public class AnalysisViewModelHistoryTest {
    private static final Lottery TOY = new Lottery("toy", "Fixture", 1, 6, 2, 2);

    @Rule
    public final TemporaryFolder temporary = new TemporaryFolder();

    @Test
    public void historicoSalvoAlimentaGeracaoEMudancaInvalidaPesosEmCache() throws Exception {
        Application application = ApplicationProvider.getApplicationContext();
        HistoryRepository repository = new HistoryRepository(null, temporary.getRoot());
        repository.save(TOY, Arrays.asList(
                new DrawRecord(1, "01/01/2020", new int[]{1, 2}),
                new DrawRecord(2, "02/01/2020", new int[]{1, 2}),
                new DrawRecord(3, "03/01/2020", new int[]{1, 3})));
        AnalysisViewModel viewModel = new AnalysisViewModel(application);
        viewModel.setExecutorForTests(Runnable::run);
        viewModel.setRandomForTests(new Random(42));
        viewModel.setRepositoryForTests(repository);

        viewModel.analyze(TOY);
        shadowOf(Looper.getMainLooper()).idle();
        String firstVersion = viewModel.weightsVersionForTests(TOY.getId());
        assertEquals(repository.getVersion(TOY), firstVersion);
        assertEquals(3, viewModel.getState().getValue().getGames().size());

        repository.save(TOY, Arrays.asList(
                new DrawRecord(1, "01/01/2020", new int[]{1, 2}),
                new DrawRecord(2, "02/01/2020", new int[]{1, 2}),
                new DrawRecord(3, "03/01/2020", new int[]{1, 3}),
                new DrawRecord(4, "04/01/2020", new int[]{5, 6})));
        viewModel.analyze(TOY);

        assertNotEquals(firstVersion, viewModel.weightsVersionForTests(TOY.getId()));
        assertEquals(repository.getVersion(TOY), viewModel.weightsVersionForTests(TOY.getId()));
    }
}

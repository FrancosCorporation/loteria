package br.com.francoscorporation.loteria;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import br.com.francoscorporation.loteria.engine.DrawRecord;
import br.com.francoscorporation.loteria.engine.Lottery;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

public class HistoryUpdaterTest {
    private static final Lottery TOY = new Lottery("toy", "Fixture", 1, 6, 2, 2);
    private static final String API = "https://servicebus2.caixa.gov.br/portaldeloterias/api/toy";

    @Rule
    public final TemporaryFolder temporary = new TemporaryFolder();

    @Test
    public void baixaSomenteLacunasESubstituiDepoisDeValidarTudo() throws Exception {
        HistoryRepository repository = repository();
        repository.save(TOY, Collections.singletonList(record(1, 1, 2)));
        String initialVersion = repository.getVersion(TOY);
        List<String> urls = new ArrayList<>();
        HistoryUpdater updater = new HistoryUpdater(repository, url -> {
            urls.add(url);
            if (url.equals(API)) return apiRecord(3, "03/01/2020", "listaDezenas", 5, 6);
            if (url.equals(API + "/2")) {
                return apiRecord(2, "02/01/2020", "dezenasSorteadasOrdemSorteio", 3, 4);
            }
            throw new AssertionError("URL inesperada: " + url);
        }, millis -> { });

        assertEquals(2, updater.update(TOY));
        assertEquals(Arrays.asList(API, API + "/2"), urls);
        assertEquals(3, repository.read(TOY).getRecords().size());
        assertEquals(3, repository.read(TOY).getRecords().get(2).getNumero());
        assertNotEquals(initialVersion, repository.getVersion(TOY));
    }

    @Test
    public void falhaDuranteDownloadPreservaArquivoAnteriorByteAByte() throws Exception {
        HistoryRepository repository = repository();
        repository.save(TOY, Collections.singletonList(record(1, 1, 2)));
        byte[] original = Files.readAllBytes(repository.fileForTests(TOY).toPath());
        HistoryUpdater updater = new HistoryUpdater(repository, url -> {
            if (url.equals(API)) return apiRecord(3, "03/01/2020", "listaDezenas", 5, 6);
            throw new IOException("sem rede");
        }, millis -> { });

        assertThrows(IOException.class, () -> updater.update(TOY));
        assertTrue(Arrays.equals(original,
                Files.readAllBytes(repository.fileForTests(TOY).toPath())));
        assertEquals(1, repository.read(TOY).getRecords().size());
    }

    @Test
    public void concursoDivergenteOuApiMaisAntigaPreservaHistorico() throws Exception {
        HistoryRepository repository = repository();
        repository.save(TOY, Arrays.asList(record(1, 1, 2), record(2, 3, 4)));
        byte[] original = Files.readAllBytes(repository.fileForTests(TOY).toPath());
        HistoryUpdater divergent = new HistoryUpdater(repository,
                url -> apiRecord(2, "02/01/2020", "listaDezenas", 4, 5), millis -> { });
        assertThrows(IllegalArgumentException.class, () -> divergent.update(TOY));
        assertTrue(Arrays.equals(original,
                Files.readAllBytes(repository.fileForTests(TOY).toPath())));

        HistoryUpdater older = new HistoryUpdater(repository,
                url -> apiRecord(1, "01/01/2020", "listaDezenas", 1, 2), millis -> { });
        assertThrows(IllegalStateException.class, () -> older.update(TOY));
        assertTrue(Arrays.equals(original,
                Files.readAllBytes(repository.fileForTests(TOY).toPath())));
    }

    @Test
    public void registroInvalidoNaoSubstituiNemEsvaziaHistoricoAnterior() throws Exception {
        HistoryRepository repository = repository();
        repository.save(TOY, Collections.singletonList(record(1, 1, 2)));
        byte[] original = Files.readAllBytes(repository.fileForTests(TOY).toPath());

        assertThrows(IllegalArgumentException.class,
                () -> repository.save(TOY, Collections.singletonList(record(2, 3))));

        assertTrue(Arrays.equals(original,
                Files.readAllBytes(repository.fileForTests(TOY).toPath())));
        assertEquals(1, repository.read(TOY).getRecords().size());
    }

    @Test
    public void falhasTemporariasSaoRepetidasComBackoff() throws Exception {
        HistoryRepository repository = repository();
        repository.save(TOY, Collections.singletonList(record(1, 1, 2)));
        List<Long> pauses = new ArrayList<>();
        final int[] attempts = {0};
        HistoryUpdater updater = new HistoryUpdater(repository, url -> {
            if (++attempts[0] < 3) throw new IOException("temporário");
            return apiRecord(1, "01/01/2020", "listaDezenas", 1, 2);
        }, pauses::add);

        assertEquals(0, updater.update(TOY));
        assertEquals(3, attempts[0]);
        assertEquals(Arrays.asList(500L, 1000L), pauses);
    }

    private HistoryRepository repository() {
        return new HistoryRepository(null, temporary.getRoot());
    }

    private static DrawRecord record(int number, int... drawn) {
        return new DrawRecord(number, String.format("%02d/01/2020", number), drawn);
    }

    private static String apiRecord(int number, String date, String field, int... drawn) {
        StringBuilder numbers = new StringBuilder();
        for (int value : drawn) {
            if (numbers.length() > 0) numbers.append(',');
            numbers.append('"').append(String.format("%02d", value)).append('"');
        }
        return "{\"numero\":" + number + ",\"dataApuracao\":\"" + date
                + "\",\"" + field + "\":[" + numbers + "]}";
    }
}

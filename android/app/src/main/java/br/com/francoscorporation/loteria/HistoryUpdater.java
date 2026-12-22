package br.com.francoscorporation.loteria;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import br.com.francoscorporation.loteria.engine.DrawRecord;
import br.com.francoscorporation.loteria.engine.HistoryParser;
import br.com.francoscorporation.loteria.engine.Lottery;

/** Porta o contrato de atualização de lib/collector.js para o armazenamento do Android. */
public final class HistoryUpdater implements HistoryUpdateCoordinator.HistorySync {
    public static final String BASE_API = "https://servicebus2.caixa.gov.br/portaldeloterias/api/";
    private static final Object UPDATE_LOCK = new Object();

    interface Transport {
        String get(String url) throws IOException;
    }

    interface Sleeper {
        void sleep(long millis) throws InterruptedException;
    }

    static final class HttpStatusException extends IOException {
        private final int status;

        HttpStatusException(int status) {
            super("Caixa retornou HTTP " + status + "; atualização não concluída.");
            this.status = status;
        }

        boolean isRetryable() {
            return status == 429 || status >= 500;
        }
    }

    private final HistoryRepository repository;
    private final Transport transport;
    private final Sleeper sleeper;

    public HistoryUpdater(HistoryRepository repository) {
        this(repository, new CaixaHttpTransport(), Thread::sleep);
    }

    HistoryUpdater(HistoryRepository repository, Transport transport, Sleeper sleeper) {
        this.repository = repository;
        this.transport = transport;
        this.sleeper = sleeper;
    }

    public int update(Lottery lottery) throws IOException, InterruptedException {
        synchronized (UPDATE_LOCK) {
            HistoryParser.ParsedHistory loaded = repository.read(lottery);
            List<DrawRecord> current = loaded.getRecords();
            Map<Long, DrawRecord> byId = new TreeMap<>();
            for (DrawRecord record : current) byId.put(record.getNumero(), record);

            DrawRecord latest = fetchRecord(lottery, null);
            if (!current.isEmpty()
                    && current.get(current.size() - 1).getNumero() > latest.getNumero()) {
                throw new IllegalStateException(
                        "A API retornou um concurso anterior ao último registro local.");
            }
            DrawRecord existingLatest = byId.get(latest.getNumero());
            if (existingLatest != null && !existingLatest.equals(latest)) {
                throw new IllegalArgumentException("O concurso " + latest.getNumero()
                        + " da API diverge do histórico local.");
            }

            int downloaded = 0;
            for (long number = 1; number <= latest.getNumero(); number++) {
                if (Thread.currentThread().isInterrupted()) throw new InterruptedException();
                if (byId.containsKey(number)) continue;
                if (number == latest.getNumero()) {
                    byId.put(number, latest);
                } else {
                    sleeper.sleep(100);
                    byId.put(number, fetchRecord(lottery, number));
                }
                downloaded++;
            }
            if (downloaded > 0 || loaded.getInvalidLines() > 0 || loaded.getDuplicates() > 0) {
                repository.save(lottery, new ArrayList<>(byId.values()));
            }
            return downloaded;
        }
    }

    private DrawRecord fetchRecord(Lottery lottery, Long number)
            throws IOException, InterruptedException {
        String url = BASE_API + lottery.getId() + (number == null ? "" : "/" + number);
        for (int attempt = 0; attempt < 3; attempt++) {
            try {
                String payload = transport.get(url);
                return HistoryParser.parseCaixaRecord(payload, lottery, number);
            } catch (IOException error) {
                if (error instanceof HttpStatusException
                        && !((HttpStatusException) error).isRetryable()) throw error;
                if (attempt == 2) throw error;
                sleeper.sleep(500L * (1L << attempt));
            }
        }
        throw new IOException("Falha ao consultar a Caixa.");
    }
}

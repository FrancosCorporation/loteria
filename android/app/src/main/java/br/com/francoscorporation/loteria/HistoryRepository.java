package br.com.francoscorporation.loteria;

import android.content.res.AssetManager;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;

import br.com.francoscorporation.loteria.engine.DrawRecord;
import br.com.francoscorporation.loteria.engine.HistoryParser;
import br.com.francoscorporation.loteria.engine.Lottery;

/** Lê os assets originais e mantém atualizações validadas no armazenamento privado. */
public final class HistoryRepository {
    private final AssetManager assets;
    private final File directory;

    public HistoryRepository(AssetManager assets, File directory) {
        this.assets = assets;
        this.directory = directory;
    }

    public HistoryParser.ParsedHistory read(Lottery lottery) throws IOException {
        File updated = file(lottery);
        if (updated.isFile()) {
            try (Reader reader = Files.newBufferedReader(updated.toPath(), StandardCharsets.UTF_8)) {
                return HistoryParser.parse(reader, lottery);
            }
        }
        if (assets == null) return HistoryParser.parse("", lottery);
        try (InputStream input = assets.open(lottery.getAssetPath());
             Reader reader = new InputStreamReader(input, StandardCharsets.UTF_8)) {
            return HistoryParser.parse(reader, lottery);
        }
    }

    public void save(Lottery lottery, List<DrawRecord> records) throws IOException {
        String content = serialize(records);
        HistoryParser.ParsedHistory parsed = HistoryParser.parse(content, lottery);
        if (parsed.getInvalidLines() > 0) {
            throw new IllegalArgumentException("Histórico com registros inválidos; gravação cancelada.");
        }
        byte[] validated = serialize(parsed.getRecords()).getBytes(StandardCharsets.UTF_8);
        Files.createDirectories(directory.toPath());
        Path target = file(lottery).toPath();
        Path temporary = Files.createTempFile(directory.toPath(), lottery.getId() + "-", ".tmp");
        try {
            try (FileOutputStream output = new FileOutputStream(temporary.toFile())) {
                output.write(validated);
                output.flush();
                output.getFD().sync();
            }
            moveReplacing(temporary, target);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    public String getVersion(Lottery lottery) {
        File updated = file(lottery);
        if (!updated.isFile()) return "asset:" + lottery.getId();
        return updated.lastModified() + ":" + updated.length();
    }

    File fileForTests(Lottery lottery) {
        return file(lottery);
    }

    private File file(Lottery lottery) {
        return new File(directory, lottery.getId() + ".txt");
    }

    private static void moveReplacing(Path source, Path target) throws IOException {
        try {
            Files.move(source, target, StandardCopyOption.ATOMIC_MOVE,
                    StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException error) {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static String serialize(List<DrawRecord> records) {
        StringBuilder content = new StringBuilder();
        for (DrawRecord record : records) {
            content.append("{\"numero\":").append(record.getNumero())
                    .append(",\"data\":\"").append(record.getData()).append("\",\"dezenas\":[");
            int[] numbers = record.getDezenas();
            for (int index = 0; index < numbers.length; index++) {
                if (index > 0) content.append(',');
                content.append(numbers[index]);
            }
            content.append("]}\n");
        }
        return content.toString();
    }
}

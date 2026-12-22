package br.com.francoscorporation.loteria.engine;

import org.junit.Test;

import java.util.Arrays;
import java.util.concurrent.CancellationException;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

public class HistoryParserTest {
    private final Lottery mega = Lotteries.get("megasena");

    @Test
    public void jsonLinesOrdenaDeduplicaERecuperaLinhasValidas() throws Exception {
        String content = draw(3, "03/01/2020", new int[]{1, 2, 3, 4, 5, 6})
                + draw(1, "01/01/2020", new int[]{1, 2, 3, 4, 5, 6})
                + draw(1, "01/01/2020", new int[]{6, 5, 4, 3, 2, 1})
                + "{\"numero\":\n";
        HistoryParser.ParsedHistory loaded = HistoryParser.parse(content, mega);
        assertEquals(2, loaded.getRecords().size());
        assertEquals(1, loaded.getRecords().get(0).getNumero());
        assertEquals(3, loaded.getRecords().get(1).getNumero());
        assertEquals(1, loaded.getInvalidLines());
        assertEquals(1, loaded.getDuplicates());
        assertEquals(2, loaded.getWarnings().size());
    }

    @Test
    public void conflitosEDatasForaDeOrdemAbortam() {
        String conflict = draw(1, "01/01/2020", new int[]{1, 2, 3, 4, 5, 6})
                + draw(1, "01/01/2020", new int[]{7, 8, 9, 10, 11, 12});
        Exception conflictError = assertThrows(IllegalArgumentException.class,
                () -> HistoryParser.parse(conflict, mega));
        assertTrue(conflictError.getMessage().contains("conflitantes"));

        String dates = draw(1, "02/01/2020", new int[]{1, 2, 3, 4, 5, 6})
                + draw(2, "01/01/2020", new int[]{1, 2, 3, 4, 5, 6});
        Exception dateError = assertThrows(IllegalArgumentException.class,
                () -> HistoryParser.parse(dates, mega));
        assertTrue(dateError.getMessage().contains("Datas fora de ordem"));
    }

    @Test
    public void validaFaixaCardinalidadeUnicidadeECalendario() throws Exception {
        int[] valid = {1, 2, 3, 4, 5, 6};
        assertThrows(IllegalArgumentException.class, () -> HistoryParser.validateRecord(
                1, "01/01/2020", new int[]{1, 1, 3, 4, 5, 6}, mega));
        assertThrows(IllegalArgumentException.class, () -> HistoryParser.validateRecord(
                1, "01/01/2020", new int[]{0, 2, 3, 4, 5, 6}, mega));
        assertThrows(IllegalArgumentException.class, () -> HistoryParser.validateRecord(
                1, "01/01/2020", new int[]{1, 2, 3, 4, 5, 61}, mega));
        assertThrows(IllegalArgumentException.class, () -> HistoryParser.validateRecord(
                1, "01/01/2020", new int[]{1, 2, 3}, mega));
        assertThrows(IllegalArgumentException.class, () -> HistoryParser.validateRecord(
                1, "31/02/2020", valid, mega));
        HistoryParser.ParsedHistory fractional = HistoryParser.parse(
                draw(1, "01/01/2020", valid).replace("\"numero\":1", "\"numero\":1.5"), mega);
        assertEquals(1, fractional.getInvalidLines());
        assertTrue(fractional.getRecords().isEmpty());
        HistoryParser.validateRecord(1, "29/02/2020", valid, mega);
    }

    @Test
    public void lotomaniaAceitaZeroExigeVinteSorteadasECinquentaNaReferencia() {
        Lottery lotomania = Lotteries.get("lotomania");
        int[] draw = new int[20];
        Arrays.setAll(draw, index -> index);
        DrawRecord record = HistoryParser.validateRecord(1, "01/01/2020", draw, lotomania);
        assertEquals(0, record.getDezenas()[0]);
        assertEquals(50, lotomania.getReferenceSize());
        int[] with100 = draw.clone();
        with100[19] = 100;
        assertThrows(IllegalArgumentException.class, () -> HistoryParser.validateRecord(
                1, "01/01/2020", with100, lotomania));
        assertThrows(IllegalArgumentException.class, () -> HistoryParser.validateRecord(
                1, "01/01/2020", new int[50], lotomania));
    }

    @Test
    public void dezenasSaoNormalizadasEmOrdemCrescente() {
        DrawRecord record = HistoryParser.validateRecord(1, "01/01/2020",
                new int[]{60, 1, 30, 2, 10, 20}, mega);
        assertArrayEquals(new int[]{1, 2, 10, 20, 30, 60}, record.getDezenas());
    }

    @Test
    public void escapeUnicodeAceitaSomenteDigitosHexadecimaisAscii() throws Exception {
        String validDate = draw(1, "01/01/2020", new int[]{1, 2, 3, 4, 5, 6});
        String asciiEscapes = validDate.replace("2020",
                "\\" + "u0032" + "\\" + "u0030" + "\\" + "u0032" + "\\" + "u0030");
        assertEquals(1, HistoryParser.parse(asciiEscapes, mega).getRecords().size());

        String fullwidthEscapes = validDate.replace("2020", "\\" + "u００３２");
        HistoryParser.ParsedHistory rejected = HistoryParser.parse(fullwidthEscapes, mega);
        assertTrue(rejected.getRecords().isEmpty());
        assertEquals(1, rejected.getInvalidLines());
        assertTrue(rejected.getWarnings().get(0).contains("escape Unicode inválido"));
    }

    @Test
    public void parserRespeitaCancelamentoCooperativo() {
        Thread.currentThread().interrupt();
        try {
            assertThrows(CancellationException.class, () -> HistoryParser.parse(
                    draw(1, "01/01/2020", new int[]{1, 2, 3, 4, 5, 6}), mega));
        } finally {
            assertTrue(Thread.interrupted());
        }
    }

    private static String draw(int number, String date, int[] numbers) {
        StringBuilder json = new StringBuilder("{\"numero\":").append(number)
                .append(",\"data\":\"").append(date).append("\",\"dezenas\":[");
        for (int index = 0; index < numbers.length; index++) {
            if (index > 0) json.append(',');
            json.append(numbers[index]);
        }
        return json.append("]}\n").toString();
    }
}

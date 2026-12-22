package br.com.francoscorporation.loteria.engine;

import java.util.Arrays;

public final class DrawRecord {
    private final long numero;
    private final String data;
    private final long epochDay;
    private final int[] dezenas;

    public DrawRecord(long numero, String data, int[] dezenas) {
        if (numero < 1) throw new IllegalArgumentException("número do concurso inválido");
        this.numero = numero;
        this.data = data;
        this.epochDay = HistoryParser.parseDate(data);
        this.dezenas = dezenas == null ? null : dezenas.clone();
        if (this.dezenas != null) Arrays.sort(this.dezenas);
    }

    public long getNumero() { return numero; }
    public String getData() { return data; }
    long getEpochDay() { return epochDay; }

    public int[] getDezenas() { return dezenas.clone(); }
    int[] dezenasInternal() { return dezenas; }

    @Override
    public boolean equals(Object other) {
        if (this == other) return true;
        if (!(other instanceof DrawRecord)) return false;
        DrawRecord that = (DrawRecord) other;
        return numero == that.numero && data.equals(that.data)
                && Arrays.equals(dezenas, that.dezenas);
    }

    @Override
    public int hashCode() {
        return 31 * (31 * Long.hashCode(numero) + data.hashCode()) + Arrays.hashCode(dezenas);
    }
}

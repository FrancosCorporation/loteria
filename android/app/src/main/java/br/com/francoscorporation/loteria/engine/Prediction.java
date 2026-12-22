package br.com.francoscorporation.loteria.engine;

public final class Prediction {
    private final int[] dezenas;
    private final double[] probabilidades;

    Prediction(int[] dezenas, double[] probabilidades) {
        this.dezenas = dezenas.clone();
        this.probabilidades = probabilidades == null ? null : probabilidades.clone();
    }

    public int[] getDezenas() { return dezenas.clone(); }

    /** Pode ser null para estratégias que só produzem ranking. */
    public double[] getProbabilidades() {
        return probabilidades == null ? null : probabilidades.clone();
    }

    double[] probabilidadesInternal() { return probabilidades; }
}

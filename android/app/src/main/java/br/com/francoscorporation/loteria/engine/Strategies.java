package br.com.francoscorporation.loteria.engine;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public final class Strategies {
    static final double PRIOR = 100.0;

    public static final class Spec {
        private final String id;
        private final String name;
        private final Integer window;
        private final Integer halfLife;

        Spec(String id, String name, Integer window, Integer halfLife) {
            this.id = id;
            this.name = name;
            this.window = window;
            this.halfLife = halfLife;
        }

        public String getId() { return id; }
        public String getName() { return name; }
        Integer getWindow() { return window; }
        Integer getHalfLife() { return halfLife; }
    }

    private static final List<Spec> SPECS = Collections.unmodifiableList(Arrays.asList(
            new Spec("uniforme", "Uniforme (referência)", null, null),
            new Spec("frequencia_historica", "Frequência histórica", null, null),
            new Spec("frequencia_20", "Frequência dos últimos 20", 20, null),
            new Spec("frequencia_50", "Frequência dos últimos 50", 50, null),
            new Spec("frequencia_100", "Frequência dos últimos 100", 100, null),
            new Spec("frequencia_200", "Frequência dos últimos 200", 200, null),
            new Spec("frequencia_500", "Frequência dos últimos 500", 500, null),
            new Spec("decaimento_50", "Decaimento com meia-vida de 50", null, 50),
            new Spec("decaimento_200", "Decaimento com meia-vida de 200", null, 200),
            new Spec("frio_historico", "Dezenas frias no histórico", null, null),
            new Spec("atraso", "Maiores atrasos atuais", null, null),
            new Spec("repetir_anterior", "Repetir dezenas do concurso anterior", null, null),
            new Spec("markov", "Transição condicionada ao concurso anterior", null, null),
            new Spec("pares_anterior", "Coocorrência com o concurso anterior", null, null),
            new Spec("coocorrencia_gulosa", "Construção gulosa por coocorrência", null, null),
            new Spec("ensemble", "Ensemble histórico e últimos 100", null, null)
    ));

    private Strategies() {}

    public static List<Spec> all() { return SPECS; }

    public static List<String> ids() {
        List<String> ids = new ArrayList<>();
        for (Spec spec : SPECS) ids.add(spec.id);
        return Collections.unmodifiableList(ids);
    }

    public static Spec get(String id) {
        for (Spec spec : SPECS) {
            if (spec.id.equals(id)) return spec;
        }
        throw new IllegalArgumentException("Estratégia desconhecida: " + id + ".");
    }

    public static StrategyModel create(Lottery config, String id) {
        return new StrategyModel(config, get(id));
    }
}

package br.com.francoscorporation.loteria.engine;

import java.util.Collections;
import java.util.List;
import java.util.Map;

public final class AnalysisReport {
    public static final class Segment {
        private final int concursos;
        private final long primeiroConcurso;
        private final long ultimoConcurso;

        Segment(int concursos, long primeiroConcurso, long ultimoConcurso) {
            this.concursos = concursos;
            this.primeiroConcurso = primeiroConcurso;
            this.ultimoConcurso = ultimoConcurso;
        }

        public int getConcursos() { return concursos; }
        public long getPrimeiroConcurso() { return primeiroConcurso; }
        public long getUltimoConcurso() { return ultimoConcurso; }
    }

    public static final class ModelSummary {
        private final String id;
        private final String nome;
        private final int concursos;
        private final double mediaAcertos;
        private final Double brierMedio;
        private final int[] distribuicaoAcertos;

        ModelSummary(String id, String nome, int concursos, double mediaAcertos,
                     Double brierMedio, int[] distribuicaoAcertos) {
            this.id = id;
            this.nome = nome;
            this.concursos = concursos;
            this.mediaAcertos = mediaAcertos;
            this.brierMedio = brierMedio;
            this.distribuicaoAcertos = distribuicaoAcertos.clone();
        }

        public String getId() { return id; }
        public String getNome() { return nome; }
        public int getConcursos() { return concursos; }
        public double getMediaAcertos() { return mediaAcertos; }
        public Double getBrierMedio() { return brierMedio; }
        public int[] getDistribuicaoAcertos() { return distribuicaoAcertos.clone(); }
    }

    public static final class PairedComparison {
        private final double media;
        private final double erroPadrao;
        private final double inferior;
        private final double superior;

        PairedComparison(double media, double erroPadrao, double inferior, double superior) {
            this.media = media;
            this.erroPadrao = erroPadrao;
            this.inferior = inferior;
            this.superior = superior;
        }

        public double getMedia() { return media; }
        public double getErroPadrao() { return erroPadrao; }
        public double getInferior() { return inferior; }
        public double getSuperior() { return superior; }
    }

    private final String status;
    private final int minimoConcursos;
    private final int concursosDisponiveis;
    private final String selectedId;
    private final Segment treino;
    private final Segment validacao;
    private final Segment teste;
    private final List<ModelSummary> validacaoModelos;
    private final Map<String, ModelSummary> testeModelos;
    private final double mediaTeoricaUniforme;
    private final PairedComparison comparacaoAcertos;
    private final int[] combinacaoSeguinte;
    private final String conclusao;

    private AnalysisReport(String status, int minimoConcursos, int concursosDisponiveis,
                           String selectedId, Segment treino, Segment validacao, Segment teste,
                           List<ModelSummary> validacaoModelos,
                           Map<String, ModelSummary> testeModelos,
                           double mediaTeoricaUniforme, PairedComparison comparacaoAcertos,
                           int[] combinacaoSeguinte, String conclusao) {
        this.status = status;
        this.minimoConcursos = minimoConcursos;
        this.concursosDisponiveis = concursosDisponiveis;
        this.selectedId = selectedId;
        this.treino = treino;
        this.validacao = validacao;
        this.teste = teste;
        this.validacaoModelos = validacaoModelos == null ? null
                : Collections.unmodifiableList(validacaoModelos);
        this.testeModelos = testeModelos == null ? null : Collections.unmodifiableMap(testeModelos);
        this.mediaTeoricaUniforme = mediaTeoricaUniforme;
        this.comparacaoAcertos = comparacaoAcertos;
        this.combinacaoSeguinte = combinacaoSeguinte == null ? null : combinacaoSeguinte.clone();
        this.conclusao = conclusao;
    }

    static AnalysisReport insufficient(int size) {
        return new AnalysisReport("dados_insuficientes", 100, size, null,
                null, null, null, null, null, Double.NaN, null, null, null);
    }

    static AnalysisReport completed(int size, String selectedId, Segment treino,
                                    Segment validacao, Segment teste,
                                    List<ModelSummary> validacaoModelos,
                                    Map<String, ModelSummary> testeModelos,
                                    double mediaTeoricaUniforme,
                                    PairedComparison comparacaoAcertos,
                                    int[] combinacaoSeguinte, String conclusao) {
        return new AnalysisReport("concluido", 100, size, selectedId, treino, validacao,
                teste, validacaoModelos, testeModelos, mediaTeoricaUniforme,
                comparacaoAcertos, combinacaoSeguinte, conclusao);
    }

    public String getStatus() { return status; }
    public boolean isConcluded() { return "concluido".equals(status); }
    public int getMinimoConcursos() { return minimoConcursos; }
    public int getConcursosDisponiveis() { return concursosDisponiveis; }
    public String getSelectedId() { return selectedId; }
    public Segment getTreino() { return treino; }
    public Segment getValidacao() { return validacao; }
    public Segment getTeste() { return teste; }
    public List<ModelSummary> getValidacaoModelos() { return validacaoModelos; }
    public Map<String, ModelSummary> getTesteModelos() { return testeModelos; }
    public double getMediaTeoricaUniforme() { return mediaTeoricaUniforme; }
    public PairedComparison getComparacaoAcertos() { return comparacaoAcertos; }
    public int[] getCombinacaoSeguinte() { return combinacaoSeguinte.clone(); }
    public String getConclusao() { return conclusao; }

    public ModelSummary getSelectedValidation() {
        for (ModelSummary summary : validacaoModelos) {
            if (summary.id.equals(selectedId)) return summary;
        }
        throw new IllegalStateException("Resumo do campeão ausente.");
    }

    public ModelSummary getSelectedTest() { return testeModelos.get(selectedId); }
    public ModelSummary getUniformTest() { return testeModelos.get("uniforme"); }
}

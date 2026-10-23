'use strict';

const { historyMetadata, normalizeRecords } = require('./history');
const { theoreticalDistribution, descriptiveStatistics } = require('./statistics');
const { evaluateHistory } = require('./evaluation');
const { historicalPatterns } = require('./patterns');

const METHODOLOGY_VERSION = 2;

function buildReport(records, config, warnings = []) {
  records = normalizeRecords(records, config);
  return {
    versaoMetodologia: METHODOLOGY_VERSION,
    loteria: config.id,
    nome: config.name,
    fonteRegras: config.source,
    base: historyMetadata(records),
    avisosLeitura: warnings,
    teoria: theoreticalDistribution(config),
    estatisticasDescritivas: descriptiveStatistics(records, config),
    padroesHistoricos: historicalPatterns(records, config),
    avaliacao: evaluateHistory(records, config),
    limites: [
      'Análise educacional. Resultados passados não tornam uma combinação mais provável em sorteios justos.',
      'Uma métrica por dezena não representa a chance de acertar todas as dezenas.',
      'O último concurso local e sua data indicam a cobertura; atualização com a API é uma etapa explícita.',
      'O SHA-256 identifica os dados analisados, sem certificar sua autenticidade na origem.',
    ],
  };
}

function formatReport(report, { details = false } = {}) {
  const number = value => value.toLocaleString('pt-BR', { maximumFractionDigits: 2 });
  const percentage = value => {
    if (value === null) return 'sem dados';
    if (value > 0 && value * 100 < 0.01) return '<0,01%';
    return number(value * 100) + '%';
  };
  const { base, teoria: theory, avaliacao: evaluation } = report;
  const lines = [
    `\nANÁLISE ESTATÍSTICA — ${report.nome}`,
    `Base local: ${number(base.concursos)} concursos; último: ${base.ultimoConcurso ?? 'nenhum'} (${base.ultimaData ?? 'sem data'}).`,
    `Concursos ausentes até o último registro: ${base.concursosAusentes}.`,
    `Identificador SHA-256: ${base.sha256}`,
    '\nPROBABILIDADES TEÓRICAS',
    `Universo: ${theory.tamanhoUniverso}; sorteadas: ${theory.dezenasSorteadas}; conjunto de referência: ${theory.tamanhoConjuntoReferencia}.`,
    `Coincidências esperadas por acaso: ${number(theory.coincidenciasEsperadas)}.`,
    theory.observacao,
    'Coincidências | Probabilidade (%) | Aproximadamente 1 em',
  ];
  for (const row of theory.distribuicao.filter(row => row.probabilidade > 0)) {
    lines.push(`${String(row.acertos).padStart(12)} | ${(row.probabilidade * 100).toFixed(8).padStart(17)} | ${number(row.umEm)}`);
  }
  const patterns = report.padroesHistoricos;
  if (patterns) {
    const repetition = patterns.repeticoes;
    lines.push('\nPADRÕES OBSERVADOS NO HISTÓRICO',
      `Pares de concursos consecutivos analisados: ${number(repetition.paresConsecutivos)}; transições ignoradas por lacuna: ${repetition.transicoesIgnoradasPorLacuna}.`,
      `Média de dezenas repetidas: ${repetition.mediaObservada === null ? 'sem dados' : number(repetition.mediaObservada)}; referência uniforme: ${number(repetition.mediaSobHipoteseUniforme)}.`,
      `Mínimo matemático de dezenas repetidas entre dois sorteios: ${repetition.minimoMatematico}. Média não é mínimo garantido.`,
      'Repetidas | Pares observados | Frequência observada | Referência uniforme');
    for (const row of repetition.distribuicao.filter(row => row.paresObservados || row.probabilidadeSobHipoteseUniforme > 0)) {
      lines.push(`${row.dezenasRepetidas} | ${row.paresObservados} | ${percentage(row.proporcaoObservada)} | ${percentage(row.probabilidadeSobHipoteseUniforme)}`);
    }
    lines.push(
      `Taxa observada de reaparecimento entre dezenas que saíram no anterior: ${percentage(repetition.saiuNoConcursoAnterior.proporcaoObservada)}.`,
      `Taxa observada de aparecimento entre dezenas ausentes no anterior: ${percentage(repetition.naoSaiuNoConcursoAnterior.proporcaoObservada)}.`,
      `Dezenas sem nenhuma ocorrência no histórico: ${patterns.ausenciaAtual.semOcorrenciasNoHistorico.length}.`,
      `Coocorrências calculadas para todos os ${number(patterns.coocorrencias.totalParesPossiveis)} pares de dezenas; detalhes no JSON.`,
      `Soma média observada: ${patterns.estrutura.soma.mediaObservada === null ? 'sem dados' : number(patterns.estrutura.soma.mediaObservada)}; referência uniforme: ${number(patterns.estrutura.soma.mediaSobHipoteseUniforme)}.`,
      'As referências uniformes são hipóteses de comparação. As frequências acima não são probabilidades futuras.',
    );
    if (details) {
      const periods = patterns.frequenciasPorPeriodo;
      lines.push('\nFREQUÊNCIAS E AUSÊNCIAS POR DEZENA — ORDEM NUMÉRICA',
        `Primeira metade: ${periods.primeiraMetade.concursos} registros; segunda: ${periods.segundaMetade.concursos}; recentes: ${periods.ultimos100Registros.concursos}.`,
        'Dezena | Ocorrências | Histórico (%) | 1ª metade (%) | 2ª metade (%) | Últimos até 100 (%) | Ausência atual');
      report.estatisticasDescritivas.frequencias.forEach((row, i) => {
        const absence = patterns.ausenciaAtual.porDezena[i];
        lines.push(`${String(row.dezena).padStart(2, '0')} | ${row.ocorrencias} | ${percentage(row.proporcaoObservada)} | ${percentage(periods.primeiraMetade.frequencias[i].proporcaoObservada)} | ${percentage(periods.segundaMetade.frequencias[i].proporcaoObservada)} | ${percentage(periods.ultimos100Registros.frequencias[i].proporcaoObservada)} | ${absence.contagemEhLimiteInferior ? 'ao menos ' : ''}${absence.concursosConsecutivosSemAparecer}`);
      });
      lines.push(patterns.ausenciaAtual.observacao,
        'Paridade (pares/ímpares) | Concursos | Frequência observada | Referência uniforme');
      for (const row of patterns.estrutura.paridade.filter(row => row.concursosObservados || row.probabilidadeSobHipoteseUniforme > 0)) {
        lines.push(`${row.pares}/${row.impares} | ${row.concursosObservados} | ${percentage(row.proporcaoObservada)} | ${percentage(row.probabilidadeSobHipoteseUniforme)}`);
      }
      lines.push('Maior sequência consecutiva no resultado | Concursos | Frequência observada');
      for (const row of patterns.estrutura.maiorSequenciaConsecutiva.filter(row => row.concursosObservados)) {
        lines.push(`${row.comprimento} | ${row.concursosObservados} | ${percentage(row.proporcaoObservada)}`);
      }
    }
  }
  lines.push('\nAVALIAÇÃO CRONOLÓGICA');
  if (evaluation.status === 'dados_insuficientes') {
    lines.push(`São necessários pelo menos ${evaluation.minimoConcursos} concursos válidos para avaliar modelos.`);
  } else {
    lines.push(
      `Treino: ${evaluation.treino.concursos}; validação: ${evaluation.validacao.concursos}; teste final: ${evaluation.teste.concursos}.`,
      evaluation.metrica,
      'Modelo | Brier na validação | Brier no teste',
    );
    for (const model of evaluation.modelos) {
      lines.push(`${model.nome} | ${model.brierValidacao.toFixed(8)} | ${model.brierTeste.toFixed(8)}`);
    }
    const selected = evaluation.modelos.find(model => model.id === evaluation.modeloSelecionadoNaValidacao);
    const interval = selected.diferencaVsUniforme.intervalo95Aproximado;
    lines.push(`Diferença de Brier (selecionado menos uniforme), intervalo de 95% aproximado: [${interval.inferior.toFixed(8)}, ${interval.superior.toFixed(8)}].`,
      'Intervalo exploratório por concurso, com hipótese de independência; valores negativos favorecem o modelo.');
    lines.push(`Modelo selecionado antes do teste: ${evaluation.modeloSelecionadoNaValidacao}.`, evaluation.conclusao);
  }
  if (report.avisosLeitura.length) lines.push('\nAVISOS DO HISTÓRICO', ...report.avisosLeitura);
  lines.push('\n' + report.limites[0], report.limites[1]);
  return lines.join('\n');
}

module.exports = { METHODOLOGY_VERSION, buildReport, formatReport };

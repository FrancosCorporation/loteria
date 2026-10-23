'use strict';

const { normalizeRecords } = require('./history');

// These choices are fixed before evaluating the final chronological partition.
const MODELS = Object.freeze([
  Object.freeze({ id: 'uniforme', name: 'Uniforme (referência)', window: null, prior: 0 }),
  Object.freeze({ id: 'frequencia_historica', name: 'Frequência histórica suavizada', window: null, prior: 100 }),
  Object.freeze({ id: 'frequencia_100', name: 'Frequência dos últimos 100 concursos suavizada', window: 100, prior: 100 }),
]);

function createModel(config, specification) {
  const counts = Array(config.population).fill(0);
  const queue = [];
  let observations = 0;
  const base = config.drawSize / config.population;
  return {
    predict() {
      if (specification.id === 'uniforme' || !observations) return counts.map(() => base);
      return counts.map(count => (count + specification.prior * base)
        / (observations + specification.prior));
    },
    observe(record) {
      if (specification.id === 'uniforme') return;
      for (const number of record.dezenas) counts[number - config.minNumber]++;
      observations++;
      if (specification.window) {
        queue.push(record);
        if (queue.length > specification.window) {
          for (const number of queue.shift().dezenas) counts[number - config.minNumber]--;
          observations--;
        }
      }
    },
  };
}

function brierScore(probabilities, drawn, config) {
  if (probabilities.length !== config.population
    || probabilities.some(p => !Number.isFinite(p) || p < 0 || p > 1)) {
    throw new Error('Vetor de probabilidades inválido.');
  }
  const present = new Set(drawn);
  return probabilities.reduce((sum, probability, i) => {
    const actual = present.has(i + config.minNumber) ? 1 : 0;
    return sum + (probability - actual) ** 2;
  }, 0) / config.population;
}

const mean = values => values.reduce((sum, value) => sum + value, 0) / values.length;

function pairedDifference(candidate, reference) {
  if (candidate.length !== reference.length || candidate.length < 2) {
    throw new Error('A comparação pareada exige pelo menos dois concursos comuns.');
  }
  const differences = candidate.map((value, i) => value - reference[i]);
  const average = mean(differences);
  const variance = differences.reduce((sum, d) => sum + (d - average) ** 2, 0) / (differences.length - 1);
  const standardError = Math.sqrt(variance / differences.length);
  return {
    media: average,
    erroPadrao: standardError,
    intervalo95Aproximado: {
      inferior: average - 1.96 * standardError,
      superior: average + 1.96 * standardError,
    },
    metodo: 'Diferença pareada de Brier (modelo menos uniforme), por concurso; aproximação normal, assumindo concursos independentes. Dependência temporal pode alterar a cobertura.',
  };
}

function segment(records, start, end) {
  return {
    concursos: end - start,
    primeiroConcurso: records[start].numero,
    ultimoConcurso: records[end - 1].numero,
  };
}

function evaluateHistory(input, config) {
  const records = normalizeRecords(input, config);
  if (records.length < 100) {
    return { status: 'dados_insuficientes', minimoConcursos: 100, concursosDisponiveis: records.length };
  }
  const trainingEnd = Math.floor(records.length * 0.6);
  const validationEnd = Math.floor(records.length * 0.8);
  const evaluations = MODELS.map(specification => ({
    specification,
    model: createModel(config, specification),
    validationScores: [],
    testScores: [],
  }));

  for (let i = 0; i < validationEnd; i++) {
    for (const evaluation of evaluations) {
      if (i >= trainingEnd) {
        evaluation.validationScores.push(brierScore(evaluation.model.predict(), records[i].dezenas, config));
      }
      // Observe only after scoring this contest.
      evaluation.model.observe(records[i]);
    }
  }

  // Selection happens before the first held-out outcome is scored. Ties keep the reference.
  let selected = evaluations[0];
  for (const evaluation of evaluations.slice(1)) {
    if (mean(evaluation.validationScores) < mean(selected.validationScores) - 1e-12) selected = evaluation;
  }

  for (let i = validationEnd; i < records.length; i++) {
    for (const evaluation of evaluations) {
      evaluation.testScores.push(brierScore(evaluation.model.predict(), records[i].dezenas, config));
      evaluation.model.observe(records[i]);
    }
  }

  const baseline = mean(evaluations[0].testScores);
  const selectedComparison = pairedDifference(selected.testScores, evaluations[0].testScores);
  let conclusion;
  if (selected.specification.id === 'uniforme') {
    conclusion = 'A validação selecionou a referência uniforme; não foi demonstrada vantagem preditiva.';
  } else if (selectedComparison.media >= 0) {
    conclusion = 'O modelo selecionado não superou a referência uniforme no teste final.';
  } else if (selectedComparison.intervalo95Aproximado.superior >= 0) {
    conclusion = 'A pequena diferença de Brier a favor do modelo é compatível com flutuação no intervalo aproximado. Não foi demonstrada vantagem preditiva.';
  } else {
    conclusion = 'O modelo selecionado teve Brier menor neste teste histórico, inclusive no intervalo aproximado. É necessário avaliar dados futuros independentes; isso não demonstra previsão da combinação completa.';
  }
  return {
    status: 'concluido',
    protocolo: 'Divisão cronológica 60/20/20. Cada resultado só entra no modelo após sua avaliação.',
    metrica: 'Brier binário médio por dezena e concurso; menor é melhor. Não é percentual de acertos.',
    treino: segment(records, 0, trainingEnd),
    validacao: segment(records, trainingEnd, validationEnd),
    teste: segment(records, validationEnd, records.length),
    modeloSelecionadoNaValidacao: selected.specification.id,
    modelos: evaluations.map(evaluation => ({
      id: evaluation.specification.id,
      nome: evaluation.specification.name,
      janelaConcursos: evaluation.specification.window,
      pesoPriorUniforme: evaluation.specification.prior,
      brierValidacao: mean(evaluation.validationScores),
      brierTeste: mean(evaluation.testScores),
      habilidadeVsUniforme: 1 - mean(evaluation.testScores) / baseline,
      diferencaVsUniforme: pairedDifference(evaluation.testScores, evaluations[0].testScores),
    })),
    conclusao: conclusion,
    limites: [
      'As probabilidades avaliadas são marginais por dezena, não da combinação inteira.',
      'Os modelos atualizam contagens após cada concurso; especificações e seleção ficam fixas durante o teste.',
      'Repetir ajustes após consultar o teste elimina sua independência; novos ajustes exigem novos dados.',
      'Diferenças pequenas podem ser flutuações; não são evidência de falha no sorteio ou garantia de desempenho.',
    ],
  };
}

module.exports = { MODELS, createModel, brierScore, pairedDifference, evaluateHistory };

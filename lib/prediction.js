'use strict';

const { normalizeRecords } = require('./history');
const { createModel, brierScore, pairedDifference } = require('./evaluation');

const PRIOR = 100;
const specification = (id, name, extra = {}) => Object.freeze({ id, name, ...extra });

// Ordem, hiperparâmetros e desempates são fixos antes da avaliação do teste.
const STRATEGIES = Object.freeze([
  specification('uniforme', 'Uniforme (referência)'),
  specification('frequencia_historica', 'Frequência histórica'),
  specification('frequencia_20', 'Frequência dos últimos 20', { window: 20 }),
  specification('frequencia_50', 'Frequência dos últimos 50', { window: 50 }),
  specification('frequencia_100', 'Frequência dos últimos 100', { window: 100 }),
  specification('frequencia_200', 'Frequência dos últimos 200', { window: 200 }),
  specification('frequencia_500', 'Frequência dos últimos 500', { window: 500 }),
  specification('decaimento_50', 'Decaimento com meia-vida de 50', { halfLife: 50 }),
  specification('decaimento_200', 'Decaimento com meia-vida de 200', { halfLife: 200 }),
  specification('frio_historico', 'Dezenas frias no histórico'),
  specification('atraso', 'Maiores atrasos atuais'),
  specification('repetir_anterior', 'Repetir dezenas do concurso anterior'),
  specification('markov', 'Transição condicionada ao concurso anterior'),
  specification('pares_anterior', 'Coocorrência com o concurso anterior'),
  specification('coocorrencia_gulosa', 'Construção gulosa por coocorrência'),
  specification('ensemble', 'Ensemble histórico e últimos 100'),
]);

const mean = values => values.reduce((sum, value) => sum + value, 0) / values.length;

function getSpecification(id) {
  const found = STRATEGIES.find(item => item.id === id);
  if (!found) throw new Error(`Estratégia desconhecida: ${id}.`);
  return found;
}

function rankedNumbers(scores, config, ascending = false) {
  return Array.from({ length: config.population }, (_, index) => index)
    .sort((a, b) => (ascending ? scores[a] - scores[b] : scores[b] - scores[a]) || a - b)
    .slice(0, config.referenceSize)
    .map(index => index + config.minNumber)
    .sort((a, b) => a - b);
}

function prediction(probabilities, config, ascending = false, exposeProbabilities = true) {
  return {
    dezenas: rankedNumbers(probabilities, config, ascending),
    probabilidades: exposeProbabilities ? probabilities : null,
  };
}

function createStrategy(config, id) {
  const spec = getSpecification(id);
  const base = config.drawSize / config.population;
  if (id === 'uniforme') {
    const probabilities = Array(config.population).fill(base);
    return {
      predict: () => prediction(probabilities, config),
      observe: () => {},
    };
  }

  const historical = createModel(config, {
    id: 'frequencia_historica', window: null, prior: PRIOR,
  });
  const recent = spec.window || id === 'ensemble'
    ? createModel(config, { id, window: spec.window || 100, prior: PRIOR })
    : null;
  const population = config.population;
  const decayWeights = Array(population).fill(0);
  const lastSeen = Array(population).fill(-1);
  const transitionWins = Array.from({ length: 2 }, () => Array(population).fill(0));
  const transitionTotals = Array.from({ length: 2 }, () => Array(population).fill(0));
  const needsPairs = id === 'pares_anterior' || id === 'coocorrencia_gulosa';
  const pairWins = needsPairs
    ? Array.from({ length: population }, () => Array(population).fill(0))
    : null;
  const pairTotals = Array(population).fill(0);
  const decay = spec.halfLife ? 0.5 ** (1 / spec.halfLife) : null;
  let effectiveObservations = 0;
  let observations = 0;
  let previous = null;

  function conditionalFromPrevious(marginal) {
    if (!previous || previous.size === 0) return marginal;
    const previousIndices = [...previous].map(number => number - config.minNumber);
    return marginal.map((probability, target) => {
      const estimates = previousIndices.map(source => (
        pairWins[source][target] + PRIOR * probability
      ) / (pairTotals[source] + PRIOR));
      return mean(estimates);
    });
  }

  function greedyPrediction(marginal) {
    const selected = [];
    const available = new Set(Array.from({ length: population }, (_, index) => index));
    while (selected.length < config.referenceSize) {
      let best = null;
      let bestScore = -Infinity;
      for (const candidate of available) {
        let score = marginal[candidate];
        if (selected.length) {
          const conditional = selected.map(source => (
            pairWins[source][candidate] + PRIOR * marginal[candidate]
          ) / (pairTotals[source] + PRIOR));
          score += mean(conditional);
        }
        if (score > bestScore || (score === bestScore && candidate < best)) {
          best = candidate;
          bestScore = score;
        }
      }
      selected.push(best);
      available.delete(best);
    }
    return {
      dezenas: selected.map(index => index + config.minNumber).sort((a, b) => a - b),
      probabilidades: null,
    };
  }

  return {
    predict() {
      if (spec.window) return prediction(recent.predict(), config);
      const marginal = historical.predict();
      switch (id) {
        case 'frequencia_historica':
          return prediction(marginal, config);
        case 'decaimento_50':
        case 'decaimento_200': {
          if (!effectiveObservations) return prediction(Array(population).fill(base), config);
          const probabilities = decayWeights.map(weight => (
            weight + PRIOR * base
          ) / (effectiveObservations + PRIOR));
          return prediction(probabilities, config);
        }
        case 'frio_historico':
          return prediction(marginal, config, true, false);
        case 'atraso': {
          const delays = lastSeen.map(last => observations - last);
          return prediction(delays, config, false, false);
        }
        case 'repetir_anterior': {
          const scores = marginal.map((probability, index) => probability
            + (previous?.has(index + config.minNumber) ? 2 : 0));
          return prediction(scores, config, false, false);
        }
        case 'markov': {
          if (!previous) return prediction(marginal, config);
          const probabilities = marginal.map((probability, index) => {
            const state = previous.has(index + config.minNumber) ? 1 : 0;
            return (transitionWins[state][index] + PRIOR * probability)
              / (transitionTotals[state][index] + PRIOR);
          });
          return prediction(probabilities, config);
        }
        case 'pares_anterior':
          return prediction(conditionalFromPrevious(marginal), config);
        case 'coocorrencia_gulosa':
          return greedyPrediction(marginal);
        case 'ensemble':
          return prediction(marginal.map((probability, index) => (
            probability + recent.predict()[index]
          ) / 2), config);
        default:
          throw new Error(`Estratégia desconhecida: ${id}.`);
      }
    },

    observe(record) {
      const current = new Set(record.dezenas);
      if (id === 'markov' && previous) {
        for (let index = 0; index < population; index++) {
          const state = previous.has(index + config.minNumber) ? 1 : 0;
          transitionTotals[state][index]++;
          if (current.has(index + config.minNumber)) transitionWins[state][index]++;
        }
      }
      if (id === 'pares_anterior' && previous) {
        for (const source of previous) {
          const sourceIndex = source - config.minNumber;
          pairTotals[sourceIndex]++;
          for (const target of current) pairWins[sourceIndex][target - config.minNumber]++;
        }
      }
      if (id === 'coocorrencia_gulosa') {
        for (const source of record.dezenas) {
          const sourceIndex = source - config.minNumber;
          pairTotals[sourceIndex]++;
          for (const target of record.dezenas) {
            if (source !== target) pairWins[sourceIndex][target - config.minNumber]++;
          }
        }
      }
      if (decay !== null) {
        effectiveObservations = effectiveObservations * decay + 1;
        for (let index = 0; index < population; index++) decayWeights[index] *= decay;
        for (const number of record.dezenas) decayWeights[number - config.minNumber]++;
      }
      for (const number of record.dezenas) lastSeen[number - config.minNumber] = observations;
      historical.observe(record);
      recent?.observe(record);
      previous = current;
      observations++;
    },
  };
}

function runNormalized(records, config, options = {}) {
  const strategyIds = options.strategyIds || STRATEGIES.map(item => item.id);
  const start = options.start ?? Math.floor(records.length * 0.6);
  const end = options.end ?? records.length;
  if (!Number.isSafeInteger(start) || !Number.isSafeInteger(end)
    || start < 0 || start >= end || end > records.length) {
    throw new Error('Intervalo cronológico de avaliação inválido.');
  }
  const evaluations = strategyIds.map(id => ({
    id,
    model: createStrategy(config, id),
    hits: [],
    brierScores: [],
    games: [],
  }));

  for (let index = 0; index < end; index++) {
    for (const evaluation of evaluations) {
      if (index >= start) {
        const predicted = evaluation.model.predict();
        const drawn = new Set(records[index].dezenas);
        evaluation.games.push(predicted.dezenas);
        evaluation.hits.push(predicted.dezenas.reduce(
          (hits, number) => hits + (drawn.has(number) ? 1 : 0), 0,
        ));
        if (predicted.probabilidades) {
          evaluation.brierScores.push(brierScore(
            predicted.probabilidades, records[index].dezenas, config,
          ));
        }
      }
      // O resultado atual só entra no estado depois da predição e da pontuação.
      evaluation.model.observe(records[index]);
    }
  }
  return evaluations.map(({ model, ...result }) => result);
}

function runWalkForward(input, config, options = {}) {
  return runNormalized(normalizeRecords(input, config), config, options);
}

function selectChampion(validation) {
  if (!validation.length) throw new Error('A seleção exige ao menos uma estratégia avaliada.');
  let selected = validation[0];
  for (const candidate of validation.slice(1)) {
    const hitDifference = mean(candidate.hits) - mean(selected.hits);
    if (hitDifference > 1e-12) {
      selected = candidate;
    } else if (Math.abs(hitDifference) <= 1e-12
      && candidate.brierScores?.length && selected.brierScores?.length
      && mean(candidate.brierScores) < mean(selected.brierScores) - 1e-12) {
      selected = candidate;
    }
  }
  return selected.id;
}

function summarize(evaluation, config) {
  const distribution = Array(config.drawSize + 1).fill(0);
  for (const hits of evaluation.hits) distribution[hits]++;
  return {
    id: evaluation.id,
    nome: getSpecification(evaluation.id).name,
    concursos: evaluation.hits.length,
    mediaAcertos: mean(evaluation.hits),
    brierMedio: evaluation.brierScores.length === evaluation.hits.length && evaluation.hits.length
      ? mean(evaluation.brierScores)
      : null,
    distribuicaoAcertos: distribution,
  };
}

function segment(records, start, end) {
  return {
    concursos: end - start,
    primeiroConcurso: records[start].numero,
    ultimoConcurso: records[end - 1].numero,
  };
}

function evaluatePredictionHistory(input, config) {
  const records = normalizeRecords(input, config);
  if (records.length < 100) {
    return {
      status: 'dados_insuficientes',
      minimoConcursos: 100,
      concursosDisponiveis: records.length,
    };
  }
  const trainingEnd = Math.floor(records.length * 0.6);
  const validationEnd = Math.floor(records.length * 0.8);
  const validation = runNormalized(records, config, { start: trainingEnd, end: validationEnd });
  const selectedId = selectChampion(validation);
  const testIds = [...new Set(['uniforme', selectedId])];
  const test = runNormalized(records, config, {
    start: validationEnd, end: records.length, strategyIds: testIds,
  });
  const selectedTest = test.find(item => item.id === selectedId);
  const uniformTest = test.find(item => item.id === 'uniforme');
  const comparison = pairedDifference(selectedTest.hits, uniformTest.hits);
  comparison.metodo = 'Diferença pareada de acertos (modelo menos uniforme), por concurso; aproximação normal, assumindo concursos independentes. Dependência temporal pode alterar a cobertura.';

  const finalModel = createStrategy(config, selectedId);
  for (const record of records) finalModel.observe(record);
  let conclusion;
  if (selectedId === 'uniforme') {
    conclusion = 'A validação selecionou a referência uniforme; não foi demonstrada vantagem preditiva.';
  } else if (comparison.media <= 0) {
    conclusion = 'O campeão da validação não superou a referência uniforme em acertos no teste final.';
  } else if (comparison.intervalo95Aproximado.inferior <= 0) {
    conclusion = 'A diferença de acertos a favor do campeão é compatível com flutuação no intervalo aproximado; não foi demonstrada vantagem preditiva.';
  } else {
    conclusion = 'O campeão teve mais acertos neste teste histórico, inclusive no intervalo aproximado. A confirmação exige concursos futuros independentes; isso não garante desempenho nem prêmio.';
  }

  return {
    status: 'concluido',
    protocolo: 'Divisão cronológica 60/20/20. Seleção por acertos na validação; somente campeão e uniforme são pontuados no teste. Cada concurso entra nos modelos somente após sua avaliação.',
    metricaSelecao: 'Maior média de acertos na validação; Brier marginal como desempate quando disponível; ordem pré-registrada por fim.',
    treino: segment(records, 0, trainingEnd),
    validacao: segment(records, trainingEnd, validationEnd),
    teste: segment(records, validationEnd, records.length),
    modeloSelecionadoNaValidacao: selectedId,
    validacaoModelos: validation.map(item => summarize(item, config)),
    testeModelos: Object.fromEntries(test.map(item => [item.id, summarize(item, config)])),
    mediaTeoricaUniforme: config.referenceSize * config.drawSize / config.population,
    comparacaoAcertos: comparison,
    combinacaoSeguinte: finalModel.predict().dezenas,
    conclusao: conclusion,
    limites: [
      'Acertos médios não representam probabilidade de prêmio nem retorno financeiro.',
      'As dezenas do mesmo concurso são dependentes; a incerteza é calculada por concurso, não por dezena.',
      'A seleção entre 16 candidatos pode sobreajustar a validação; somente dados posteriores preservados confirmam generalização.',
      'Nenhuma estratégia altera as probabilidades de um sorteio uniforme e independente.',
    ],
  };
}

module.exports = {
  STRATEGIES, createStrategy, runWalkForward, selectChampion, evaluatePredictionHistory,
};

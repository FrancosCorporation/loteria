'use strict';

const test = require('node:test');
const assert = require('node:assert/strict');
const {
  STRATEGIES,
  createStrategy,
  runWalkForward,
  selectChampion,
  evaluatePredictionHistory,
} = require('../lib/prediction');
const { brierScore } = require('../lib/evaluation');

const toy = {
  id: 'toy', name: 'Fixture', minNumber: 1, maxNumber: 6,
  population: 6, drawSize: 2, referenceSize: 3,
};

function record(index, drawn) {
  const date = new Date(Date.UTC(2020, 0, index));
  const day = String(date.getUTCDate()).padStart(2, '0');
  const month = String(date.getUTCMonth() + 1).padStart(2, '0');
  return { numero: index, data: `${day}/${month}/${date.getUTCFullYear()}`, dezenas: drawn };
}

function fixture(length = 120) {
  return Array.from({ length }, (_, offset) => {
    const first = offset % toy.population + toy.minNumber;
    const second = (offset * 2 + 1) % toy.population + toy.minNumber;
    const fallback = first === toy.maxNumber ? first - 1 : first + 1;
    return record(offset + 1, first === second ? [first, fallback] : [first, second]);
  });
}

function mean(values) {
  return values.reduce((sum, value) => sum + value, 0) / values.length;
}

test('as 16 estratégias pré-registradas produzem jogos válidos e determinísticos', () => {
  assert.equal(STRATEGIES.length, 16);
  assert.deepEqual(STRATEGIES.map(strategy => strategy.id), [
    'uniforme', 'frequencia_historica', 'frequencia_20', 'frequencia_50',
    'frequencia_100', 'frequencia_200', 'frequencia_500', 'decaimento_50',
    'decaimento_200', 'frio_historico', 'atraso', 'repetir_anterior', 'markov',
    'pares_anterior', 'coocorrencia_gulosa', 'ensemble',
  ]);
  for (const specification of STRATEGIES) {
    const model = createStrategy(toy, specification.id);
    for (const item of fixture(12)) model.observe(item);
    const first = model.predict();
    const second = model.predict();
    assert.deepEqual(first, second, specification.id);
    assert.equal(first.dezenas.length, toy.referenceSize, specification.id);
    assert.equal(new Set(first.dezenas).size, toy.referenceSize, specification.id);
    assert.ok(first.dezenas.every(number => Number.isInteger(number)
      && number >= toy.minNumber && number <= toy.maxNumber), specification.id);
    assert.deepEqual(first.dezenas, [...first.dezenas].sort((a, b) => a - b), specification.id);
    if (first.probabilidades) {
      assert.equal(first.probabilidades.length, toy.population, specification.id);
      assert.ok(Number.isFinite(brierScore(first.probabilidades, [1, 2], toy)), specification.id);
    }
  }
});

test('uniforme é um conjunto fixo e frequência aprende somente com observações', () => {
  const uniform = createStrategy(toy, 'uniforme');
  assert.deepEqual(uniform.predict().dezenas, [1, 2, 3]);
  uniform.observe(record(1, [5, 6]));
  assert.deepEqual(uniform.predict().dezenas, [1, 2, 3]);

  const frequency = createStrategy(toy, 'frequencia_historica');
  for (let i = 1; i <= 10; i++) frequency.observe(record(i, [4, 5]));
  assert.ok(frequency.predict().dezenas.includes(4));
  assert.ok(frequency.predict().dezenas.includes(5));
});

test('walk-forward não usa concursos posteriores nem avalia antes de observar', () => {
  const records = fixture(30);
  const options = { start: 10, end: 20, strategyIds: STRATEGIES.map(strategy => strategy.id) };
  const complete = runWalkForward(records, toy, options);
  const truncated = runWalkForward(records.slice(0, 20), toy, options);
  assert.deepEqual(complete, truncated);
  assert.equal(complete.length, STRATEGIES.length);
  for (const result of complete) {
    assert.equal(result.hits.length, 10);
    assert.equal(result.games.length, 10);
    assert.ok(result.hits.every(hits => hits >= 0 && hits <= toy.drawSize));
  }
});

test('campeão usa média de acertos, Brier só no desempate e ordem pré-registrada por fim', () => {
  const rows = [
    { id: 'uniforme', hits: [1, 1], brierScores: [0.4, 0.4] },
    { id: 'frequencia_historica', hits: [2, 0], brierScores: [0.3, 0.3] },
    { id: 'frequencia_20', hits: [0, 2], brierScores: [0.2, 0.2] },
  ];
  assert.equal(selectChampion(rows), 'frequencia_20');
  rows[2].hits = [2, 1];
  assert.equal(selectChampion(rows), 'frequencia_20');
  rows[1].hits = [3, 1];
  assert.equal(selectChampion(rows), 'frequencia_historica');
});

test('avaliação 60/20/20 congela a seleção e testa somente campeão e uniforme', () => {
  const records = fixture();
  const report = evaluatePredictionHistory(records, toy);
  assert.equal(report.status, 'concluido');
  assert.equal(report.treino.concursos, 72);
  assert.equal(report.validacao.concursos, 24);
  assert.equal(report.teste.concursos, 24);
  assert.equal(report.validacaoModelos.length, 16);
  assert.ok(STRATEGIES.some(strategy => strategy.id === report.modeloSelecionadoNaValidacao));
  assert.deepEqual(Object.keys(report.testeModelos).sort(), ['uniforme', report.modeloSelecionadoNaValidacao].sort());
  assert.equal(report.testeModelos[report.modeloSelecionadoNaValidacao].concursos, 24);
  assert.equal(report.combinacaoSeguinte.length, toy.referenceSize);
  assert.equal(report.mediaTeoricaUniforme, 1);
  const selectedValidation = report.validacaoModelos.find(row => row.id === report.modeloSelecionadoNaValidacao);
  for (const row of report.validacaoModelos) {
    assert.ok(selectedValidation.mediaAcertos >= row.mediaAcertos - 1e-12);
  }
  assert.ok(Number.isFinite(report.comparacaoAcertos.media));
  assert.ok(Number.isFinite(report.comparacaoAcertos.intervalo95Aproximado.inferior));
  assert.equal(report.testeModelos.uniforme.distribuicaoAcertos.reduce((sum, count, hits) => sum + count * hits, 0)
    / report.testeModelos.uniforme.concursos, report.testeModelos.uniforme.mediaAcertos);
});

test('o resultado atual não alimenta a predição antes de ser pontuado', () => {
  const result = runWalkForward([record(1, [5, 6])], toy, {
    start: 0, end: 1, strategyIds: ['frequencia_historica'],
  });
  assert.deepEqual(result[0].games[0], [1, 2, 3]);
  assert.deepEqual(result[0].hits, [0]);
});

test('alterar somente o teste preserva seleção, treino e toda a validação', () => {
  const records = fixture();
  const original = evaluatePredictionHistory(records, toy);
  const changed = records.map((item, index) => index < 96 ? item : {
    ...item,
    dezenas: [(index + 2) % toy.population + 1, (index + 4) % toy.population + 1],
  });
  const modified = evaluatePredictionHistory(changed, toy);
  assert.equal(modified.modeloSelecionadoNaValidacao, original.modeloSelecionadoNaValidacao);
  assert.deepEqual(modified.validacaoModelos, original.validacaoModelos);
  assert.deepEqual(modified.treino, original.treino);
  assert.deepEqual(modified.validacao, original.validacao);
});

test('janela móvel descarta exatamente as observações mais antigas', () => {
  const recent = createStrategy(toy, 'frequencia_20');
  const historical = createStrategy(toy, 'frequencia_historica');
  for (let index = 1; index <= 20; index++) {
    recent.observe(record(index, [4, 5]));
    historical.observe(record(index, [4, 5]));
  }
  for (let index = 21; index <= 40; index++) {
    recent.observe(record(index, [1, 2]));
    historical.observe(record(index, [1, 2]));
  }
  assert.deepEqual(recent.predict().dezenas, [1, 2, 3]);
  assert.deepEqual(historical.predict().dezenas, [1, 2, 4]);
});

test('decaimento usa a meia-vida e o prior pré-registrados', () => {
  const model = createStrategy(toy, 'decaimento_50');
  const decay = 0.5 ** (1 / 50);
  model.observe(record(1, [5, 6]));
  model.observe(record(2, [5, 6]));
  const probabilities = model.predict().probabilidades;
  const base = toy.drawSize / toy.population;
  const mass = 1 + decay;
  const expectedDrawn = (mass + 100 * base) / (mass + 100);
  const expectedAbsent = (100 * base) / (mass + 100);
  assert.ok(Math.abs(probabilities[4] - expectedDrawn) < 1e-12);
  assert.ok(Math.abs(probabilities[0] - expectedAbsent) < 1e-12);
});

test('Markov condiciona a transição à presença no concurso anterior', () => {
  const model = createStrategy(toy, 'markov');
  model.observe(record(1, [1, 2]));
  model.observe(record(2, [1, 2]));
  const marginal = (2 + 100 * toy.drawSize / toy.population) / 102;
  const expectedPresent = (1 + 100 * marginal) / 101;
  const absentMarginal = (100 * toy.drawSize / toy.population) / 102;
  const expectedAbsent = (100 * absentMarginal) / 101;
  const probabilities = model.predict().probabilidades;
  assert.ok(Math.abs(probabilities[0] - expectedPresent) < 1e-12);
  assert.ok(Math.abs(probabilities[2] - expectedAbsent) < 1e-12);
});

test('ensemble é a média exata das probabilidades histórica e dos últimos 100', () => {
  const ensemble = createStrategy(toy, 'ensemble');
  const historical = createStrategy(toy, 'frequencia_historica');
  const recent = createStrategy(toy, 'frequencia_100');
  for (const item of fixture(8)) {
    ensemble.observe(item);
    historical.observe(item);
    recent.observe(item);
  }
  const actual = ensemble.predict().probabilidades;
  const longTerm = historical.predict().probabilidades;
  const shortTerm = recent.predict().probabilidades;
  actual.forEach((probability, index) => {
    assert.ok(Math.abs(probability - (longTerm[index] + shortTerm[index]) / 2) < 1e-12);
  });
});

test('histórico curto e limites inválidos são recusados sem métricas vazias', () => {
  assert.deepEqual(evaluatePredictionHistory(fixture(99), toy), {
    status: 'dados_insuficientes', minimoConcursos: 100, concursosDisponiveis: 99,
  });
  assert.throws(() => runWalkForward(fixture(10), toy, { start: 9, end: 9 }), /intervalo/i);
  assert.throws(() => createStrategy(toy, 'inexistente'), /estratégia desconhecida/i);
});

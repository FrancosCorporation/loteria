'use strict';

const test = require('node:test');
const assert = require('node:assert/strict');
const { getLottery } = require('../lib/lotteries');
const { combinations, theoreticalDistribution, descriptiveStatistics } = require('../lib/statistics');
const { MODELS, createModel, brierScore, pairedDifference, evaluateHistory } = require('../lib/evaluation');
const { buildReport } = require('../lib/report');

const toy = { id: 'toy', name: 'Fixture', minNumber: 1, maxNumber: 4, population: 4, drawSize: 2, referenceSize: 2 };
function record(index, drawn = [1, 2]) {
  const date = new Date(Date.UTC(2020, 0, index));
  const formatted = [date.getUTCDate(), date.getUTCMonth() + 1].map(n => String(n).padStart(2, '0'));
  return { numero: index, data: [...formatted, date.getUTCFullYear()].join('/'), dezenas: drawn };
}
function close(actual, expected, epsilon = 1e-12) {
  assert.ok(Math.abs(actual - expected) < epsilon, `${actual} != ${expected}`);
}

test('contagens combinatórias são exatas além do limite de inteiros Number', () => {
  assert.equal(combinations(25, 15), 3268760n);
  assert.equal(combinations(60, 6), 50063860n);
  assert.equal(combinations(31, 7), 2629575n);
  assert.equal(combinations(100, 20), 535983370403809682970n);
  assert.equal(combinations(100, -1), 0n);
  assert.equal(combinations(2, 3), 0n);
  assert.throws(() => combinations(3.5, 1));
});
test('distribuição de coincidências coincide com enumeração exaustiva de um universo pequeno', () => {
  const expectedCounts = [0, 0, 0];
  for (let a = 1; a <= 4; a++) {
    for (let b = a + 1; b <= 4; b++) expectedCounts[[a, b].filter(n => n <= 2).length]++;
  }
  const distribution = theoreticalDistribution(toy);
  assert.equal(distribution.resultadosPossiveis, '6');
  assert.deepEqual(distribution.distribuicao.map(r => Number(r.resultadosFavoraveis)), expectedCounts);
  close(distribution.distribuicao.reduce((sum, row) => sum + row.probabilidade, 0), 1);
});

test('probabilidades oficiais e média da hipergeométrica nas quatro modalidades', () => {
  for (const id of ['lotofacil', 'megasena', 'lotomania', 'diadesorte']) {
    const config = getLottery(id);
    const theory = theoreticalDistribution(config);
    close(theory.distribuicao.reduce((sum, r) => sum + r.probabilidade, 0), 1);
    close(theory.distribuicao.reduce((sum, r) => sum + r.acertos * r.probabilidade, 0), theory.coincidenciasEsperadas);
    const favorableSum = theory.distribuicao.reduce((sum, r) => sum + BigInt(r.resultadosFavoraveis), 0n);
    assert.equal(favorableSum.toString(), theory.resultadosPossiveis);
  }
  const lotofacil = theoreticalDistribution(getLottery('lotofacil'));
  close(lotofacil.distribuicao.at(-1).umEm, 3268760, 1e-8);
  close(lotofacil.coincidenciasEsperadas, 9);
  const lotomania = theoreticalDistribution(getLottery('lotomania'));
  close(lotomania.distribuicao[0].probabilidade, lotomania.distribuicao[20].probabilidade);
  assert.equal(Math.trunc(lotomania.distribuicao[20].umEm), 11372635);
  assert.match(theoreticalDistribution(getLottery('diadesorte')).observacao, /Mês de Sorte/);
});

test('Brier mede erro das probabilidades e não taxa de acerto', () => {
  close(brierScore([0.1, 0.9, 0.8, 0.3], [2, 3], toy), 0.0375);
  close(brierScore([0.5, 0.5, 0.5, 0.5], [1, 2], toy), 0.25);
  assert.throws(() => brierScore([NaN, 0, 0, 0], [1, 2], toy));
});

test('incerteza é calculada em pares por concurso, sem tratar dezenas dependentes como amostras independentes', () => {
  const comparison = pairedDifference([0.1, 0.2, 0.3], [0.2, 0.2, 0.2]);
  close(comparison.media, 0);
  close(comparison.erroPadrao, Math.sqrt(0.01 / 3));
  assert.ok(comparison.intervalo95Aproximado.inferior < 0);
  assert.ok(comparison.intervalo95Aproximado.superior > 0);
  assert.throws(() => pairedDifference([0.1], [0.2]));
});

test('a referência uniforme tem o mesmo Brier para qualquer sorteio válido', () => {
  for (const id of ['lotofacil', 'megasena', 'lotomania', 'diadesorte']) {
    const config = getLottery(id);
    const p = config.drawSize / config.population;
    const model = createModel(config, MODELS[0]);
    const drawn = Array.from({ length: config.drawSize }, (_, i) => config.minNumber + i);
    close(brierScore(model.predict(), drawn, config), p * (1 - p));
  }
});

test('suavização mantém probabilidades válidas e soma marginal igual às dezenas sorteadas', () => {
  for (const specification of MODELS) {
    const model = createModel(toy, specification);
    for (let i = 1; i <= 250; i++) model.observe(record(i, i % 2 ? [1, 2] : [3, 4]));
    const probabilities = model.predict();
    close(probabilities.reduce((a, b) => a + b), 2);
    assert.ok(probabilities.every(p => p > 0 && p < 1));
  }
});

test('janela móvel descarta observações antigas', () => {
  const model = createModel(toy, MODELS[2]);
  for (let i = 1; i <= 100; i++) model.observe(record(i, [1, 2]));
  for (let i = 101; i <= 200; i++) model.observe(record(i, [3, 4]));
  assert.deepEqual(model.predict(), [0.25, 0.25, 0.75, 0.75]);
});

test('alterar concursos futuros não muda a seleção nem as métricas da validação', () => {
  const original = Array.from({ length: 150 }, (_, i) => record(i + 1));
  const changed = original.map((r, i) => i < 120 ? r : { ...r, dezenas: [3, 4] });
  const first = evaluateHistory(original, toy);
  const second = evaluateHistory(changed, toy);
  assert.equal(first.modeloSelecionadoNaValidacao, second.modeloSelecionadoNaValidacao);
  assert.deepEqual(first.modelos.map(m => m.brierValidacao), second.modelos.map(m => m.brierValidacao));
  assert.equal(first.treino.concursos, 90);
  assert.equal(first.validacao.primeiroConcurso, 91);
  assert.equal(first.teste.primeiroConcurso, 121);
  assert.ok(second.modelos[1].brierTeste > second.modelos[0].brierTeste);
  assert.match(second.conclusao, /não superou/);
});

test('primeiro concurso do teste é pontuado antes de alimentar contagens', () => {
  const records = Array.from({ length: 100 }, (_, i) => record(i + 1, i < 80 ? [1, 2] : [3, 4]));
  const evaluation = evaluateHistory(records, toy);
  // Independently compute historical-model probabilities from previous contests only.
  let total = 0;
  for (let i = 80; i < 100; i++) {
    const seenNew = i - 80;
    const pOld = (80 + 50) / (i + 100);
    const pNew = (seenNew + 50) / (i + 100);
    total += (2 * pOld ** 2 + 2 * (pNew - 1) ** 2) / 4;
  }
  close(evaluation.modelos[1].brierTeste, total / 20);
});

test('análise insuficiente é explícita e relatórios são determinísticos sem mutar entradas', () => {
  const records = [record(1, [2, 1])];
  const copy = structuredClone(records);
  assert.equal(evaluateHistory(records, toy).status, 'dados_insuficientes');
  const a = buildReport(records, toy);
  const b = buildReport(records, toy);
  assert.deepEqual(a, b);
  assert.deepEqual(records, copy);
  assert.equal(a.base.sha256.length, 64);
  assert.equal(descriptiveStatistics(records, toy).frequencias.reduce((sum, r) => sum + r.ocorrencias, 0), 2);
});

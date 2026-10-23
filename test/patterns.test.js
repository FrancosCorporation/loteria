'use strict';

const test = require('node:test');
const assert = require('node:assert/strict');
const { historicalPatterns } = require('../lib/patterns');
const { buildReport, formatReport } = require('../lib/report');
const { getLottery } = require('../lib/lotteries');
const { loadHistory } = require('../lib/history');
const path = require('node:path');

const config = { id: 'toy', name: 'Fixture', minNumber: 1, maxNumber: 4, population: 4, drawSize: 2, referenceSize: 2 };
const draw = (numero, dezenas) => ({ numero, data: `${String(numero).padStart(2, '0')}/01/2020`, dezenas });
const close = (actual, expected) => assert.ok(Math.abs(actual - expected) < 1e-12, `${actual} != ${expected}`);

test('repetições e taxas condicionais são contadas sem atravessar lacunas', () => {
  const patterns = historicalPatterns([
    draw(1, [1, 2]), draw(2, [2, 3]), draw(4, [1, 4]), draw(5, [1, 4]),
  ], config);
  const repetition = patterns.repeticoes;
  assert.equal(repetition.paresConsecutivos, 2);
  assert.equal(repetition.transicoesIgnoradasPorLacuna, 1);
  assert.deepEqual(repetition.distribuicao.map(r => r.paresObservados), [0, 1, 1]);
  close(repetition.mediaObservada, 1.5);
  close(repetition.mediaSobHipoteseUniforme, 1);
  assert.equal(repetition.saiuNoConcursoAnterior.oportunidades, 4);
  assert.equal(repetition.saiuNoConcursoAnterior.ocorrenciasNoSeguinte, 3);
  close(repetition.saiuNoConcursoAnterior.proporcaoObservada, 0.75);
  close(repetition.naoSaiuNoConcursoAnterior.proporcaoObservada, 0.25);
});

test('ausência atual após lacuna é um limite inferior quando o último aparecimento ficou antes dela', () => {
  const patterns = historicalPatterns([
    draw(1, [1, 2]), draw(2, [2, 3]), draw(4, [1, 4]), draw(5, [1, 4]),
  ], config);
  assert.equal(patterns.ausenciaAtual.primeiroConcursoDoBlocoContinuo, 4);
  const rows = patterns.ausenciaAtual.porDezena;
  assert.equal(rows[0].concursosConsecutivosSemAparecer, 0);
  assert.equal(rows[0].contagemEhLimiteInferior, false);
  assert.equal(rows[1].concursosConsecutivosSemAparecer, 2);
  assert.equal(rows[1].ultimoConcursoObservado, 2);
  assert.equal(rows[1].contagemEhLimiteInferior, true);
});

test('coocorrências incluem todos os pares, inclusive os nunca observados, sem contar em dobro', () => {
  const patterns = historicalPatterns([draw(1, [2, 1]), draw(2, [2, 3]), draw(3, [1, 2])], config);
  assert.equal(patterns.coocorrencias.totalParesPossiveis, 6);
  assert.equal(patterns.coocorrencias.pares.reduce((sum, row) => sum + row.ocorrencias, 0), 3);
  assert.deepEqual(patterns.coocorrencias.pares.find(r => r.dezenas.join(',') === '1,2'), {
    dezenas: [1, 2], ocorrencias: 2, proporcaoObservada: 2 / 3,
  });
  assert.equal(patterns.coocorrencias.pares.find(r => r.dezenas.join(',') === '3,4').ocorrencias, 0);
  close(patterns.coocorrencias.probabilidadeSobHipoteseUniformePorPar, 1 / 6);
});

test('períodos usam denominadores próprios e não modificam os registros de entrada', () => {
  const records = [draw(1, [1, 2]), draw(2, [1, 2]), draw(3, [3, 4])];
  const original = structuredClone(records);
  const periods = historicalPatterns(records, config).frequenciasPorPeriodo;
  assert.equal(periods.primeiraMetade.concursos, 1);
  assert.equal(periods.segundaMetade.concursos, 2);
  close(periods.primeiraMetade.frequencias[0].proporcaoObservada, 1);
  close(periods.segundaMetade.frequencias[0].proporcaoObservada, 0.5);
  assert.equal(periods.ultimos100Registros.concursos, 3);
  assert.deepEqual(records, original);
});

test('paridade, somas e maior sequência coincidem com resultados conhecidos', () => {
  const structure = historicalPatterns([draw(1, [1, 2]), draw(2, [2, 4]), draw(3, [3, 4])], config).estrutura;
  assert.deepEqual(structure.paridade.map(r => r.concursosObservados), [0, 2, 1]);
  close(structure.paridade.reduce((sum, row) => sum + row.probabilidadeSobHipoteseUniforme, 0), 1);
  assert.equal(structure.soma.minimaObservada, 3);
  assert.equal(structure.soma.maximaObservada, 7);
  close(structure.soma.mediaObservada, 16 / 3);
  close(structure.soma.mediaSobHipoteseUniforme, 5);
  assert.deepEqual(structure.maiorSequenciaConsecutiva.map(r => r.concursosObservados), [1, 2]);
});

test('base vazia ou com um concurso não produz taxas fictícias de transição', () => {
  const empty = historicalPatterns([], config);
  assert.equal(empty.repeticoes.mediaObservada, null);
  assert.equal(empty.estrutura.soma.minimaObservada, null);
  assert.deepEqual(empty.ausenciaAtual.semOcorrenciasNoHistorico, [1, 2, 3, 4]);
  const single = historicalPatterns([draw(1, [1, 2])], config);
  assert.equal(single.repeticoes.naoSaiuNoConcursoAnterior.proporcaoObservada, null);
  assert.deepEqual(single.ausenciaAtual.semOcorrenciasNoHistorico, [3, 4]);
});

test('Lotomania usa 20 sorteadas para repetições, e inclui 00 em paridade e coocorrência', () => {
  const lottery = getLottery('lotomania');
  const record = draw(1, Array.from({ length: 20 }, (_, i) => i));
  const patterns = historicalPatterns([record], lottery);
  assert.equal(patterns.repeticoes.mediaSobHipoteseUniforme, 4);
  assert.equal(patterns.estrutura.paridade[10].concursosObservados, 1);
  assert.deepEqual(patterns.coocorrencias.pares[0].dezenas, [0, 1]);
  assert.equal(patterns.coocorrencias.pares[0].ocorrencias, 1);
});

test('histórico real reproduz a contagem de repetidas e detalhes aparecem só quando solicitados', () => {
  const lottery = getLottery('lotofacil');
  const records = loadHistory(path.resolve(__dirname, '../lotofacil.txt'), lottery).records
    .filter(record => record.numero <= 3629);
  const report = buildReport(records, lottery);
  const repetition = report.padroesHistoricos.repeticoes;
  assert.equal(repetition.paresConsecutivos, 3628);
  assert.equal(repetition.distribuicao[9].paresObservados, 1189);
  assert.equal(repetition.saiuNoConcursoAnterior.ocorrenciasNoSeguinte, 32540);
  assert.equal(repetition.minimoMatematico, 5);
  const count = repetition.distribuicao.slice(8).reduce((sum, row) => sum + row.paresObservados, 0);
  assert.equal(count, 3232);
  assert.match(formatReport(report), /PADRÕES OBSERVADOS/);
  assert.match(formatReport(report), /15 \| 0 \| 0% \| <0,01%/);
  assert.doesNotMatch(formatReport(report), /FREQUÊNCIAS E AUSÊNCIAS POR DEZENA/);
  assert.match(formatReport(report, { details: true }), /FREQUÊNCIAS E AUSÊNCIAS POR DEZENA/);
});

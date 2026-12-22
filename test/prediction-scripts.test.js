'use strict';

const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const os = require('node:os');
const path = require('node:path');
const { getLottery } = require('../lib/lotteries');
const { saveHistory } = require('../lib/history');
const { confirm, parseArgs } = require('../scripts/confirmar-campeoes');
const { parseArgs: parseEvaluationArgs } = require('../scripts/avaliar-estrategias');

function record(number) {
  const date = new Date(Date.UTC(2020, 0, number));
  const formatted = [date.getUTCDate(), date.getUTCMonth() + 1]
    .map(value => String(value).padStart(2, '0'));
  const first = (number - 1) % 11 + 1;
  return {
    numero: number,
    data: `${formatted[0]}/${formatted[1]}/${date.getUTCFullYear()}`,
    dezenas: Array.from({ length: 15 }, (_, index) => (first + index - 1) % 25 + 1),
  };
}

test('script de avaliação exige destino separado', () => {
  assert.throws(() => parseEvaluationArgs([]), /--saida/);
  const parsed = parseEvaluationArgs(['--saida', 'resultados', '--dados', 'dados']);
  assert.equal(parsed.outputDirectory, path.resolve('resultados'));
  assert.equal(parsed.dataDirectory, path.resolve('dados'));
});

test('confirmação preserva o original e avalia somente os concursos acrescentados', t => {
  const directory = fs.mkdtempSync(path.join(os.tmpdir(), 'loteria-confirmacao-'));
  t.after(() => fs.rmSync(directory, { recursive: true, force: true }));
  const originalDirectory = path.join(directory, 'original');
  const futureDirectory = path.join(directory, 'futuro');
  const config = getLottery('lotofacil');
  const original = Array.from({ length: 100 }, (_, index) => record(index + 1));
  saveHistory(path.join(originalDirectory, 'lotofacil.txt'), original, config);
  saveHistory(path.join(futureDirectory, 'lotofacil.txt'), [...original, record(101), record(102)], config);
  const originalBytes = fs.readFileSync(path.join(originalDirectory, 'lotofacil.txt'));
  const championsFile = path.join(directory, 'campeoes.json');
  fs.writeFileSync(championsFile, JSON.stringify({
    versaoProtocolo: 1,
    modalidades: { lotofacil: { modelo: 'markov' } },
  }));
  const options = {
    championsFile, originalDirectory, futureDirectory,
    outputFile: path.join(directory, 'confirmacao.json'),
  };
  const result = confirm(options);
  const modality = result.modalidades.lotofacil;
  assert.equal(modality.status, 'concluido');
  assert.equal(modality.modelo, 'markov');
  assert.equal(modality.primeiroConcursoNovo, 101);
  assert.equal(modality.ultimoConcursoNovo, 102);
  assert.equal(modality.campeao.concursos, 2);
  assert.equal(modality.uniforme.concursos, 2);
  assert.ok(Number.isFinite(modality.comparacaoAcertos.media));
  assert.deepEqual(confirm(options), result);
  assert.deepEqual(fs.readFileSync(path.join(originalDirectory, 'lotofacil.txt')), originalBytes);
});

test('confirmação sem novos concursos não inventa intervalo e rejeita prefixo alterado', t => {
  const directory = fs.mkdtempSync(path.join(os.tmpdir(), 'loteria-prefixo-'));
  t.after(() => fs.rmSync(directory, { recursive: true, force: true }));
  const config = getLottery('lotofacil');
  const original = Array.from({ length: 100 }, (_, index) => record(index + 1));
  saveHistory(path.join(directory, 'original', 'lotofacil.txt'), original, config);
  saveHistory(path.join(directory, 'futuro', 'lotofacil.txt'), original, config);
  const championsFile = path.join(directory, 'campeoes.json');
  fs.writeFileSync(championsFile, JSON.stringify({
    versaoProtocolo: 1, modalidades: { lotofacil: { modelo: 'markov' } },
  }));
  const options = {
    championsFile,
    originalDirectory: path.join(directory, 'original'),
    futureDirectory: path.join(directory, 'futuro'),
  };
  assert.equal(confirm(options).modalidades.lotofacil.status, 'sem_novos_concursos');
  const changed = [...original];
  changed[0] = { ...changed[0], dezenas: Array.from({ length: 15 }, (_, index) => index + 2) };
  saveHistory(path.join(directory, 'futuro', 'lotofacil.txt'), [...changed, record(101)], config);
  assert.throws(() => confirm(options), /não preserva integralmente/);
});

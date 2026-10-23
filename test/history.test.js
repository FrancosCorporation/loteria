'use strict';

const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const os = require('node:os');
const path = require('node:path');
const { getLottery } = require('../lib/lotteries');
const { validateRecord, parseHistory, historyMetadata, saveHistory, loadHistory } = require('../lib/history');
const { fetchRecord, synchronizeHistory } = require('../lib/collector');

const config = getLottery('megasena');
const draw = (numero, dezenas = [1, 2, 3, 4, 5, 6]) => ({ numero, data: `0${numero}/01/2020`, dezenas });
const jsonLines = records => records.map(r => JSON.stringify(r) + '\n').join('');
const apiPayload = record => ({
  numero: record.numero,
  dataApuracao: record.data,
  listaDezenas: record.dezenas.map(n => String(n).padStart(2, '0')),
});
const ok = record => ({ ok: true, json: async () => apiPayload(record) });
const noPause = async () => {};

function temporary(t) {
  const directory = fs.mkdtempSync(path.join(os.tmpdir(), 'loteria-history-'));
  t.after(() => fs.rmSync(directory, { recursive: true, force: true }));
  return path.join(directory, 'megasena.txt');
}

test('parser recupera linhas válidas, ordena e deduplica sem descartar concursos bons', () => {
  const content = jsonLines([draw(3), draw(1), draw(1, [6, 5, 4, 3, 2, 1])]) + '{"numero":\n';
  const loaded = parseHistory(content, config);
  assert.deepEqual(loaded.records.map(r => r.numero), [1, 3]);
  assert.equal(loaded.invalidLines, 1);
  assert.equal(loaded.duplicates, 1);
  assert.equal(loaded.warnings.length, 2);
  assert.deepEqual(historyMetadata(loaded.records).lacunas, [{ de: 2, ate: 2 }]);
});

test('conflitos no mesmo concurso e datas fora de ordem abortam a análise', () => {
  assert.throws(() => parseHistory(jsonLines([draw(1), draw(1, [7, 8, 9, 10, 11, 12])]), config), /conflitantes/);
  assert.throws(() => parseHistory(jsonLines([draw(1), { ...draw(2), data: '01/01/2019' }]), config), /Datas fora de ordem/);
});

test('validação respeita faixa, cardinalidade, unicidade e calendário', () => {
  assert.throws(() => validateRecord(draw(1, [1, 1, 3, 4, 5, 6]), config));
  assert.throws(() => validateRecord(draw(1, [0, 2, 3, 4, 5, 6]), config));
  assert.throws(() => validateRecord(draw(1, [1, 2, 3, 4, 5, 61]), config));
  assert.throws(() => validateRecord(draw(1, [1, 2, 3]), config));
  assert.throws(() => validateRecord({ ...draw(1), data: '31/02/2020' }, config));
  assert.throws(() => validateRecord({ ...draw(1), numero: 1.5 }, config));
  assert.doesNotThrow(() => validateRecord({ ...draw(1), data: '29/02/2020' }, config));
});

test('Lotomania aceita 00 e rejeita 100, com exatamente 20 dezenas sorteadas', () => {
  const lottery = getLottery('lotomania');
  const record = draw(1, Array.from({ length: 20 }, (_, i) => i));
  assert.equal(validateRecord(record, lottery).dezenas[0], 0);
  assert.throws(() => validateRecord(draw(1, [...record.dezenas.slice(1), 100]), lottery));
  assert.throws(() => validateRecord(draw(1, Array.from({ length: 50 }, (_, i) => i)), lottery));
});

test('salvamento valida tudo antes de substituir e preserva backup exato', t => {
  const filename = temporary(t);
  const original = jsonLines([draw(1)]);
  fs.writeFileSync(filename, original);
  assert.throws(() => saveHistory(filename, [draw(2, [1])], config));
  assert.equal(fs.readFileSync(filename, 'utf8'), original);
  saveHistory(filename, [draw(2), draw(1)], config);
  assert.equal(fs.readFileSync(filename + '.bak', 'utf8'), original);
  assert.deepEqual(loadHistory(filename, config).records.map(r => r.numero), [1, 2]);
  assert.equal(fs.readdirSync(path.dirname(filename)).filter(name => name.endsWith('.tmp')).length, 0);
});

test('coleta preenche lacunas anteriores e verifica o último concurso oficial', async t => {
  const filename = temporary(t);
  fs.writeFileSync(filename, jsonLines([draw(3), draw(1)]));
  const requests = [];
  const result = await synchronizeHistory(filename, config, {
    pause: noPause,
    fetchImpl: async url => {
      requests.push(url);
      return ok(url.endsWith('/2') ? draw(2) : draw(4));
    },
  });
  assert.equal(result.downloaded, 2);
  assert.equal(result.latestNumber, 4);
  assert.deepEqual(result.records.map(r => r.numero), [1, 2, 3, 4]);
  assert.equal(requests.length, 2);
  assert.ok(requests[0].endsWith('/megasena'));
  assert.ok(requests[1].endsWith('/megasena/2'));
});

test('HTTP 500 não é anunciado como histórico atualizado, mesmo após tentativas', async t => {
  const filename = temporary(t);
  const original = jsonLines([draw(1)]);
  fs.writeFileSync(filename, original);
  let attempts = 0;
  await assert.rejects(synchronizeHistory(filename, config, {
    pause: noPause,
    fetchImpl: async () => { attempts++; return { ok: false, status: 500 }; },
  }), /HTTP 500/);
  assert.equal(attempts, 3);
  assert.equal(fs.readFileSync(filename, 'utf8'), original);
  assert.ok(!fs.existsSync(filename + '.bak'));
});

test('falha no meio da coleta preserva o arquivo original completo', async t => {
  const filename = temporary(t);
  const original = jsonLines([draw(1)]);
  fs.writeFileSync(filename, original);
  await assert.rejects(synchronizeHistory(filename, config, {
    pause: noPause,
    fetchImpl: async url => url.endsWith('/3')
      ? { ok: false, status: 404 }
      : ok(url.endsWith('/2') ? draw(2) : draw(4)),
  }), /HTTP 404/);
  assert.equal(fs.readFileSync(filename, 'utf8'), original);
});

test('resposta de concurso incorreto e dezenas malformadas não são salvas', async () => {
  await assert.rejects(fetchRecord(config, 2, { fetchImpl: async () => ok(draw(3)) }), /solicitado 2/);
  await assert.rejects(fetchRecord(config, 1, {
    fetchImpl: async () => ({ ok: true, json: async () => ({ ...apiPayload(draw(1)), listaDezenas: ['1x', '2', '3', '4', '5', '6'] }) }),
  }), /sem dezenas válidas/);
});

test('falhas de rede são limitadas e a requisição recebe um sinal de timeout', async () => {
  let attempts = 0;
  await assert.rejects(fetchRecord(config, 1, {
    pause: noPause,
    fetchImpl: async (_url, options) => {
      assert.ok(options.signal instanceof AbortSignal);
      attempts++;
      throw new Error('rede indisponível');
    },
  }), /após 3 tentativas/);
  assert.equal(attempts, 3);
});

test('coleta detecta alteração concorrente e mantém o novo conteúdo', async t => {
  const filename = temporary(t);
  fs.writeFileSync(filename, jsonLines([draw(1)]));
  const changed = jsonLines([draw(1), draw(2)]);
  await assert.rejects(synchronizeHistory(filename, config, {
    pause: noPause,
    fetchImpl: async () => {
      fs.writeFileSync(filename, changed);
      return ok(draw(2));
    },
  }), /mudou durante/);
  assert.equal(fs.readFileSync(filename, 'utf8'), changed);
});

test('API desatualizada e divergência em concurso existente preservam o acervo', async t => {
  const filename = temporary(t);
  const original = jsonLines([draw(1), draw(2)]);
  fs.writeFileSync(filename, original);
  await assert.rejects(synchronizeHistory(filename, config, { fetchImpl: async () => ok(draw(1)) }), /anterior/);
  await assert.rejects(synchronizeHistory(filename, config, {
    fetchImpl: async () => ok(draw(2, [7, 8, 9, 10, 11, 12])),
  }), /diverge/);
  assert.equal(fs.readFileSync(filename, 'utf8'), original);
});

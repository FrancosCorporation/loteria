'use strict';

const fs = require('node:fs');
const { validateRecord, normalizeRecords, loadHistory, saveHistory } = require('./history');

const BASE_API = 'https://servicebus2.caixa.gov.br/portaldeloterias/api/';
const FETCH_TIMEOUT_MS = 15000;
const wait = ms => new Promise(resolve => setTimeout(resolve, ms));

function apiRecord(payload, config, expectedNumber) {
  const drawn = payload?.dezenasSorteadasOrdemSorteio ?? payload?.listaDezenas;
  if (!Array.isArray(drawn) || drawn.some(n => typeof n !== 'string' || !/^\d{1,2}$/.test(n))) {
    throw new Error('Resposta da Caixa sem dezenas válidas.');
  }
  const record = validateRecord({
    numero: payload.numero, data: payload.dataApuracao, dezenas: drawn.map(Number),
  }, config);
  if (expectedNumber !== undefined && record.numero !== expectedNumber) {
    throw new Error(`Resposta do concurso ${record.numero}, mas foi solicitado ${expectedNumber}.`);
  }
  return record;
}

async function fetchRecord(config, number, { fetchImpl = globalThis.fetch, pause = wait } = {}) {
  const url = `${BASE_API}${config.id}${number === undefined ? '' : '/' + number}`;
  for (let attempt = 0; attempt < 3; attempt++) {
    let response;
    try {
      response = await fetchImpl(url, { signal: AbortSignal.timeout(FETCH_TIMEOUT_MS) });
    } catch (error) {
      if (attempt < 2) {
        await pause(500 * 2 ** attempt);
        continue;
      }
      throw new Error(`Falha ao consultar a Caixa após 3 tentativas: ${error.message}`, { cause: error });
    }
    if (!response.ok) {
      if (attempt < 2 && (response.status === 429 || response.status >= 500)) {
        await pause(500 * 2 ** attempt);
        continue;
      }
      throw new Error(`Caixa retornou HTTP ${response.status}; atualização não concluída.`);
    }
    // Malformed JSON or invalid records are errors, never a successful end of history.
    return apiRecord(await response.json(), config, number);
  }
}

async function synchronizeHistory(filename, config, options = {}) {
  const original = fs.existsSync(filename) ? fs.readFileSync(filename, 'utf8') : null;
  const loaded = loadHistory(filename, config);
  const latest = await fetchRecord(config, undefined, options);
  if (loaded.records.at(-1)?.numero > latest.numero) {
    throw new Error('A API retornou um concurso anterior ao último registro local. Histórico preservado.');
  }
  const byId = new Map(loaded.records.map(record => [record.numero, record]));
  const existingLatest = byId.get(latest.numero);
  if (existingLatest && JSON.stringify(existingLatest) !== JSON.stringify(latest)) {
    throw new Error(`O concurso ${latest.numero} da API diverge do histórico local. Histórico preservado.`);
  }
  let downloaded = 0;
  const pause = options.pause ?? wait;
  for (let number = 1; number <= latest.numero; number++) {
    if (byId.has(number)) continue;
    if (number === latest.numero) byId.set(number, latest);
    else {
      await pause(100);
      byId.set(number, await fetchRecord(config, number, options));
    }
    downloaded++;
    options.onProgress?.(number);
  }
  const records = normalizeRecords([...byId.values()], config);
  // Avoid overwriting history changed by another process while downloads were in progress.
  const current = fs.existsSync(filename) ? fs.readFileSync(filename, 'utf8') : null;
  if (current !== original) throw new Error('O histórico mudou durante a coleta; execute novamente.');
  if (downloaded || loaded.invalidLines || loaded.duplicates) saveHistory(filename, records, config);
  return { ...loaded, records, downloaded, latestNumber: latest.numero };
}

module.exports = { BASE_API, FETCH_TIMEOUT_MS, apiRecord, fetchRecord, synchronizeHistory };

'use strict';

const fs = require('node:fs');
const { createHash, randomUUID } = require('node:crypto');
const path = require('node:path');

function parseDate(value) {
  if (typeof value !== 'string' || !/^\d{2}\/\d{2}\/\d{4}$/.test(value)) {
    throw new Error('data deve estar no formato DD/MM/AAAA');
  }
  const [day, month, year] = value.split('/').map(Number);
  const date = new Date(Date.UTC(year, month - 1, day));
  if (year < 1900 || date.getUTCFullYear() !== year
    || date.getUTCMonth() !== month - 1 || date.getUTCDate() !== day) {
    throw new Error('data de concurso inválida');
  }
  return date.getTime();
}

function validateRecord(record, config) {
  if (!record || !Number.isSafeInteger(record.numero) || record.numero < 1) {
    throw new Error('número do concurso inválido');
  }
  parseDate(record.data);
  if (!Array.isArray(record.dezenas) || record.dezenas.length !== config.drawSize
    || record.dezenas.some(n => !Number.isSafeInteger(n)
      || n < config.minNumber || n > config.maxNumber)
    || new Set(record.dezenas).size !== config.drawSize) {
    throw new Error(`${config.name}: são necessárias ${config.drawSize} dezenas distintas`
      + ` entre ${config.minNumber} e ${config.maxNumber}`);
  }
  return {
    numero: record.numero,
    data: record.data,
    dezenas: [...record.dezenas].sort((a, b) => a - b),
  };
}

function normalizeRecords(records, config) {
  const byId = new Map();
  for (const input of records) {
    const record = validateRecord(input, config);
    const previous = byId.get(record.numero);
    if (previous && JSON.stringify(previous) !== JSON.stringify(record)) {
      throw new Error(`Concurso ${record.numero} tem registros conflitantes; revise o histórico.`);
    }
    byId.set(record.numero, record);
  }
  const normalized = [...byId.values()].sort((a, b) => a.numero - b.numero);
  for (let i = 1; i < normalized.length; i++) {
    if (parseDate(normalized[i].data) < parseDate(normalized[i - 1].data)) {
      throw new Error(`Datas fora de ordem no concurso ${normalized[i].numero}; revise o histórico.`);
    }
  }
  return normalized;
}

function parseHistory(content, config) {
  const records = [];
  const warnings = [];
  content.split(/\r?\n/).forEach((line, index) => {
    if (!line.trim()) return;
    try {
      records.push(validateRecord(JSON.parse(line), config));
    } catch (error) {
      warnings.push(`Linha ${index + 1} ignorada: ${error.message}.`);
    }
  });
  const normalized = normalizeRecords(records, config);
  const duplicates = records.length - normalized.length;
  if (duplicates) warnings.push(`${duplicates} registro(s) duplicado(s) idêntico(s) ignorado(s).`);
  return { records: normalized, warnings, invalidLines: warnings.length - (duplicates ? 1 : 0), duplicates };
}

function loadHistory(filename, config) {
  try {
    return parseHistory(fs.readFileSync(filename, 'utf8'), config);
  } catch (error) {
    if (error.code === 'ENOENT') return { records: [], warnings: [], invalidLines: 0, duplicates: 0 };
    throw error;
  }
}

function historyMetadata(records) {
  const missingRanges = [];
  let expected = 1;
  for (const record of records) {
    if (record.numero > expected) missingRanges.push({ de: expected, ate: record.numero - 1 });
    expected = record.numero + 1;
  }
  return {
    concursos: records.length,
    primeiroConcurso: records[0]?.numero ?? null,
    ultimoConcurso: records.at(-1)?.numero ?? null,
    primeiraData: records[0]?.data ?? null,
    ultimaData: records.at(-1)?.data ?? null,
    concursosAusentes: missingRanges.reduce((sum, r) => sum + r.ate - r.de + 1, 0),
    lacunas: missingRanges,
    sha256: createHash('sha256').update(JSON.stringify(records)).digest('hex'),
  };
}

// Replace only after every record is validated. A failed download never leaves a partial line.
function saveHistory(filename, records, config) {
  const normalized = normalizeRecords(records, config);
  const content = normalized.map(r => JSON.stringify(r) + '\n').join('');
  fs.mkdirSync(path.dirname(filename), { recursive: true });
  const temporary = `${filename}.${randomUUID()}.tmp`;
  try {
    fs.writeFileSync(temporary, content, { flag: 'wx' });
    if (fs.existsSync(filename)) fs.copyFileSync(filename, `${filename}.bak`);
    fs.renameSync(temporary, filename);
  } finally {
    fs.rmSync(temporary, { force: true });
  }
}

module.exports = {
  parseDate, validateRecord, normalizeRecords, parseHistory, loadHistory, historyMetadata, saveHistory,
};

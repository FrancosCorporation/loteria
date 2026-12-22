#!/usr/bin/env node
'use strict';

const fs = require('node:fs');
const path = require('node:path');
const { getLottery } = require('../lib/lotteries');
const { loadHistory, historyMetadata } = require('../lib/history');
const { runWalkForward } = require('../lib/prediction');
const { pairedDifference } = require('../lib/evaluation');

function parseArgs(args) {
  const options = { originalDirectory: path.resolve(__dirname, '..') };
  const keys = {
    '--campeoes': 'championsFile',
    '--dados-futuros': 'futureDirectory',
    '--dados-originais': 'originalDirectory',
    '--saida': 'outputFile',
  };
  for (let index = 0; index < args.length; index++) {
    const key = args[index];
    const value = args[index + 1];
    if (!Object.hasOwn(keys, key) || !value || value.startsWith('--')) {
      throw new Error('Uso: node scripts/confirmar-campeoes.js --campeoes campeoes.json --dados-futuros DIRETORIO --saida resultado.json [--dados-originais DIRETORIO]');
    }
    options[keys[key]] = path.resolve(value);
    index++;
  }
  if (!options.championsFile || !options.futureDirectory || !options.outputFile) {
    throw new Error('Informe --campeoes, --dados-futuros e --saida.');
  }
  return options;
}

function summarize(result, config) {
  const distribution = Array(config.drawSize + 1).fill(0);
  for (const hits of result.hits) distribution[hits]++;
  return {
    concursos: result.hits.length,
    mediaAcertos: result.hits.reduce((sum, hits) => sum + hits, 0) / result.hits.length,
    distribuicaoAcertos: distribution,
  };
}

function confirm(options) {
  const frozen = JSON.parse(fs.readFileSync(options.championsFile, 'utf8'));
  const report = { versaoProtocolo: frozen.versaoProtocolo, modalidades: {} };
  for (const [id, champion] of Object.entries(frozen.modalidades)) {
    const config = getLottery(id);
    const original = loadHistory(path.join(options.originalDirectory, `${id}.txt`), config).records;
    const updated = loadHistory(path.join(options.futureDirectory, `${id}.txt`), config).records;
    if (updated.length < original.length
      || JSON.stringify(updated.slice(0, original.length)) !== JSON.stringify(original)) {
      throw new Error(`${id}: a cópia atualizada não preserva integralmente o histórico original.`);
    }
    const base = historyMetadata(updated);
    if (updated.length === original.length) {
      report.modalidades[id] = { modelo: champion.modelo, status: 'sem_novos_concursos', base };
      continue;
    }
    const evaluations = runWalkForward(updated, config, {
      start: original.length,
      end: updated.length,
      strategyIds: [...new Set(['uniforme', champion.modelo])],
    });
    const selected = evaluations.find(result => result.id === champion.modelo);
    const uniform = evaluations.find(result => result.id === 'uniforme');
    const comparison = selected.hits.length >= 2
      ? pairedDifference(selected.hits, uniform.hits)
      : null;
    if (comparison) comparison.metodo = 'Diferença pareada de acertos (campeão congelado menos uniforme), por concurso; aproximação normal.';
    report.modalidades[id] = {
      modelo: champion.modelo,
      status: 'concluido',
      primeiroConcursoNovo: updated[original.length].numero,
      ultimoConcursoNovo: updated.at(-1).numero,
      campeao: summarize(selected, config),
      uniforme: summarize(uniform, config),
      comparacaoAcertos: comparison,
      base,
    };
  }
  return report;
}

function main(args = process.argv.slice(2)) {
  const options = parseArgs(args);
  const report = confirm(options);
  fs.mkdirSync(path.dirname(options.outputFile), { recursive: true });
  fs.writeFileSync(options.outputFile, JSON.stringify(report, null, 2) + '\n');
  for (const [id, result] of Object.entries(report.modalidades)) {
    if (result.status === 'sem_novos_concursos') console.log(`${id} | sem novos concursos`);
    else console.log(`${id} | ${result.modelo} | novos=${result.campeao.concursos} | campeão=${result.campeao.mediaAcertos.toFixed(4)} | uniforme=${result.uniforme.mediaAcertos.toFixed(4)}`);
  }
  console.log(`Confirmação salva em ${options.outputFile}`);
  return report;
}

if (require.main === module) {
  try {
    main();
  } catch (error) {
    console.error(`Falha: ${error.message}`);
    process.exitCode = 1;
  }
}

module.exports = { main, parseArgs, confirm };

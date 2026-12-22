#!/usr/bin/env node
'use strict';

const fs = require('node:fs');
const path = require('node:path');
const { LOTTERIES } = require('../lib/lotteries');
const { loadHistory, historyMetadata } = require('../lib/history');
const { evaluatePredictionHistory } = require('../lib/prediction');

function parseArgs(args) {
  const options = { dataDirectory: path.resolve(__dirname, '..') };
  for (let index = 0; index < args.length; index++) {
    const key = args[index];
    const value = args[index + 1];
    if (!['--saida', '--dados'].includes(key) || !value || value.startsWith('--')) {
      throw new Error('Uso: node scripts/avaliar-estrategias.js --saida DIRETORIO [--dados DIRETORIO]');
    }
    options[key === '--saida' ? 'outputDirectory' : 'dataDirectory'] = path.resolve(value);
    index++;
  }
  if (!options.outputDirectory) throw new Error('Informe --saida para não sobrescrever os relatórios existentes.');
  return options;
}

function main(args = process.argv.slice(2)) {
  const options = parseArgs(args);
  fs.mkdirSync(options.outputDirectory, { recursive: true });
  const champions = {
    versaoProtocolo: 1,
    selecao: 'Maior média de acertos na validação cronológica; Brier como desempate; ordem fixa por fim.',
    modalidades: {},
  };

  for (const config of Object.values(LOTTERIES)) {
    const loaded = loadHistory(path.join(options.dataDirectory, `${config.id}.txt`), config);
    if (!loaded.records.length) throw new Error(`Histórico vazio: ${config.id}.`);
    const base = historyMetadata(loaded.records);
    const evaluation = evaluatePredictionHistory(loaded.records, config);
    if (evaluation.status !== 'concluido') throw new Error(`Dados insuficientes: ${config.id}.`);
    const report = { loteria: config.id, base, ...evaluation };
    fs.writeFileSync(
      path.join(options.outputDirectory, `estrategias-${config.id}.json`),
      JSON.stringify(report, null, 2) + '\n',
    );
    champions.modalidades[config.id] = {
      modelo: evaluation.modeloSelecionadoNaValidacao,
      baseSha256: base.sha256,
      ultimoConcurso: base.ultimoConcurso,
      combinacaoSeguinte: evaluation.combinacaoSeguinte,
    };
    const selected = evaluation.testeModelos[evaluation.modeloSelecionadoNaValidacao];
    console.log([
      config.name,
      evaluation.modeloSelecionadoNaValidacao,
      `validação=${evaluation.validacaoModelos.find(row => row.id === evaluation.modeloSelecionadoNaValidacao).mediaAcertos.toFixed(4)}`,
      `teste=${selected.mediaAcertos.toFixed(4)}`,
      `uniforme=${evaluation.testeModelos.uniforme.mediaAcertos.toFixed(4)}`,
      `diferença=${evaluation.comparacaoAcertos.media.toFixed(4)}`,
    ].join(' | '));
  }
  const championsFile = path.join(options.outputDirectory, 'campeoes.json');
  fs.writeFileSync(championsFile, JSON.stringify(champions, null, 2) + '\n');
  console.log(`Relatórios e campeões congelados em ${options.outputDirectory}`);
  return champions;
}

if (require.main === module) {
  try {
    main();
  } catch (error) {
    console.error(`Falha: ${error.message}`);
    process.exitCode = 1;
  }
}

module.exports = { main, parseArgs };

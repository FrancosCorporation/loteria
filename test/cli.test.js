'use strict';

const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const os = require('node:os');
const path = require('node:path');
const { spawnSync } = require('node:child_process');
const { getLottery } = require('../lib/lotteries');
const { loadHistory } = require('../lib/history');
const { buildReport } = require('../lib/report');

const root = path.resolve(__dirname, '..');
const entrypoint = path.join(root, 'lotofacil.js');
const run = (...args) => spawnSync(process.execPath, [entrypoint, ...args], { cwd: root, encoding: 'utf8' });

test('CLI offline produz JSON válido e reprodutível usando o histórico real', () => {
  const first = run('--loteria', 'lotofacil', '--json', '-');
  const second = run('--loteria', 'lotofacil', '--json', '-');
  assert.equal(first.status, 0, first.stderr);
  assert.equal(first.stdout, second.stdout);
  assert.equal(first.stderr, '');
  const report = JSON.parse(first.stdout);
  assert.equal(report.loteria, 'lotofacil');
  assert.ok(report.base.concursos >= 3629);
  assert.equal(report.avisosLeitura.length, 0);
  assert.equal(report.avaliacao.status, 'concluido');
  assert.ok(!Object.hasOwn(report, 'sugestoes'));
});

test('os quatro acervos passam pela validação da modalidade correta', () => {
  for (const id of ['lotofacil', 'megasena', 'lotomania', 'diadesorte']) {
    const config = getLottery(id);
    const history = loadHistory(path.join(root, `${id}.txt`), config);
    assert.equal(history.warnings.length, 0, id);
    const report = buildReport(history.records, config);
    assert.equal(report.base.concursosAusentes, 0, id);
    assert.equal(report.avaliacao.status, 'concluido', id);
  }
});

test('argumentos inválidos, modalidade desconhecida e execução sem TTY falham claramente', () => {
  for (const args of [['--loteria'], ['--loteria', 'inexistente'], ['--loteria', 'constructor'], ['--inexistente'], []]) {
    const result = run(...args);
    assert.equal(result.status, 1);
    assert.match(result.stderr, /Falha:/);
  }
  assert.equal(run('--help').status, 0);
});

test('histórico vazio não produz relatório de avaliação', t => {
  const directory = fs.mkdtempSync(path.join(os.tmpdir(), 'loteria-cli-'));
  t.after(() => fs.rmSync(directory, { recursive: true, force: true }));
  const result = run('--loteria', 'lotofacil', '--dados', directory);
  assert.equal(result.status, 1);
  assert.match(result.stderr, /Sem concursos válidos/);
});

test('exportação salva JSON e recusa sobrescrever um acervo ou manifesto', t => {
  const directory = fs.mkdtempSync(path.join(os.tmpdir(), 'loteria-export-'));
  t.after(() => fs.rmSync(directory, { recursive: true, force: true }));
  const reportFile = path.join(directory, 'nested', 'report.json');
  const result = run('--loteria', 'lotofacil', '--json', reportFile);
  assert.equal(result.status, 0, result.stderr);
  assert.equal(JSON.parse(fs.readFileSync(reportFile)).loteria, 'lotofacil');
  for (const target of ['lotofacil.txt', 'package.json', 'package-lock.json']) {
    const before = fs.readFileSync(path.join(root, target));
    assert.equal(run('--loteria', 'lotofacil', '--json', target).status, 1);
    assert.deepEqual(fs.readFileSync(path.join(root, target)), before);
  }
});

test('importar o entrypoint não inicia menu nem coleta', () => {
  const result = spawnSync(process.execPath, ['-e', "require('./lotofacil.js')"], { cwd: root, encoding: 'utf8' });
  assert.equal(result.status, 0);
  assert.equal(result.stdout, '');
  assert.equal(result.stderr, '');
});

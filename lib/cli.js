'use strict';

const fs = require('node:fs');
const path = require('node:path');
const readline = require('node:readline/promises');
const { getLottery } = require('./lotteries');
const { loadHistory } = require('./history');
const { synchronizeHistory } = require('./collector');
const { buildReport, formatReport } = require('./report');

const PROJECT_ROOT = path.resolve(__dirname, '..');
const HELP = `Análise educacional dos resultados da Caixa (offline por padrão).

Uso: npm start -- --loteria lotofacil [opções]

  --loteria ID       megasena, lotofacil, lotomania ou diadesorte
  --atualizar        consulta a API oficial, preenche lacunas e salva com backup
  --dados DIRETORIO  diretório dos históricos (padrão: raiz do projeto)
  --json ARQUIVO     salva relatório JSON; use - para JSON na saída padrão
  --detalhes         exibe frequências por período, ausências e estrutura
  --help            exibe esta ajuda

Sem --loteria, abre o menu interativo. Nenhuma sugestão de aposta é gerada.`;

function parseArgs(args) {
  const options = { dataDirectory: PROJECT_ROOT, update: false };
  const keys = { '--loteria': 'lottery', '--dados': 'dataDirectory', '--json': 'json' };
  for (let i = 0; i < args.length; i++) {
    const arg = args[i];
    if (arg === '--help' || arg === '-h') options.help = true;
    else if (arg === '--atualizar') options.update = true;
    else if (arg === '--detalhes') options.details = true;
    else if (Object.hasOwn(keys, arg)) {
      if (args[i + 1] === undefined || args[i + 1].startsWith('--')) {
        throw new Error(`Informe um valor para ${arg}.`);
      }
      options[keys[arg]] = args[++i];
    } else throw new Error(`Opção desconhecida: ${arg}. Use --help.`);
  }
  if (options.lottery) getLottery(options.lottery);
  return options;
}

async function chooseLottery(input, output) {
  if (!input.isTTY) throw new Error('Informe --loteria para executar sem terminal interativo. Use --help.');
  const rl = readline.createInterface({ input, output });
  try {
    output.write('1: Mega-Sena | 2: Lotofácil | 3: Lotomania | 4: Dia de Sorte\n');
    const choice = await rl.question('Escolha: ');
    const lottery = { 1: 'megasena', 2: 'lotofacil', 3: 'lotomania', 4: 'diadesorte' }[choice.trim()];
    if (!lottery) throw new Error('Opção de loteria inválida.');
    return lottery;
  } finally {
    rl.close();
  }
}

async function main(args = process.argv.slice(2), { input = process.stdin, output = process.stdout, errorOutput = process.stderr } = {}) {
  const options = parseArgs(args);
  if (options.help) {
    output.write(HELP + '\n');
    return;
  }
  if (options.json === '-' && !options.lottery) {
    throw new Error('Use --loteria junto de --json - para manter a saída como JSON válido.');
  }
  const config = getLottery(options.lottery ?? await chooseLottery(input, output));
  const filename = path.resolve(options.dataDirectory, `${config.id}.txt`);
  const jsonFile = options.json && options.json !== '-' ? path.resolve(options.json) : null;
  // Never allow the report to replace a history or source file.
  if (jsonFile && (path.extname(jsonFile).toLowerCase() !== '.json'
    || ['package.json', 'package-lock.json'].includes(path.basename(jsonFile)))) {
    throw new Error('Escolha um arquivo de relatório .json diferente de package.json e package-lock.json.');
  }
  let loaded;
  if (options.update) {
    loaded = await synchronizeHistory(filename, config, {
      onProgress: number => errorOutput.write(`Coletado concurso ${number}.\n`),
    });
    errorOutput.write(`Atualização concluída: ${loaded.downloaded} novo(s); último oficial consultado: ${loaded.latestNumber}.\n`);
  } else loaded = loadHistory(filename, config);
  if (!loaded.records.length) {
    throw new Error(`Sem concursos válidos em ${filename}. Use --atualizar ou informe --dados.`);
  }
  const report = buildReport(loaded.records, config, loaded.warnings);
  const json = JSON.stringify(report, null, 2) + '\n';
  if (options.json === '-') output.write(json);
  else {
    if (jsonFile) {
      fs.mkdirSync(path.dirname(jsonFile), { recursive: true });
      fs.writeFileSync(jsonFile, json);
    }
    output.write(formatReport(report, { details: options.details }) + '\n');
    if (jsonFile) output.write(`\nRelatório JSON: ${jsonFile}\n`);
  }
  return report;
}

module.exports = { main, parseArgs };

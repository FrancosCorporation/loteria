'use strict';

const { normalizeRecords } = require('./history');
const { combinations, theoreticalDistribution, descriptiveStatistics } = require('./statistics');

const ratio = (numerator, denominator) => denominator ? numerator / denominator : null;

function frequencyPeriod(records, config) {
  return {
    concursos: records.length,
    primeiroConcurso: records[0]?.numero ?? null,
    ultimoConcurso: records.at(-1)?.numero ?? null,
    frequencias: descriptiveStatistics(records, config).frequencias,
  };
}

function historicalPatterns(input, config) {
  const records = normalizeRecords(input, config);
  const { population, drawSize, minNumber, maxNumber } = config;
  const counts = Array(population).fill(0);
  const lastSeen = Array(population).fill(null);
  const pairs = Array.from({ length: population }, () => Array(population).fill(0));
  const repetitions = Array(drawSize + 1).fill(0);
  const evenHistogram = Array(drawSize + 1).fill(0);
  const runHistogram = Array(drawSize + 1).fill(0);
  let consecutivePairs = 0;
  let repeatedTotal = 0;
  let trailingBlockStart = 0;
  let sumTotal = 0;
  let minSum = Infinity;
  let maxSum = -Infinity;

  for (let i = 0; i < records.length; i++) {
    const record = records[i];
    const drawn = new Set(record.dezenas);
    for (const number of record.dezenas) {
      const index = number - minNumber;
      counts[index]++;
      lastSeen[index] = i;
    }
    for (let a = 0; a < drawSize; a++) {
      for (let b = a + 1; b < drawSize; b++) {
        pairs[record.dezenas[a] - minNumber][record.dezenas[b] - minNumber]++;
      }
    }
    evenHistogram[record.dezenas.filter(n => n % 2 === 0).length]++;
    const sum = record.dezenas.reduce((total, number) => total + number, 0);
    sumTotal += sum;
    minSum = Math.min(minSum, sum);
    maxSum = Math.max(maxSum, sum);
    let longestRun = 1;
    let run = 1;
    for (let j = 1; j < drawSize; j++) {
      run = record.dezenas[j] === record.dezenas[j - 1] + 1 ? run + 1 : 1;
      longestRun = Math.max(longestRun, run);
    }
    runHistogram[longestRun]++;
    if (i > 0) {
      if (record.numero !== records[i - 1].numero + 1) trailingBlockStart = i;
      else {
        const repeated = records[i - 1].dezenas.filter(n => drawn.has(n)).length;
        repetitions[repeated]++;
        repeatedTotal += repeated;
        consecutivePairs++;
      }
    }
  }

  const repetitionTheory = theoreticalDistribution({ ...config, referenceSize: drawSize });
  const split = Math.floor(records.length / 2);
  const halfNames = ['primeiraMetade', 'segundaMetade'];
  const periods = Object.fromEntries([records.slice(0, split), records.slice(split)]
    .map((period, i) => [halfNames[i], frequencyPeriod(period, config)]));
  const jointProbability = drawSize * (drawSize - 1) / (population * (population - 1));
  const pairRows = [];
  for (let a = 0; a < population; a++) {
    for (let b = a + 1; b < population; b++) {
      pairRows.push({
        dezenas: [a + minNumber, b + minNumber],
        ocorrencias: pairs[a][b],
        proporcaoObservada: ratio(pairs[a][b], records.length),
      });
    }
  }
  const evenCount = Array.from({ length: population }, (_, i) => i + minNumber).filter(n => n % 2 === 0).length;
  const possibleDraws = combinations(population, drawSize);
  const group = (opportunities, occurrences) => ({
    oportunidades: opportunities,
    ocorrenciasNoSeguinte: occurrences,
    proporcaoObservada: ratio(occurrences, opportunities),
    probabilidadeSobHipoteseUniforme: drawSize / population,
  });

  return {
    escopo: 'Descrição dos dados observados; não seleciona dezenas nem estima vantagens para apostas.',
    frequenciasPorPeriodo: {
      ...periods,
      ultimos100Registros: frequencyPeriod(records.slice(-100), config),
      ultimos500Registros: frequencyPeriod(records.slice(-500), config),
      observacao: 'Períodos fixos por quantidade de registros válidos; frequências não são probabilidades futuras.',
    },
    ausenciaAtual: {
      primeiroConcursoDoBlocoContinuo: records[trailingBlockStart]?.numero ?? null,
      porDezena: lastSeen.map((index, number) => {
        const seenInBlock = index !== null && index >= trailingBlockStart;
        return {
          dezena: number + minNumber,
          ultimoConcursoObservado: index === null ? null : records[index].numero,
          concursosConsecutivosSemAparecer: seenInBlock
            ? records.length - 1 - index : records.length - trailingBlockStart,
          contagemEhLimiteInferior: !seenInBlock,
        };
      }),
      semOcorrenciasNoHistorico: counts.flatMap((count, i) => count ? [] : [i + minNumber]),
      observacao: 'Ausências usam somente o bloco final sem lacunas. Sem ocorrência nesse bloco, o valor é um limite inferior; atraso não é previsão de retorno.',
    },
    repeticoes: {
      paresConsecutivos: consecutivePairs,
      transicoesIgnoradasPorLacuna: Math.max(0, records.length - 1) - consecutivePairs,
      mediaObservada: ratio(repeatedTotal, consecutivePairs),
      mediaSobHipoteseUniforme: drawSize ** 2 / population,
      minimoMatematico: Math.max(0, 2 * drawSize - population),
      distribuicao: repetitions.map((count, hits) => ({
        dezenasRepetidas: hits,
        paresObservados: count,
        proporcaoObservada: ratio(count, consecutivePairs),
        probabilidadeSobHipoteseUniforme: repetitionTheory.distribuicao[hits].probabilidade,
      })),
      saiuNoConcursoAnterior: group(consecutivePairs * drawSize, repeatedTotal),
      naoSaiuNoConcursoAnterior: group(consecutivePairs * (population - drawSize), consecutivePairs * drawSize - repeatedTotal),
      observacao: 'Contagens agregadas por dezena entre concursos consecutivos. As dezenas de um mesmo concurso são dependentes; as taxas descrevem o passado.',
    },
    coocorrencias: {
      totalParesPossiveis: pairRows.length,
      probabilidadeSobHipoteseUniformePorPar: jointProbability,
      pares: pairRows,
      observacao: 'Todos os pares são apresentados em ordem numérica, inclusive os não observados. Frequência conjunta não é sinal de repetição futura.',
    },
    estrutura: {
      paridade: evenHistogram.map((count, evens) => ({
        pares: evens,
        impares: drawSize - evens,
        concursosObservados: count,
        proporcaoObservada: ratio(count, records.length),
        probabilidadeSobHipoteseUniforme: Number(combinations(evenCount, evens)
          * combinations(population - evenCount, drawSize - evens)) / Number(possibleDraws),
      })),
      soma: {
        mediaObservada: ratio(sumTotal, records.length),
        mediaSobHipoteseUniforme: drawSize * (minNumber + maxNumber) / 2,
        minimaObservada: records.length ? minSum : null,
        maximaObservada: records.length ? maxSum : null,
      },
      maiorSequenciaConsecutiva: runHistogram.slice(1).map((count, i) => ({
        comprimento: i + 1,
        concursosObservados: count,
        proporcaoObservada: ratio(count, records.length),
      })),
      observacao: 'Soma, paridade e sequências são descrições do conjunto sorteado, sem filtros para gerar apostas.',
    },
  };
}

module.exports = { historicalPatterns };

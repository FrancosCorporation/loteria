'use strict';

// BigInt keeps combinatorial counts exact, including C(100, 20).
function combinations(n, k) {
  if (!Number.isSafeInteger(n) || n < 0 || !Number.isSafeInteger(k)) {
    throw new Error('Os argumentos combinatórios devem ser inteiros válidos.');
  }
  if (k < 0 || k > n) return 0n;
  k = Math.min(k, n - k);
  let result = 1n;
  for (let i = 1; i <= k; i++) result = result * BigInt(n - k + i) / BigInt(i);
  return result;
}

function theoreticalDistribution(config) {
  const { population, referenceSize, drawSize } = config;
  const total = combinations(population, drawSize);
  return {
    hipotese: 'Sorteio uniforme e independente dos concursos anteriores.',
    tamanhoUniverso: population,
    dezenasSorteadas: drawSize,
    tamanhoConjuntoReferencia: referenceSize,
    probabilidadePorDezena: drawSize / population,
    coincidenciasEsperadas: referenceSize * drawSize / population,
    resultadosPossiveis: total.toString(),
    distribuicao: Array.from({ length: drawSize + 1 }, (_, hits) => {
      const favorable = combinations(referenceSize, hits)
        * combinations(population - referenceSize, drawSize - hits);
      const probability = Number(favorable) / Number(total);
      return {
        acertos: hits,
        resultadosFavoraveis: favorable.toString(),
        probabilidade: probability,
        umEm: probability ? 1 / probability : null,
      };
    }),
    observacao: config.id === 'diadesorte'
      ? 'Somente as sete dezenas. O Mês de Sorte é separado e não consta neste histórico.'
      : 'Distribuição de coincidências de um conjunto fixo de referência; não são previsões.',
  };
}

function descriptiveStatistics(records, config) {
  const counts = Array(config.population).fill(0);
  for (const record of records) {
    for (const number of record.dezenas) counts[number - config.minNumber]++;
  }
  return {
    escopo: 'Frequências observadas no histórico completo, em ordem numérica.',
    frequencias: counts.map((count, index) => ({
      dezena: index + config.minNumber,
      ocorrencias: count,
      proporcaoObservada: records.length ? count / records.length : null,
      proporcaoTeorica: config.drawSize / config.population,
    })),
  };
}

module.exports = { combinations, theoreticalDistribution, descriptiveStatistics };

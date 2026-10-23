'use strict';

const LOTTERIES = Object.freeze(Object.fromEntries([
  ['megasena', 'Mega-Sena', 1, 60, 6, 6, 'Mega-Sena'],
  ['lotofacil', 'Lotofácil', 1, 25, 15, 15, 'Lotofacil'],
  ['lotomania', 'Lotomania', 0, 99, 20, 50, 'Lotomania'],
  ['diadesorte', 'Dia de Sorte', 1, 31, 7, 7, 'Dia-de-Sorte'],
].map(([id, name, minNumber, maxNumber, drawSize, referenceSize, page]) => [id, Object.freeze({
  id, name, minNumber, maxNumber, drawSize, referenceSize,
  population: maxNumber - minNumber + 1,
  source: `https://loterias.caixa.gov.br/Paginas/${page}.aspx`,
})])));

function getLottery(id) {
  if (!Object.hasOwn(LOTTERIES, id)) throw new Error(`Loteria desconhecida: ${id}.`);
  return LOTTERIES[id];
}

module.exports = { LOTTERIES, getLottery };

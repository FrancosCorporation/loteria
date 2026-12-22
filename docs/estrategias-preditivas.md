# Avaliação de estratégias por acertos

## Objetivo e limite

O experimento compara formas de escolher **uma combinação simples por concurso**, usando somente resultados anteriores. A métrica principal é a média de dezenas coincidentes entre a combinação escolhida e o resultado seguinte. Isso responde a uma pergunta diferente do Brier marginal usado no relatório original.

Nenhum modelo torna uma loteria justa previsível. Média de acertos não é probabilidade de prêmio, retorno financeiro ou garantia de desempenho. As combinações produzidas são experimentais; o projeto não registra apostas.

## Protocolo pré-registrado

- Divisão cronológica: 60% treino, 20% validação e 20% teste.
- Cada concurso é previsto e pontuado **antes** de alimentar os estados dos modelos.
- Um campeão por modalidade é escolhido pela maior média de acertos na validação.
- Brier marginal é somente desempate, quando disponível nos dois candidatos; persistindo o empate, vale a ordem fixa de `lib/prediction.js`.
- Depois da seleção, somente o campeão e a referência uniforme são pontuados no teste.
- A incerteza usa diferenças pareadas por concurso e aproximação normal de 95%. Ela pressupõe concursos independentes; dependência temporal pode alterar a cobertura.
- A referência teórica é `tamanho do jogo × dezenas sorteadas ÷ universo`. Ela evita depender somente do resultado acidental do conjunto uniforme fixo.
- Depois do teste local, os campeões são congelados. Concursos oficiais posteriores são coletados somente em cópias para confirmação, sem nova seleção.

Tamanhos dos jogos: 6 dezenas na Mega-Sena, 15 na Lotofácil, 50 na Lotomania e 7 no Dia de Sorte. O Mês de Sorte não entra no Dia de Sorte.

## Candidatos

Os 16 candidatos, nesta ordem, são: uniforme; frequência histórica; frequências dos últimos 20, 50, 100, 200 e 500 concursos; decaimentos com meia-vida de 50 e 200; dezenas frias; atraso; repetição do anterior; Markov; coocorrência com o anterior; construção gulosa por coocorrência; e ensemble histórico/100 concursos.

Frequências, decaimentos, Markov, coocorrências e ensemble usam suavização uniforme equivalente a 100 observações. Empates de dezenas são resolvidos por ordem numérica, sem consultar o resultado atual.

## Executar

```bash
npm run avaliar -- --saida /tmp/opencode/loteria-estrategias
```

O comando lê os históricos originais sem modificá-los, grava `estrategias-<modalidade>.json` para as quatro modalidades e congela `campeoes.json`. Duas execuções sobre a mesma base e versão produzem arquivos idênticos.

Para confirmar em uma cópia já atualizada:

```bash
npm run confirmar -- \
  --campeoes /tmp/opencode/loteria-estrategias/campeoes.json \
  --dados-futuros /tmp/opencode/loteria-futura \
  --saida /tmp/opencode/loteria-estrategias/confirmacao.json
```

A confirmação rejeita uma cópia que não preserve integralmente o prefixo original. Se houver apenas um concurso novo, informa os acertos, mas não inventa um intervalo que exige ao menos duas observações.

## Resultado retrospectivo de 19/11/2026

Os valores abaixo foram obtidos antes da coleta de confirmação. O teste local é evidência exploratória, não garantia futura. Os JSONs e seus hashes desta execução estão preservados em `output/estrategias/`.

| Modalidade | Campeão na validação | Média na validação | Campeão no teste | Uniforme no teste | Média teórica | Diferença pareada e IC aproximado |
|---|---|---:|---:|---:|---:|---|
| Mega-Sena | `decaimento_200` | 0,6316 | 0,6689 | 0,5688 | 0,6000 | +0,1002 `[+0,0157; +0,1846]` |
| Lotofácil | `markov` | 9,1074 | 9,0317 | 9,0441 | 9,0000 | −0,0124 `[−0,1258; +0,1010]` |
| Lotomania | `pares_anterior` | 10,1349 | 9,9037 | 9,9317 | 10,0000 | −0,0280 `[−0,2508; +0,1947]` |
| Dia de Sorte | `frequencia_historica` | 1,6447 | 1,6272 | 1,5044 | 1,5806 | +0,1228 `[−0,0466; +0,2922]` |

Na Mega-Sena, o intervalo contra o **conjunto uniforme fixo** ficou acima de zero neste recorte. Isso não basta para afirmar previsão: a referência fixa também ficou abaixo da média teórica, houve seleção entre candidatos e modalidades, e o resultado precisa ser replicado nos concursos posteriores. Nas outras três modalidades, não houve ganho demonstrado contra a referência.

## Combinações experimentais seguintes

Estas combinações usam o campeão congelado treinado até o último registro da base original. Não são recomendações financeiras nem aumentam a chance matemática de um sorteio uniforme.

- Mega-Sena: `10 11 34 38 46 56`
- Lotofácil: `01 02 03 04 09 10 11 12 13 14 18 20 21 24 25`
- Dia de Sorte: `04 07 10 11 17 20 24`
- Lotomania: consulte as 50 dezenas em `campeoes.json` ou no aplicativo.

## Confirmação independente

Os campeões foram congelados em `campeoes.json` com SHA-256 `3b609ae11d6ed910136262cc2f5618e0ee2bd5a6debc3b41942e4ec27a52130f`. Depois disso, as cópias temporárias foram atualizadas pela API oficial. Os quatro históricos originais permaneceram inalterados.

| Modalidade | Novos concursos | Campeão | Média do campeão | Média uniforme | Diferença pareada e IC aproximado |
|---|---:|---|---:|---:|---|
| Mega-Sena | 142 (2946–3087) | `decaimento_200` | 0,6056 | 0,6901 | −0,0845 `[−0,2688; +0,0998]` |
| Lotofácil | 204 (3630–3833) | `markov` | 9,0441 | 9,0784 | −0,0343 `[−0,2537; +0,1851]` |
| Lotomania | 146 (2856–3001) | `pares_anterior` | 10,2055 | 10,3836 | −0,1781 `[−0,6198; +0,2637]` |
| Dia de Sorte | 211 (1141–1351) | `frequencia_historica` | 1,5687 | 1,6066 | −0,0379 `[−0,2291; +0,1533]` |

**Nenhum campeão confirmou vantagem.** As quatro diferenças pontuais contra a referência foram negativas e todos os intervalos incluíram zero. Em particular, o resultado positivo retrospectivo da Mega-Sena não se replicou. Não houve substituição de modelos após essa consulta.

A conclusão objetiva é que este experimento **não encontrou uma estratégia comprovadamente superior à escolha uniforme**. As combinações experimentais continuam disponíveis para reproduzir o estudo, não como promessa de maximização futura. Novas alterações de modelo depois desta confirmação precisarão de outro período verdadeiramente não consultado.

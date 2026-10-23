# Findings

## Inspeção local
- Árvore limpa inicialmente; nenhum AGENTS.md aplicável encontrado nos ancestrais.
- Entry point de 203 linhas mistura coleta, leitura e gerador ponderado por frequência.
- Não há avaliação histórica fora da amostra; comentários afirmam tendências sem evidência.
- Parser aceita cardinalidade arbitrária, dezenas repetidas e faixa 1..100 para todas as modalidades.
- Lotomania deveria aceitar 00; o gerador usa 1..100 e o parser rejeita zero.
- Coleta trata HTTP 500 como base atualizada; isso mascara falhas do serviço.
- Último concurso é inferido pela última linha, sem ordenar/deduplicar.
- package-lock.json existe e é rastreado; havia sido omitido pelo filtro da listagem inicial.
- Históricos existentes: Lotofácil 3629 linhas, Mega-Sena 2945, Lotomania 2855, Dia de Sorte 1140.
- Nenhuma automação financeira ou de apostas existe.
- Os quatro históricos são contíguos, sem duplicatas ou dezenas inválidas pelas regras corretas.
- Lotomania contém 00 desde o concurso 1; a validação antiga descartava esses registros válidos.
- Fontes oficiais confirmam Lotofácil C(25,15)=3.268.760; Mega-Sena C(60,6)=50.063.860;
  Dia de Sorte C(31,7)=2.629.575. Lotomania: 20 sorteados, 50 marcados entre 100.
- Dia de Sorte tem Mês de Sorte separado; os históricos locais não contêm esse dado.

## Referências consultadas em 2026-10-22
- Regras oficiais: https://loterias.caixa.gov.br/Paginas/Lotofacil.aspx
- Regras oficiais: https://loterias.caixa.gov.br/Paginas/Lotomania.aspx
- Regras oficiais: https://loterias.caixa.gov.br/Paginas/Mega-Sena.aspx
- Regras oficiais: https://loterias.caixa.gov.br/Paginas/Dia-de-Sorte.aspx
- Brier binário é o erro quadrático médio das probabilidades; menor é melhor:
  https://scikit-learn.org/stable/modules/generated/sklearn.metrics.brier_score_loss.html
- Resultados históricos e métricas marginais não demonstram previsão de uma combinação completa.

## Resultado final
- Lotofácil: treino 2177, validação 726, teste 726; Brier uniforme 0,24 e histórico 0,23997046065397526.
- Intervalo normal aproximado da diferença por concurso: [-0,00020907738233073484; 0,00014999869028096627].
- Mega-Sena e Lotomania selecionaram uniforme na validação; Dia de Sorte não superou uniforme no teste.
- Não foi demonstrada vantagem preditiva por nenhuma avaliação.
- Confirmado contrato da API em consulta real de leitura do concurso 1 da Lotofácil; nenhuma escrita nos históricos.

## Continuidade — medições solicitadas
- Usuário autorizou melhorar o código em escopo educacional e pediu frequência, ausência, repetições e outros padrões.
- Não implementar filtros para apostas, recomendações de dezenas, pagamentos ou automação de jogos.
- Recontagem da Lotofácil: 3628 pares consecutivos, 32540 repetições individuais / 54420 oportunidades = 59,7942%.
- Média de 8,96913 dezenas repetidas; 396 pares tiveram menos de oito repetidas. Isso não é mínimo garantido.
- Nenhuma combinação completa repetida na base local. Essa observação não exclui repetição futura.
- Métricas descritivas do histórico completo devem permanecer separadas dos modelos avaliados cronologicamente.
- Novo relatório inclui todos os pares de dezenas, em ordem numérica, e compara períodos fixos sem recomendar combinações.
- Repetições teóricas usam drawSize como referência: na Lotomania são 20 contra 20 (média 4), nunca 50 contra 20.
- Saída preserva probabilidades positivas pequenas como <0,01%, sem sugerir que sejam impossíveis.

## Comparação executada com versão anterior
- Fonte antiga: lotofacil.js do commit 00b10c5be81adf7a0e2124173085925185919df7.
- Executadas funções de leitura antigas isoladas do main, sem coleta ou geração de sugestões.
- Mesma base da Lotomania: antiga 2288 registros; atual 2855; 567 concursos válidos (19,86%) descartados antes por conter 00.
- Mega-Sena, Lotofácil e Dia de Sorte: contagens coincidem nas duas leituras.
- Casos sintéticos confirmam que a antiga aceita dezena 100 na Mega-Sena, dezenas repetidas e cardinalidade incorreta; atual rejeita esses dados.
- Antiga não deduplica registros idênticos e infere último concurso pela última linha; atual normaliza e ordena.
- Não há métrica de acertos diretamente comparável: antiga gera combinações aleatórias, atual não gera combinações.
- Referência uniforme não é a versão antiga. Comparação de Brier atual versus uniforme permanece sem vantagem demonstrada.

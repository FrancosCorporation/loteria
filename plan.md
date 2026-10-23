# Plano — loteria

## Estado em 23/10/2026

O projeto executa análise estatística educacional de quatro históricos oficiais, em Node.js 22+ e CommonJS, sem dependências externas. O entrypoint continua sendo `lotofacil.js`.

## Entregue

- [x] Coleta oficial com timeout de 15s, tentativas limitadas e falhas explícitas.
- [x] Validação específica por modalidade, inclusive 00 da Lotomania, datas e duplicatas.
- [x] Preenchimento de lacunas, backup e gravação após validar toda a coleta.
- [x] Distribuição hipergeométrica com contagens combinatórias exatas em BigInt.
- [x] Avaliação cronológica 60/20/20, sem usar o resultado antes de pontuá-lo.
- [x] Modelos uniforme e de frequências suavizadas, seleção pela validação e avaliação final.
- [x] Brier e intervalo aproximado da diferença por concurso, sem confundir métrica com acertos.
- [x] CLI offline, argumentos para execução não interativa e exportação JSON determinística.
- [x] Medições de repetição, ausência, coocorrência, paridade, somas e sequências, com frequências por períodos.
- [x] Opção --detalhes e exportação das medições em padroesHistoricos, versão metodológica 2.
- [x] 37 testes offline e CI em Node 22/24.
- [x] Docker não-root com `/app` gravável para exportar; relatórios gerados fora do contexto da imagem, CI em Node 22/24 e smoke offline de exportação.
- [x] Compose validado e históricos versionados preservados.

## Resultados e limites

As quatro avaliações não demonstraram vantagem preditiva. Na Lotofácil, uma pequena diferença de Brier é compatível com flutuação; Mega-Sena e Lotomania selecionaram uniforme na validação; Dia de Sorte não superou uniforme no teste. A metodologia não prevê a combinação completa nem busca garantir um percentual de acerto.

A base local termina em março/2026 na Lotofácil e novembro/2025 nas outras três modalidades. Atualização com a API é explícita. O Mês de Sorte não consta nos históricos. O intervalo é uma aproximação normal e pode ser afetado por dependência temporal.

O build Docker e a exportação JSON dentro da imagem foram validados em 23/10/2026. A avaliação com novos concursos permanece futura; ela deve usar resultados que não tenham participado da seleção da metodologia.

## Continuidade

1. Avaliar versões futuras em concursos ainda não usados para escolher a metodologia.
2. Considerar agendamento somente para atualização de resultados e relatórios educacionais.
3. Preservar o acervo e as variantes em `archive/`.

Registro detalhado desta tarefa: `.planning/2026-10-22-analise-estatistica-verificavel/`.

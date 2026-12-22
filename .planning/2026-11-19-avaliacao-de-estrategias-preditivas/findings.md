# Findings & Decisions

## Requirements
- Objetivo: procurar a melhor estratégia possível com os resultados históricos para maximizar acertos futuros.
- Não afirmar que loteria justa é previsível; qualquer vantagem precisa aparecer fora da amostra e ser distinguível de ruído.
- Avaliar as quatro modalidades já suportadas, com atenção especial à Lotofácil.
- Não alterar os históricos originais nem fazer apostas. Após congelar os modelos, novos concursos poderão ser coletados somente em cópias temporárias para confirmação independente.
- Após os experimentos, criar um aplicativo Android nativo e compilar um APK instalável para o telefone do usuário.
- O app não usará WebView como substituto de interface nativa e apresentará as limitações estatísticas de forma visível.

## Pré-registro anterior à execução dos modelos
- Divisão cronológica: 60% treino, 20% validação, 20% teste; cada concurso alimenta os modelos somente depois de ser avaliado.
- Cada estratégia escolhe exatamente `referenceSize` dezenas: 6 Mega-Sena, 15 Lotofácil, 50 Lotomania e 7 Dia de Sorte.
- Métrica de seleção: maior média de coincidências por aposta na validação. Desempate: menor erro Brier na validação; persistindo empate, ordem fixa da lista abaixo.
- Teste final: média de acertos, diferença pareada contra uniforme, intervalo normal aproximado de 95% por concurso e distribuição de acertos. Nenhuma troca de modelo após ver o teste será apresentada como confirmação independente.
- Candidatos em ordem fixa:
  1. `uniforme`: conjunto fixo em ordem numérica, sem usar histórico.
  2. `frequencia_historica`: maiores frequências acumuladas.
  3. `frequencia_20`: maiores frequências nos últimos até 20 concursos.
  4. `frequencia_50`: janela de 50.
  5. `frequencia_100`: janela de 100.
  6. `frequencia_200`: janela de 200.
  7. `frequencia_500`: janela de 500.
  8. `decaimento_50`: frequência exponencial com meia-vida de 50 concursos.
  9. `decaimento_200`: frequência exponencial com meia-vida de 200 concursos.
  10. `frio_historico`: menores frequências acumuladas.
  11. `atraso`: maiores ausências atuais.
  12. `repetir_anterior`: prioriza dezenas do concurso anterior e completa por frequência histórica.
  13. `markov`: probabilidade condicional de cada dezena dado se apareceu ou não no concurso anterior, suavizada pela taxa marginal.
  14. `pares_anterior`: pontua cada dezena pela coocorrência histórica com as dezenas do concurso anterior, com suavização pela frequência marginal.
  15. `coocorrencia_gulosa`: constrói o jogo incrementalmente por frequência e coocorrência entre as dezenas escolhidas.
  16. `ensemble`: média das probabilidades marginais histórica e dos últimos 100, ambas suavizadas.
- Desempate de dezenas dentro de um modelo: maior probabilidade/score, menor Brier marginal quando aplicável somente na seleção do modelo, e por fim ordem numérica fixa. Nenhum resultado futuro entra no desempate.
- Ao final, o modelo campeão da validação será treinado até o último concurso apenas para gerar uma combinação experimental seguinte; isso não altera suas métricas de teste.

## Research Findings
- A auditoria já confirmou 43/43 testes aprovados, integridade das quatro bases e relatórios atuais determinísticos.
- `lib/evaluation.js:6-10` contém somente uniforme, frequência histórica e frequência dos últimos 100; `lib/evaluation.js:93-117` seleciona e testa exclusivamente por Brier marginal. Portanto, a avaliação atual não escolhe o modelo pela média de acertos de uma aposta.
- Reuso confirmado: `lib/lotteries.js` fornece regras; `lib/history.js` normalização; `lib/statistics.js` distribuição hipergeométrica; `lib/evaluation.js` fórmula de comparação pareada e suavização dos modelos existentes.
- Detalhes fixados antes da execução: prior uniforme equivalente a 100 concursos para frequências e ensemble; Markov usa prior de 100 transições condicionado à frequência marginal; decaimento usa prior de 100 na massa efetiva; coocorrências usam prior de 100 com expectativa marginal. Brier será desempate somente quando ambos os modelos produzirem vetores probabilísticos válidos; nos demais empates vale a ordem fixa.
- Além da referência fixa, o relatório incluirá a média teórica hipergeométrica, evitando depender apenas do desempenho acidental de um único conjunto uniforme.
- Toolchain inicial: Java 21 e adb presentes; Gradle, sdkmanager e Kotlin ausentes. Há 138 GB livres. SDK/Gradle serão isolados dentro do projeto, sem instalação global.
- O detector ECC auxiliar não está instalado nos caminhos conhecidos; runner confirmado diretamente por `package.json` e execução anterior: npm/`node --test`.
- Resultados retrospectivos: Mega `decaimento_200` 0,6689 contra uniforme 0,5688 (IC pareado +0,0157 a +0,1846); Lotofácil `markov` 9,0317 contra 9,0441; Lotomania `pares_anterior` 9,9037 contra 9,9317; Dia de Sorte `frequencia_historica` 1,6272 contra 1,5044 (IC inclui zero).
- Campeões congelados antes da coleta futura em `/tmp/opencode/loteria-auditoria/estrategias-run-a/campeoes.json`, SHA-256 `3b609ae11d6ed910136262cc2f5618e0ee2bd5a6debc3b41942e4ec27a52130f`. Duas execuções retrospectivas foram idênticas byte a byte.
- Coleta futura somente em cópias: Mega 142 novos (2946–3087), Lotofácil 204 (3630–3833), Lotomania 146 (2856–3001), Dia de Sorte 211 (1141–1351). Originais preservados por `git diff --exit-code`.
- Confirmação independente: todos os campeões ficaram abaixo da referência uniforme e todos os intervalos incluíram zero. Mega 0,6056 vs 0,6901; Lotofácil 9,0441 vs 9,0784; Lotomania 10,2055 vs 10,3836; Dia de Sorte 1,5687 vs 1,6066. O ganho retrospectivo da Mega não se replicou. Não existe vantagem preditiva confirmada no experimento.

## Technical Decisions
| Decision | Rationale |
|----------|-----------|
| Reutilizar os módulos locais antes de criar código | Exigência do workspace e redução de divergências de parsing/matemática |
| Pré-registro amplo, mas uma única seleção por modalidade | Explorar alternativas sem esconder o problema de múltiplas comparações |
| Não otimizar diretamente somente prêmios máximos | Jackpots são raros demais para fornecer seleção estatisticamente estável nas amostras disponíveis |

## Novo pedido: atualização e apresentação
- O APK anterior não baixa concursos: `AnalysisViewModel` lê somente assets e o manifesto não declara `INTERNET`.
- O usuário escolheu verificação ao abrir e semanal em segundo plano, linha discreta de última atualização e visual com bolas coloridas.
- A geração deve continuar offline com o último histórico válido salvo; estatísticas e relatórios continuam fora da tela.
- Reuso: `lib/collector.js` define API oficial, preenchimento de lacunas, três tentativas e proteção contra divergências; `lib/history.js` define validação e gravação somente após validar o conjunto completo; `HistoryParser.java` já implementa validação, normalização e JSON sem dependência.
- Implementação Android necessária porque o coletor Node não executa no app; a nova persistência ficará no armazenamento privado e nunca substituirá os arquivos históricos originais do repositório/assets.
- A atualização semanal usará WorkManager com rede disponível; o agendamento é flexível e pode sofrer atraso por Doze/bateria. A tela informará somente a última atualização concluída, não progresso ou erro.
- Implementação concluída: o repositório lê primeiro a cópia privada e usa os assets como fallback; a gravação valida, sincroniza um arquivo temporário e o move sobre o destino. O atualizador preenche lacunas, faz três tentativas para falhas temporárias e rejeita divergências ou API anterior ao acervo local.
- O coordenador registra a data somente depois de concluir as quatro modalidades. Uma falha pode deixar modalidades já validadas atualizadas, mas nunca substitui dados por conteúdo inválido nem apresenta uma data de sucesso completo.
- O `AnalysisViewModel` compara a versão do arquivo salvo antes de reutilizar pesos e recarrega o histórico quando ela muda. A geração não depende da conclusão da atualização nem de internet.
- Interface nativa: `GameCardView` desenha os números em bolas, informa todas as dezenas na descrição de acessibilidade e acomoda as 50 dezenas da Lotomania. As quatro cores com números brancos têm contraste mínimo de 4,5:1 nos testes.
- Evidências finais: 58/58 testes Android, 58/58 testes Node, `assembleDebug` e `lintDebug` concluídos, lint com 0 erros e 9 avisos. A consulta real aos endpoints mais recentes retornou HTTP 200 e registros válidos nas quatro modalidades.
- APK final: versão 1.1 (`versionCode 2`), pacote `br.com.francoscorporation.loteria`, `minSdk 26`, `target/compileSdk 35`, assinatura v2 válida. Permissões finais: `INTERNET`, `WAKE_LOCK`, `ACCESS_NETWORK_STATE` e `RECEIVE_BOOT_COMPLETED`; `FOREGROUND_SERVICE` e a permissão auxiliar de receivers foram removidas do merge.
- Revisão independente inicial encontrou quatro problemas: falha de uma modalidade bloqueava as seguintes, retorno do segundo plano não agendava, retry em backoff podia bloquear a abertura e gravação inválida podia esvaziar o acervo. Todos foram corrigidos com testes de regressão; a revisão posterior aprovou sem achados restantes de alta ou média severidade.
- APK de entrega substituído e idêntico byte a byte ao build: 2.900.034 bytes, SHA-256 `222184e9bfef72615507f13693f08539b1f0057965ec1b2d42158d8dedd9cb26`.
- Os quatro históricos dentro do APK entregue continuam idênticos byte a byte aos arquivos originais e aos assets do projeto.

## Issues Encountered
| Issue | Resolution |
|-------|------------|
| Falha em uma modalidade impedia consultar as seguintes | Tentar todas, guardar a primeira falha e manter o timestamp condicionado ao sucesso integral; interrupções continuam abortando |
| Retornar do segundo plano não agendava nova verificação | Agendar também em `MainActivity.onRestart`, mantendo `KEEP` contra duplicação de execução |
| Retry pendente impedia nova verificação imediata com `KEEP` | Abertura termina após as tentativas internas sem backoff do WorkManager; rotina semanal mantém retry |
| Parser descartava registro inválido e `save()` podia gravar arquivo vazio | Rejeitar `invalidLines` antes de criar temporário ou substituir o destino; teste confirma preservação byte a byte |

## Resources
- Relatórios e scripts temporários ficarão em `/tmp/opencode/loteria-auditoria/`.

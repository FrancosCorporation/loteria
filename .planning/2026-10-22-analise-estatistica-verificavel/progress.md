# Progress

## 2026-10-22
- Inspecionados código, documentação, infraestrutura e amostras dos históricos.
- Definido escopo de análise educacional com validação temporal e probabilidades verificáveis.
- Iniciada verificação das regras nas páginas oficiais da Caixa.
- Implementados módulos de validação, coleta, combinatória exata, avaliação temporal e CLI offline.
- Primeira análise local da Lotofácil: 3629 concursos, teste final de 726; Brier uniforme 0,24 e histórico 0,23997046.
- Primeira suíte: 27/28 passaram; uma referência decimal arbitrária do teste da Lotomania estava incorreta.
  Corrigido para verificar o valor inteiro da tabela oficial; a enumeração exaustiva pequena e as identidades combinatórias já passavam.
- Acrescentado intervalo aproximado da diferença de Brier pareada por concurso para explicitar incerteza.

## 2026-10-23
- Suíte com 29 testes aprovada; resultados dos quatro históricos exportados para output/relatorio-*.json.
- Lotofácil: intervalo da diferença [-0,00020908; 0,00015000], compatível com zero.
- Mega-Sena e Lotomania: validação selecionou uniforme; Dia de Sorte: frequência não superou uniforme no teste.
- Nenhuma das quatro avaliações demonstrou vantagem preditiva; dados originais preservados.
- Consulta real da API aprovada, somente leitura do concurso 1 da Lotofácil.
- npm ci, npm audit (zero vulnerabilidades), sintaxe de todos os módulos, Compose config e diff --check aprovados.
- README, plan.md, resumo.md e histórico de melhorias atualizados. CI inclui a suíte real.
- Concluída a implementação educacional. Não executados container, coleta integral, pagamentos ou apostas.

### Complemento educacional autorizado
- Criado lib/patterns.js com frequências por períodos, ausências, repetições, coocorrências, paridade, soma e sequências.
- Tratadas lacunas, denominadores vazios, ausência parcialmente observada e 00 da Lotomania.
- Relatório v2: resumo padrão, --detalhes para tabelas por dezena e estrutura, JSON com todos os pares e períodos.
- 37 testes passaram; CLI executada com --detalhes e exportação. Quatro relatórios v2 gerados localmente.
- Revisão de saída encontrou arredondamento de probabilidades positivas para zero; corrigido para <0,01% e coberto por teste.
- Históricos originais preservados. Modelos preditivos não modificados; novas medidas são descritivas e nenhuma vantagem preditiva foi demonstrada.

### Execução e comparação solicitada
- Reexecutada suíte: 37/37 aprovados; regenerados os quatro relatórios da versão atual.
- Parser do commit 00b10c5 executado sobre os mesmos acervos e seis casos sintéticos em diretório temporário.
- Confirmada recuperação de 567 concursos válidos da Lotomania e melhor validação de registros.
- Gerado output/relatorio-comparacao.json, com commit antigo, contagens, SHA-256 das bases, resultados atuais e limites.
- Melhoria comprovada de integridade; melhoria de acertos não demonstrada. Não executada coleta nem geração de sugestões.

### Retomada de integração — 2026-10-23
- Reexecução independente: `npm run check` aprovou 37/37, `npm audit --audit-level=high` reportou zero vulnerabilidades, `docker compose config -q`, sintaxe dos módulos e `git diff --check HEAD` passaram.
- Análises offline das quatro modalidades produziram JSON válido, versão metodológica 2 e avaliação concluída em scratch temporário. Históricos e `output/jogos.txt` permaneceram idênticos.
- Docker build revelou que `/app` era somente leitura para `node`; corrigido o ownership do diretório. Build e smoke offline no container passaram, incluindo exportação em `/app` como UID 1000. CI recebeu build e smoke de container não-root.
- `.dockerignore` agora exclui relatórios JSON gerados e conserva o histórico manual `output/jogos.txt`.

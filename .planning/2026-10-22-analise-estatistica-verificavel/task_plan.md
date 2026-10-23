# Reestruturação da análise estatística

## Goal
Melhorar a confiabilidade da análise educacional dos históricos: validação por modalidade,
probabilidades combinatórias e avaliação temporal de modelos de frequência contra o acaso.
Entregar código executável e resultados reproduzíveis, sem promessas de acerto ou automação de apostas/pagamentos.

## Next Step
Nenhuma implementação pendente neste plano. Retomar a comparação preditiva somente quando houver concursos oficiais posteriores ao período já avaliado e preservar a separação temporal; não iniciar integração financeira sem escolha explícita de provedor e modalidade.

## Phases
### Phase 1 — Diagnóstico e referências
**Status:** complete
- [x] Inspecionar entrypoint, documentação e estado do Git.
- [x] Conferir regras e integridade dos históricos.

### Phase 2 — Implementação
**Status:** complete
- [x] Separar catálogo, histórico/coleta, estatística, avaliação e apresentação.
- [x] Implementar validação de dezenas, deduplicação e falhas de coleta explícitas.
- [x] Implementar probabilidades exatas e avaliação cronológica sem dados futuros.
- [x] CLI offline e exportação JSON reproduzível.

### Phase 3 — Verificação e entrega
**Status:** complete
- [x] Testes relevantes para matemática, vazamento temporal, integridade e rede simulada.
- [x] Rodar a análise nos quatro históricos sem modificá-los.
- [x] Atualizar README e CI; registrar resultados e limites.

### Phase 4 — Medições educacionais adicionais
**Status:** complete
- [x] Frequências por períodos, repetições e ausências com tratamento de lacunas.
- [x] Coocorrências, paridade, somas e sequências, com referências matemáticas explícitas.
- [x] Integrar resumo no terminal, detalhes por dezena e exportação JSON.
- [x] Verificar contagens em exemplos pequenos, testar integração e atualizar documentação.

### Phase 5 — Executar e comparar com a versão anterior
**Status:** complete
- [x] Rodar a suíte e os quatro relatórios atuais.
- [x] Comparar leitura dos mesmos históricos e casos de integridade com o código de HEAD.
- [x] Registrar métricas atuais e explicitar que não existe comparação direta de acertos entre saídas distintas.

## Verification
- 29 testes offline aprovados em Node 22.22.1.
- npm ci e npm audit aprovados (zero dependências/vulnerabilidades).
- Sintaxe de todos os módulos, docker compose config e git diff --check aprovados.
- Consulta oficial somente de leitura do concurso 1 da Lotofácil aprovada.
- Históricos versionados e output/jogos.txt com diff vazio.
- Relatórios locais das quatro modalidades em output/relatorio-*.json.
- Container e atualização integral dos históricos não executados; rede simulada coberta na suíte.
- Complemento: 37 testes aprovados, CLI com --detalhes executada e quatro relatórios atualizados para versão 2.
- Probabilidades positivas muito pequenas são apresentadas como <0,01%, evitando arredondá-las a zero nas tabelas resumidas.
- Comparação com 00b10c5: parser antigo lê 2288/2855 concursos da Lotomania; atual lê 2855/2855. Demais acervos têm mesmas contagens.
- Seis casos comparativos de integridade executados offline. Relatório em output/relatorio-comparacao.json.

## Decisions
- O fluxo suportado será análise estatística educacional, sem geração de palpites ou integração financeira.
- Preservar os históricos versionados e as variantes em archive/.
- Manter Node.js 22+, CommonJS e o entrypoint lotofacil.js.
- Testar esta reestruturação: a restrição histórica mencionada em plan.md não é uma instrução vigente e esta alteração envolve cálculos e validação de dados externos.

## Errors
- apply_patch rejeitou delete/add do mesmo arquivo na mesma operação; corrigido usando escrita única nos arquivos recém-gerados.
- Primeira suíte: referência decimal do teste de Lotomania incorreta; ajustada à tabela oficial truncada, mantendo checagens exatas independentes por enumeração.
- Busca de AGENTS.md sem resultados retornou código 1 e interrompeu leitura encadeada do plano; leitura refeita separadamente, sem perda de dados.

# Plano — loteria

**Regra de limpeza:** ao terminar cada tarefa, apague o que você criou para testar ou gerar (temporários, bancos e volumes de teste, contêineres, imagens, builds, capturas, logs) e confira que saiu; reutilize o mesmo banco de teste; nunca apague o que não criou, dados reais, saves, entregas ou o que outra sessão esteja usando.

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

## Fluxo Pix sob demanda — retomada em 25/10/2026

- [x] Protótipo local com destinatário fixo, revisão explícita, confirmação humana, limites, prevenção de duplicidade e histórico local.
- [x] Modo demo sem chamadas financeiras e modo sandbox com token de teste e identificação explícita de resultados não reais.
- [x] 59 testes offline, incluindo assinatura/idempotência do modo live via provedor simulado; smoke HTTP do demo local.
- [ ] Sandbox real: tentativa de R$ 1,00 com `X-test-token: true` retornou HTTP 403 sem ID de payout; requer credencial de teste com permissão Payouts.
- [ ] Produção segue condicionada à elegibilidade e configuração da conta Payouts, credenciais, chave pública registrada e confirmação do titular/instituição. Nenhuma transferência real foi feita.

## Resultados e limites

As quatro avaliações não demonstraram vantagem preditiva. Na Lotofácil, uma pequena diferença de Brier é compatível com flutuação; Mega-Sena e Lotomania selecionaram uniforme na validação; Dia de Sorte não superou uniforme no teste. A metodologia não prevê a combinação completa nem busca garantir um percentual de acerto.

A base local termina em março/2026 na Lotofácil e novembro/2025 nas outras três modalidades. Atualização com a API é explícita. O Mês de Sorte não consta nos históricos. O intervalo é uma aproximação normal e pode ser afetado por dependência temporal.

O build Docker e a exportação JSON dentro da imagem foram validados em 23/10/2026. A avaliação com novos concursos permanece futura; ela deve usar resultados que não tenham participado da seleção da metodologia.

## Continuidade

1. Avaliar versões futuras em concursos ainda não usados para escolher a metodologia.
2. Considerar agendamento somente para atualização de resultados e relatórios educacionais.
3. Preservar o acervo e as variantes em `archive/`.

Registro detalhado desta tarefa: `.planning/2026-10-22-analise-estatistica-verificavel/`.

## Consolidado em 22/12/2026

Extraído dos documentos soltos do projeto; a origem está entre parênteses. Os originais estão em `.quarentena/2026-12-22/loteria/` e no histórico do git. Datas e estados são os da época de cada documento.

- Phase 2 (in_progress): revisar todo o código de produção e automações, testes, dados, Docker/CI, segurança e dependências, e confirmar cada achado com referências de arquivo e linha (.planning/2026-11-19-auditoria-completa-do-repositorio/task_plan.md)
- Phase 4 (pending): classificar achados por severidade, remover falsos positivos, comparar a cobertura da auditoria com o inventário completo e registrar limitações, erros e evidências finais (.planning/2026-11-19-auditoria-completa-do-repositorio/task_plan.md)
- Phase 5 (pending): apresentar resumo executivo, achados priorizados e resultados dos testes; informar que nenhum código-fonte foi alterado e preservar as mudanças pré-existentes (.planning/2026-11-19-auditoria-completa-do-repositorio/task_plan.md)
- Next Step: concluir as duas revisões estáticas independentes (núcleo de loterias e protótipo Pix, ambas somente leitura) e verificar arquivos arquivados, dados e inconsistências de configuração; consolidação ainda aguardada (.planning/2026-11-19-auditoria-completa-do-repositorio/progress.md)
- Divergência documental de contagem de testes: `README.md:97` e `plan.md:19` informam 37, enquanto `plan.md:27` e `resumo.md:8` informam 43 após o fluxo Pix; pode exigir atualização documental (.planning/2026-11-19-auditoria-completa-do-repositorio/findings.md)
- Achado ALTO confirmado de segredos/PII no contexto e na imagem Docker segue sem correção nesta auditoria (escopo somente leitura); causa em `Dockerfile:6` (`COPY . .`) e `.dockerignore` que não exclui `pix-workflow/` (.planning/2026-11-19-auditoria-completa-do-repositorio/findings.md)
- O teste do protótipo Pix não existirá em checkout limpo nem na CI até ser adicionado ao Git; a checagem de sintaxe dos arquivos de `archive/` usa `|| true`, portanto a CI não falha com erro de sintaxe nesses experimentos (.planning/2026-11-19-auditoria-completa-do-repositorio/findings.md)
- Risco legado em `archive/`: os dois experimentos importam `node-fetch`, inexistente nas dependências atuais, fazem coleta/gravação automática sem os timeouts do fluxo suportado, e `archive/lotofacil_qwen3.5.js:64-88` tem laço sem limite externo para produzir três sugestões (.planning/2026-11-19-auditoria-completa-do-repositorio/findings.md)
- Retomar a comparação preditiva somente quando houver concursos oficiais posteriores ao período já avaliado, preservando a separação temporal; não iniciar integração financeira sem escolha explícita de provedor e modalidade (.planning/2026-10-22-analise-estatistica-verificavel/task_plan.md)
- Container e atualização integral dos históricos não foram executados; rede simulada coberta apenas na suíte; não executados pagamentos ou apostas (.planning/2026-10-22-analise-estatistica-verificavel/task_plan.md)
- Nenhuma ação pendente no escopo; fase atual "Concluído"; Next: APK 1.1 com atualização automática e nova interface entregue e verificado (.planning/2026-11-19-avaliacao-de-estrategias-preditivas/progress.md)
- Next Step registrado no plano: nenhuma ação pendente no escopo; APK 1.1 entregue e verificado; todas as Phases 1 a 11 marcadas como complete (.planning/2026-11-19-avaliacao-de-estrategias-preditivas/task_plan.md)
- Limitação aberta: APK debug ainda não executado em emulador/aparelho físico (.planning/2026-11-19-avaliacao-de-estrategias-preditivas/progress.md)
- Limites documentados na revisão independente final: sem TalkBack/aparelho físico, sem restauração após morte do processo e sem reprodução de corrida real no cancelamento (.planning/2026-11-19-avaliacao-de-estrategias-preditivas/progress.md)
- Relatórios e scripts temporários ficarão em `/tmp/opencode/loteria-auditoria/` (.planning/2026-11-19-avaliacao-de-estrategias-preditivas/findings.md)
- Regra permanente para qualquer coleta adicional: novos concursos só poderão ser coletados em cópias temporárias, após congelar os modelos, para confirmação independente; originais nunca são alterados (.planning/2026-11-19-avaliacao-de-estrategias-preditivas/findings.md)
- Proibição permanente de escopo: não alterar os históricos originais nem fazer apostas (.planning/2026-11-19-avaliacao-de-estrategias-preditivas/findings.md)
- Nenhuma decisão em aberto registrada; as decisões tomadas estão consolidadas nas tabelas "Decisions Made" e "Technical Decisions" (.planning/2026-11-19-avaliacao-de-estrategias-preditivas/task_plan.md)
- TEST-01 — não foi adicionada nem executada suíte de testes nesta rodada; o falso script echo foi removido. (MELHORIAS.md)
- Manter estado atual e comandos suportados em README.md e plan.md; as anotações de MELHORIAS.md são auditoria histórica de versões antigas. (MELHORIAS.md)
- Não trocar a API oficial da Caixa por scrape; manter servicebus2.caixa.gov.br e contrato 500/404/!res.ok. (MELHORIAS.md)
- Não excluir os dados .txt (lotofacil.txt, megasena.txt, lotomania.txt, diadesorte.txt, output/jogos.txt, analise_lotofacil.txt, erros_lotofacil.txt). (MELHORIAS.md)
- Não reescrever o coletor em outro runtime/framework; manter Node 20 + commonjs + node-fetch como stack vigente. (MELHORIAS.md)
- Não fazer reescrita de histórico (git filter-repo) no DEVOPS-01; usar git rm --cached + commit. (MELHORIAS.md)
- Novas alterações de modelo depois da confirmação precisarão de outro período verdadeiramente não consultado. (docs/estrategias-preditivas.md)
- Concursos oficiais posteriores são coletados somente em cópias para confirmação, sem nova seleção. (docs/estrategias-preditivas.md)

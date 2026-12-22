# Sessões 19–20/11/2026 — estratégias, app Android, WhatsApp e Mercado Pago

## Estratégias e aplicativo Android

- Implementados o motor `lib/prediction.js` e os scripts de avaliação/confirmação para comparar 16 estratégias nas quatro modalidades, com separação cronológica, seleção somente na validação e modelos congelados antes da consulta a concursos posteriores. Nenhum campeão confirmou vantagem sobre a referência uniforme nos dados futuros; o ganho retrospectivo da Mega-Sena não se replicou. Resultados e limites estão em `docs/estrategias-preditivas.md` e `output/estrategias/`.
- Criado o app Android nativo em Java com Views, sem WebView. A tela permite escolher Mega-Sena, Lotofácil, Lotomania ou Dia de Sorte e gerar três jogos com bolas coloridas, sem exibir estatísticas ou relatórios. A geração usa frequências como pesos nos bastidores, não repete dezenas dentro do mesmo jogo e não registra nem executa apostas.
- Acrescentada atualização pela API oficial da Caixa ao abrir/retornar ao app e semanalmente pelo WorkManager. O coletor preenche lacunas, tenta as quatro modalidades independentemente, repete falhas temporárias e rejeita dados inválidos ou divergentes. Os arquivos atualizados ficam no armazenamento privado com gravação atômica; sem internet, o app usa o último histórico válido ou os assets originais. A data de atualização só muda após sucesso completo nas quatro modalidades.
- Foram corrigidos, com testes de regressão, problemas de ciclo de vida, cancelamento, insets, acessibilidade, repetição de dezenas com pesos esgotados, agendamento, backoff, independência das modalidades e preservação do histórico após falhas. Os quatro históricos originais e os dados Pix locais foram preservados.

## Build e artefato final

- Validação final: **58/58 testes Android**, **58/58 testes Node**, `assembleDebug` concluído e `lintDebug` com **0 erros e 9 avisos não bloqueantes**. Os endpoints oficiais mais recentes responderam HTTP 200 com registros válidos nas quatro modalidades.
- APK final: `android/LoteriaEstatistica-debug.apk`, versão **1.1** (`versionCode 2`), pacote `br.com.francoscorporation.loteria`, Android 8.0 ou superior (`minSdk 26`, `target/compileSdk 35`), assinatura v2 com certificado Android Debug e somente as permissões necessárias para rede e WorkManager.
- O artefato local foi conferido novamente: **2.900.034 bytes**, SHA-256 `222184e9bfef72615507f13693f08539b1f0057965ec1b2d42158d8dedd9cb26`, idêntico ao build; os históricos embutidos continuam idênticos aos originais. Instalação, build e limitações estão em `android/README.md`.
- Não houve execução em aparelho físico/emulador nem validação com TalkBack real. O APK é de teste local, não um pacote para publicação na Play Store.

## Envio verificado pelo WhatsApp empresarial

- O envio usou exclusivamente a sessão Baileys empresarial já existente, sem WhatsApp Web/Chrome e sem novo pareamento. Em `../site_corp/whatssap_vendas/backend/src/services/whatsapp/session.ts`, `EmbeddedWahaSession.sendFile` foi ajustado para preservar o nome do arquivo, remover query/fragmento da URL e usar MIME específico para APK. O ajuste passou por teste, typecheck e Prettier; foi aplicado ao runtime, o backend foi reiniciado e a sessão reconectada.
- O APK foi enviado pela conta **+55 62 98583-5588** ao grupo **Its for me** (`556285835588-1582836582@g.us`), na instância CRM `teste`. Mensagem `3EB013D6ECE5F4C3F5698F`, status `sent`; registro final `6b0085651f9bdb0cf9ed78b9`, conversa `6abff7859c98f756168acb95`, com eco do anexo em `2026-11-20T17:37:44.606Z`.
- A confirmação não se limitou ao status de envio: o anexo retornado pela CDN do WhatsApp foi baixado e comparado ao original. Os dois arquivos têm **2.900.034 bytes** e o mesmo SHA-256 `222184e9bfef72615507f13693f08539b1f0057965ec1b2d42158d8dedd9cb26`, com o nome `LoteriaEstatistica-debug.apk` preservado.
- A identidade operacional da conta e do destino foi registrada em `../site_corp/whatssap_vendas/AGENTS.md`. O health do backend permaneceu degradado somente pelo Ollama; MongoDB, Redis e a sessão WhatsApp estavam operacionais.

## Validação da conta/credencial do Mercado Pago

- A credencial de teste foi validada somente por leitura com `GET https://api.mercadolibre.com/users/me`: **HTTP 200**, conta `3793578294`, `siteStatus: active` e tags `user_product_seller`, `test_user` e `normal`. O Access Token não foi exposto neste registro.
- Foram consultadas as documentações oficiais atuais de Payouts, credenciais, testes e produção. A autenticação bem-sucedida comprova que a credencial é válida para consultar a conta, **não** que a aplicação tenha permissão para Payouts nem que transferências estejam autorizadas.
- A tentativa sandbox anterior de R$ 1,00 permanece registrada como **HTTP 403, sem ID de payout e sem movimentação financeira**. A produção continua bloqueada até haver aplicação Payouts habilitada, testes aprovados, credenciais produtivas, registro da chave pública Ed25519 com a equipe de Integrações e confirmação dos dados do destinatário.
- Nenhum Pix real foi solicitado ou executado, nenhuma aposta foi feita e não houve commit ou push. Todas as alterações preexistentes permanecem locais e preservadas.

---

# Sessão 25/10/2026 — fluxo Pix sob demanda

- Retomado o protótipo em `pix-workflow/`: fluxo local de revisão e confirmação, destinatário fixo, limites por operação/mês, registro local e bloqueio de repetição enquanto houver resultado pendente/incerto.
- Adicionado `PIX_MODE=sandbox`: usa `X-test-token: true`, não exige chave Ed25519 de produção e identifica todos os resultados como testes sem dinheiro real. O modo `demo` segue offline; o modo `live` mantém assinatura Ed25519, idempotência e confirmação explícita.
- Corrigida a mensagem após consulta de status para refletir crédito, devolução, falha ou processamento; reforçada a rejeição de dados placeholder no modo live.
- O e-mail enviado está como chave EMAIL no `pix-workflow/.env` local (permissão 600, ignorado pelo Git), com nome/instituição pendentes e `PIX_MODE=sandbox`. Por solicitação do usuário, o Access Token fornecido foi colocado em `MP_TEST_ACCESS_TOKEN`; senha e código do usuário de teste não foram guardados.
- Uma solicitação de teste de R$ 1,00 foi enviada com `X-test-token: true`. O Mercado Pago respondeu HTTP 403, sem ID de payout; a operação foi registrada como falha e não houve transferência real. A documentação de Payouts associa HTTP 403 a falta de permissão. O token/app ainda precisa estar habilitado para Payouts no ambiente Teste. A Public Key da aplicação não substitui a chave Ed25519 de assinatura.
- Validação: `npm test` 43/43; `node --check` do servidor e frontend; `git diff --check`; smoke HTTP do demo anterior e execução sandbox real bloqueada por HTTP 403. A porta padrão 8787 estava ocupada; o app usa 8788.
- Próximo passo: fornecer/configurar credencial de teste com acesso ao produto Payouts e confirmar titular/instituição da chave. Produção continua bloqueada; nenhuma transferência real foi feita.

Referências oficiais consultadas: [criação e consulta de Payouts](https://www.mercadopago.com.br/developers/es/docs/payouts/integration-configuration/money-transfers), [status de transação](https://www.mercadopago.com.br/developers/pt/docs/payouts/resources/transaction-status-and-errors) e [credenciais de Payouts](https://www.mercadopago.com.br/developers/pt/docs/payouts/resources/credentials).

# Sessão 23/10/2026 — pesquisa de conta dedicada e API para Pix imediato

## Objetivo esclarecido pelo usuário

Disponibilizar uma conta separada, abastecida com saldo limitado, para que um modelo ou código possa solicitar transferências Pix na hora. O exemplo apresentado foi enviar dinheiro à sogra. Após discutir recorrência mensal, o usuário esclareceu que deseja execução sob demanda, sem depender de agendamentos ou do acesso à sua conta principal.

## Opções pesquisadas em fontes oficiais

| Instituição | Recurso encontrado | Condições e pendências |
|---|---|---|
| Mercado Pago | Payouts: transferência do saldo da conta para contas Mercado Pago, contas bancárias externas e chaves Pix; agendamento é opcional. | Documentação exige conta de vendedor com saldo e configuração de produção. O cadastro da chave pública envolve a equipe de Integrações. A elegibilidade de uma conta CPF usada exclusivamente para transferências pessoais permanece sem confirmação. |
| Santander | API Transferências via Pix, na oferta de APIs para empresas. | Validar contratação, modalidade de conta, permissões e limites no portal de desenvolvedores. |
| Itaú | Soluções empresariais de Pix Pagamentos. | Credenciais solicitadas pelos canais de relacionamento do banco; validar contratação e elegibilidade da conta. |
| Inter Empresas | API Banking com envio e consulta de pagamento Pix. | Segundo a documentação consultada, APIs exclusivas para PJ; PF e MEI não têm acesso. |
| Efí | API de envio Pix, SDKs e servidor MCP oficial para conectar modelos às APIs. | Exige escopo de envio e webhook; documentação restringe a ampliação dos limites de envio à conta Efí Empresas. A existência do MCP não elimina condições de conta, permissões e limites. |
| Asaas | API de transferência do saldo próprio para conta externa ou chave Pix, inclusive sem agendamento. | Há contas PF e PJ, mas a liberação efetiva de transferências e as exigências de cadastro precisam ser confirmadas para a modalidade escolhida. |

A sugestão inicial foi verificar a elegibilidade do Mercado Pago Payouts para uma conta dedicada antes de escolher o provedor. Não foi afirmado que uma conta pessoal comum já tenha acesso liberado à saída de dinheiro por API. APIs de cobrança/recebimento Pix devem ser diferenciadas das APIs de transferência/saída de saldo.

## Arquitetura proposta e estado

Fluxo proposto: **modelo solicita → serviço próprio valida regras → API da conta dedicada solicita o Pix → confirmação por consulta ou webhook**. Credenciais ficam no serviço, fora das mensagens do modelo. Controles discutidos: destinatários permitidos, limite por transferência e acumulado, saldo limitado, prevenção de duplicidade e registro do resultado. Uma solicitação aceita ou em processamento não equivale à transferência concluída.

A integração financeira está em fase de pesquisa. Provedor e modalidade CPF/CNPJ ainda não foram definidos; nenhuma conta foi conectada e nenhuma transferência foi executada. O código atual do repositório continua sendo o analisador educacional de loterias descrito nas sessões abaixo.

Próximos passos: definir CPF ou CNPJ, confirmar elegibilidade de envio via API e condições do provedor, e preparar uma integração de testes com dados fictícios antes de qualquer operação real.

## Referências consultadas

- Mercado Pago: [Payouts e pré-requisitos](https://www.mercadopago.com.br/developers/pt/docs/payouts/overview), [transferências e agendamento opcional](https://www.mercadopago.com.br/developers/es/docs/payouts/integration-configuration/money-transfers), [requisitos de produção](https://www.mercadopago.com.br/developers/pt/docs/payouts/go-to-production).
- Santander: [API Transferências via Pix](https://developer.santander.com.br/api/visao-geral/transferencias-pix-visao-geral), [APIs para empresas](https://www.santander.com.br/empresas/cash/api/).
- Itaú: [portal de APIs](https://devportal.itau.com.br/baas/), [credenciais e autenticação](https://devportal.itau.com.br/autenticacao-documentacao).
- Inter: [funcionalidades das APIs](https://developers.inter.co/docs/introducao/nossas-apis), [elegibilidade PJ e exclusão de PF/MEI](https://ajuda.inter.co/conta-digital-pessoa-juridica/o-que-e-uma-api/).
- Efí: [envio Pix e limites](https://dev.efipay.com.br/docs/api-pix/envio-pagamento-pix/), [MCP oficial](https://github.com/efipay/mcp-server-efi).
- Asaas: [transferências Pix para outra instituição](https://docs.asaas.com/docs/transferencia-para-contas-de-outra-instituicao-pix-ted), [termos de uso e modalidades de cadastro](https://central.ajuda.asaas.com/hc/pt-br/articles/32096847160859-Termos-e-Condi%C3%A7%C3%B5es-de-Uso).

---

# Sessão 23/10/2026 — medições educacionais adicionais

Comparação executada com o parser de `00b10c5`: na mesma base da Lotomania, a antiga leu 2.288 concursos e a atual 2.855, recuperando 567 registros válidos descartados por conter 00. Outros três acervos têm contagens iguais. Seis casos de integridade confirmam rejeição de dezenas inválidas, deduplicação e ordenação na atual. Suíte reexecutada: 37/37. Evidência em `output/relatorio-comparacao.json`. A comparação de acertos não é direta, pois a antiga gera palpites e a atual não; as avaliações atuais contra uniforme não demonstraram vantagem preditiva.

Incluído `lib/patterns.js` com frequências nas metades cronológicas e nos últimos 100/500 registros, ausência atual no bloco final sem lacunas, distribuição de repetições, taxas condicionais observadas, todos os pares de coocorrência, paridade, somas e maior sequência consecutiva. Lacunas e denominadores vazios recebem tratamento explícito.

O relatório passa à versão metodológica 2 e apresenta resumo por padrão e tabelas adicionais com `--detalhes`. As novas descrições não alimentam a avaliação preditiva; os modelos e os resultados de teste não foram alterados. Não foi demonstrada vantagem preditiva. Foram aprovados 37 testes offline.

---

# Sessão 23/10/2026 — análise estatística verificável

Reestruturado o entrypoint em módulos de catálogo, histórico, coleta, estatística, avaliação e interface. A análise é offline por padrão, com exportação JSON determinística e identificação SHA-256 da base normalizada.

A leitura passa a respeitar as regras de cada modalidade, inclusive o 00 da Lotomania. Registros conflitantes abortam a análise. A coleta preenche lacunas e só substitui o histórico após sucesso completo, preservando backup; HTTP 500 deixa de ser tratado como base atualizada.

O fluxo de sugestões não validadas foi substituído por análise educacional: distribuição hipergeométrica exata, modelos marginais de frequência suavizada e uniforme, separação cronológica 60/20/20 e seleção antes do teste final. Métrica Brier e intervalo aproximado da diferença deixam explícitos os limites. Não foi implementada integração financeira ou de apostas.

Verificação: 29 testes offline aprovados e análise nos quatro históricos. Consulta oficial somente de leitura do concurso 1 da Lotofácil validou o contrato da API. Os acervos originais não foram alterados. Nenhuma avaliação demonstrou vantagem preditiva. Relatórios locais em `output/relatorio-*.json`.

---

# Resumo — loteria

## Retomada 2026-10-23 — integração do container

- A revisão confirmou 37 testes offline aprovados, zero vulnerabilidades no `npm audit`, configuração Compose válida e relatórios v2 válidos para as quatro modalidades. A sintaxe de todos os módulos/testes e `git diff --check` passaram; os históricos e `output/jogos.txt` não mudaram.
- Um smoke no container encontrou `/app` sem permissão de escrita para o usuário `node`. O Dockerfile agora dá ownership do diretório à conta não-root, a CI constrói a imagem e verifica a exportação offline, e `.dockerignore` exclui `output/relatorio-*.json` sem excluir o acervo `output/jogos.txt`.
- Build Docker local passou com contexto de 1,011 MB; a imagem executou análise da Lotomania e gravou relatório sob UID 1000. O build exibiu somente o aviso de que o builder Docker legado será removido em versão futura; não impediu a validação.
- Sem nova coleta da API, escrita em históricos, aposta, serviço persistente ou operação financeira. Próxima avaliação preditiva depende de novos concursos independentes; integração Pix segue sem provedor/modalidade aprovados.

## Sessão 2026-10-14 (planejamento padronizado + DEVOPS-03)

### 1. Identificação
- **Objetivo:** fluxo padronizado (auditar → plan/resumo → executar pendência → validar → push → liberar checkout).
- **Estado final:** sincronizado com `origin/main`; pronto para remoção local.

### 2. Resumo executivo
Todos os itens do `MELHORIAS.md` de 2026-10-11 já estavam concluídos; a única pendência executável sem testes era DEVOPS-03 (CI), antes bloqueada por escopo de token OAuth. Token atual possui escopo `workflow` → CI estática criada e publicada.

### 3. Atividades
- Reinspeção: coletor com timeout/backup, Docker reproduzível, `node_modules` fora do índice — nada novo a corrigir.
- Criados `plan.md`/`resumo.md`; workflow `.github/workflows/ci.yml` (Node 22/24): `node --check` no entrypoint e variantes (variantes com `|| true` por serem material de arquivo), `npm ci`, `npm audit --audit-level=high`, `docker compose config -q`, `git diff --check`.

### 4. Arquivos modificados
| Arquivo | Alteração | Motivo |
|---|---|---|
| `.github/workflows/ci.yml` | criado | DEVOPS-03 |
| `plan.md` | criado | planejamento padronizado |
| `resumo.md` | criado | este registro |
| `MELHORIAS.md` | nota DEVOPS-03 | rastreabilidade |

### 5. Problemas encontrados
Nenhum novo. Herdados: ausência de testes (TEST-01); dependência do formato da API Caixa.

### 6. Decisões técnicas
- Sintaxe das variantes `archive/` checada de forma não bloqueante (são material histórico).
- CI sem testes (regra vigente) e sem `docker build` (imagem já validada em sessão anterior; build é coberto indiretamente por `npm ci` + `compose config`).

### 7. Testes e validações
- `node --check lotofacil.js`: OK; `npm audit --audit-level=high`: 0; `docker compose config -q`: OK; `git diff --check`: limpo.
- Não executado: coleta real na API, testes, container.

### 8. Resultados
- [x] DEVOPS-03 publicado (CI verde).
- [x] Documentação padronizada criada.
- [x] Sem dados locais a preservar (históricos `.txt` são todos rastreados).

### 9. Próximos passos
OBJ-02 (fixtures de teste), OBJ-03 (ESM×CJS), OBJ-04 (agendamento) — ver `plan.md`.

### 10. Continuidade para o próximo agente
- HEAD sincronizado com `origin/main`; checkout pode ser removido.
- Ao retomar: prioridade é TEST-01 com fixture pequena do formato oficial.

## Consolidado em 22/12/2026

Extraído dos documentos soltos do projeto; a origem está entre parênteses. Os originais estão em `.quarentena/2026-12-22/loteria/` e no histórico do git. Datas e estados são os da época de cada documento.

- Arquitetura: aplicação Node.js CommonJS sem dependências externas declaradas, entrypoint `lotofacil.js`, módulos em `lib/`, testes nativos `node --test`, Docker/Compose e CI em `.github/workflows/ci.yml` (.planning/2026-11-19-auditoria-completa-do-repositorio/findings.md)
- Modalidades documentadas: Mega-Sena, Lotofácil, Lotomania e Dia de Sorte; o fluxo principal é análise estatística educacional offline, com coleta oficial opcional (.planning/2026-11-19-auditoria-completa-do-repositorio/findings.md)
- Regra permanente: não implementar filtros para apostas, recomendações de dezenas, pagamentos ou automação de jogos; escopo educacional autorizado pelo usuário (.planning/2026-10-22-analise-estatistica-verificavel/findings.md)
- Decisão: o fluxo suportado é análise estatística educacional, sem geração de palpites nem integração financeira (.planning/2026-10-22-analise-estatistica-verificavel/task_plan.md)
- Decisão: preservar os históricos versionados e as variantes em `archive/` (.planning/2026-10-22-analise-estatistica-verificavel/task_plan.md)
- Decisão: manter Node.js 22+, CommonJS e o entrypoint `lotofacil.js` (.planning/2026-10-22-analise-estatistica-verificavel/task_plan.md)
- Regra permanente: métricas descritivas do histórico completo devem permanecer separadas dos modelos avaliados cronologicamente (.planning/2026-10-22-analise-estatistica-verificavel/findings.md)
- Regra de cálculo: repetições teóricas usam `drawSize` como referência — na Lotomania são 20 contra 20 (média 4), nunca 50 contra 20 (.planning/2026-10-22-analise-estatistica-verificavel/findings.md)
- Regra de saída: probabilidades positivas muito pequenas são apresentadas como `<0,01%`, sem arredondá-las a zero nem sugerir impossibilidade (.planning/2026-10-22-analise-estatistica-verificavel/findings.md)
- Relatório v2: resumo padrão no terminal, `--detalhes` para tabelas por dezena e estrutura, JSON com todos os pares de dezenas em ordem numérica e comparação de períodos fixos, sem recomendar combinações (.planning/2026-10-22-analise-estatistica-verificavel/progress.md)
- `lib/patterns.js` cobre frequências por períodos, ausências, repetições, coocorrências, paridade, soma e sequências, com tratamento de lacunas, denominadores vazios, ausência parcialmente observada e o 00 da Lotomania (.planning/2026-10-22-analise-estatistica-verificavel/progress.md)
- Combinatória oficial confirmada: Lotofácil C(25,15)=3.268.760; Mega-Sena C(60,6)=50.063.860; Dia de Sorte C(31,7)=2.629.575; Lotomania com 20 sorteados e 50 marcados entre 100 (.planning/2026-10-22-analise-estatistica-verificavel/findings.md)
- Lotomania contém 00 desde o concurso 1; a validação antiga descartava esses registros válidos e o gerador usava faixa 1..100 (.planning/2026-10-22-analise-estatistica-verificavel/findings.md)
- Dia de Sorte tem Mês de Sorte separado e os históricos locais não contêm esse dado (.planning/2026-10-22-analise-estatistica-verificavel/findings.md)
- Implementações permanentes: validação de dezenas, deduplicação, falhas de coleta explícitas (HTTP 500 não conta como base atualizada), probabilidades exatas, avaliação cronológica sem dados futuros, CLI offline e exportação JSON reproduzível (.planning/2026-10-22-analise-estatistica-verificavel/task_plan.md)
- Regras da auditoria: verificar o repositório por completo, responder em português, não corrigir nem alterar código-fonte e preservar todas as modificações e arquivos não rastreados existentes (.planning/2026-11-19-auditoria-completa-do-repositorio/findings.md)
- Decisões da auditoria: executar em quatro etapas (inventário, revisão estática, verificação dinâmica, consolidação); incluir arquivos não rastreados no escopo; usar plano isolado; exigir evidência para cada achado (.planning/2026-11-19-auditoria-completa-do-repositorio/findings.md)
- `AGENTS.md` não existe na raiz; aplicar as instruções herdadas de `/home/servidor/Git/AGENTS.md` e procurar instruções em subdiretórios (.planning/2026-11-19-auditoria-completa-do-repositorio/task_plan.md)
- `pix-workflow/` é um protótipo Pix separado e não rastreado, com servidor, frontend, testes, estado local e um `.env`; estado documentado é sandbox/demo, sem transferência real concluída, e valores secretos não devem ser expostos (.planning/2026-11-19-auditoria-completa-do-repositorio/findings.md)
- `.gitignore` cobre `pix-workflow/.env`, `pix-workflow/state/` e `pix-workflow/*.pem`, mas não protege o contexto Docker; `.dockerignore` exclui `.env` somente na raiz (.planning/2026-11-19-auditoria-completa-do-repositorio/findings.md)
- CI testa Node 22/24, executa `npm audit`, valida o Compose e constrói a imagem Docker; ações do GitHub fixadas por SHA e permissão `contents: read` (.planning/2026-11-19-auditoria-completa-do-repositorio/findings.md)
- Container executa como UID/GID 1000 (`node`), com ownership de `/app` corrigido; `.dockerignore` exclui relatórios JSON gerados e conserva o histórico manual `output/jogos.txt` (.planning/2026-10-22-analise-estatistica-verificavel/progress.md)
- Ambiente e estado do Git: Node `v22.22.1`, npm `9.2.0`, Python `3.14.4`, projeto exige Node >=22; branch `main` acompanhando `origin/main`; HEAD inicial `881aa9e feat: add verifiable educational lottery analysis`; 38 arquivos rastreados; licença MIT consistente com `package.json` (.planning/2026-11-19-auditoria-completa-do-repositorio/findings.md)
- Fora do fluxo suportado: os dois experimentos em `archive/` e os artefatos antigos `analise_lotofacil.txt`, `erros_lotofacil.txt` e `output/jogos.txt`, preservados sem tratamento como defeitos atuais (.planning/2026-11-19-auditoria-completa-do-repositorio/findings.md)
- Objetivo do trabalho: procurar a melhor estratégia possível com os resultados históricos para maximizar acertos futuros (.planning/2026-11-19-avaliacao-de-estrategias-preditivas/findings.md)
- Goal formal: comparar estratégias de escolha de dezenas usando somente resultados anteriores, selecionar o modelo sem consultar o teste final e medir se ele supera a referência uniforme em acertos, com relatório reproduzível e sem promessas de prêmio (.planning/2026-11-19-avaliacao-de-estrategias-preditivas/task_plan.md)
- Regra permanente: não afirmar que loteria justa é previsível; qualquer vantagem precisa aparecer fora da amostra e ser distinguível de ruído (.planning/2026-11-19-avaliacao-de-estrategias-preditivas/findings.md)
- Escopo cobre as quatro modalidades já suportadas, com atenção especial à Lotofácil (.planning/2026-11-19-avaliacao-de-estrategias-preditivas/findings.md)
- Pré-registro: divisão cronológica 60% treino, 20% validação, 20% teste; cada concurso alimenta os modelos somente depois de ser avaliado (.planning/2026-11-19-avaliacao-de-estrategias-preditivas/findings.md)
- Cardinalidade fixa por estratégia (`referenceSize`): 6 Mega-Sena, 15 Lotofácil, 50 Lotomania e 7 Dia de Sorte (.planning/2026-11-19-avaliacao-de-estrategias-preditivas/findings.md)
- Métrica de seleção: maior média de coincidências por aposta na validação; desempate por menor erro Brier na validação e, persistindo empate, ordem fixa da lista (.planning/2026-11-19-avaliacao-de-estrategias-preditivas/findings.md)
- 16 candidatos em ordem fixa: `uniforme`, `frequencia_historica`, `frequencia_20`, `frequencia_50`, `frequencia_100`, `frequencia_200`, `frequencia_500`, `decaimento_50`, `decaimento_200`, `frio_historico`, `atraso`, `repetir_anterior`, `markov`, `pares_anterior`, `coocorrencia_gulosa`, `ensemble` (.planning/2026-11-19-avaliacao-de-estrategias-preditivas/findings.md)
- Teste final: média de acertos, diferença pareada contra uniforme, intervalo normal aproximado de 95% por concurso e distribuição de acertos; nenhuma troca de modelo após ver o teste será apresentada como confirmação independente (.planning/2026-11-19-avaliacao-de-estrategias-preditivas/findings.md)
- Priors fixados antes da execução: prior uniforme equivalente a 100 concursos para frequências e ensemble; Markov com prior de 100 transições condicionado à frequência marginal; decaimento com prior de 100 na massa efetiva; coocorrências com prior de 100 com expectativa marginal (.planning/2026-11-19-avaliacao-de-estrategias-preditivas/findings.md)
- Desempate de dezenas dentro de um modelo: maior probabilidade/score, menor Brier marginal quando aplicável somente na seleção do modelo, e por fim ordem numérica fixa; nenhum resultado futuro entra no desempate (.planning/2026-11-19-avaliacao-de-estrategias-preditivas/findings.md)
- Ao final, o campeão da validação é treinado até o último concurso apenas para gerar uma combinação experimental seguinte, sem alterar suas métricas de teste (.planning/2026-11-19-avaliacao-de-estrategias-preditivas/findings.md)
- Reuso obrigatório de módulos locais: `lib/lotteries.js` (regras), `lib/history.js` (normalização), `lib/statistics.js` (distribuição hipergeométrica), `lib/evaluation.js` (comparação pareada e suavização) (.planning/2026-11-19-avaliacao-de-estrategias-preditivas/findings.md)
- Estado anterior do avaliador: `lib/evaluation.js:6-10` continha somente uniforme, frequência histórica e frequência dos últimos 100; `lib/evaluation.js:93-117` selecionava e testava exclusivamente por Brier marginal (.planning/2026-11-19-avaliacao-de-estrategias-preditivas/findings.md)
- Motor novo do experimento: `lib/prediction.js` e script `scripts/avaliar-estrategias.js`, com suíte Node executada por npm/`node --test` conforme `package.json` (.planning/2026-11-19-avaliacao-de-estrategias-preditivas/progress.md)
- Toolchain Android isolada dentro do projeto, sem instalação global: Gradle 8.10.2, Android SDK 35, Build Tools 35.0.0, cmdline-tools 12.0; Java 21 e adb já presentes, 138 GB livres (.planning/2026-11-19-avaliacao-de-estrategias-preditivas/findings.md)
- App Android Java nativo, sem WebView como substituto de interface nativa; nova persistência no armazenamento privado, nunca substituindo os arquivos históricos originais do repositório/assets (.planning/2026-11-19-avaliacao-de-estrategias-preditivas/findings.md)
- Contratos de atualização reutilizados: `lib/collector.js` (API oficial, preenchimento de lacunas, três tentativas, proteção contra divergências), `lib/history.js` (validação e gravação somente após validar o conjunto completo) e `HistoryParser.java` (validação, normalização e JSON sem dependência) (.planning/2026-11-19-avaliacao-de-estrategias-preditivas/findings.md)
- Agendamento: verificação ao abrir e semanal em segundo plano via WorkManager com rede disponível; agendamento flexível, sujeito a atraso por Doze/bateria; a tela informa somente a última atualização concluída, não progresso ou erro (.planning/2026-11-19-avaliacao-de-estrategias-preditivas/findings.md)
- A geração deve continuar offline com o último histórico válido salvo; estatísticas e relatórios continuam fora da tela (.planning/2026-11-19-avaliacao-de-estrategias-preditivas/findings.md)
- Repositório lê primeiro a cópia privada e usa os assets como fallback; a gravação valida, sincroniza um arquivo temporário e o move sobre o destino; o atualizador preenche lacunas, faz três tentativas para falhas temporárias e rejeita divergências ou API anterior ao acervo local (.planning/2026-11-19-avaliacao-de-estrategias-preditivas/findings.md)
- O coordenador registra a data somente depois de concluir as quatro modalidades; uma falha pode deixar modalidades já validadas atualizadas, mas nunca substitui dados por conteúdo inválido nem apresenta data de sucesso completo (.planning/2026-11-19-avaliacao-de-estrategias-preditivas/findings.md)
- `AnalysisViewModel` compara a versão do arquivo salvo antes de reutilizar pesos e recarrega o histórico quando ela muda; a geração não depende da conclusão da atualização nem de internet (.planning/2026-11-19-avaliacao-de-estrategias-preditivas/findings.md)
- Interface nativa: `GameCardView` desenha os números em bolas, informa todas as dezenas na descrição de acessibilidade e acomoda as 50 dezenas da Lotomania; as quatro cores com números brancos têm contraste mínimo de 4,5:1 nos testes (.planning/2026-11-19-avaliacao-de-estrategias-preditivas/findings.md)
- APK final: versão 1.1 (`versionCode 2`), pacote `br.com.francoscorporation.loteria`, `minSdk 26`, target/compileSdk 35, assinatura v2 válida; permissões `INTERNET`, `WAKE_LOCK`, `ACCESS_NETWORK_STATE` e `RECEIVE_BOOT_COMPLETED`, com `FOREGROUND_SERVICE` e a permissão auxiliar de receivers removidas do merge (.planning/2026-11-19-avaliacao-de-estrategias-preditivas/findings.md)
- Gerador simples: `Strategies.create(..., "frequencia_historica")` e `HistoryParser` fornecem os pesos; somente `GameGenerator` foi acrescentado para sorteio ponderado sem reposição, mantendo o motor retrospectivo intacto (.planning/2026-11-19-avaliacao-de-estrategias-preditivas/progress.md)
- Interface limpa: somente modalidade, botão de geração e três jogos; `ProgressBar`, `statusText` e strings de aviso foram removidos e a troca de modalidade invalida o resultado anterior (.planning/2026-11-19-avaliacao-de-estrategias-preditivas/progress.md)
- Decisões tomadas: Pix fora do escopo; experimento inicial em `/tmp/opencode`; seleção por acertos na validação, não pelo teste; referência uniforme e intervalos pareados por concurso; candidatos e desempates registrados antes da execução (.planning/2026-11-19-avaliacao-de-estrategias-preditivas/task_plan.md)
- Decisões técnicas: reutilizar os módulos locais antes de criar código; pré-registro amplo com uma única seleção por modalidade; não otimizar diretamente somente prêmios máximos, pois jackpots são raros demais para seleção estatisticamente estável (.planning/2026-11-19-avaliacao-de-estrategias-preditivas/findings.md)
- Artefatos de referência: `docs/estrategias-preditivas.md` (metodologia e resultados), `output/estrategias/` (relatórios e hashes) e `android/README.md` (instalação e build) (.planning/2026-11-19-avaliacao-de-estrategias-preditivas/progress.md)
- Repositório /home/servidor/Git/loteria, branch main; stack Node 20 + node-fetch (coleta API Caixa). (MELHORIAS.md)
- Fluxo suportado atual usa fetch nativo de Node 22, sem dependências externas. (MELHORIAS.md)
- Entrypoint único: package.json:5 (main: lotofacil.js) e package.json:7 (start: node lotofacil.js). (MELHORIAS.md)
- Dados .txt na raiz são histórico JSON-lines incremental (saveLine, lotofacil.js:19-21), versionado de propósito. (MELHORIAS.md)
- .gitignore:1 já contém node_modules/ e .dockerignore:1 já ignora node_modules no build. (MELHORIAS.md)
- Loop de coleta: while(true) em lotofacil.js:33, delay(100) (linha 36), try/catch (linhas 35–62), !res.ok (linha 39) e 500/404 tratados como base atualizada (linhas 40–44). (MELHORIAS.md)
- SEC-01: linhas inválidas são ignoradas com aviso, backup criado antes da primeira escrita e falhas de main tratadas. (MELHORIAS.md)
- Experimento de estratégias preditivas compara escolha de uma combinação simples por concurso usando somente resultados anteriores; métrica principal é média de dezenas coincidentes com o resultado seguinte. (docs/estrategias-preditivas.md)
- Protocolo pré-registrado: divisão cronológica 60% treino, 20% validação, 20% teste; cada concurso previsto e pontuado antes de alimentar estados dos modelos. (docs/estrategias-preditivas.md)
- Campeão por modalidade escolhido pela maior média de acertos na validação; Brier marginal somente desempate; depois da seleção somente campeão e referência uniforme pontuados no teste. (docs/estrategias-preditivas.md)
- Incerteza usa diferenças pareadas por concurso e aproximação normal de 95%; referência teórica é tamanho do jogo × dezenas sorteadas ÷ universo. (docs/estrategias-preditivas.md)
- Tamanhos dos jogos: 6 dezenas na Mega-Sena, 15 na Lotofácil, 50 na Lotomania e 7 no Dia de Sorte; o Mês de Sorte não entra no Dia de Sorte. (docs/estrategias-preditivas.md)
- 16 candidatos: uniforme; frequência histórica; frequências dos últimos 20, 50, 100, 200 e 500 concursos; decaimentos com meia-vida de 50 e 200; dezenas frias; atraso; repetição do anterior; Markov; coocorrência com o anterior; construção gulosa por coocorrência; e ensemble histórico/100 concursos. (docs/estrategias-preditivas.md)
- Suavização uniforme equivalente a 100 observações; empates de dezenas resolvidos por ordem numérica, sem consultar resultado atual. (docs/estrategias-preditivas.md)
- Nenhum campeão confirmou vantagem na confirmação independente; quatro diferenças pontuais contra a referência foram negativas e todos os intervalos incluíram zero; não houve substituição de modelos após essa consulta. (docs/estrategias-preditivas.md)
- Conclusão objetiva: experimento não encontrou estratégia comprovadamente superior à escolha uniforme. (docs/estrategias-preditivas.md)

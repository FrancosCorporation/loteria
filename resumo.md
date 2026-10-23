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

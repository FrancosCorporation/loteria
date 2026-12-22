# Findings & Decisions

## Requirements
- Verificar o repositório por completo.
- Responder em português.
- Não corrigir nem alterar código-fonte durante esta auditoria.
- Preservar todas as modificações e arquivos não rastreados já existentes.

## Research Findings
- Estado inicial do Git: branch `main` acompanhando `origin/main`.
- Mudanças pré-existentes: `.gitignore`, `README.md`, `package.json`, `plan.md` e `resumo.md` modificados; `pix-workflow/` e `test/pix-workflow.test.js` não rastreados.
- Há 38 arquivos rastreados no Git.
- Não existe `AGENTS.md` na raiz; as instruções herdadas do workspace exigem verificar reaproveitamento antes de implementações, correções ou refatorações (não aplicável a uma auditoria sem alterações).
- Um plano anterior, `2026-10-22-analise-estatistica-verificavel`, foi preservado; esta auditoria usa plano próprio.

- Inventário atual: aplicação Node.js CommonJS sem dependências externas declaradas, entrypoint `lotofacil.js`, módulos em `lib/`, testes nativos `node --test`, Docker/Compose e CI em `.github/workflows/ci.yml`.
- Modalidades documentadas: Mega-Sena, Lotofácil, Lotomania e Dia de Sorte; o fluxo principal é análise estatística educacional offline, com coleta oficial opcional.
- Há um protótipo Pix separado e não rastreado em `pix-workflow/`, com servidor, frontend, testes, estado local e um arquivo `.env`; valores secretos não devem ser expostos no relatório.
- `archive/` contém dois experimentos antigos fora do fluxo suportado; ainda serão revisados estaticamente por fazerem parte do repositório.
- Runtime disponível: Node `v22.22.1`, npm `9.2.0`, Python `3.14.4`; o projeto exige Node >=22.
- HEAD inicial: `881aa9e feat: add verifiable educational lottery analysis`, alinhado a `origin/main` antes das mudanças locais.

- Dependências: `package-lock.json` confirma ausência de pacotes externos; CI testa Node 22/24, executa `npm audit`, valida Compose e constrói a imagem Docker.
- Ações do GitHub estão fixadas por SHA e o workflow tem `contents: read`, boas práticas observadas.
- Risco a confirmar: `.dockerignore` exclui `.env` somente na raiz e não exclui explicitamente `pix-workflow/`; com `COPY . .`, o `.env`, o estado e possíveis PEMs do protótipo podem entrar na imagem. O `.gitignore` não protege o contexto Docker.
- `.gitignore` atual já cobre `pix-workflow/.env`, `pix-workflow/state/` e `pix-workflow/*.pem`.
- A checagem de sintaxe dos dois arquivos de `archive/` usa `|| true`; portanto, a CI não falha se esses experimentos tiverem erro de sintaxe.
- Como os arquivos Pix estão não rastreados, o teste Pix local não existirá em um checkout limpo nem na CI até ser adicionado ao Git; a cobertura documentada e a executada localmente podem divergir.

- `git diff --check HEAD` passou antes da auditoria; as mudanças locais adicionam o protótipo Pix e sua documentação/configuração, sem alterar o núcleo estatístico.
- Documentação atual afirma 37 testes em `README.md:97` e `plan.md:19`, enquanto `plan.md:27` e `resumo.md:8` afirmam 43 após o fluxo Pix. A contagem real será verificada; a divergência pode exigir atualização documental.
- `MELHORIAS.md` é explicitamente um registro histórico (`MELHORIAS.md:9`), portanto caminhos e pendências antigas não serão tratados como defeitos atuais sem reconfirmação.
- O estado documentado do Pix é sandbox/demo, sem transferência real concluída; credenciais e dados pessoais não serão reproduzidos nos achados.

- Os dois experimentos em `archive/` importam `node-fetch`, que não existe nas dependências atuais; executá-los diretamente pode falhar. Eles também fazem coleta/gravação automática e não têm o timeout e as proteções do fluxo suportado. Como o README os declara fora do fluxo suportado, isso será classificado como risco legado, não regressão do núcleo.
- `archive/lotofacil_qwen3.5.js:64-88` possui laço sem limite externo para produzir três sugestões; se as restrições forem inviáveis, pode não terminar. É código arquivado e não referenciado pelos scripts atuais.
- Permissões locais observadas: `pix-workflow/.env` e `pix-workflow/state/operations.json` estão em modo 600. Nenhum `.env`, PEM ou arquivo de chave aparece entre os arquivos rastreados.
- Acervos `analise_lotofacil.txt`, `erros_lotofacil.txt` e `output/jogos.txt` são artefatos antigos preservados, não entrypoints do fluxo atual.

- Verificação dinâmica em 19/11/2026: `npm test` executou 43 testes, todos aprovados (37 do núcleo + 6 do protótipo Pix), em 3,64 s. Portanto, `README.md:97` e `plan.md:19` estão desatualizados ao apresentar 37 como a contagem atual sem qualificar que são somente os testes de loterias.
- `node --check` passou nos 17 arquivos JavaScript do projeto, incluindo módulos, testes, frontend Pix e arquivos de `archive/`.
- `npm audit --audit-level=high`: 0 vulnerabilidades; não há dependências externas no lockfile.
- `docker compose -f compose.yaml config -q`: passou; Docker client/server 29.1.3 disponível.
- Novo `git diff --check HEAD`: passou.

- **ALTO confirmado — segredos/PII no contexto e na imagem Docker:** o build real `loteria:auditoria-2026-11-19` concluiu e a inspeção confirmou `/app/pix-workflow/.env` e `/app/pix-workflow/state/operations.json` presentes, modo 600, pertencentes e legíveis pelo usuário `node`. Causa: `Dockerfile:6` copia todo o contexto e `.dockerignore` não exclui esses caminhos. Compartilhar a imagem ou seu cache pode divulgar token, dados do beneficiário e operações; valores não foram exibidos.
- Build Docker passou, execução é UID/GID 1000 (`node`) e o smoke offline gerou JSON válido dentro do container. Foi emitido apenas o aviso de depreciação do builder legado.
- CLI executada com sucesso para as quatro modalidades, gerando relatórios em `/tmp/opencode/loteria-auditoria/`. Contagens e últimas datas coincidem com o README: Lotofácil 3.629 (06/03/2026), Mega-Sena 2.945 (29/11/2025), Lotomania 2.855 (28/11/2025), Dia de Sorte 1.140 (11/11/2025). Nenhuma lacuna foi reportada.
- Todos os cinco JSONs existentes em `output/` foram parseados com sucesso; os quatro relatórios recém-gerados também são JSON válido.
- Uma varredura complementar de segredos/históricos falhou antes da execução por erro de quoting no comando shell; será substituída por comandos mais simples, sem repetir a mesma ação.

- Varredura simples concluída: nenhum `.env`, PEM ou arquivo de chave é rastreado; somente `resumo.md` contém o nome da variável de token, sem o valor.
- Integridade básica independente dos quatro históricos: todas as 10.569 linhas são JSON válido com a forma esperada, sem IDs duplicados ou linhas inválidas. As regras completas por modalidade também foram exercitadas pelo teste 13 e pela CLI.
- Os hashes SHA-256 das bases nos quatro relatórios recém-gerados são idênticos aos hashes dos relatórios existentes em `output/`; todos usam versão metodológica 2.

- O plano anterior de reestruturação está marcado como concluído e seus resultados históricos coincidem com as execuções atuais; nenhum item central adicional foi confirmado a partir desse registro.
- Licença MIT presente e consistente com `package.json`.

- GitHub Actions remoto: workflow `Validation` concluído com sucesso no HEAD `881aa9e` em 23/10/2026. Isso valida o commit publicado, não as mudanças locais não rastreadas do Pix.
- Cobertura nativa (`node --test --experimental-test-coverage`): 43/43 testes novamente aprovados; 96,51% de linhas, 86,13% de branches e 97,38% de funções nos arquivos carregados. `evaluation.js`, `lotteries.js`, `patterns.js` e `statistics.js` chegaram a 100% nas três métricas. O relatório não mede `public/app.js` nem `archive/`, portanto não representa cobertura de todo o repositório.
- `node lotofacil.js --help` passou; nenhum link Markdown local quebrado nos cinco documentos verificados.

- `git fsck --full --no-dangling` não reportou erros; HEAD e upstream estão sincronizados (`0 0`). O histórico de 14 commits não contém nomes de arquivos `.env`, PEM ou chaves com as extensões verificadas.
- A ausência de segredos rastreados não elimina o achado Docker: `.dockerignore` também processa arquivos ignorados pelo Git, e o build local confirmou a inclusão do `.env` e do estado. O HEAD remoto limpo não contém o protótipo Pix; o risco se manifesta ao construir/distribuir uma imagem a partir desta working tree local.
- Nenhum código JavaScript rastreado ou acervo de dados foi alterado durante a auditoria.

- Os quatro relatórios recém-gerados são idênticos byte a byte aos relatórios existentes correspondentes em `output/`.
- `.planning/.active_plan` foi restaurado ao plano anterior; a inicialização do plano de auditoria não deixou alteração nesse arquivo rastreado.

## Technical Decisions
| Decision | Rationale |
|----------|-----------|
| Auditoria em inventário, revisão estática, verificação dinâmica e consolidação | Cobrir código e comportamento sem gerar mudanças não solicitadas |
| Incluir arquivos não rastreados no escopo | Eles fazem parte do estado atual do repositório apresentado pelo usuário |

## Issues Encountered
| Issue | Resolution |
|-------|------------|
| `AGENTS.md` ausente na raiz | Usar instruções herdadas e localizar eventuais arquivos em subdiretórios |

## Resources
- Inventário e evidências serão registrados aqui com caminhos, linhas e comandos.

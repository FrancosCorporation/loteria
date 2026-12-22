# Progress Log

## Session: 2026-11-19

### Current Status
- **Phase:** 2 - Revisão estática completa
- **Started:** 2026-11-19

### Actions Taken
- Verificado estado inicial do Git sem alterá-lo.
- Identificado plano de trabalho anterior e criado plano isolado para esta auditoria.
- Iniciado inventário do repositório.
- Lidos `package.json` e `README.md`; mapeados todos os arquivos fora de `.git`, runtimes e commits recentes.
- Confirmado que o escopo inclui o protótipo Pix não rastreado e os experimentos em `archive/`.
- Revisados manifestos, lockfile, Dockerfile, Compose, ignores e workflow de CI.
- Delegadas revisões estáticas independentes do núcleo de loterias e do protótipo Pix; ambas somente leitura.
- Lidos `plan.md`, `resumo.md`, `MELHORIAS.md` e o diff local completo dos arquivos rastreados.
- Executado `git diff --check HEAD`: exit 0.
- Revisados os dois experimentos em `archive/` e os acervos textuais pequenos.
- Verificadas permissões e nomes — não valores — das variáveis do `.env` Pix.
- Verificação dinâmica concluída: testes, cobertura, sintaxe, dependências, Compose, CLI, dados, Docker e diff executados; único check com resultado negativo é a presença de arquivos sensíveis na imagem.
- Última CI do HEAD publicado consultada: sucesso.
- Aguardando consolidação das duas revisões estáticas independentes.

### Test Results
| Test | Expected | Actual | Status |
|------|----------|--------|--------|
| `npm test` | Todos os testes passam | 43/43 aprovados, 0 falhas, 3,64 s | pass |
| `node --check` em todos os 17 JS | Sintaxe válida | 17/17 aprovados | pass |
| `npm audit --audit-level=high` | Sem vulnerabilidades conhecidas | 0 vulnerabilidades | pass |
| `docker compose -f compose.yaml config -q` | Compose válido | exit 0 | pass |
| `git diff --check HEAD` | Sem erros de whitespace | exit 0 | pass |
| CLI offline nas quatro modalidades | Relatórios válidos e contagens esperadas | 4/4 passaram; JSON válido | pass |
| JSONs existentes em `output/` | Todos parseáveis | 5/5 válidos | pass |
| `docker build` + smoke offline | Build, não-root e exportação válidos | Build OK; UID/GID 1000; JSON válido | pass |
| Inspeção de arquivos sensíveis na imagem | `.env` e estado Pix não deveriam ser copiados | Ambos presentes e legíveis pelo usuário `node` | **fail** |
| Integridade básica dos quatro históricos | Linhas válidas e IDs únicos | 10.569/10.569 válidas; 0 duplicatas | pass |
| Reprodutibilidade dos relatórios | Mesma base e hash dos relatórios existentes | 4/4 hashes idênticos; metodologia v2 | pass |
| `node --test --experimental-test-coverage` | Testes passam e cobertura é mensurável | 43/43; 96,51% linhas nos arquivos carregados | pass |
| `node lotofacil.js --help` | Ajuda da CLI funciona | exit 0 | pass |
| Links Markdown locais | Nenhum destino ausente | 0 links quebrados | pass |
| GitHub Actions no HEAD publicado | Último workflow concluído | `Validation` success em `881aa9e` | pass |
| `git fsck --full --no-dangling` | Objetos Git íntegros | Nenhum erro reportado | pass |
| Sincronia HEAD/upstream | Sem commits pendentes entre as referências | 0 ahead / 0 behind | pass |
| Preservação de código e acervos rastreados | Nenhuma alteração pela auditoria | `git diff --exit-code` vazio para JS e dados | pass |
| Comparação integral dos relatórios | Saída determinística | 4/4 idênticos byte a byte | pass |

### Errors
| Error | Resolution |
|-------|------------|
| `AGENTS.md` não encontrado na raiz | Seguir instruções herdadas e procurar arquivos em subdiretórios |
| `Portable shell scanner ... unterminated-quote` | Reescrever a varredura com quoting simples; nenhum comando dessa tentativa foi executado |

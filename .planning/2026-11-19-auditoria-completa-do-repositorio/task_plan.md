# Task Plan: Auditoria completa do repositório

## Goal
Verificar todo o repositório — arquitetura, código, dados, testes, dependências, segurança, documentação e estado do Git — e entregar achados priorizados com evidências reproduzíveis, sem alterar o código-fonte.

## Next Step
Concluir as revisões estáticas independentes e verificar arquivos arquivados, dados e inconsistências de configuração.

## Current Phase
Phase 2

## Phases

### Phase 1: Inventário e contexto
- [x] Mapear estrutura, arquivos rastreados/não rastreados e instruções do projeto
- [x] Ler documentação, manifestos, configuração e mudanças locais existentes
- [x] Registrar arquitetura e escopo da verificação em findings.md
- **Status:** complete

### Phase 2: Revisão estática completa
- [ ] Revisar todo o código de produção e automações
- [ ] Revisar testes, dados, Docker/CI, segurança e dependências
- [ ] Confirmar achados com referências de arquivo e linha
- **Status:** in_progress

### Phase 3: Verificação dinâmica
- [x] Executar testes e checks nativos disponíveis
- [x] Exercitar fluxos principais e casos-limite sem modificar dados do usuário
- [x] Verificar build/lint/sintaxe e registrar comandos e resultados
- **Status:** complete

### Phase 4: Consolidação e revisão dos achados
- [ ] Classificar achados por severidade e remover falsos positivos
- [ ] Comparar cobertura da auditoria com o inventário completo
- [ ] Registrar limitações, erros e evidências finais
- **Status:** pending

### Phase 5: Entrega
- [ ] Apresentar resumo executivo, achados priorizados e resultados dos testes
- [ ] Informar que nenhum código-fonte foi alterado e preservar mudanças pré-existentes
- **Status:** pending

## Decisions Made
| Decision | Rationale |
|----------|-----------|
| Auditoria somente leitura no código e nos dados | O usuário pediu verificação, não correções; há mudanças locais pré-existentes que devem ser preservadas |
| Plano isolado em `.planning/2026-11-19-auditoria-completa-do-repositorio` | Evitar misturar esta auditoria com o plano já existente de análise estatística |
| Evidências obrigatórias para cada achado | Reduzir falsos positivos e tornar a revisão reproduzível |

## Errors Encountered
| Error | Resolution |
|-------|------------|
| `AGENTS.md` não existe na raiz do projeto | Aplicar as instruções herdadas de `/home/servidor/Git/AGENTS.md` e procurar instruções em subdiretórios |
| Varredura complementar não executou por `unterminated-quote` no shell | Substituir o comando por padrões simples e um script Node separado |

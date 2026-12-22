# Task Plan: Avaliação de estratégias preditivas

## Goal
Comparar estratégias de escolha de dezenas usando somente resultados anteriores, selecionar o modelo sem consultar o teste final e medir se ele supera a referência uniforme em acertos, com relatório reproduzível e sem promessas de prêmio.

## Next Step
Nenhuma ação pendente no escopo; APK 1.1 entregue e verificado.

## Current Phase
Concluído

## Phases

### Phase 1: Contratos e pré-registro do experimento
- [x] Reutilizar parser, regras, combinatória e separação temporal do projeto
- [x] Pré-registrar candidatos, desempates, métricas e divisão treino/validação/teste
- [x] Preservar o teste final até escolher um candidato por modalidade
- **Status:** complete

### Phase 2: Implementação do experimento
- [x] Criar motor e script reproduzível reutilizando os módulos atuais, sem alterar os históricos
- [x] Implementar estratégias e métricas de acertos por aposta com testes RED/GREEN
- [x] Adicionar verificações contra vazamento temporal e cardinalidade inválida
- **Status:** complete

### Phase 3: Execução e validação estatística
- [x] Executar nas quatro modalidades sem chamadas de rede ou alteração dos históricos
- [x] Comparar validação e teste final com referência uniforme e intervalos por concurso
- [x] Verificar reprodutibilidade, limites e sinais de sobreajuste
- **Status:** complete

### Phase 4: Consolidação
- [x] Identificar se existe vantagem real fora da amostra ou apenas ruído
- [x] Gerar combinações experimentais para o próximo concurso somente com o histórico completo
- [x] Registrar resultados, candidatos descartados e recomendações honestas
- **Status:** complete

### Phase 5: Confirmação com dados futuros preservados
- [x] Após congelar os campeões, coletar somente em cópias temporárias os concursos oficiais posteriores às bases atuais
- [x] Avaliar os campeões nos novos concursos sem nova seleção de modelo
- [x] Registrar disponibilidade, cobertura e resultado dessa confirmação independente
- **Status:** complete

### Phase 6: Aplicativo Android nativo
- [x] Verificar toolchain Android disponível e definir app Java nativo simples, offline e acessível
- [x] Implementar modelos, avaliação, históricos e geração experimental no app sem WebView
- [x] Adicionar testes e uma interface para modalidade, desempenho, confirmação e combinação seguinte
- **Status:** complete

### Phase 7: APK e verificação final
- [x] Executar testes do núcleo e do Android
- [x] Compilar APK instalável e verificar assinatura, pacote e conteúdo
- [x] Entregar caminho do APK, instruções de instalação e limites estatísticos
- **Status:** complete

### Phase 8: Entrega
- [x] Entregar tabela por modalidade, melhor estratégia e evidência de ganho ou ausência dela
- [x] Informar arquivos criados, testes e qualquer limitação restante
- **Status:** complete

### Phase 9: Gerador com interface limpa
- [x] Remover estatísticas, confirmação, avisos e indicadores de processamento, deixando modalidade, geração e três jogos
- [x] Gerar três jogos novos por toque com pesos históricos e regras da modalidade
- [x] Invalidar jogos anteriores ao trocar de modalidade e exigir novo toque para exibi-los
- [x] Cobrir variação, faixa, ordenação, unicidade, recriação e ausência dos blocos antigos com testes
- [x] Substituir o APK e entregar o novo hash após 39/39 testes Android e 58/58 testes Node
- **Status:** complete

### Phase 10: Históricos atualizáveis
- [x] Reutilizar o contrato de `lib/collector.js`, `lib/history.js` e `HistoryParser` para consultar a API oficial da Caixa
- [x] Baixar somente concursos ausentes, validar tudo e substituir o histórico local atomicamente sem alterar os assets originais
- [x] Manter fallback offline e invalidar pesos em cache quando o histórico salvo mudar
- [x] Agendar verificação ao abrir e a cada sete dias com restrição de rede, preservando geração sem internet
- [x] Exibir discretamente a última atualização concluída
- **Status:** complete

### Phase 11: UX/UI e entrega
- [x] Criar cartões com bolas coloridas e cores por modalidade, mantendo leitura por acessibilidade
- [x] Aprimorar hierarquia, espaçamento, seletor, botão e apresentação dos três jogos sem exibir estatísticas
- [x] Executar testes Android/Node, lint e revisão independente
- [x] Compilar, substituir e inspecionar o APK; atualizar documentação e hash
- **Status:** complete

## Decisions Made
| Decision | Rationale |
|----------|-----------|
| Pix fora do escopo | O usuário redirecionou o objetivo para desempenho preditivo das loterias |
| Experimento inicial em `/tmp/opencode` | Permitir comparar modelos sem alterar prematuramente o fluxo suportado nem as mudanças locais |
| Seleção por acertos na validação, não pelo teste | Evitar escolher o vencedor olhando para o período usado como confirmação |
| Referência uniforme e intervalos pareados por concurso | Distinguir vantagem de flutuações finitas e respeitar dependência entre dezenas do mesmo sorteio |
| Candidatos e desempates registrados antes da execução | Reduzir data snooping e múltiplos testes oportunistas |

## Errors Encountered
| Error | Resolution |
|-------|------------|
| `checkDebugAarMetadata` exigiu AndroidX após adoção do `ViewModel` | `android.useAndroidX=true` adicionado a `android/gradle.properties`; build e 30 testes aprovados |
| Foco de entrada não era restabelecido após recriação quando a visibilidade já tinha sido restaurada | Controle por Activity e foco em `View.post`; teste de recriação e ação de acessibilidade aprovados |
| AndroidX adicionou `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` ao APK | Permissão e uso removidos no merge porque o app não registra receivers; `aapt` confirmou ausência de `uses-permission` |
| Sorteio com todos os pesos restantes zerados podia reutilizar um índice | Teste RED reproduziu; controle separado de índices usados garantiu GREEN e ausência de repetição |
| Revisão encontrou indicador de processamento e aviso de erro ainda visíveis | `ProgressBar`, `statusText` e strings relacionadas foram removidos; testes passaram a exigir a ausência dos IDs |
| Jogos antigos reapareciam ao retornar à modalidade sem novo toque | Troca efetiva de modalidade invalida o estado; teste de ida e volta confirmou resultados ocultos até nova geração |

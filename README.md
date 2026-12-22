# Loteria

Análise estatística educacional dos resultados oficiais da Caixa, com históricos locais e avaliação cronológica de modelos. Node.js 22 ou superior, CommonJS, sem dependências externas no fluxo suportado.

## Executar

```bash
npm ci
npm start -- --loteria lotofacil
```

Modalidades: `megasena`, `lotofacil`, `lotomania` e `diadesorte`. `npm start` abre o menu em um terminal interativo. A análise usa os arquivos locais e funciona offline por padrão.

Para exportar um relatório completo:

```bash
npm start -- --loteria lotofacil --json output/relatorio-lotofacil.json
```

Para obter somente JSON na saída padrão, execute diretamente com Node, evitando o cabeçalho do npm:

```bash
node lotofacil.js --loteria lotofacil --json -
```

`--dados DIRETORIO` permite analisar uma cópia dos históricos. `--help` mostra todas as opções.

Para mostrar as medições por dezena, por período e a estrutura dos resultados no terminal:

```bash
npm start -- --loteria lotofacil --detalhes --json output/relatorio-lotofacil.json
```

## Medições educacionais do histórico

O resumo inclui a distribuição de dezenas repetidas entre concursos consecutivos, as taxas observadas de aparecimento entre dezenas presentes/ausentes no concurso anterior e a soma média dos resultados. As referências uniformes são hipóteses matemáticas para comparação.

Proporções positivas menores que 0,01% aparecem como `<0,01%` nas tabelas resumidas, para não confundir arredondamento com impossibilidade. O JSON mantém os valores numéricos completos.

Com `--detalhes`, o terminal mostra frequências por dezena no histórico completo, nas duas metades cronológicas e nos últimos até 100 registros, além de ausência atual, paridade e maior sequência consecutiva. O JSON também inclui os últimos até 500 registros e as contagens de **todos** os pares de dezenas, em ordem numérica, incluindo pares nunca observados. As janelas usam seus próprios denominadores e limites de concursos.

Transições que atravessam lacunas são excluídas da contagem de repetições. A ausência atual usa somente o bloco final de concursos sem lacunas; se não houver ocorrência nesse bloco, a contagem é um limite inferior. Uma ausência longa não indica que uma dezena esteja prestes a aparecer.

Na base local da Lotofácil, foram 3.628 pares consecutivos, média de 8,97 repetidas e 89,08% dos pares com oito ou mais repetidas. O mínimo matemático é cinco, não oito. A taxa observada de reaparecimento entre dezenas presentes no anterior foi 59,79%; entre as ausentes no anterior, a taxa observada de aparecimento foi 60,31%. São descrições agregadas do passado, sem equivalência a probabilidades futuras por dezena.

Essas medições aparecem no campo `padroesHistoricos`, versão metodológica 2 do relatório. São calculadas separadamente da avaliação cronológica e não alimentam os modelos retrospectivamente. As especificações dos modelos e os resultados de validação/teste anteriores permanecem os mesmos: não foi demonstrada vantagem preditiva. O relatório original não gera combinações; o experimento separado de acertos está documentado em [Estratégias preditivas](docs/estrategias-preditivas.md).

## O que mudou no algoritmo

O gerador antigo atribuía pesos às frequências e aplicava filtros de soma e paridade sem avaliar se funcionavam em concursos posteriores. O fluxo suportado agora produz uma análise mensurável:

1. Valida cada concurso pelas regras da modalidade, ordena e deduplica registros. Na Lotomania, aceita `00` e exige 20 dezenas sorteadas entre `00` e `99`; o conjunto de referência tem 50 dezenas.
2. Calcula a distribuição exata de coincidências com a fórmula hipergeométrica: `C(K, h) × C(N − K, D − h) / C(N, D)`. As contagens usam `BigInt`; somente as probabilidades apresentadas são aproximadas.
3. Divide os concursos cronologicamente: 60% para treino, 20% para validação e 20% para teste final. Avalia cada concurso antes de incluir seu resultado nas contagens.
4. Compara três modelos previamente definidos: uniforme, frequência histórica e frequência dos últimos 100 concursos. Os dois últimos recebem um prior uniforme de peso equivalente a 100 concursos para suavizar oscilações.
5. Seleciona o menor erro na validação antes de avaliar o teste final. Os modelos atualizam contagens após cada resultado, mantendo suas especificações fixas.

O **Brier** é a média do erro quadrático da probabilidade de cada dezena aparecer. Menor é melhor. Ele **não é percentual de acertos**, chance de prêmio ou probabilidade da combinação completa. A habilidade relativa ao uniforme no JSON também é uma comparação de erros, sem equivalência a acertos.

O relatório inclui um intervalo de 95% aproximado para a diferença de Brier entre modelo e uniforme, calculado em pares **por concurso**, sem tratar as dezenas do mesmo sorteio como observações independentes. É uma aproximação normal que pressupõe independência entre concursos; a dependência temporal dos erros pode alterar sua cobertura. Intervalos contendo zero são compatíveis com ausência de diferença.

As frequências descritivas do histórico completo aparecem no JSON em ordem numérica e não alimentam retrospectivamente as previsões da avaliação. O SHA-256 dos registros normalizados identifica a base usada, sem autenticar os dados na origem. A mesma base e versão metodológica produzem o mesmo relatório.

## Resultados na base local

Execução de 23/10/2026, sem atualizar os históricos:

| Modalidade | Concursos | Última data local | Concursos no teste | Resultado |
|---|---:|---|---:|---|
| Lotofácil | 3.629 | 06/03/2026 | 726 | Diferença de Brier compatível com flutuação |
| Mega-Sena | 2.945 | 29/11/2025 | 589 | Validação selecionou uniforme |
| Lotomania | 2.855 | 28/11/2025 | 571 | Validação selecionou uniforme |
| Dia de Sorte | 1.140 | 11/11/2025 | 228 | Modelo selecionado não superou uniforme no teste |

Na Lotofácil, Brier uniforme `0,24000000`, frequência histórica `0,23997046`. O intervalo aproximado da diferença foi `[-0,00020908; 0,00015000]`, incluindo zero. **A avaliação não demonstrou vantagem preditiva.** Não há evidência de aproximação a 100% de acertos.

Resultados passados não tornam uma combinação mais provável em um sorteio justo. Repetir ajustes após observar o teste elimina sua independência: uma nova versão precisa ser avaliada em novos dados futuros. No Dia de Sorte, a análise cobre somente as sete dezenas; o Mês de Sorte não consta dos históricos locais e não entra na avaliação.

## Comparação de 16 estratégias por acertos

O módulo `lib/prediction.js` complementa o diagnóstico por Brier com jogos simples, média de acertos, distribuição de faixas e comparação pareada contra a referência uniforme. A seleção usa somente a validação cronológica; o teste fica reservado ao campeão e ao uniforme.

```bash
npm run avaliar -- --saida /tmp/opencode/loteria-estrategias
```

Os campeões congelados também foram avaliados em concursos oficiais posteriores coletados somente em cópias. **Nenhum confirmou vantagem sobre a referência**, e o ganho retrospectivo da Mega-Sena não se replicou. Consulte o protocolo, as tabelas e os comandos de confirmação em [docs/estrategias-preditivas.md](docs/estrategias-preditivas.md). As combinações seguintes são experimentais, sem garantia de prêmio ou retorno.

## Aplicativo Android nativo

O diretório `android/` contém o app **Gerador de jogos**, em Java com Views e sem WebView. Ao abrir e semanalmente, ele consulta a API oficial da Caixa para atualizar os quatro históricos no armazenamento privado. A geração continua funcionando offline com o último histórico válido; falhas de rede ou dados inválidos não substituem essa base, e os assets originais permanecem intactos.

A tela apresenta a modalidade, a última atualização concluída, o botão **Gerar 3 jogos** e três cartões com bolas coloridas. As frequências do histórico são usadas como pesos somente nos bastidores; nenhuma análise, estatística ou confirmação é exibida. O app não registra nem executa apostas.

O APK de teste instalável está em `android/LoteriaEstatistica-debug.apk` (Android 8.0 ou superior). Veja o hash, as instruções de instalação, os comandos de build e as limitações em [android/README.md](android/README.md).

## Atualizar os resultados

```bash
npm start -- --loteria lotofacil --atualizar
```

A coleta consulta a API oficial para descobrir o último concurso e preenche lacunas, incluindo concursos antigos ausentes. Cada requisição tem timeout de 15 segundos e até três tentativas para falhas transitórias. Erros HTTP ou respostas inválidas encerram a atualização com erro.

A gravação ocorre após concluir e validar a coleta, por substituição do arquivo temporário no mesmo diretório. O arquivo anterior é preservado em `<loteria>.txt.bak`. Uma falha durante o download mantém o histórico original. Alterações concorrentes detectadas durante a coleta abortam a gravação; evite executar dois atualizadores simultaneamente.

Linhas inválidas são ignoradas com avisos; duplicatas idênticas são consolidadas. Registros conflitantes para o mesmo concurso e datas fora de ordem exigem revisão do histórico. Sem `--atualizar`, nenhuma consulta ou escrita nos históricos é realizada. A cobertura exibida é a do último concurso local, não uma afirmação de que o histórico está atualizado com a Caixa.

## Verificação

```bash
npm test
```

A suíte cobre combinatória, enumeração exaustiva de um universo pequeno, ausência de vazamento temporal, comparação pareada, as 16 estratégias e sua confirmação, validação do `00`, conflitos, preservação de backups, falhas de rede simuladas, execução da CLI e as medições históricas, incluindo lacunas e amostras pequenas. A suíte é offline. A CI executa os testes em Node 22 e 24.

## Docker

```bash
docker compose up --build
```

O Compose abre o menu interativo, mantém os históricos na pasta do projeto e usa um volume para `node_modules`. Também é possível passar os argumentos diretamente:

```bash
docker compose run --rm loteria node lotofacil.js --loteria lotofacil
```

A imagem roda como usuário não-root `node` e pode gravar relatórios em `/app`. No Compose, o bind mount persiste esses arquivos na pasta do projeto; uma execução direta com `docker run` sem volume descarta as gravações ao encerrar o container.

## Estrutura

- `lotofacil.js`: entrypoint suportado por `npm start`.
- `lib/lotteries.js`: regras das modalidades.
- `lib/history.js` e `lib/collector.js`: validação, integridade e coleta oficial.
- `lib/statistics.js` e `lib/evaluation.js`: matemática e avaliação temporal por Brier.
- `lib/prediction.js`: 16 estratégias e avaliação cronológica por acertos.
- `lib/patterns.js`: repetição, ausência, frequências por períodos, pares e estrutura dos resultados.
- `lib/report.js` e `lib/cli.js`: relatórios e interface de terminal.
- `scripts/avaliar-estrategias.js` e `scripts/confirmar-campeoes.js`: experimento reproduzível e confirmação em cópias.
- `test/`: testes offline.
- `output/relatorio-*.json`: relatórios gerados, ignorados pelo Git.
- `archive/`: experimentos antigos preservados, fora do fluxo suportado; podem exigir dependências próprias.

Os históricos `.txt`, arquivos de análises antigas e `output/jogos.txt` são preservados como acervo. O programa produz relatórios estatísticos educacionais e combinações experimentais reproduzíveis. Não implementa acesso à conta Caixa nem registro/execução de apostas.

O protótipo separado de revisão e envio Pix local está em [pix-workflow/README.md](pix-workflow/README.md). Ele não faz parte da análise de loterias.

## Referências

- Regras e tabelas oficiais: [Lotofácil](https://loterias.caixa.gov.br/Paginas/Lotofacil.aspx), [Mega-Sena](https://loterias.caixa.gov.br/Paginas/Mega-Sena.aspx), [Lotomania](https://loterias.caixa.gov.br/Paginas/Lotomania.aspx) e [Dia de Sorte](https://loterias.caixa.gov.br/Paginas/Dia-de-Sorte.aspx).
- Definição do [Brier binário na documentação do scikit-learn](https://scikit-learn.org/stable/modules/generated/sklearn.metrics.brier_score_loss.html). O cálculo neste projeto é implementado diretamente em JavaScript.

## Licença

MIT — consulte `LICENSE`.

# Gerador de jogos — Android

Aplicativo nativo em Java com Android Views, sem WebView. A tela contém a escolha da modalidade, a última atualização concluída, o botão **Gerar 3 jogos** e, após a geração, três cartões com bolas coloridas. Não exibe estatísticas, relatórios, confirmações ou avisos.

As frequências dos históricos são transformadas em pesos nos bastidores para sorteios ponderados, sem repetição de dezenas dentro do mesmo jogo. Cada toque produz uma nova seleção de três jogos. Mega-Sena usa 6 dezenas, Lotofácil 15, Lotomania 50 e Dia de Sorte 7.

O app não registra nem executa apostas. Os quatro históricos originais estão embutidos sem alterações.

## Atualização e funcionamento offline

- Ao abrir ou retornar ao app, uma verificação é agendada com o WorkManager. Outra rotina é mantida com intervalo de sete dias e restrição de rede disponível; o sistema pode atrasá-la por bateria ou Doze.
- A consulta usa a API oficial da Caixa, descobre o concurso mais recente e preenche somente as lacunas. Falhas temporárias têm até três tentativas por consulta, com espera progressiva.
- As quatro modalidades são tentadas independentemente. A data de última atualização só é registrada depois que todas concluem com sucesso.
- As atualizações ficam no armazenamento privado, em `files/historicos`. Cada arquivo completo é validado antes da gravação temporária, sincronização e substituição; registros inválidos são recusados sem apagar o histórico anterior.
- Divergências em concursos existentes, respostas incorretas e uma API mais antiga que o acervo local interrompem a atualização daquela modalidade sem corromper seus dados.
- Sem internet, a geração usa o último histórico privado válido ou, na primeira execução, os assets originais. A geração não espera a atualização terminar.
- Os pesos em cache são invalidados quando a versão do histórico salvo muda.

As permissões do APK são `INTERNET` para a consulta oficial e `WAKE_LOCK`, `ACCESS_NETWORK_STATE` e `RECEIVE_BOOT_COMPLETED`, utilizadas pelo WorkManager. O trabalho não executa em primeiro plano e o APK não declara `FOREGROUND_SERVICE`.

## APK para instalar

- Arquivo: `android/LoteriaEstatistica-debug.apk`
- Caminho absoluto nesta máquina: `/home/servidor/Git/loteria/android/LoteriaEstatistica-debug.apk`
- Versão: **1.1** (`versionCode 2`)
- Tamanho: 2.900.034 bytes
- SHA-256: `222184e9bfef72615507f13693f08539b1f0057965ec1b2d42158d8dedd9cb26`
- Pacote: `br.com.francoscorporation.loteria`
- Compatibilidade: Android 8.0 ou superior (`minSdk 26`; `target/compileSdk 35`)

Para conferir o arquivo nesta máquina:

```bash
sha256sum android/LoteriaEstatistica-debug.apk
```

## Instalar no telefone

1. Copie `LoteriaEstatistica-debug.apk` para o telefone, por exemplo por USB.
2. No telefone, abra o arquivo pelo gerenciador de arquivos.
3. Se o Android solicitar, autorize **Instalar apps desconhecidos** somente para o gerenciador de arquivos utilizado e conclua a instalação.
4. Abra **Gerador de jogos**, escolha a modalidade e toque em **Gerar 3 jogos**.

Como alternativa, com o telefone conectado e a depuração USB já configurada:

```bash
adb install -r android/LoteriaEstatistica-debug.apk
```

Este APK usa o certificado **Android Debug**. É instalável para uso e teste local, mas não é um pacote de publicação na Play Store. Não foi executado em emulador ou aparelho físico, nem validado com TalkBack real; a validação foi feita por testes JVM/Robolectric, lint, compilação e inspeção do APK. O `ViewModel` preserva recriações de configuração, não uma morte do processo pelo sistema.

## Geração e apresentação

O gerador reutiliza `StrategyModel` com `frequencia_historica`. `GameGenerator` sorteia sem reposição dentro de cada jogo, usando as frequências como pesos e evitando jogos idênticos na mesma geração.

`GameCardView` desenha as dezenas em bolas e fornece a sequência completa na descrição de acessibilidade. As cores por modalidade têm contraste mínimo de 4,5:1 com os números brancos, e o tamanho das bolas acompanha a escala de fonte. O teste de renderização confirma que as 50 bolas da Lotomania permanecem dentro do cartão.

## Compilar e testar

A toolchain isolada desta máquina usa Java 21, Gradle 8.10.2, Android SDK 35 e Build Tools 35.0.0:

```bash
cd /home/servidor/Git/loteria/android
export ANDROID_HOME=/home/servidor/Git/loteria/.android-sdk
export ANDROID_SDK_ROOT="$ANDROID_HOME"
export GRADLE_USER_HOME=/home/servidor/Git/loteria/.gradle-local
export ANDROID_USER_HOME=/home/servidor/Git/loteria/android/.android-home
/home/servidor/Git/loteria/.tooling/gradle-8.10.2/bin/gradle \
  testDebugUnitTest assembleDebug lintDebug --console=plain
```

O APK do Gradle fica em `app/build/outputs/apk/debug/app-debug.apk`. A cópia `LoteriaEstatistica-debug.apk` na raiz deste diretório é o artefato de entrega.

## Verificações concluídas

- `testDebugUnitTest`: **58 testes**, nenhuma falha, erro ou teste ignorado; build completo final executado com `testDebugUnitTest assembleDebug lintDebug`.
- Atualização com preenchimento de lacunas, retries, divergências, API desatualizada e preservação byte a byte após falha de rede ou tentativa de gravar registro inválido.
- Falha em uma modalidade não impede a tentativa nas demais; interrupção aborta imediatamente; a data somente muda após sucesso nas quatro.
- Agendamento ao abrir, ao retornar do segundo plano e semanalmente, sem deixar uma nova abertura presa ao backoff de uma execução anterior.
- Histórico salvo integrado à geração e invalidação dos pesos quando chega um concurso novo.
- Três jogos nas quatro modalidades, com quantidade correta de dezenas, sem repetição interna e sem blocos de estatísticas ou confirmação.
- Recriação da Activity durante e depois da geração, preservando `ViewModel`, trabalho e jogos.
- Insets de barras/cutout na API 35, headings nas APIs 26, 27 e 35, foco de acessibilidade, contraste e renderização das 50 dezenas da Lotomania.
- Consulta real aos endpoints mais recentes da Caixa: HTTP 200 e registros válidos nas quatro modalidades.
- `npm run check`: **58/58 testes** aprovados.
- `assembleDebug` e `lintDebug`: `BUILD SUCCESSFUL`; lint com **0 erros e 9 avisos** não bloqueantes sobre versões de dependências e ícone.
- Assinatura APK Signature Scheme v2 válida, com certificado Android Debug.
- Manifesto inspecionado: pacote, versão, Activity principal, `minSdk 26`, `targetSdk 35` e somente as quatro permissões descritas acima.
- APK de entrega idêntico byte a byte ao build; históricos embutidos idênticos byte a byte aos arquivos originais.

Não houve teste físico de navegação por gestos/três botões ou TalkBack. A cobertura de código não foi medida; os testes citados verificam os comportamentos críticos da atualização, geração e interface.

Código principal: `app/src/main/java/br/com/francoscorporation/loteria/`. Testes JVM/Robolectric: `app/src/test/java/br/com/francoscorporation/loteria/`.

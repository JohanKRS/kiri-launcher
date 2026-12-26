# Inicialização e catálogo no Android

O módulo `:benchmark` instala um APK de testes separado. O alvo é o Kiri `optimized` com o ID
`io.github.johankrs.kiri.debug` e permissão de perfil via shell. As edições de distribuição não
recebem essa permissão. O código da medição não entra no launcher.

**Use um aparelho de teste sem dados pessoais.** O AndroidX pode encerrar, reinstalar e apagar
dados do pacote de teste, que tem o mesmo ID do Kiri debug. Mantenha o launcher do sistema como
padrão. Use a grade ou o carrossel na TV e os gestos originais no celular. O roteiro reconhece português e
inglês. Na TV, ele exige que a tela inicial abra com um cartão selecionado. Se a configuração do
botão Home aparecer sozinha, o teste falha. Depois, procura o cartão “Todos os apps”, confirma
a seleção com OK, percorre a grade e retorna. No celular, ele espera um controle da tela
inicial, desliza para abrir a gaveta, percorre os apps e volta. O teste verifica a presença da
gaveta pelo identificador `kiri_drawer` e funciona com a barra de busca visível ou oculta.
Uma tela inesperada interrompe o teste.

## Perfil incluído

O arquivo [baseline-prof.txt](../app/src/main/baseline-prof.txt) combina duas coletas do
`BaselineProfileRule` no mesmo APK da versão 0.9.2. No celular virtual com Android 11, o AndroidX
indicou estabilidade na 12ª rodada. Na TV virtual com Android 13 e 120 canais de teste,
na 9ª. A coleta na TV usou 7 segundos entre setas para acomodar a renderização por software.
O teste de velocidade mantém a cadência original.

As 2.851 entradas únicas do celular e as 3.332 da TV têm 2.028 em comum. Após a união, as
788 classes e os 3.367 métodos correspondem a assinaturas do APK de coleta. A abertura na TV
chega direto à grade, sem passar pela configuração do botão Home. A eficácia no aparelho
requer as medições abaixo.

## Coletar um Baseline Profile

Prefira um aparelho virtual com Android 13 ou mais recente. Perfis em Android 11 e 12 requerem
imagens de desenvolvimento com suporte a ADB root. Emuladores servem para coletar as regras do
ART e exercitar a navegação. Para comparar latência e fluidez use aparelhos físicos.

Na raiz do projeto, selecione um dispositivo por vez com `ANDROID_SERIAL`. A propriedade
`kiri.collectProfile` desativa a minificação e a remoção de recursos exclusivamente no
`optimized` de coleta. Assim os nomes dos métodos correspondem às entradas do R8.

```bash
export ANDROID_SERIAL=SERIAL
./gradlew :app:assembleOptimized :benchmark:assembleOptimized -Pkiri.collectProfile=true
adb install -r -t app/build/outputs/apk/optimized/app-optimized.apk
adb install -r -t benchmark/build/outputs/apk/optimized/benchmark-optimized.apk

runner=io.github.johankrs.kiri.benchmark/androidx.test.runner.AndroidJUnitRunner
# Verifique primeiro a navegação sem redefinir a compilação nem reinstalar o app.
adb shell am instrument -w -r \
  -e class io.github.johankrs.kiri.benchmark.CatalogJourneyTest "$runner"

# Após confirmar a ida e a volta, colete o perfil em um dispositivo de teste.
adb shell am instrument -w -r \
  -e class io.github.johankrs.kiri.benchmark.KiriProfile \
  -e androidx.benchmark.enabledRules BaselineProfile "$runner"
adb shell ls /sdcard/Android/media/io.github.johankrs.kiri.benchmark/
```

Confira o resultado no terminal. O teste precisa completar o percurso e salvar o perfil.
Em dispositivos virtuais lentos, `-e kiri.waitMs 120000` antes de `"$runner"` amplia o prazo
para localizar os controles. Se o emulador não acompanhar o controle, o teste de navegação e a
coleta de perfil aceitam `-e kiri.keyDelayMs 7000` para espaçar as setas no catálogo da TV.
Esse intervalo não se aplica ao Macrobenchmark. Se o caminho indicado pelo AndroidX for diferente,
use o diretório indicado na saída. Copie o arquivo de regras de texto da execução correta para o computador com
`adb pull`. Repita no segundo formato. Guarde os originais fora do repositório.

```bash
python3 -B benchmark/merge.py /tmp/celular.txt /tmp/tv.txt --output app/src/main/baseline-prof.txt
python3 -B benchmark/merge.py --check app/src/main/baseline-prof.txt
```

O script mantém só declarações de classes e métodos do Kiri observados pelo ART. Une as marcas
de um mesmo método, descarta pacotes externos e grava as regras em ordem estável. As dependências
como Compose já fornecem perfis próprios. A verificação exige a abertura do Kiri, a gaveta e
o catálogo da TV. Se um desses métodos mudar de nome, ajuste os critérios de validação e
colete o perfil com o código atualizado. Revise o diff antes de substituir o arquivo versionado.
O R8 reescreve os nomes ao otimizar o aplicativo.

## Conferir o caminho executado no Android 13 ou mais recente

Em uma imagem de teste que permita a exportação pelo shell, também é possível inspecionar o
perfil que o ART registrou no pacote após o percurso. Faça isso com o APK de coleta recém-instalado
no aparelho de teste e com o launcher ainda aberto, depois de concluir o `CatalogJourneyTest`.

```bash
pkg=io.github.johankrs.kiri.debug
adb shell am broadcast -a androidx.profileinstaller.action.SAVE_PROFILE \
  -n "$pkg/androidx.profileinstaller.ProfileInstallReceiver"
adb shell pm dump-profiles --dump-classes-and-methods "$pkg"
adb pull "/data/misc/profman/$pkg-primary.prof.txt" /tmp/kiri-observado.txt
```

O retorno `result=12` indica que o Profile Installer enviou o sinal para o ART salvar o perfil.
O arquivo também pode conter regras do sistema, de dependências e de sessões anteriores.
Use um aparelho de teste isolado, mantenha a saída bruta fora do repositório e confira se as
assinaturas ainda existem no APK de coleta. Um arquivo dessa inspeção é uma amostra do ART.
O `BaselineProfileRule` repete o percurso para verificar a estabilidade entre coletas.

## Medir no aparelho

Agora compile de novo **sem** a propriedade de coleta. Use a mesma TV, catálogo e fundo em toda a
comparação. Para exercitar a rolagem, use pelo menos nove linhas de apps. Deixe as animações
ligadas, aguarde o aparelho esfriar e verifique bateria e modo de energia.

```bash
./gradlew :benchmark:connectedOptimizedAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.class=io.github.johankrs.kiri.benchmark.KiriBenchmark \
  -Pandroid.testInstrumentationRunnerArguments.androidx.benchmark.enabledRules=Macrobenchmark
```

A abertura e o catálogo usam cinco execuções em cada um dos dois modos de compilação. `None` reinicia o estado
compilado. `Partial(Require)` exige a instalação do perfil empacotado, que inclui as regras das
dependências. Essa comparação mede o conjunto dos perfis. Para isolar só as regras do Kiri,
repita o modo `Partial` em dois builds do mesmo código, um com o arquivo do Kiri e outro sem ele.

- Na abertura a frio, compare o tempo da primeira imagem com o da tela pronta para uso.
  O Kiri sinaliza o carregamento dos ajustes, do catálogo e, na TV, das entradas. O trecho
  `Kiri.settings.snapshot` mede a transformação das preferências.
- Na navegação, confira os tempos de quadro, o atraso em relação ao prazo de apresentação
  quando disponível e o traço Perfetto. Separe resultados de listas curtas e longas. Na TV,
  `tvHomeWithProfile` também percorre os favoritos visíveis em quatro ciclos de ida e volta com o perfil
  instalado. O pico observado de memória residente na navegação complementa a leitura de PSS.
  Use a mesma resolução e taxa de atualização e registre o fundo escolhido em cada teste.
- Guarde o JSON e os traços indicados pelo AndroidX em `benchmark/build/outputs/`. Não publique
  traços de aparelhos pessoais. Compare as medianas e a dispersão, repetindo com a ordem dos
  builds invertida. Os modos de compilação não reproduzem todas as condições de uma instalação
  limpa. Confira a primeira abertura e as telas de apresentação separadamente.

Complete com o [roteiro da TV](../scripts/tv/README.md) para p95, p99, memória, controle remoto
e inspeção visual. Para testar sem um dispositivo, `:benchmark:assembleOptimized` verifica a
compilação do APK de testes.

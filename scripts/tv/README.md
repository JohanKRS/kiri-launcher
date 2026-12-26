# Como comparar duas versões na TV

O coletor usa Python 3.9 ou mais recente e Android SDK Platform Tools no PATH. Ele não precisa de acesso root. Em uma TV de teste com depuração autorizada, confirme a conexão com `adb devices`. Mantenha a depuração desativada quando não estiver testando.

## Preparação

1. Use a mesma TV, modo de imagem, frequência, resolução da interface, lista de apps, entradas, ordem e papel de parede. Registre se é uma TV com pouca RAM e se a interface Android roda em 1080p ou 4K. Uma tela 4K pode compor a interface em 1080p.
2. Compare APKs `optimized` do mesmo computador e assinados com a mesma chave de desenvolvimento. O pacote é `io.github.johankrs.kiri.debug`. Ele compartilha o ID com o debug. Preserve os dados existentes. Não compare um build debug a um optimized. Para medir a edição pública instalada, informe `--pacote io.github.johankrs.kiri`.
3. Distinga as versões no nome do cenário. O número da versão pode ser o mesmo. Use um diretório separado por TV e frequência para não misturar aparelhos. O coletor não guarda o serial. Escolha um nome de cenário sem dados pessoais.
4. Espere terminar a instalação e a atualização de apps. Aqueça cada cenário uma vez e descarte essa rodada. Separe a abertura a frio. Repita pelo menos cinco vezes por condição. Alterne a ordem das versões entre os blocos, evitando comparar um aparelho frio com outro já aquecido.
5. Deixe o Kiri em primeiro plano. Não use a reprodução de vídeo nem a captura da tela durante o teste de quadros, salvo se esse for o cenário. Faça a inspeção visual em rodada separada.

## Coleta

Execute os comandos na pasta `scripts/tv`.

```bash
python3 -B medir_tv.py --serial SERIAL --cenario original-grade-120 --apk /caminho/A.apk --segundos 30 --saida tv-sala-60
python3 -B medir_tv.py --serial SERIAL --cenario proposta-grade-120 --apk /caminho/B.apk --segundos 30 --saida tv-sala-60
python3 -B medir_tv.py --resumir --saida tv-sala-60
python3 -B comparar_tv.py original-grade-120 proposta-grade-120 --saida tv-sala-60
python3 -B testar_leitura.py -v
```

Quando você tem os dois APKs, `--apk` confere se o arquivo local é o mesmo que está instalado na TV. O coletor calcula o SHA-256 antes de zerar os contadores. Se os arquivos diferirem ou a TV impedir a conferência, a rodada para. Se o caminho de instalação mudar durante a coleta, a rodada é descartada. Só o resumo SHA-256 aparece nos resultados. O coletor não salva os caminhos nem o número de série da TV.

Para usar essa conferência, instale o APK único do build de teste. Com apps distribuídos em pacotes divididos, ou em TVs que não permitem ler o APK instalado pelo ADB, omita `--apk` nos dois comandos. Separe essas medições das rodadas conferidas. O relatório distingue APKs com o mesmo número de versão e recusa uma comparação entre o mesmo arquivo conferido nos dois lados. Nos comandos, troque `/caminho/A.apk` e `/caminho/B.apk` pelos arquivos correspondentes.

O primeiro e o segundo comando são executados com a versão indicada aberta. Remova `--serial SERIAL` se houver só um dispositivo conectado. Pressione Enter no terminal e espere a mensagem para começar a usar o controle. O programa zera apenas a estatística de renderização do processo selecionado. O programa não instala o APK nem aperta teclas. Com `--direto` a coleta começa sem pedir Enter. O pacote deve estar à frente nas verificações iniciais e na final. Se trocar de app durante a coleta, descarte a rodada.

## Sequências sugeridas

| Cenário | Movimento a repetir | O que observar |
|---|---|---|
| Início | 4 vezes para a direita, 4 para a esquerda, repetir com a mesma cadência | Nitidez do banner, atraso da borda, foco previsível |
| Grade com 120 apps | Abrir Todos os apps, 8 descidas, 8 subidas, repetir a 2 ou 3 toques por segundo | Linhas vazias, cartões atrasados, estabilidade do foco e do retorno |
| Grade curta | Repetir a abertura e o retorno com 12 apps e sem entradas | Abertura sem regressão para listas pequenas |
| Menu | Segurar OK, movimentar e voltar sem alterar a grade | Posição, cartão e retorno após editar ou cancelar |
| Fundo | Repetir a mesma sequência com foto, Aurora, álbum e vídeo local, em rodadas separadas | Custo do fundo, fluidez dos cartões, retomada do vídeo |
| Memória | Dez ciclos de entrar e voltar. Repetir após outro conjunto de dez | PSS estabiliza ou cresce a cada ciclo, recargas e encerramentos do processo |

Para comparar com o teste controlado, use seis colunas, nenhuma entrada antes dos apps e a mesma ordem. Com 120 apps e foco no primeiro, oito descidas levam ao 49º. Em um catálogo real, verifique o rótulo e volte sem disparar um aplicativo externo. O teste de toque longo, a lista com HDMI e a remoção de apps devem usar dados descartáveis.

## Comparação no navegador

O comando `comparar_tv.py` atualiza os CSVs e gera `comparacao.html` na pasta de medições. Abra esse arquivo localmente. Use o nome do cenário de referência primeiro e o da revisão em seguida. Cada relatório substitui o anterior nessa pasta. O programa não precisa de conexão com a TV para ler as rodadas já salvas.

Confira a diferença entre as medianas, o número de rodadas por métrica e os intervalos do menor ao maior valor. Uma diferença negativa significa que a mediana da revisão é menor. Para quadros atrasados o resultado é em pontos percentuais. A comparação exige cinco leituras válidas por versão para cada métrica. Se uma TV não informar RSS, as outras métricas continuam disponíveis. Faixas separadas ou sobrepostas descrevem as leituras, sem indicar por si só significância estatística.

O comparador recusa grupos misturados ou sem a mesma API, resolução, duração, origem e pacote. Use uma pasta para cada aparelho e frequência. Confirme manualmente que a ordem dos apps, a temperatura, o modo de imagem, a cadência e a tela são comparáveis. Não há coleta de identificadores do aparelho.

## Como ler os resultados

O resumo salva `rodadas.csv`, `medianas.csv` e `variacao.csv`. Os arquivos usam ponto e vírgula como delimitador. As colunas p50, p90, p95 e p99 são tempos de quadro em milissegundos fornecidos pelo Android. A mediana de cinco p95 resume cinco rodadas. Ela não é o p95 dos quadros agrupados.

- Em `variacao.csv`, `rodadas_com_valor` conta os registros disponíveis para cada métrica. Confira mínimo, máximo e `mad`, o desvio absoluto mediano entre rodadas. Se cinco p95 forem 9, 10, 10, 11 e 100 ms, a mediana será 10 ms e o desvio absoluto mediano será 1 ms. Investigue também o pico de 100 ms. Compare ao menos cinco rodadas de cada versão e leve em conta a dispersão das duas. Um desvio pequeno sozinho não comprova melhoria.
- `origem=atividade` usa a janela MainActivity quando o Android fornece um bloco separado com contadores. `origem=processo` indica que só há o agregado. O agregado pode incluir outras superfícies, como o fundo animado. O resumo separa as origens. Só use medidas equivalentes na comparação.
- `quadros_processo` e `p95_processo_ms` ficam como diagnóstico. Para memória, PSS divide o custo das páginas compartilhadas. RSS inclui as páginas residentes. São amostras do processo ao final de cada rodada, sem medir pico nem toda a GPU.
- Rodadas com menos de 100 quadros, sem p95 ou sem proporção de atrasados ficam fora das medianas. É um limite prático deste roteiro. Uma tela parada costuma ter poucos quadros. Isso é desejável e não caracteriza falha. Use Perfetto para investigar atividade em repouso, em vez de forçar movimento nessa medição.
- O valor vazio indica um dado indisponível. Se o sistema não expuser a janela, confirme o comportamento com Perfetto e FrameTimeline no Android 12 ou mais recente. Em Android 11, use os eventos de renderização e de escalonamento do sistema. Os arquivos do coletor não guardam o logcat nem o conteúdo das telas.
- Em uma tela de 60 Hz, há 16,67 ms entre atualizações. Esse é o orçamento de referência, não uma regra para interpretar sozinho o histograma do Android. Compare p95, p99, proporção de quadros atrasados, tempo da tecla à resposta visual e PSS. VSync, frequência e critérios do Android variam entre versões. Não converta o p95 em FPS.
- Como critério de produto sugerido, exija que a melhora supere a variação entre rodadas e não venha acompanhada de piora consistente em p99, memória, retorno ou foco. Nenhum piscar, corte novo, perda de detalhe ou cartão vazio é aceitável durante a inspeção visual. Para medir latência da tecla à tela, use câmera externa de alta taxa ou um traço com eventos de entrada e apresentação.

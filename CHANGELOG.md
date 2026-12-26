# Changelog

Tudo o que muda no Kiri, versão por versão, da mais nova para a mais antiga. Cada versão vira
uma tag `v<versão>` e um release no GitHub com o APK. Os números entre parênteses são os PRs.

A versão fica num lugar só, `kiri.version` em `gradle.properties`, no formato
`MAIOR.MENOR.CORREÇÃO`. Enquanto o Kiri estiver em 0.x, qualquer versão nova pode mudar bastante
coisa. Como lançar uma versão: ver "Releases" no README.

## [Não lançado]

## [0.9.2] - 2026-12-26

### Celular e tablet
- A barra **Buscar apps e ajustes** ganhou mais espaço antes da primeira linha de ícones.
  Em **Configurações → Gaveta de apps**, você pode ocultá-la ou ajustar o espaço abaixo dela
  sem mudar a distância entre as linhas de apps. A busca continua nas Configurações.
- Ao abrir um app de uma pasta, o painel acompanha a animação da tela inicial, inclusive o
  desfoque de **Foco** em aparelhos compatíveis. Ao voltar, a pasta já está fechada.

## [0.9.1] - 2026-12-26

### TV
- Na primeira abertura, o Kiri entra direto na tela inicial. Para escolher o que o botão Home
  do controle abre, vá a **Configurações → Botão Home**. Quem já configurou o botão mantém a escolha.
- O perfil de inicialização foi atualizado para o novo percurso na TV e no celular.

## [0.9.0] - 2026-12-26

### TV
- Em Todos os apps, suba a partir da primeira linha para ir ao índice A–Z. Use as setas para
  escolher uma inicial, o início ou o fim da lista e confirme com OK. O índice só usa apps visíveis.
- Em **Leitura na sala**, experimente nomes maiores, foco com mais contraste e margens para os
  cantos que a TV corta. Confira a prévia antes de aplicar.
- Ao renomear um app, a seleção o acompanha. Ao ocultar, o controle continua funcionando.
  Para desfazer uma remoção ou ocultação recente, use Menu ou segure OK enquanto aparece o aviso.
- Em TVs compatíveis com Android 14 ou mais recente, a galeria respeita a seleção de fotos
  autorizadas. Ao voltar, a lista e as marcações acompanham mudanças de permissão.
- As pontas do carrossel ganham espaço para o zoom e o contorno. Cartões, entradas e widgets
  informam nome, estado e ações ao leitor de tela. O destaque do TalkBack acompanha as setas
  do controle, inclusive nos menus. Com as animações ligadas, um nome que não cabe no cartão
  desliza uma vez depois de uma pausa no foco e volta à posição inicial.
- O Kiri descarta teclas interrompidas ao sair e voltar e consome a tecla usada para despertar
  a tela. Setas rápidas seguidas de OK confirmam o último destino mesmo entre dois quadros.
  A lista de apps e a tela inicial mantêm apenas os cartões próximos da parte visível.
  A grade rola sem passar por trás dos widgets e mantém a arte em cache ao mover o foco.
  A imagem acompanha o zoom, mantendo a anterior enquanto a nova é carregada. A lista reutiliza
  as artes dos favoritos e prioriza o destino de um salto no índice.

### Celular e tablet
- Escolha vários apps de uma vez para a tela inicial. O Kiri usa os espaços livres na ordem
  escolhida e preserva a posição dos outros itens. É possível desfazer edições recentes.
- A busca local encontra apps pelo nome original ou editado e ajustes por palavras relacionadas.
  Nas telas largas, as categorias e os ajustes ficam lado a lado e acompanham o tamanho da janela.
- A gaveta calcula o espaço por linha para acomodar nomes longos. A prévia inclui a busca e
  sugere menos colunas se os alvos de toque ficarem apertados. As margens se adaptam à janela
  sem alterar o valor salvo. Barras do sistema, textos e seleções acompanham o tema e o fundo.
- Melhorias na abertura e fixação de atalhos, inclusive ao girar a tela. Se um app não puder
  abrir, o Kiri avisa. A edição de nomes preserva caracteres acentuados e emojis compostos.

### Backup, fotos e cotações
- Antes de restaurar, confira perfis, itens ausentes, widgets e mídias que ficam no aparelho de
  origem. Trocar o papel de parede exige uma escolha explícita. O Kiri explica quando a foto
  anterior precisa ser escolhida de novo e preserva uma foto trocada depois da importação.
  Se a foto local não couber na cópia de retorno, ela fica protegida e ainda dá para restaurar
  os outros itens. Desfazer a primeira importação retira também a cópia interna da foto.
- A restauração parcial respeita a ordem da TV, as entradas e os apps ocultos. Desfazer remove
  também perfis criados pela restauração. A gravação do arquivo ocorre em blocos, com verificação
  antes de substituir a cópia anterior. Uma falha de leitura impede uma restauração insegura.
- Fotos respeitam a orientação da câmera, inclusive em imagens espelhadas. Fundos em movimento
  deixam de pedir quadros quando estão completamente cobertos.
- O conversor reconhece valores colados com vírgula ou ponto e pede confirmação quando há duas
  leituras possíveis. O Kiri identifica preços antigos pela hora e fonte e descarta pares que
  saíram da lista ou pertencem a outra fonte.

### Verificação
- Testes de interface, Lint, medições de quadros na TV e cenários de inicialização e navegação
  com AndroidX Macrobenchmark. O perfil de execução para celular e TV orienta a pré-compilação
  das partes mais usadas do Kiri. O kit de TV pode conferir o APK instalado
  antes de cada rodada e compara as medições no navegador, sem enviar os dados.
- Documentação do botão Home opcional na TV e do envio de vídeos. A publicação automática
  só é considerada quando o número da versão muda.

## [0.8.0] - 2026-12-14

### Gaveta
- Rolando a gaveta, os apps vão até o topo de verdade da tela, por baixo da barra de status,
  entrando numa névoa: cada vez mais desfocados e um pouco mais apagados conforme sobem, sem
  linha, faixa ou sombra. Antes eles sumiam antes do topo, com um corte brusco e uma mancha
  clara que parecia sombra. A névoa só aparece quando a lista sai do começo e desce junto com a
  rolagem, então nada fica desfocado de repente.
- Embaixo não há mais desfoque: os apps passam direto por baixo da barra de navegação até a
  borda da tela (#46).

### Configurações
- "Rotação da tela" em Configurações › Organização, no celular e no tablet: Do sistema (como
  antes, segue a trava de rotação do Android), Sempre (gira com o aparelho mesmo com a trava
  ligada), Só retrato e Só paisagem. Travado num deles, o Kiri ainda acompanha o aparelho virado
  ao contrário, até onde o aparelho deixa (a maioria dos celulares nunca fica de cabeça para
  baixo). Vale para todo o Kiri e já abre na posição certa. Num tablet com Android 16 ou mais
  novo, o Kiri pede ao Android para continuar ouvindo essa escolha, que tablets passaram a
  ignorar. A TV não tem a opção (#47).

### Animações
- A tela inicial volta de um app sem pular no meio. Quando o aparelho fica ocupado um instante
  logo na volta (comum no tablet), a animação seguia o relógio e, no estilo Foco, ia de
  desfocada direto para nítida; agora ela continua de onde estava. O primeiro quadro da volta
  também não mostra mais a tela ainda desfocada e inteira, que sumia no quadro seguinte para
  voltar esmaecendo. E voltando pelo Home de um app aberto pela gaveta ou fora da primeira
  página, a gaveta fecha e a primeira página aparece de uma vez, antes de a tela voltar, em
  vez de se mexerem no meio do efeito (#48).

## [0.7.1] - 2026-12-02

### Animações
- Os apps da gaveta voltam de um app do mesmo jeito que foram, ao contrário: sem esmaecer. No
  estilo Foco, por exemplo, eles se desfocam quando o app abre e, quando o app fecha, aparecem
  ainda desfocados e voltam a ficar nítidos. Antes, na volta, eles também esmaeciam (#45).

## [0.7.0] - 2026-12-01

### Tela inicial
- Atalhos de sites e de outros apps na tela inicial: com o Kiri como tela inicial, o "Adicionar à
  tela inicial" do Chrome, do Samsung Internet e de outros navegadores volta a aparecer, e também
  o de apps que fixam atalhos (um contato, uma rota, uma conversa). O Kiri mostra por cima do app
  uma folha de vidro com o atalho como ele vai ficar na tela inicial, de que app ele vem, e
  "Adicionar à tela inicial" ou "Cancelar". O atalho vai para o primeiro lugar livre a partir da
  página principal, e o Home abre a tela inicial nessa página. Na tela inicial ele é como um app:
  tem a forma e o vidro dos ícones, muda de lugar, entra em pastas, troca de ícone e de nome em
  "Editar ícone e nome" e sai em "Remover da tela inicial"; não aparece na gaveta e não tem
  Informações, Play Store nem Desinstalar (seriam as do app que o criou). Atalho de um app
  desinstalado some junto com ele. Só o app escolhido como tela inicial recebe esses pedidos, e a
  TV não recebe (#44).

### Gaveta
- Voltar de um app para a gaveta aberta não mostra mais o papel de parede nítido antes da gaveta
  desfocada: no One UI o Android traz a janela do Kiri de volta esmaecendo por cima do papel de
  parede, e com a gaveta toda aberta e desfocada a janela agora deixa de pedir o papel de parede
  enquanto o app está na frente, e volta a pedir quando o Kiri termina de voltar (#44).

## [0.6.0] - 2026-11-29

### TV
- Altura do carrossel, em Configurações › Tela da TV (aparece com o arranjo Carrossel): de 1 (mais
  baixo) a 7. O padrão agora é 3, em que sobra embaixo dos banners o mesmo espaço que sobra à
  esquerda deles; antes o carrossel ficava mais alto, onde hoje é o 5. Com os nomes aparecendo, ele
  não desce tanto que o nome do banner com o foco saia da tela: o menos para no nível mais baixo em
  que o nome ainda cabe inteiro (o 2, com o zoom padrão). Sem nomes, desce até o 1 (#39).
- Zoom no foco, em Configurações › Tela da TV: quanto o banner com o foco cresce, de 0 (não
  cresce, só ganha o contorno) a 7. O 4 é o padrão e é o zoom de antes, na grade e no carrossel. O
  nome embaixo do banner se afasta na mesma medida (#36).
- Vidro com desfoque na tela inicial da TV: com "Suas imagens" de papel de parede (ou o papel da
  própria TV, quando o Kiri consegue lê-lo), os widgets, os banners de vidro e os das entradas
  mostram o papel desfocado atrás, e não mais nítido. Cada imagem é desfocada uma vez, pequena e
  fora da tela, antes de entrar no rodízio; durante a troca o vidro só dissolve as duas cópias
  prontas, junto com o papel. Os papéis desenhados pelo Kiri são lisos e ficam iguais desfocados,
  e o papel vivo continua só com a tinta do vidro (#38).
- Borda do foco mais limpa: num banner claro aparecia um fio escuro entre a borda e o banner,
  porque as duas bordas se encostavam no meio de um pixel e o fundo vazava ali. Agora a borda
  passa um pouco por cima da beirada do banner (e do widget), é branca de verdade (antes era um
  pouco transparente e ficava cinza num banner branco) e as curvas dos cantos acompanham as do
  banner. A espessura se escolhe em Configurações › Tela da TV › Borda do foco, de 0 (sem borda)
  a 6; o padrão, 3, é um pouco mais fino que a borda de antes, que virou o 4 (#40).
- Banners prontos de consoles: o Switch 2, o PS5, o PS5 Digital e o Xbox Series X ganharam
  desenhos em linha mais simples no estilo Noite (os dois PS5 com a mesma silhueta de frente) e o
  mesmo tamanho de nome em cada estilo; o modelo do PlayStation 5 aparece como "PS5". O Noite
  perdeu a faixa colorida de baixo em todos os consoles. As diagonais do Faixas não serrilham mais
  e, no Retrô, a grade fica centrada no sol e o nome em itálico não pende mais para o lado (#41).
- Seu vídeo de papel de parede na TV: um vídeo curto, sem som, em loop sem emenda atrás da tela
  inicial, em Configurações › Tela da TV › Seu vídeo. Chega pelo celular ("Mandar do celular",
  pelo QR na rede da casa, até 300 MB) ou de um app da TV; o Kiri recusa o que a TV não consegue
  tocar. O vídeo é decodificado pelo chip da TV e vai direto ao plano de vídeo: num painel 4K, um
  vídeo 4K sai em 4K de verdade, mesmo com a interface em 1080p, e não passa pela GPU. O vidro
  fica sem desfoque sobre ele, só com a tinta. O primeiro quadro aparece enquanto o vídeo começa,
  e o decodificador é liberado assim que um app abre por cima (#43).
- Esmaecer os banners sem uso, em Configurações › Tela da TV: com a TV parada na tela inicial por
  1 a 30 minutos (Nunca é o padrão), os banners ficam bem transparentes, devagar, e o papel de
  parede aparece; os widgets continuam. Qualquer tecla traz tudo de volta na hora, e essa tecla
  só acorda a tela: não move o foco nem abre um app (#43).

### Papel de parede
- Na TV, apagar imagens de Suas imagens ficou fácil pelo controle. OK numa imagem abre ela maior,
  com Mostrar agora, Apagar e Marcar várias numa coluna ao lado, e as setas não saem dali até
  escolher ou voltar. Antes os botões ficavam dentro da miniatura: o "Tirar" aparecia cortado
  ("Ti") e a seta para o lado tirava o foco deles. Com Marcar várias, OK marca as imagens e
  "Apagar N imagens", em cima, apaga todas de uma vez. Apagar tira só a cópia do Kiri: o original
  continua onde estava. Os botões desse tipo (como Adicionar N imagens e Pronto) agora crescem e
  ganham uma borda clara com o foco, como as miniaturas. Em Mandar do celular, a fileira das
  últimas imagens que chegaram mostra as quatro inteiras, sem a última espremida na borda (#37).

### Configurações
- Com o controle (ou um teclado), voltar de uma tela põe o foco na linha que levou até ela:
  voltar de Tela da TV cai em Tela da TV, e não mais em Botão Home, no topo. Ao abrir as
  configurações de novo, o foco começa no topo como antes (#37).

### Animações
- Gaveta em **Revelar do dedo** e em **Cascata**: depois de rolar a lista da gaveta, os apps às
  vezes não acompanhavam mais a animação. Ficavam todos à vista enquanto o círculo abria ou
  fechava e sumiam de uma vez no fim, ou um app já estava no lugar enquanto os outros ainda
  subiam. Cada app agora acompanha a gaveta sempre (#35).
- Voltar de um app aberto pela gaveta não mostra mais o papel de parede sozinho antes da gaveta:
  o vidro da gaveta já está lá, e só os apps dela fazem a volta escolhida em "A tela inicial sai
  e volta" (#35).
- Saiu a escolha de como um app abre (Revelar do ícone, Subir, Esmaecer, Padrão do aparelho):
  quem desenha o app abrindo é o Android, e no One UI do S24 todas abriam igual. O Kiri continua
  pedindo ao Android que o app abra a partir do ícone tocado. A escolha antiga é esquecida e não
  volta com um backup antigo (#35).

## [0.5.0] - 2026-11-28

### Nomes dos apps
- Os nomes debaixo dos ícones podem ser escritos numa fonte condensada, a Sofia Sans Condensed,
  em Configurações > Tipografia > Fonte dos nomes (Figtree ou Sofia). A Figtree continua como padrão e em todo o
  resto do Kiri. Com letras mais estreitas, um nome longo cabe melhor nas duas linhas e quase
  nunca precisa diminuir. A fonte foi cortada para as letras e os pesos que o Kiri usa e
  acrescenta cerca de 110 KB ao app (#26).

### Tela inicial
- Soltar um app trazido da gaveta ou de uma pasta ficou suave: o ícone desliza até a célula e só
  então vira o ícone de verdade, sem duas cópias na tela. Antes o ícone já aparecia no lugar final
  enquanto a cópia arrastada ainda estava onde foi solta, e ela sumia de repente. A cópia agora
  também é desenhada igual à da tela inicial (mesmo espaço para o nome), então não dá um pulo na
  troca. Solto em cima de um app ou de uma pasta, ele some aos poucos até entrar, sem piscar no
  fim; vale também para os itens arrastados dentro da própria tela inicial (#27).

### Widgets
- A barrinha de rolagem do Mercado só aparece enquanto a lista se move: surge suave quando o
  dedo começa a rolar, fica até a lista assentar num item inteiro e some suave um instante depois.
  Antes ela ficava sempre visível, um pouco apagada, quando havia mais itens do que cabiam (#29).

### Papel de parede: suas imagens se revezando
- Na TV, "Imagem sua" virou "Suas imagens": várias imagens que se revezam no papel de parede da
  tela inicial. Em Tela da TV, a linha "Suas imagens" abre a lista delas: a primeira peça
  adiciona mais, a que está na tela tem "Agora", e OK numa delas oferece "Mostrar agora" e
  "Tirar" (#30).
- "Escolher imagens" agora lista as imagens da TV e dos pendrives no próprio Kiri, separadas por
  lugar: Downloads, Imagens, Câmera, Capturas, outras pastas pelo nome e cada pendrive pelo nome
  dele. OK marca quantas quiser, e "Adicionar" guarda uma cópia de cada. Antes a TV dizia que não
  havia app para procurar a imagem: o Google TV não tem galeria nem seletor de arquivos. "Outro
  app" só aparece quando a TV tem uma galeria ou um gerenciador de arquivos de verdade (#30).
- "Do celular": a TV mostra um código QR; a câmera do celular abre uma página da própria TV, na
  mesma rede Wi-Fi, e as fotos escolhidas lá chegam direto em "Suas imagens", sem instalar nada
  em nenhum dos dois. A página só existe enquanto essa tela está aberta, tem uma parte do
  endereço sorteada, só responde a aparelhos da rede da casa e só recebe imagens de até 40 MB.
  Na versão da Google Play com Android 13 ou mais, é assim que as imagens chegam à TV: a Play não
  aceita a permissão de fotos num launcher (#30).
- Rodízio, na TV e no celular: "Trocar a cada" (de 1 minuto a 1 semana, 1 hora de início),
  "Ordem" (Aleatória, todas passam antes de alguma repetir, ou Em sequência) e "Transição"
  (Nenhuma, Rápida, Suave ou Lenta). A troca só acontece com o papel de parede à vista: nada roda
  com a tela apagada ou com um app aberto, e uma imagem que venceu nesse meio tempo troca logo que
  a tela inicial volta, com a transição à vista (#30).
- Leve na TV: cada imagem é desenhada uma vez numa camada guardada, como o papel parado do #25.
  Durante a transição há duas camadas, e só a opacidade da nova muda a cada quadro; no fim fica
  uma só (#30).
- No celular e no tablet, "Rodízio de imagens" em Papel de parede: as imagens entram pelo
  seletor de fotos do Android e passam a ser o papel animado do Kiri, que dissolve uma na outra
  numa linha de desenho só dele, sem esperar a tela inicial. Escurecer, Desfocar a imagem e Rolar
  com as páginas valem para todas; "Tela de bloqueio" Acompanha (recebe a mesma imagem, parada)
  ou Fica como está. O vidro da tela inicial acompanha a imagem da vez (#30).

### Configurações
- Com o controle remoto ou um teclado, o foco fica na linha inteira de cada seletor, e não mais
  no botão − / + ou ‹ ›: esquerda e direita mudam o valor (segurando, continua mudando), e cima e
  baixo vão para o item de cima ou de baixo. O botão daquele lado acende enquanto a tecla anda, e
  no fim da escala a tecla não leva mais o foco para outro lugar, como o botão de voltar. No toque
  nada muda. Vale para todas as telas de configurações e para os seletores do menu dos widgets e
  das pastas (#31).
- O foco nas configurações agora é só o fundo colorido da linha ou do botão, sem o contorno por
  dentro: o fundo já mostra onde o foco está (#31).
- O fundo do foco não some mais da linha do Tema quando o tema é trocado por ela (#31).

### Aparência
- Cor do vidro: todo vidro do Kiri (widgets, ícones sobre vidro, menus, pastas, a gaveta e os
  widgets da TV) pode ganhar uma cor, escolhida numa roda de cores livre: em volta muda a cor,
  para fora do meio ela fica mais forte. A cor também pode vir do papel de parede, a que mais
  aparece nele. Em Configurações › Aparência › Cor do vidro (#32).
- Junto da cor, Luz deixa o vidro mais claro ou mais escuro, sem passar do ponto em que o texto
  sobre ele deixa de ser lido, e Transparência deixa o vidro mais limpo ou mais sólido. O
  desfoque continua um só para todo o vidro (#32).
- Cada ícone (em Editar ícone e nome) e cada widget de outro app vestido de vidro (no menu
  Aparência dele) podem ter a própria cor ou seguir a de todo o vidro. O widget Mercado tem a cor
  nos próprios ajustes (#32).
- Na TV a roda anda com o controle: esquerda e direita giram a cor, e OK pega o ponto para mexer
  com as quatro setas (#32).

### Apps e ícones
- Ícones de fundo todo preto agora mostram o brilho dos cantos do vidro: a luz da borda volta
  inteira e branca, em vez de escurecer junto com a cor, e o canto aceso brilha mais. Como nos
  outros ícones, segue o "Brilho da borda" (Leve, Médio, Forte ou Desligado). Os outros ícones
  ficam como estavam (#33).
- O reflexo ao rolar saiu do Kiri: os ícones não inclinam mais nem ganham a faixa de brilho
  quando a gaveta ou as páginas rolam, e o ajuste "Reflexo ao rolar" saiu de Aparência > Ícones
  (#33).

### TV
- As sombras dos banners e dos widgets da tela inicial ficaram mais leves e sem faixas. Elas eram
  feitas de cinco camadas empilhadas, e cada degrau aparecia como uma linha, ainda mais numa TV
  grande. Agora cada uma é uma sombra só, desfocada pela placa de vídeo, que some aos poucos; e é
  desenhada uma vez por banner, não cinco (#24).
- O ícone das entradas HDMI agora é a porta HDMI, mais larga em cima e com a lingueta dentro.
  Antes ele tinha "perninhas" e parecia uma mesa (#24).
- A tela inicial da TV pede muito menos da placa de vídeo enquanto o foco anda. Cada banner, cada
  widget e o papel de parede parado são desenhados uma vez e depois só reaproveitados; só o banner
  com o foco é desenhado de novo, para ficar nítido maior. As sombras saem prontas de uma imagem
  feita uma vez, sem desfoque nem recorte a cada quadro, com o mesmo visual. E a janela fica opaca
  quando o papel de parede não é o "Da TV": a TV não junta mais o papel de parede do sistema por
  baixo do Kiri a cada quadro, o que numa TV 4K ela fazia com a mesma placa de vídeo (#25).
- Cantos dos banners em Configurações › Tela da TV: Arredondados (como sempre foi), Pouco
  arredondados ou Retos. O contorno do foco, a sombra, o banner do menu e os de "Todos os apps"
  seguem o formato escolhido. Vai no backup com o resto da tela da TV (#28).

### Google Play
- As notas desta versão para a Play ficam em `fastlane/metadata/android/*/changelogs/500.txt`.
  A 0.4.0 e a 0.4.1 não chegaram à Play, então elas contam o que mudou desde a 0.3.0 (#34).

## [0.4.1] - 2026-11-27

### TV
- Botão Home: no Android 14 o Kiri não aparecia na lista da Acessibilidade da TV depois de
  "Permitir" (visto numa TV TCL). O jeito que já resolvia isso no Android 11 agora vale para todas
  as versões (#23).
- A tela do Botão Home não pisca mais entre "Ligado" e "O Android não iniciou o Kiri" quando o
  Android para e reinicia o serviço num instante, logo depois de ligado. Ela também pergunta ao
  próprio Android se o serviço está rodando, então não diz mais "Falta ligar o Kiri na
  Acessibilidade" com o Home já voltando ao Kiri (#23).

### Configurações
- No tema escuro, o item com o foco do controle ganha um contorno na cor do Kiri e um fundo mais
  claro, redondo nos botões redondos. Antes ele só clareava um pouco e, numa TV, mal dava para ver
  onde estava o foco. No tema claro o foco ganha o mesmo contorno (#21).

### Google Play
- As notas desta versão para a Play ficam em `fastlane/metadata/android/*/changelogs/401.txt`.
  Como a 0.4.0 não chegou à Play, elas contam tudo o que mudou desde a 0.3.0 (#22).

## [0.4.0] - 2026-11-27

### Papéis de parede animados
- Seis papéis de parede animados que o próprio Kiri desenha: Aurora viva, Bruma, Fios de névoa,
  Pastilhas de luz, Serra na névoa e Flores de kiri. Cada um vem nas seis cores do ícone do Kiri
  e com movimento Normal, Lento ou Parado. Não são vídeo nem imagem: cada cena é desenhada pequena,
  separada do resto da tela inicial, e a tela estica. Como se mexem devagar, desenham no máximo 30
  quadros por segundo, mesmo numa tela de 120 Hz. Por isso pesam pouco até numa TV fraca, e param
  de desenhar quando não estão à vista (#18).
- Na TV, a Aurora viva é o novo fundo padrão da tela inicial. Quem estava com a Aurora de antes, que
  era o padrão, passa para a viva; a de antes continua na lista como "Aurora parada", e os outros
  fundos escolhidos ficam como estão. Em Tela da TV aparecem Cor e Movimento quando o fundo é
  animado. Na cor Névoa, que é clara, o relógio, a engrenagem e os nomes dos banners ficam escuros
  (#18).
- No celular e no tablet, Papel de parede ganha "Papel de parede animado do Kiri": escolha a cena,
  a cor e o movimento e toque em "Usar como papel de parede", e o Android mostra o papel e pede para
  confirmar. Depois disso, as mudanças aparecem na hora. O vidro do Kiri desfoca uma imagem parada
  da cena, então o desfoque funciona com ele mesmo na versão da Play Store (#18).

### Backup
- Backup automático, em Configurações › Backup e restauração › Backup automático: o Kiri salva
  um backup sozinho todo dia, a cada alguns dias (de 2 a 30), toda semana ou todo mês, por volta do
  horário escolhido. Quem acorda o Kiri é o agendador do próprio Android, sem biblioteca nova: o
  backup continua depois de reiniciar, espera a bateria sair do baixo e, se o aparelho estava
  desligado na hora, sai assim que der (#17).
- Vai para uma pasta escolhida uma vez pelo seletor de pastas do Android (sem escolher, vai para
  Download/Kiri), guardando os últimos 1 a 30 (7 de início): o Kiri só apaga arquivos que ele
  mesmo fez no automático, que se chamam "Kiri auto ...", nunca um salvo à mão. Ou vai sempre para
  o mesmo arquivo, para o Google Drive, que não deixa um app escolher uma pasta inteira dele e
  guarda sozinho as versões anteriores. "Só quando algo mudar" não cria outro backup igual ao
  último. Na TV, sem seletor, fica em Download/Kiri (#17).
- As chaves do Mercado ficam de fora, como no backup à mão. Ligadas, você digita a senha uma vez:
  o Kiri não guarda a senha, só a chave tirada dela, trancada pelo Android, e cada backup abre na
  restauração com essa mesma senha (#17).
- "Salvar um agora" salva na hora, no mesmo lugar, mesmo sem mudanças, e "Último automático" diz
  quando foi, em que pasta ou arquivo ficou ou o que deu errado e como resolver (#17).

### Configurações
- "Tema" em Configurações › Aparência: Do sistema, Claro ou Escuro. As próprias configurações
  mudam na hora. Sem escolha, o celular segue o aparelho e a TV fica no escuro, porque quase
  nenhuma TV tem modo escuro e muita gente assiste com a luz apagada (#16).
- Em cada tela de configurações, os seletores dão ao valor o mesmo espaço, o do maior valor da
  tela, e assim o menos e a seta para a esquerda de todas as linhas ficam numa coluna só, como o
  mais e a seta para a direita (#16).

### TV
- Botão Home: em Configurações › Botão Home (e sozinho, uma vez, quando o Kiri abre na TV pela
  primeira vez) o Kiri mostra o que o Home do controle abre e se oferece para ser a tela inicial.
  Onde o Android deixa escolher, ele pede do jeito do Android. Onde a tela inicial de fábrica tem
  prioridade sobre qualquer escolha, como a do Google TV, o Kiri vem no lugar dela sempre que ela
  aparece, pelo mesmo serviço de acessibilidade do toque duplo: só depois de você permitir, com
  aviso do que o serviço faz e não faz, e desligável na mesma tela. O serviço só fica sabendo
  quando uma janela da tela inicial de fábrica aparece, e de nenhum outro app (#14).
- Uma TV que lista o mesmo sintonizador duas vezes (uma Hisense lista "Tuner" duas vezes) mostra
  uma entrada só (#14).
- Na TV, as configurações mostram só o que vale para a TV. Saem Papel de parede (o da TV fica em
  Tela da TV), Ícones e Tipografia, que eram dos ícones e nomes do celular, e "Tela da TV" passa a
  ser a primeira linha de Aparência. Em Animações saem a gaveta e o "Voo em onda", que na TV era igual ao "Voo
  de volta" (#15).
- Tela da TV ganha "Espaço entre os banners" (7 níveis; o 4 é o de antes) e "Sombra" (Nenhuma,
  Leve, Média, Forte), que vale para os banners e os widgets. Antes a única sombra era a dos ícones
  do celular, e desligá-la não mudava nada na TV (#15).
- "Revelar do banner": na TV o app abre a partir do banner dele, e a tela inicial volta para o
  banner, como o celular faz com o ícone (#15).
- "Ícone do Kiri" vira "Banner do Kiri" na TV e mostra os banners de cada cor, que são o que a TV
  mostra na lista de apps (#15).
- Os ajustes do widget Mercado, abertos pelo menu do widget na TV, mostram o widget como a TV o
  desenha e só o que vale lá: atualizar a cada, a lista e de onde vêm os preços. Tamanho de teste,
  vidro, cantos e gráfico, que são do widget do celular, ficam de fora (#15).

### Google Play
- As notas desta versão para a Play ficam em `fastlane/metadata/android/*/changelogs/400.txt`,
  em português e em inglês (#20).

## [0.3.0] - 2026-11-27

### Tela inicial
- Um app que troca o próprio ícone por dentro (os que oferecem vários ícones para escolher)
  continua no mesmo lugar da tela inicial ou da pasta, com o nome, o ícone e o fundo que você
  escolheu para ele, em vez de sumir da tela inicial e ficar só na gaveta. Vale também para o
  gesto que abre o app, para a tela inicial da TV e para um app cuja atualização muda a tela
  por onde ele abre (#10).

### Google Play
- A ficha da loja fica no repositório, em `fastlane/metadata/android/pt-BR/`: nome, descrições,
  ícone, imagem de destaque, banner da TV e capturas do celular e da TV. A ficha inteira também
  existe em inglês, em `en-US/`, e as notas desta versão para a Play ficam em `changelogs/300.txt`
  nos dois idiomas (#12).

### Gaveta
- Abrindo ou fechando a gaveta, a borda de cima da folha não é mais uma linha reta: o vidro
  (desfoque e cor) vai de transparente até a cor da gaveta num degradê suave, que acompanha o
  dedo. Com a gaveta toda aberta, a tela inteira continua com o mesmo vidro (#8).

### Movimento
- Duas maneiras novas de abrir e fechar a gaveta, acompanhando o dedo como as outras: **Revelar
  do dedo** (o vidro se abre num círculo de borda suave a partir de onde o dedo começou, e cada
  app aparece quando o círculo passa por ele) e **Cascata** (o vidro embaça no lugar e os apps
  sobem fileira por fileira, de baixo para cima). "Deslizar de baixo" virou **Subir** e "Zoom"
  virou **Aproximar** (#9).
- A tela inicial sai e volta do mesmo jeito para a gaveta e para os apps, com cinco maneiras:
  **Recuar** (a de antes), **Voo de volta** (ganha zoom por fora e volta voando rapidinho para o
  lugar, com um leve assentar; ao abrir um app, o zoom sai do ícone tocado), **Voo em onda**
  (cada item voa sozinho e os mais perto chegam primeiro), **Foco** (desfoca como o fundo de uma
  foto) e **Esmaecer**, além de **Nenhuma**. Enquanto um app abre, a tela não some, para nunca
  ficar vazia se o app demorar (#9).
- Abrir um app a partir do ícone, que mostra o app num recorte que se abre do ícone, passou a se
  chamar **Revelar do ícone**. Quem desenha o app abrindo é o Android (#9).
- As escolhas de Animações são passadas com as setas, como os outros nomes das configurações, com
  o nome em cima e as setas alinhadas de uma linha para a outra (#9).

### Idiomas
- O Kiri inteiro em inglês revisado, para quem usa o aparelho em inglês: os textos foram
  reescritos para soar natural (configurações, menus, backup, pastas, Mercado e a TV). Em
  português nada muda, a não ser dois avisos que citavam nomes antigos de telas (#13).
- No Android 13 ou mais novo dá para escolher o idioma só do Kiri, sem mudar o do aparelho:
  Configurações › Apps › Kiri › Idioma (inglês ou português) (#13).

## [0.2.1] - 2026-11-27

### Gestos
- Antes de abrir a Acessibilidade do Android, o Kiri mostra numa tela à parte para que serve o
  serviço (só bloquear a tela quando você faz o gesto), o que ele não faz (não lê a tela, não vê
  o que você digita, não coleta nem envia dados) e como desligar, com "Permitir" e "Agora não".
  Escolher "Bloquear a tela" para um gesto só vale depois de "Permitir" (#11).

### Google Play
- A versão do Google Play volta a ter o serviço de acessibilidade, então o toque duplo pode
  bloquear a tela também nela. O Play Console pede para ele uma declaração com um vídeo do aviso
  acima. Seguem fora dela o acesso a todos os arquivos, a lista de todos os apps e as fotos (#11).

## [0.2.0] - 2026-11-26

Primeira versão também para o Google Play: o release traz, além do APK, o pacote do app
(`kiri-launcher-0.2.0.aab`) para enviar no Play Console.

### Pastas
- A pasta aberta tem uma casa quadrada para cada app: os ícones ficam à mesma distância na
  horizontal e na vertical, e o painel tem a mesma margem nos quatro lados. Com 4, 9 ou 16 apps
  (e com 3, 7 ou 8, que fecham a mesma grade) o painel é um quadrado. O nome da pasta vai numa
  etiqueta do mesmo vidro logo acima do painel, e tocar nele continua renomeando (#6).
- Com muitos apps para a largura da tela, o espaço entre as linhas diminui antes dos ícones,
  que ficam quase do tamanho dos da tela inicial (#6).
- Segurar um app dentro da pasta aberta mostra o mesmo menu da tela inicial (editar, esconder,
  informações, desinstalar...). Arrastando, o menu some e o app muda de lugar na pasta, como
  antes (#7).
- Com a pasta aberta, arrastar para cima ou para baixo fora do painel fecha a pasta e faz o gesto
  da tela inicial: a gaveta sobe acompanhando o dedo, ou descem as notificações. Arrastar o
  próprio painel continua fechando só a pasta (#7).

### Widgets
- Tocar e segurar num widget acende o vidro até a borda, acompanhando os cantos arredondados,
  sem o corte reto de antes: vale para o Mercado e para os widgets de outros apps que usam o
  vidro do Kiri. Botão com forma própria (uma pílula, um círculo) continua com a luz dele (#3).
- Mercado: quando há mais itens do que cabem, o widget rola com o dedo e sempre para num item
  inteiro, nunca pela metade, em qualquer tamanho. Uma marca fina à direita avisa que há mais (#3).
- Mercado: um app instalado à parte pode oferecer ao widget uma fonte completa de preços (ações
  do Brasil e dos EUA, moedas e gráficos). Ela aparece em "De onde vêm os preços", ao lado dos
  serviços oficiais, dizendo de qual app vem, e só vale depois de escolhida; se o app for
  removido, voltam os serviços oficiais. Como fazer um app assim:
  [docs/fontes-de-cotacoes.md](docs/fontes-de-cotacoes.md) (#5).

### Gestos
- O serviço de acessibilidade do Kiri só existe para o Android enquanto um gesto bloqueia a tela.
  Sem esse gesto ele some da lista de acessibilidade do aparelho, e os apps que se recusam a abrir
  ao lado de um serviço assim (alguns bancos) deixam de ver um no Kiri. Escolher de novo
  "Bloquear a tela" o traz de volta à lista e abre a página dele, onde é preciso ligá-lo outra
  vez: o Android esquece que estava ligado (#5).

### Google Play
- O Kiri passa a mirar o Android 16 (API 36), como o Google Play exige de todo app novo desde
  31 de agosto de 2026 (#5).
- Cada release traz também o `.aab`, assinado com a chave de release, e `scripts/release.sh`
  confere a assinatura dele como confere a do APK (#5).
- O `.aab` é a versão do Google Play: o mesmo Kiri sem o que o Play pede para declarar e justificar
  antes de publicar até um teste (acesso a todos os arquivos, ver todos os apps, fotos e o serviço
  de acessibilidade). Nela o vidro desfoca o papel de parede escolhido no Kiri, nenhum gesto
  bloqueia a tela, a TV escolhe a imagem por outro app e os widgets de apps sem ícone não
  aparecem; cada tela que ofereceria uma dessas coisas diz isso. O APK continua com tudo (#5).
- Política de privacidade: [docs/privacidade.md](docs/privacidade.md) (#5).

## [0.1.0] - 2026-11-26

Primeira versão pública. Reúne tudo o que foi feito desde o começo do projeto, antes de o código
vir para este repositório.

O APK é o app `io.github.johankrs.kiri`, assinado com a chave de release do Kiri.

### Tela inicial
- Páginas de apps com grade ajustável (linhas, colunas, margem e tamanho do ícone) e prévia ao
  vivo. Arrastar move um app ou troca dois de lugar.
- Nome de app nunca é cortado: quebra em mais linhas, e todas as linhas da grade ficam com a
  mesma altura.
- Grade "margem manda": os ícones vão de uma margem à outra, com "Mesmo espaço na vertical" ou um
  "Espaço vertical" à parte, e "Posição da grade" em cima, no meio ou embaixo.
- Mudar linhas ou colunas não bagunça mais a tela: cada página guarda a grade em que foi
  arrumada, o que está embaixo continua embaixo, e voltar ao número antigo põe tudo no lugar.
- Tela "Páginas": adicionar (inclusive vazia), tirar, mudar a ordem e escolher a página inicial,
  aberta pelo menu de um espaço vazio, com movimento calmo e o papel de parede parado.
- Menu ao segurar num espaço vazio: Widgets, Papel de parede, Páginas e Configurações.
- Gestos configuráveis (deslizar para cima e para baixo, toque duplo, segurar), cada um com uma
  ação: gaveta, notificações, widgets, páginas, configurações, abrir um app ou "Bloquear a tela".
  Bloquear usa o serviço de acessibilidade do Kiri, desligado até a pessoa ligar.
- Retrato e paisagem com arranjos separados.
- Tudo acompanha o dedo e termina com mola: arrastar, gaveta, pastas, páginas e painéis.

### Gaveta
- Gaveta em tela cheia, sem busca, que acompanha o dedo. O fundo chega antes e os ícones assentam
  por último.
- Vidro, opacidade, desfoque e tinta ajustáveis.
- Segurar um app na gaveta e arrastar direto para a tela inicial.
- App recém-instalado entra só na gaveta, nunca sozinho na tela inicial.

### Apps e ícones
- Menu ao segurar um app: pôr ou tirar da tela inicial, "Editar ícone e nome", "Esconder app" e
  os atalhos Informações, Play Store e Desinstalar.
- Renomear app, valendo na tela inicial, na gaveta e nos menus.
- Trocar o ícone de um app por um de pacote de ícones. Os pacotes ficam fechados e a busca acha o
  app pelo nome em todos eles.
- Ícones com forma geométrica (círculo, cantos arredondados, squircle), vidro, borda lisa ou com
  relevo e a faixa de luz ao rolar. O tamanho do desenho se ajusta no geral e por app, e um ícone
  adaptativo pode trocar o próprio fundo pelo vidro.
- Esconder apps pelo menu do app ou em Configurações › Organização › Esconder apps.
- Tudo é por app: mudar o ícone ou o nome na tela inicial muda na gaveta, e vice-versa.

### Pastas
- Soltar um app sobre outro cria uma pasta, já com nome quando o Android diz que os dois são do
  mesmo tipo.
- Fechada, mostra as miniaturas no melhor encaixe, sobre vidro ou sem fundo, e "+N" quando passa
  do limite. Aberta, é um painel de vidro que nasce da pasta e acompanha o dedo.
- Renomear, mudar a ordem, tirar um app arrastando, desfazer a pasta, e Configurações › Pastas
  com prévia ao vivo.
- O teclado ao renomear não espreme mais a tela, há ajustes de espaço entre os apps e de margem,
  e a pasta vira painel sem pulo. Abre sem o zoom da tela inicial, com os ícones do mesmo
  tamanho dos dela.

### Widgets
- Tela de widgets própria: os que estão na tela inicial e todos os que os apps oferecem,
  agrupados por app.
- Widgets de outros apps na tela inicial, com a permissão e a configuração do próprio widget,
  mover, redimensionar e remover. Apps com widgets e sem ícone, como o Clima da Samsung,
  agora aparecem.
- "Aparência" veste um widget de outro app com o vidro do Kiri: ocultar o fundo dele, usar as
  cores do Kiri, a Figtree e afastar o conteúdo da borda.
- Os widgets do Kiri se redimensionam e se adaptam ao espaço, sem nunca diminuir o texto.

### Mercado (ações e moedas)
- Ações do Brasil e dos EUA e moedas numa lista só, em qualquer tamanho de 2×1 a 8×8.
- Conversor de moedas com os preços que o widget já buscou.
- Pré e pós-mercado das ações dos EUA, gráfico das últimas 6 horas de negociação e atualização
  na hora tocando no título, sem número quebrado no widget pequeno.
- Painel da ação que nasce do próprio widget, com gráfico de 24 horas, semana, mês, ano e 5 anos.
  Escurece a tela inteira e cresce a partir de onde o widget está.
- Fontes oficiais, todas com gráfico: brapi (B3), Alpaca e Finnhub (EUA), AwesomeAPI e
  Frankfurter (moedas), com passo a passo das chaves no app e teste na hora. Nenhuma chave
  vem no app: cada pessoa cola a sua, que fica só no aparelho.

### Android TV
- Tela inicial própria: banners em grade ou carrossel, à esquerda, no centro ou justificados, em
  três tamanhos, com papéis de parede desenhados pelo Kiri.
- Entradas da TV (antena, HDMI, AV) como itens, com banners prontos de consoles e PC em cinco
  estilos e um editor de banner e nome.
- "Todos os apps", foco do controle que não fica preso, a engrenagem e a tecla Menu abrindo as
  configurações, e a tela "Tela da TV" com prévia ao vivo.
- Widgets Relógio e Mercado no alto, com mover, tamanho e tirar pelo controle.
- Papel de parede com uma imagem sua, da TV ou de um pendrive.

### Aparência
- Vidro Fumê, Cristal e Névoa, numa receita só para painéis, widgets, ícones e menus, com o
  desfoque do papel de parede feito pelo próprio Kiri (funciona onde o Android não desfoca) e o
  vidro vivo nos menus.
- Figtree em tudo, com tamanho e peso dos nomes dos apps ajustáveis.
- Papel de parede escolhido e enquadrado pelo Kiri.
- Ícone do próprio Kiri, "Fios de névoa", em seis cores, em Configurações › Aparência › Ícone do
  Kiri.
- Transições à escolha ao abrir um app, ao voltar para a tela inicial e ao abrir a gaveta.
- Configurações em blocos sobre o papel de parede desfocado. Seletores sem slider: ‹ › para
  nomes e − + para números, sempre no mesmo lugar.

### Backup
- Backup de tudo num arquivo `.kiri`, salvo pelo seletor do Android (o Google Drive incluído), e
  restauração por partes, com "Voltar ao que estava antes".
- As chaves do Mercado podem ir no backup, trancadas com uma senha.
- Widget que o Android esqueceu depois de formatar vira "Toque para colocar de novo".

### Desempenho
- Vidro, ícones e desfoque de 3 a 8 vezes mais rápidos, menos memória, cuidado com TVs de pouca
  memória e tela inicial e gaveta prontas ao voltar das configurações.
- Papel de parede nítido, na resolução da tela.

### Permissões
Cada uma precisa de justificativa na Play Store:
- `QUERY_ALL_PACKAGES`, para ver todos os apps e todos os widgets.
- Serviço de acessibilidade, só para bloquear a tela, desligado até a pessoa ligar.
- `MANAGE_EXTERNAL_STORAGE`, opcional, para ler o papel de parede e desfocá-lo.
- `READ_MEDIA_IMAGES`, para a imagem sua na TV.
- `REQUEST_DELETE_PACKAGES`, para desinstalar pelo menu.
- `INTERNET`, para os preços do Mercado.

### Ainda não visto em aparelho
A tela da TV, o backup, a grade nova, o ícone do Kiri, as páginas calmas e o bloqueio da tela só
foram testados na nuvem.

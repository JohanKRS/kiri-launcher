# Política de privacidade do Kiri Launcher

Atualizada em 26 de dezembro de 2026.

O Kiri Launcher (`io.github.johankrs.kiri`) é uma tela inicial de código aberto para Android.
Você pode usá-lo sem conta. O Kiri não tem anúncios, não faz análise de uso e não envia seus
dados a um servidor do Kiri.

## O que fica no aparelho

O Kiri guarda a disposição da tela inicial, os ajustes, os ícones escolhidos, a lista de ações e
moedas do widget Mercado e as chaves que você inserir para os serviços de cotações. A busca de
apps e configurações funciona no aparelho. Os termos da pesquisa ficam nele.

O backup automático do Android pode incluir dados do aplicativo, de acordo com as configurações
do aparelho e da sua conta. O Kiri não tem acesso a esse backup. No backup feito pelo próprio
Kiri, você escolhe o local de destino, que pode ser um serviço de armazenamento em nuvem.
As chaves dos serviços de cotações só entram nesse arquivo se você escolher incluí-las com senha.

## Permissões e finalidades

- **Apps instalados** — o Kiri consulta os apps para exibi-los na gaveta e na tela inicial e
  encontrar widgets e pacotes de ícones. Seu backup pode conter os identificadores dos apps que
  você organizou.
- **Internet** — o widget Mercado busca preços nos serviços que você escolheu (brapi.dev,
  Alpaca, Finnhub, AwesomeAPI e Frankfurter). Os pedidos incluem o código da ação ou moeda e,
  quando o serviço exige, a sua chave. Cada serviço tem sua própria política de privacidade.
- **Acesso a todos os arquivos** — é opcional. Serve para ler a imagem do papel de parede do
  Android, desfocar uma cópia atrás do vidro e localizar backups do Kiri salvos no aparelho.
- **Fotos na TV** — o acesso é opcional. Permite escolher imagens do aparelho e de pendrives
  para o fundo da tela inicial. Quando o Android permite compartilhar só algumas fotos, o
  Kiri mostra as que você autorizou. Use “Alterar seleção” para rever esse acesso. Ao adicionar
  uma foto ao álbum, o Kiri guarda uma cópia ajustada ao tamanho da tela. Para remover a cópia,
  exclua a foto do álbum no Kiri.
- **Papel de parede** — permite aplicar a imagem que você escolher.
- **Barra de notificações e desinstalação** — o Kiri pode abrir a barra ou pedir ao Android
  para desinstalar um app quando você solicitar.

A versão do Google Play dispensa as permissões de acesso a todos os arquivos, à lista completa
dos apps e à biblioteca de fotos. Nela o vidro pode desfocar um papel de parede escolhido no
próprio Kiri.

## Transferência pela rede local

Na TV, a opção “Mandar do celular” mostra um código para abrir uma página na rede local. Conforme
a tela escolhida, você pode enviar fotos ou um vídeo para usar como papel de parede. O arquivo vai
do celular para a TV pela rede da casa. O Kiri encerra a página de transferência quando você sai
dessa tela. Use uma rede de confiança e compartilhe o código apenas com quem vai enviar os
arquivos.

## Serviço de acessibilidade

O serviço de acessibilidade é opcional. No celular e no tablet, ele permite que um gesto bloqueie
a tela. Para esse uso, o Kiri não solicita eventos de janela.

Em TVs nas quais o botão Home abre a tela de fábrica, você pode escolher abrir o Kiri em seu
lugar. Se ativar essa opção e autorizar o serviço no Android, o Kiri recebe avisos de mudança de
janela apenas do aplicativo que fornece a tela inicial de fábrica. O serviço confere o nome do
pacote e a classe da janela para reconhecer a tela inicial e abrir o Kiri.

O Kiri explica cada uso antes de pedir sua autorização. O serviço não tem permissão para ler o
conteúdo das janelas. Você pode desativá-lo nos ajustes de Acessibilidade do Android. Na TV,
também pode desligar a substituição do botão Home nas configurações do Kiri.

## Outros apps

Um app instalado à parte pode oferecer cotações ao widget Mercado. O Kiri só pergunta a ele o preço
do que está na lista, e só depois que a pessoa escolhe esse app como fonte.

## Contato

Para dúvidas ou pedidos, [abra uma issue](https://github.com/JohanKRS/kiri-launcher/issues).
As mensagens são públicas. Não inclua chaves, arquivos de backup nem dados pessoais.

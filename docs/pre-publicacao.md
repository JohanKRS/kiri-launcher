# Antes de publicar no Google Play

Confira a versão de teste interno em um celular e em uma TV. Registre a versão do Android, o modelo
e o resultado de cada etapa. Use contas e arquivos de teste.

## Serviço de acessibilidade

- [ ] Abra o app sem configurar o serviço. Confira que a navegação continua funcionando.
- [ ] Em um celular, atribua o bloqueio a um gesto. Recuse a autorização e confirme que a tela
      continua acessível. Aceite, ative o serviço no Android e teste o gesto. Troque a ação para
      conferir o desligamento. O serviço de bloqueio não solicita eventos de janela.
- [ ] Na TV, abra **Botão Home**. Teste recusa, ativação e desativação, inclusive com o serviço
      desligado no Android. Teste uma troca de launcher. Só a tela inicial selecionada deve levar
      ao Kiri. Confira que outros apps e a tela de configurações da TV continuam acessíveis.
- [ ] Confira o aviso do Android e as explicações do Kiri em português e inglês. Grave os dois
      fluxos, incluindo a escolha de não autorizar e como desativar cada função.
- [ ] Revise a declaração de acessibilidade no Play Console. Inclua os dois usos opcionais, o
      filtro por pacote e classe da tela inicial na TV e a impossibilidade de ler o conteúdo
      das janelas. Confira as evidências e o formulário de segurança de dados antes do envio.

## Transferência e documentação

- [ ] Na mesma rede de confiança, envie uma foto, várias fotos e um vídeo em suas respectivas telas.
      Saia de cada tela e confirme que o endereço antigo parou de responder.
- [ ] Confira a [política](privacidade.md), sua data e o link publicado. Compare as descrições
      [em português](../fastlane/metadata/android/pt-BR/full_description.txt) e
      [em inglês](../fastlane/metadata/android/en-US/full_description.txt) com a ficha do Console.
- [ ] Verifique a assinatura, o número da versão, as notas e as permissões do pacote Play.
      Repita o [roteiro de TV](../scripts/tv/README.md) em aparelho de entrada antes de divulgar
      números de desempenho.

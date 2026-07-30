# Menssagem Automatica

MVP Android para rotina assistida de envio em grupos do WhatsApp com:

- rotina fixa de segunda a sabado
- notificacao para confirmacao do gerente
- grupos previamente cadastrados
- historico local das execucoes
- abertura segura do WhatsApp ou WhatsApp Business

## O que este app faz

No horario agendado, o app cria uma execucao pendente e mostra uma notificacao.
Depois da confirmacao do gerente, ele:

- copia a mensagem
- abre o WhatsApp escolhido
- mostra os grupos cadastrados para acompanhamento
- registra quais grupos ja foram concluídos

## Limite importante

Este MVP **nao envia mensagens sozinho por dentro do WhatsApp** e **nao automatiza clique em grupo**.
Ele foi desenhado para o fluxo assistido que combinamos: confirmar, abrir o WhatsApp e acompanhar o envio.

## Estrutura principal

- `app/src/main/java/br/com/menssagemautomatica/MainActivity.kt`
  Contem modelos, repositorio local, agendador, receivers, notificacoes e telas Compose.
- `app/src/main/AndroidManifest.xml`
  Declara permissoes, activity principal e receivers.
- `app/build.gradle.kts`
  Configura o modulo Android com Jetpack Compose.

## Como abrir

1. Abra a pasta no Android Studio.
2. Aguarde o sync do Gradle.
3. Gere o `Gradle Wrapper` se o Studio pedir.
4. Rode em um aparelho Android com notificacoes habilitadas.

## Observacoes

- O projeto foi montado manualmente porque este ambiente nao tinha `Java`, `Gradle` nem `Android SDK` disponiveis para compilacao local.
- A rotina inicial vem seeded como exemplo:
  - segunda a sabado
  - 21:00
  - app de entrega: WhatsApp Business
  - grupos: Motoristas, Expedicao e Conferencia

## Proximos passos recomendados

- mover o repositorio para arquivos separados
- cadastrar grupos e rotinas pela interface
- solicitar permissoes de forma guiada
- melhorar o fluxo pos-confirmacao para reduzir toques do gerente

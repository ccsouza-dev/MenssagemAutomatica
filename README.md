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
- registra quais grupos ja foram concluidos

## Limite importante

Este MVP **nao envia mensagens sozinho por dentro do WhatsApp** e **nao automatiza clique em grupo**.
Ele foi desenhado para o fluxo assistido que combinamos: confirmar, abrir o WhatsApp e acompanhar o envio.

## Estrutura principal

- `app/src/main/java/br/com/menssagemautomatica/MainActivity.java`
  Tela principal com UI programatica (Views Java).
- `app/src/main/java/br/com/menssagemautomatica/RoutineRepository.java`
  Persistencia local em SharedPreferences (rotinas e execucoes).
- `app/src/main/java/br/com/menssagemautomatica/RoutineScheduler.java`
  Agendamento de alarmes com AlarmManager.
- `app/src/main/java/br/com/menssagemautomatica/Notifications.java`
  Notificacoes de confirmacao para o gerente.
- `app/src/main/java/br/com/menssagemautomatica/RoutineAlarmReceiver.java`
  Dispara execucao quando o alarme toca.
- `app/src/main/java/br/com/menssagemautomatica/BootCompletedReceiver.java`
  Reagenda alarmes apos reinicio do aparelho.
- `app/src/main/java/br/com/menssagemautomatica/UpdateInfo.java`
  Verificacao opcional de novas versoes via GitHub Releases.
- `app/src/main/AndroidManifest.xml`
  Declara permissoes, activity principal e receivers.
- `app/build.gradle`
  Configura o modulo Android (Java 17, minSdk 26).

## Como abrir

1. Abra a pasta no Android Studio.
2. Aguarde o sync do Gradle.
3. Gere o `Gradle Wrapper` se o Studio pedir.
4. Rode em um aparelho Android com notificacoes habilitadas.

## Observacoes

- O projeto usa **Java** com UI programatica (sem Jetpack Compose).
- A verificacao de atualizacao e **opcional**: sem internet o app abre normalmente.
- O app impede execucoes duplicadas da mesma rotina no mesmo dia.
- A rotina inicial vem seeded como exemplo:
  - segunda a sabado
  - 21:00
  - app de entrega: WhatsApp Business
  - grupos: Motoristas, Expedicao e Conferencia

## Proximos passos recomendados

- limitar tamanho do historico de execucoes
- cadastrar multiplas rotinas pela interface
- melhorar o fluxo pos-confirmacao para reduzir toques do gerente

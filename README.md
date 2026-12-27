# Mensagem Automática

App Android nativo que ajuda um gerente a enviar todos os dias, em horário fixo, a mesma mensagem para vários grupos do WhatsApp.
No horário agendado, o app lembra o gerente com uma notificação, pede a confirmação do envio, abre o WhatsApp com a mensagem pronta e mostra uma checklist dos grupos.
Cada execução fica registrada em um histórico local, com quais grupos já foram concluídos.

![Java](https://img.shields.io/badge/Java-17-ED8B00?logo=openjdk&logoColor=white)
![Android](https://img.shields.io/badge/Android-minSdk%2026%20%7C%20targetSdk%2035-3DDC84?logo=android&logoColor=white)
![Gradle](https://img.shields.io/badge/Gradle-8.7-02303A?logo=gradle&logoColor=white)

O APK de cada versão está disponível na página de [Releases](https://github.com/ccsouza-dev/MenssagemAutomatica/releases).

## Funcionalidades

- Rotina agendada em horário fixo, por padrão de segunda a sábado (dias, horário, mensagem e grupos editáveis na tela).
- Notificação de confirmação para o gerente no horário da rotina.
- Grupos do WhatsApp previamente cadastrados no app (um por linha), usados como checklist do envio.
- Abertura do WhatsApp ou do WhatsApp Business com a mensagem já preenchida; se o app escolhido não estiver instalado, o outro é usado.
- Botão para copiar a mensagem para a área de transferência.
- Marcação de cada grupo como enviado; a execução é concluída quando todos os grupos são marcados.
- Cancelamento de uma execução pendente.
- Histórico local das execuções concluídas e canceladas.
- Proteção contra execuções duplicadas da mesma rotina no mesmo dia.
- Botão "Testar agora" para criar uma execução imediata da rotina.
- Reagendamento automático dos alarmes após reinício do aparelho ou atualização do app.
- Verificação opcional de novas versões via GitHub Releases: sem internet, o app abre normalmente.

## Como funciona

1. **Agendamento**: o `RoutineScheduler` calcula o próximo dia e horário válidos da rotina e registra um alarme no `AlarmManager`.
2. **Notificação**: quando o alarme toca, o `RoutineAlarmReceiver` cria uma execução pendente, mostra a notificação de confirmação e já agenda a próxima ocorrência.
3. **Confirmação do gerente**: ao tocar na notificação, o app abre com a execução destacada. O gerente pode confirmar ou cancelar o envio.
4. **Envio assistido**: ao confirmar, o app abre o WhatsApp escolhido com a mensagem pronta para o gerente selecionar os grupos. A mensagem também pode ser copiada, e a lista de grupos cadastrados aparece como checklist.
5. **Histórico**: o gerente marca cada grupo como enviado. Quando todos estão marcados, a execução vai para o histórico como concluída, com a data de agendamento, a data de conclusão e quantos grupos foram concluídos.

```text
Alarme (AlarmManager) -> Notificação -> Gerente confirma -> WhatsApp com mensagem pronta
                                                         -> Checklist de grupos -> Histórico
```

## Limite importante

Este app **não envia mensagens sozinho por dentro do WhatsApp** e **não automatiza clique em grupo**.
Ele foi desenhado para um fluxo assistido: confirmar, abrir o WhatsApp e acompanhar o envio.

## Decisões técnicas

- **Envio assistido, sem automação dentro do WhatsApp**: o app não simula cliques nem envia mensagens por conta própria, respeitando os termos de uso do WhatsApp. Ele usa apenas o link de compartilhamento (`whatsapp://send?text=...`) para abrir o app com a mensagem preenchida, e o gerente escolhe os grupos e envia.
- **Grupos cadastrados manualmente**: o WhatsApp não libera a lista de grupos para leitura por outro app, então os grupos são digitados no próprio app e usados como checklist.
- **UI programática com Views em Java**: a interface é montada em código, sem XML de layout e sem Jetpack Compose, mantendo o projeto leve e com poucas dependências (`androidx.core` e `androidx.activity`).
- **Persistência em SharedPreferences**: rotinas e execuções são serializadas em JSON e salvas localmente, sem banco de dados nem backend.
- **AlarmManager + BootCompletedReceiver**: os alarmes usam `setExactAndAllowWhileIdle` quando a permissão de alarme exato está liberada, com fallback para alarme inexato caso contrário. Como o Android apaga os alarmes ao reiniciar, o `BootCompletedReceiver` reagenda tudo no `BOOT_COMPLETED` e no `MY_PACKAGE_REPLACED`.
- **Proteção contra execução duplicada**: antes de criar uma execução, o repositório verifica se já existe uma execução pendente ou confirmada da mesma rotina no mesmo dia.
- **Atualização opcional e não bloqueante**: a consulta à API do GitHub Releases roda em uma thread separada, com timeout; se falhar ou não houver internet, o app segue normalmente. Quando há versão nova, um diálogo oferece o download do APK.
- **Permissões tratadas na tela**: no Android 13+ o app pede a permissão de notificação, e no Android 12+ indica quando a permissão de alarme exato não está liberada, com atalho para as configurações.

## Arquitetura / estrutura

- `app/src/main/java/br/com/menssagemautomatica/MainActivity.java`
  Tela principal com UI programática (Views Java).
- `app/src/main/java/br/com/menssagemautomatica/RoutineRepository.java`
  Persistência local em SharedPreferences (rotinas e execuções).
- `app/src/main/java/br/com/menssagemautomatica/RoutineScheduler.java`
  Agendamento de alarmes com AlarmManager.
- `app/src/main/java/br/com/menssagemautomatica/Notifications.java`
  Notificações de confirmação para o gerente.
- `app/src/main/java/br/com/menssagemautomatica/RoutineAlarmReceiver.java`
  Dispara a execução quando o alarme toca.
- `app/src/main/java/br/com/menssagemautomatica/BootCompletedReceiver.java`
  Reagenda alarmes após reinício do aparelho.
- `app/src/main/java/br/com/menssagemautomatica/UpdateInfo.java`
  Verificação opcional de novas versões via GitHub Releases.
- `app/src/main/AndroidManifest.xml`
  Declara permissões, activity principal e receivers.
- `app/build.gradle`
  Configura o módulo Android (Java 17, minSdk 26).

Classes de apoio: `Routine`, `RoutineExecution`, `GroupTarget`, `GroupExecution` (modelos), `ExecutionStatus` (pendente, confirmada, concluída, cancelada), `DeliveryApp` (WhatsApp ou WhatsApp Business), `AppUtils` e `AppConstants`.

## Como executar

Requisitos: Android Studio com JDK 17 ou superior e Android SDK 35 (compileSdk/targetSdk 35).

1. Abra a pasta no Android Studio.
2. Aguarde o sync do Gradle.
3. Gere o `Gradle Wrapper` se o Studio pedir.
4. Rode em um aparelho Android com notificações habilitadas.

### Rotina de exemplo

Na primeira execução, o app cria uma rotina de exemplo:

- segunda a sábado
- 21:00
- app de entrega: WhatsApp Business
- grupos: Motoristas, Expedicao e Conferencia

## Próximos passos

- limitar tamanho do histórico de execuções
- cadastrar múltiplas rotinas pela interface
- melhorar o fluxo pós-confirmação para reduzir toques do gerente

---

Desenvolvido por Christiano Collaço de Souza — [github.com/ccsouza-dev](https://github.com/ccsouza-dev)

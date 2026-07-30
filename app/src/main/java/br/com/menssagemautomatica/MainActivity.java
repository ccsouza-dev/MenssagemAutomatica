package br.com.menssagemautomatica;

import android.Manifest;
import android.app.AlarmManager;
import android.app.AlertDialog;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.ComponentActivity;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

public class MainActivity extends ComponentActivity {
    private static final String TAG = "MenssagemAutomatica";
    private static final String PREFS_NAME = "menssagem_automatica_prefs";
    private static final String KEY_ROUTINES = "routines";
    private static final String KEY_EXECUTIONS = "executions";
    private static final String ACTION_TRIGGER = "br.com.menssagemautomatica.TRIGGER";
    private static final String EXTRA_ROUTINE_ID = "routine_id";
    private static final String EXTRA_EXECUTION_ID = "execution_id";
    private static final String CHANNEL_ID = "routine_confirmations";

    private RoutineRepository repository;
    private LinearLayout contentLayout;
    private String highlightedExecutionId;
    private boolean uiReady;

    private final ActivityResultLauncher<String> notificationPermissionLauncher =
        registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
            toast(granted ? "Notificacoes liberadas." : "Notificacoes continuam bloqueadas.");
            refreshUi();
        });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        uiReady = false;
        setContentView(createLoadingView());
        checkMandatoryUpdate();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!uiReady) return;
        refreshUi();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (!uiReady) return;
        highlightedExecutionId = intent.getStringExtra(EXTRA_EXECUTION_ID);
        refreshUi();
    }

    private View createLoadingView() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setBackgroundColor(Color.parseColor("#0F172A"));
        root.setPadding(dp(20), dp(20), dp(20), dp(20));

        TextView title = new TextView(this);
        title.setText("Verificando atualizacao...");
        title.setTextSize(18f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(Color.parseColor("#FFFFFF"));
        root.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("Aguarde um instante.");
        subtitle.setTextSize(14f);
        subtitle.setTextColor(Color.parseColor("#E2E8F0"));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        );
        params.topMargin = dp(10);
        subtitle.setLayoutParams(params);
        root.addView(subtitle);

        return root;
    }

    private void initMainUi() {
        repository = RoutineRepository.from(this);
        highlightedExecutionId = getIntent().getStringExtra(EXTRA_EXECUTION_ID);
        RoutineScheduler.scheduleAll(getApplicationContext());
        setContentView(createContentView());
        uiReady = true;
        refreshUi();
    }

    private void checkMandatoryUpdate() {
        new Thread(() -> {
            try {
                UpdateInfo latest = UpdateInfo.fetchLatest();
                if (latest == null || latest.versionName == null) {
                    runOnUiThread(this::showUpdateCheckFailedDialog);
                    return;
                }

                String currentVersion = "0.0.0";
                try {
                    currentVersion = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
                } catch (Exception ignored) {
                }
                String current = currentVersion;
                String currentFinal = currentVersion;
                if (UpdateInfo.isVersionNewer(latest.versionName, current)) {
                    runOnUiThread(() -> showUpdateRequiredDialog(latest, currentFinal));
                    return;
                }

                runOnUiThread(this::initMainUi);
            } catch (Exception exception) {
                Log.w(TAG, "Update check failed", exception);
                runOnUiThread(this::showUpdateCheckFailedDialog);
            }
        }).start();
    }

    private void showUpdateRequiredDialog(UpdateInfo latest, String currentVersion) {
        String message = "Existe uma atualizacao obrigatoria disponivel.\n\n"
            + "Versao instalada: " + currentVersion + "\n"
            + "Versao nova: " + latest.versionName + "\n\n"
            + "Atualize para continuar usando.";

        AlertDialog dialog = new AlertDialog.Builder(this)
            .setTitle("Atualizacao obrigatoria")
            .setMessage(message)
            .setCancelable(false)
            .setPositiveButton("Baixar atualizacao", (d, which) -> {
                Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(latest.downloadUrl));
                startActivity(intent);
            })
            .setNegativeButton("Fechar app", (d, which) -> finishAffinity())
            .create();

        dialog.show();
    }

    private void showUpdateCheckFailedDialog() {
        String message = "Nao foi possivel verificar atualizacoes agora.\n\n"
            + "Conecte-se a internet e tente novamente.";

        AlertDialog dialog = new AlertDialog.Builder(this)
            .setTitle("Sem verificacao")
            .setMessage(message)
            .setCancelable(false)
            .setPositiveButton("Tentar novamente", (d, which) -> {
                d.dismiss();
                setContentView(createLoadingView());
                checkMandatoryUpdate();
            })
            .setNegativeButton("Fechar app", (d, which) -> finishAffinity())
            .create();

        dialog.show();
    }

    private View createContentView() {
        ScrollView scrollView = new ScrollView(this);
        scrollView.setBackgroundColor(Color.parseColor("#F2F5FB"));

        contentLayout = new LinearLayout(this);
        contentLayout.setOrientation(LinearLayout.VERTICAL);
        contentLayout.setPadding(dp(16), dp(16), dp(16), dp(32));

        scrollView.addView(contentLayout, new ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ));

        return scrollView;
    }

    private void refreshUi() {
        if (!uiReady || contentLayout == null) return;
        contentLayout.removeAllViews();
        addHeader();
        addPreparationSection();
        addRoutineSection();
        addExecutionSection();
        addHistorySection();
    }

    private void addHeader() {
        LinearLayout hero = heroCard();
        hero.addView(text("Menssagem Automatica", 28f, true, "#FFFFFF", 0));
        hero.addView(text(
            "Organize as rotinas, confirme o envio e acompanhe a checklist dos grupos em um fluxo mais direto.",
            15f,
            false,
            "#E0E7FF",
            8
        ));

        LinearLayout chips = chipRow();
        chips.addView(infoChip("Rotinas", String.valueOf(repository.getRoutines().size()), "#312E81", "#EEF2FF", "#C7D2FE"));
        chips.addView(infoChip("Pendentes", String.valueOf(repository.getPendingAndConfirmedExecutions(highlightedExecutionId).size()), "#14532D", "#ECFDF5", "#BBF7D0"));
        chips.addView(infoChip("Historico", String.valueOf(repository.getHistoryExecutions().size()), "#7C2D12", "#FFF7ED", "#FED7AA"));
        hero.addView(chips);
        contentLayout.addView(hero);
    }

    private void addPreparationSection() {
        LinearLayout card = card(false);
        card.addView(sectionTitle("Preparacao do aparelho"));
        card.addView(text(
            "Este app agenda as rotinas, notifica o gerente e organiza o envio para os grupos ja cadastrados.",
            14f,
            false,
            "#475569",
            8
        ));
        if (!AppUtils.canScheduleExactAlarms(this)) {
            card.addView(text(
                "Sem a permissao de alarme exato, o Android pode atrasar alguns minutos o disparo da notificacao.",
                14f,
                false,
                "#C2410C",
                8
            ));
        }

        LinearLayout actions = actionRow();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !canPostNotifications()) {
            actions.addView(actionButton("Liberar notificacoes", 0, () ->
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            ));
        }
        if (!AppUtils.canScheduleExactAlarms(this)) {
            actions.addView(actionButton("Permitir alarmes", 0, () ->
                AppUtils.openExactAlarmSettings(this)
            ));
        }
        actions.addView(actionButton("Reagendar", 0, () -> {
            RoutineScheduler.scheduleAll(this);
            toast("Alarmes reagendados.");
        }));
        card.addView(actions);
        contentLayout.addView(card);
    }

    private void addRoutineSection() {
        contentLayout.addView(sectionTitle("Rotinas"));
        for (Routine routine : repository.getRoutines()) {
            LinearLayout card = card(false);
            card.addView(text(routine.name, 18f, true, "#111827", 0));
            LinearLayout meta = chipRow();
            meta.addView(infoChip("Horario", AppUtils.twoDigits(routine.hour) + ":" + AppUtils.twoDigits(routine.minute), "#1D4ED8", "#EFF6FF", "#BFDBFE"));
            meta.addView(infoChip("App", routine.deliveryApp.label, "#065F46", "#ECFDF5", "#A7F3D0"));
            meta.addView(infoChip("Grupos", String.valueOf(routine.groups.size()), "#7C3AED", "#F5F3FF", "#DDD6FE"));
            card.addView(meta);
            card.addView(text("Mensagem: " + routine.message, 15f, false, "#111827", 8));
            card.addView(text("Horario: " + AppUtils.twoDigits(routine.hour) + ":" + AppUtils.twoDigits(routine.minute), 15f, false, "#111827", 6));
            card.addView(text("Dias: " + AppUtils.joinDays(routine.daysOfWeek), 15f, false, "#111827", 6));
            card.addView(text("App: " + routine.deliveryApp.label, 15f, false, "#111827", 6));
            card.addView(text("Grupos: " + AppUtils.joinGroupNames(routine.groups), 15f, false, "#111827", 6));
            card.addView(text(
                "Os grupos sao cadastrados manualmente aqui no app. O WhatsApp nao libera a lista de grupos para leitura por outro app.",
                14f,
                false,
                "#6B7280",
                8
            ));
            LinearLayout actions = actionRow();
            actions.addView(actionButton("Editar rotina", 0, () -> showRoutineEditor(routine)));
            actions.addView(actionButton("Editar grupos", 0, () -> showGroupsEditor(routine)));
            actions.addView(actionButton("Testar agora", 0, () -> createImmediateExecution(routine)));
            card.addView(actions);
            contentLayout.addView(card);
        }
    }

    private void addExecutionSection() {
        contentLayout.addView(sectionTitle("Execucoes"));
        List<RoutineExecution> executions = repository.getPendingAndConfirmedExecutions(highlightedExecutionId);
        if (executions.isEmpty()) {
            contentLayout.addView(emptyCard("Nenhuma execucao pendente agora."));
            return;
        }

        for (RoutineExecution execution : executions) {
            LinearLayout card = card(execution.id.equals(highlightedExecutionId));
            card.addView(text(execution.routineName, 18f, true, "#111827", 0));
            card.addView(statusBadge(execution.status));
            LinearLayout meta = chipRow();
            meta.addView(infoChip("App", execution.deliveryApp.label, "#065F46", "#ECFDF5", "#A7F3D0"));
            meta.addView(infoChip("Grupos", String.valueOf(execution.groups.size()), "#7C3AED", "#F5F3FF", "#DDD6FE"));
            card.addView(meta);
            card.addView(text(execution.message, 15f, false, "#111827", 8));
            card.addView(text("Agendado para: " + AppUtils.formatDateTime(execution.scheduledAtMillis), 15f, false, "#111827", 8));
            if (execution.confirmedAtMillis != null) {
                card.addView(text("Confirmado em: " + AppUtils.formatDateTime(execution.confirmedAtMillis), 15f, false, "#111827", 6));
            }

            LinearLayout actions = actionRow();
            if (execution.status == ExecutionStatus.PENDING) {
                actions.addView(actionButton("Confirmar", 0, () -> {
                    repository.confirmExecution(execution.id);
                    toast("Rotina confirmada.");
                    refreshUi();
                }));
                actions.addView(actionButton("Cancelar", 0, () ->
                    new AlertDialog.Builder(this)
                        .setTitle("Cancelar envio")
                        .setMessage("Essa execucao vai sair do fluxo do dia e permanecer apenas no historico.")
                        .setPositiveButton("Cancelar rotina", (dialog, which) -> {
                            repository.cancelExecution(execution.id);
                            toast("Rotina cancelada.");
                            refreshUi();
                        })
                        .setNegativeButton("Voltar", null)
                        .show()
                ));
            } else {
                actions.addView(actionButton("Copiar mensagem", 0, () -> {
                    ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                    clipboard.setPrimaryClip(ClipData.newPlainText("mensagem", execution.message));
                    toast("Mensagem copiada.");
                }));
                actions.addView(actionButton("Enviar no WhatsApp", 0, () ->
                    AppUtils.openWhatsAppWithMessage(this, execution.deliveryApp, execution.message)
                ));
            }
            card.addView(actions);

            card.addView(text("Grupos configurados", 15f, true, "#111827", 12));
            for (GroupExecution group : execution.groups) {
                card.addView(groupRow(execution, group));
            }
            contentLayout.addView(card);
        }
    }

    private void addHistorySection() {
        contentLayout.addView(sectionTitle("Historico"));
        List<RoutineExecution> executions = repository.getHistoryExecutions();
        if (executions.isEmpty()) {
            contentLayout.addView(emptyCard("Ainda nao ha historico salvo."));
            return;
        }

        for (RoutineExecution execution : executions) {
            LinearLayout card = card(false);
            card.addView(text(execution.routineName, 18f, true, "#111827", 0));
            card.addView(statusBadge(execution.status));
            LinearLayout meta = chipRow();
            meta.addView(infoChip("App", execution.deliveryApp.label, "#065F46", "#ECFDF5", "#A7F3D0"));
            meta.addView(infoChip("Grupos", String.valueOf(execution.groups.size()), "#7C3AED", "#F5F3FF", "#DDD6FE"));
            card.addView(meta);
            card.addView(text("Agendado para: " + AppUtils.formatDateTime(execution.scheduledAtMillis), 15f, false, "#111827", 8));
            if (execution.completedAtMillis != null) {
                card.addView(text("Concluido em: " + AppUtils.formatDateTime(execution.completedAtMillis), 15f, false, "#111827", 6));
            }
            int completedGroups = 0;
            for (GroupExecution group : execution.groups) {
                if (group.sentAtMillis != null) completedGroups++;
            }
            card.addView(text("Grupos concluidos: " + completedGroups + "/" + execution.groups.size(), 15f, false, "#111827", 6));
            contentLayout.addView(card);
        }
    }

    private LinearLayout groupRow(RoutineExecution execution, GroupExecution group) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setBackground(roundedBackground(group.sentAtMillis == null ? "#F8FAFC" : "#ECFDF5", group.sentAtMillis == null ? "#CBD5E1" : "#86EFAC", 18));
        row.setPadding(dp(12), dp(12), dp(12), dp(12));
        row.setLayoutParams(cardLayoutParams(10));
        applyElevation(row, 2f);
        row.addView(text(group.groupName, 15f, true, "#111827", 0));
        String status = group.sentAtMillis == null
            ? "Pendente"
            : "Marcado como enviado em " + AppUtils.formatDateTime(group.sentAtMillis);
        row.addView(text(status, 14f, false, "#4B5563", 4));

        if (group.sentAtMillis == null && execution.status == ExecutionStatus.CONFIRMED) {
            row.addView(actionButton("Marcar como enviado", 10, () -> {
                repository.markGroupSent(execution.id, group.groupId);
                toast("Grupo marcado como enviado.");
                refreshUi();
            }));
        }
        return row;
    }

    private TextView sectionTitle(String label) {
        return text(label, 22f, true, "#0F172A", 22);
    }

    private LinearLayout emptyCard(String message) {
        LinearLayout card = card(false);
        card.addView(text(message, 15f, false, "#111827", 0));
        return card;
    }

    private void showGroupsEditor(Routine routine) {
        ScrollView scrollView = new ScrollView(this);
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(8), dp(8), dp(8), dp(8));
        scrollView.addView(form);

        form.addView(text("Grupos do WhatsApp", 14f, true, "#111827", 0));
        form.addView(text(
            "Digite um grupo por linha, exatamente como voce quer visualizar na checklist do envio.",
            13f,
            false,
            "#6B7280",
            6
        ));
        EditText groupsInput = inputField(AppUtils.joinGroupNamesMultiline(routine.groups), true);
        form.addView(groupsInput);

        AlertDialog dialog = new AlertDialog.Builder(this)
            .setTitle("Editar grupos")
            .setView(scrollView)
            .setPositiveButton("Salvar", null)
            .setNegativeButton("Cancelar", null)
            .create();

        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            List<String> groupNames = AppUtils.readNonEmptyLines(groupsInput.getText().toString());
            if (groupNames.isEmpty()) {
                toast("Informe pelo menos um grupo.");
                return;
            }

            List<GroupTarget> groups = new ArrayList<>();
            for (int index = 0; index < groupNames.size(); index++) {
                String groupName = groupNames.get(index);
                groups.add(new GroupTarget(AppUtils.groupIdFromName(groupName, index), groupName));
            }

            Routine updatedRoutine = new Routine(
                routine.id,
                routine.name,
                routine.message,
                routine.hour,
                routine.minute,
                routine.daysOfWeek,
                routine.deliveryApp,
                groups,
                routine.enabled
            );

            repository.upsertRoutine(updatedRoutine);
            RoutineScheduler.scheduleAll(getApplicationContext());
            toast("Grupos atualizados e alarmes reagendados.");
            refreshUi();
            dialog.dismiss();
        }));

        dialog.show();
    }

    private void showRoutineEditor(Routine routine) {
        ScrollView scrollView = new ScrollView(this);
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(8), dp(8), dp(8), dp(8));
        scrollView.addView(form);

        form.addView(text("Nome da rotina", 14f, true, "#111827", 0));
        EditText nameInput = inputField(routine.name, false);
        form.addView(nameInput);

        form.addView(text("Horario", 14f, true, "#111827", 12));
        LinearLayout timeRow = actionRow();
        EditText hourInput = numericField(AppUtils.twoDigits(routine.hour), "Hora");
        EditText minuteInput = numericField(AppUtils.twoDigits(routine.minute), "Minuto");
        timeRow.addView(sizedInput(hourInput, 0.48f));
        timeRow.addView(sizedInput(minuteInput, 0.48f));
        form.addView(timeRow);

        form.addView(text("Mensagem", 14f, true, "#111827", 12));
        EditText messageInput = inputField(routine.message, true);
        form.addView(messageInput);

        form.addView(text("Grupos do WhatsApp", 14f, true, "#111827", 12));
        form.addView(text(
            "Digite um grupo por linha, exatamente como voce quer visualizar na checklist do envio.",
            13f,
            false,
            "#6B7280",
            6
        ));
        EditText groupsInput = inputField(AppUtils.joinGroupNamesMultiline(routine.groups), true);
        form.addView(groupsInput);

        form.addView(text("Aplicativo de envio", 14f, true, "#111827", 12));
        RadioGroup appGroup = new RadioGroup(this);
        appGroup.setOrientation(RadioGroup.VERTICAL);
        RadioButton whatsappOption = new RadioButton(this);
        whatsappOption.setText(DeliveryApp.WHATSAPP.label);
        whatsappOption.setId(View.generateViewId());
        RadioButton businessOption = new RadioButton(this);
        businessOption.setText(DeliveryApp.BUSINESS.label);
        businessOption.setId(View.generateViewId());
        appGroup.addView(whatsappOption);
        appGroup.addView(businessOption);
        appGroup.check(routine.deliveryApp == DeliveryApp.WHATSAPP ? whatsappOption.getId() : businessOption.getId());
        form.addView(appGroup);

        form.addView(text("Dias da rotina", 14f, true, "#111827", 12));
        CheckBox seg = dayCheckBox("Segunda", routine.daysOfWeek.contains(1));
        CheckBox ter = dayCheckBox("Terca", routine.daysOfWeek.contains(2));
        CheckBox qua = dayCheckBox("Quarta", routine.daysOfWeek.contains(3));
        CheckBox qui = dayCheckBox("Quinta", routine.daysOfWeek.contains(4));
        CheckBox sex = dayCheckBox("Sexta", routine.daysOfWeek.contains(5));
        CheckBox sab = dayCheckBox("Sabado", routine.daysOfWeek.contains(6));
        CheckBox dom = dayCheckBox("Domingo", routine.daysOfWeek.contains(7));
        form.addView(seg);
        form.addView(ter);
        form.addView(qua);
        form.addView(qui);
        form.addView(sex);
        form.addView(sab);
        form.addView(dom);

        CheckBox enabledCheck = dayCheckBox("Rotina ativa", routine.enabled);
        enabledCheck.setText("Rotina ativa");
        form.addView(enabledCheck);

        AlertDialog dialog = new AlertDialog.Builder(this)
            .setTitle("Editar rotina")
            .setView(scrollView)
            .setPositiveButton("Salvar", null)
            .setNegativeButton("Cancelar", null)
            .create();

        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String name = nameInput.getText().toString().trim();
            String message = messageInput.getText().toString().trim();
            int hour = AppUtils.parseInt(hourInput.getText().toString().trim(), -1);
            int minute = AppUtils.parseInt(minuteInput.getText().toString().trim(), -1);
            List<String> groupNames = AppUtils.readNonEmptyLines(groupsInput.getText().toString());
            Set<Integer> days = new HashSet<>();
            if (seg.isChecked()) days.add(1);
            if (ter.isChecked()) days.add(2);
            if (qua.isChecked()) days.add(3);
            if (qui.isChecked()) days.add(4);
            if (sex.isChecked()) days.add(5);
            if (sab.isChecked()) days.add(6);
            if (dom.isChecked()) days.add(7);

            if (name.isEmpty()) {
                toast("Preencha o nome da rotina.");
                return;
            }
            if (hour < 0 || hour > 23 || minute < 0 || minute > 59) {
                toast("Informe um horario valido.");
                return;
            }
            if (message.isEmpty()) {
                toast("Digite a mensagem da rotina.");
                return;
            }
            if (groupNames.isEmpty()) {
                toast("Informe pelo menos um grupo.");
                return;
            }
            if (days.isEmpty()) {
                toast("Selecione ao menos um dia da semana.");
                return;
            }

            List<GroupTarget> groups = new ArrayList<>();
            for (int index = 0; index < groupNames.size(); index++) {
                String groupName = groupNames.get(index);
                groups.add(new GroupTarget(AppUtils.groupIdFromName(groupName, index), groupName));
            }

            DeliveryApp selectedApp = appGroup.getCheckedRadioButtonId() == whatsappOption.getId()
                ? DeliveryApp.WHATSAPP
                : DeliveryApp.BUSINESS;

            Routine updatedRoutine = new Routine(
                routine.id,
                name,
                message,
                hour,
                minute,
                days,
                selectedApp,
                groups,
                enabledCheck.isChecked()
            );

            repository.upsertRoutine(updatedRoutine);
            RoutineScheduler.scheduleAll(getApplicationContext());
            toast("Rotina salva e reagendada.");
            refreshUi();
            dialog.dismiss();
        }));

        dialog.show();
    }

    private void createImmediateExecution(Routine routine) {
        RoutineExecution execution = repository.createPendingExecution(routine.id, System.currentTimeMillis());
        if (execution == null) {
            toast("Nao foi possivel criar a execucao.");
            return;
        }
        Notifications.showConfirmationNotification(this, routine, execution);
        highlightedExecutionId = execution.id;
        toast("Execucao de teste criada.");
        refreshUi();
    }

    private TextView statusBadge(ExecutionStatus status) {
        String label;
        String backgroundColor;
        switch (status) {
            case PENDING:
                label = "Pendente";
                backgroundColor = "#FEF3C7";
                break;
            case CONFIRMED:
                label = "Confirmado";
                backgroundColor = "#D1FAE5";
                break;
            case COMPLETED:
                label = "Concluido";
                backgroundColor = "#DBEAFE";
                break;
            default:
                label = "Cancelado";
                backgroundColor = "#FEE2E2";
                break;
        }

        TextView view = new TextView(this);
        view.setText(label);
        view.setTextColor(Color.parseColor("#1F2937"));
        view.setTextSize(13f);
        view.setTypeface(Typeface.DEFAULT_BOLD);
        view.setBackground(roundedBackground(backgroundColor, backgroundColor));
        view.setPadding(dp(10), dp(6), dp(10), dp(6));
        view.setLayoutParams(new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ));
        ((LinearLayout.LayoutParams) view.getLayoutParams()).topMargin = dp(10);
        return view;
    }

    private LinearLayout actionRow() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.START);
        row.setLayoutParams(cardLayoutParams(12));
        return row;
    }

    private Button actionButton(String label, int topMarginDp, Runnable onClick) {
        Button button = new Button(this);
        button.setText(label);
        button.setAllCaps(false);
        button.setTextColor(Color.parseColor("#FFFFFF"));
        button.setBackground(roundedBackground("#111827", "#111827", 16));
        button.setPadding(dp(18), dp(12), dp(18), dp(12));
        applyElevation(button, 2f);
        button.setOnClickListener(v -> onClick.run());
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        );
        params.rightMargin = dp(10);
        if (topMarginDp > 0) {
            params.topMargin = dp(topMarginDp);
        }
        button.setLayoutParams(params);
        return button;
    }

    private EditText inputField(String value, boolean multiline) {
        EditText input = new EditText(this);
        input.setText(value);
        input.setTextColor(Color.parseColor("#111827"));
        input.setHintTextColor(Color.parseColor("#9CA3AF"));
        input.setBackground(roundedBackground("#FFFFFF", "#CBD5E1", 16));
        input.setPadding(dp(12), dp(10), dp(12), dp(10));
        input.setLayoutParams(cardLayoutParams(8));
        if (multiline) {
            input.setMinLines(4);
            input.setGravity(Gravity.TOP | Gravity.START);
        } else {
            input.setSingleLine(true);
        }
        return input;
    }

    private EditText numericField(String value, String hint) {
        EditText input = inputField(value, false);
        input.setHint(hint);
        input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        return input;
    }

    private LinearLayout sizedInput(EditText input, float weight) {
        LinearLayout wrapper = new LinearLayout(this);
        wrapper.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, weight);
        params.rightMargin = dp(10);
        wrapper.setLayoutParams(params);
        input.setLayoutParams(new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ));
        wrapper.addView(input);
        return wrapper;
    }

    private CheckBox dayCheckBox(String label, boolean checked) {
        CheckBox box = new CheckBox(this);
        box.setText(label);
        box.setChecked(checked);
        box.setTextColor(Color.parseColor("#111827"));
        return box;
    }

    private LinearLayout card(boolean highlighted) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(roundedBackground(
            highlighted ? "#FFF7ED" : "#FFFFFF",
            highlighted ? "#FB923C" : "#E2E8F0",
            24
        ));
        card.setPadding(dp(16), dp(16), dp(16), dp(16));
        card.setLayoutParams(cardLayoutParams(12));
        applyElevation(card, highlighted ? 6f : 3f);
        return card;
    }

    private GradientDrawable roundedBackground(String fillColor, String strokeColor) {
        return roundedBackground(fillColor, strokeColor, 16);
    }

    private GradientDrawable roundedBackground(String fillColor, String strokeColor, int radiusDp) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setShape(GradientDrawable.RECTANGLE);
        drawable.setCornerRadius(dp(radiusDp));
        drawable.setColor(Color.parseColor(fillColor));
        drawable.setStroke(dp(1), Color.parseColor(strokeColor));
        return drawable;
    }

    private TextView text(String value, float sizeSp, boolean bold, String color, int topMarginDp) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(sizeSp);
        view.setTypeface(bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        view.setTextColor(Color.parseColor(color));
        view.setLayoutParams(new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ));
        if (topMarginDp > 0) {
            ((LinearLayout.LayoutParams) view.getLayoutParams()).topMargin = dp(topMarginDp);
        }
        return view;
    }

    private LinearLayout.LayoutParams cardLayoutParams(int topMarginDp) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        );
        if (topMarginDp > 0) {
            params.topMargin = dp(topMarginDp);
        }
        return params;
    }

    private LinearLayout heroCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable background = new GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            new int[] { Color.parseColor("#0F172A"), Color.parseColor("#1D4ED8") }
        );
        background.setCornerRadius(dp(28));
        card.setBackground(background);
        card.setPadding(dp(18), dp(18), dp(18), dp(18));
        card.setLayoutParams(cardLayoutParams(0));
        applyElevation(card, 8f);
        return card;
    }

    private LinearLayout chipRow() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.START);
        row.setLayoutParams(cardLayoutParams(12));
        return row;
    }

    private LinearLayout infoChip(String title, String value, String textColor, String fillColor, String strokeColor) {
        LinearLayout chip = new LinearLayout(this);
        chip.setOrientation(LinearLayout.VERTICAL);
        chip.setBackground(roundedBackground(fillColor, strokeColor, 18));
        chip.setPadding(dp(12), dp(8), dp(12), dp(8));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        );
        params.rightMargin = dp(10);
        chip.setLayoutParams(params);
        chip.addView(text(title, 11f, false, "#64748B", 0));
        chip.addView(text(value, 13f, true, textColor, 2));
        return chip;
    }

    private void applyElevation(View view, float elevationDp) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            view.setElevation(dp((int) elevationDp));
        }
    }

    private boolean canPostNotifications() {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
            || ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density);
    }

    enum DeliveryApp {
        WHATSAPP("WhatsApp", "com.whatsapp"),
        BUSINESS("WhatsApp Business", "com.whatsapp.w4b");

        final String label;
        final String packageName;

        DeliveryApp(String label, String packageName) {
            this.label = label;
            this.packageName = packageName;
        }
    }

    enum ExecutionStatus {
        PENDING,
        CONFIRMED,
        COMPLETED,
        CANCELED
    }

    static class GroupTarget {
        final String id;
        final String name;

        GroupTarget(String id, String name) {
            this.id = id;
            this.name = name;
        }
    }

    static class Routine {
        final String id;
        final String name;
        final String message;
        final int hour;
        final int minute;
        final Set<Integer> daysOfWeek;
        final DeliveryApp deliveryApp;
        final List<GroupTarget> groups;
        final boolean enabled;

        Routine(String id, String name, String message, int hour, int minute, Set<Integer> daysOfWeek,
                DeliveryApp deliveryApp, List<GroupTarget> groups, boolean enabled) {
            this.id = id;
            this.name = name;
            this.message = message;
            this.hour = hour;
            this.minute = minute;
            this.daysOfWeek = daysOfWeek;
            this.deliveryApp = deliveryApp;
            this.groups = groups;
            this.enabled = enabled;
        }
    }

    static class GroupExecution {
        final String groupId;
        final String groupName;
        final Long sentAtMillis;

        GroupExecution(String groupId, String groupName, Long sentAtMillis) {
            this.groupId = groupId;
            this.groupName = groupName;
            this.sentAtMillis = sentAtMillis;
        }
    }

    static class RoutineExecution {
        final String id;
        final String routineId;
        final String routineName;
        final String message;
        final DeliveryApp deliveryApp;
        final long scheduledAtMillis;
        final ExecutionStatus status;
        final Long confirmedAtMillis;
        final Long completedAtMillis;
        final List<GroupExecution> groups;

        RoutineExecution(String id, String routineId, String routineName, String message,
                         DeliveryApp deliveryApp, long scheduledAtMillis, ExecutionStatus status,
                         Long confirmedAtMillis, Long completedAtMillis, List<GroupExecution> groups) {
            this.id = id;
            this.routineId = routineId;
            this.routineName = routineName;
            this.message = message;
            this.deliveryApp = deliveryApp;
            this.scheduledAtMillis = scheduledAtMillis;
            this.status = status;
            this.confirmedAtMillis = confirmedAtMillis;
            this.completedAtMillis = completedAtMillis;
            this.groups = groups;
        }
    }

    static class RoutineRepository {
        private static volatile RoutineRepository instance;

        private final SharedPreferences prefs;

        private RoutineRepository(Context context) {
            prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
            if (loadRoutines().isEmpty()) {
                saveRoutines(seedRoutines());
            }
        }

        static RoutineRepository from(Context context) {
            if (instance == null) {
                synchronized (RoutineRepository.class) {
                    if (instance == null) {
                        instance = new RoutineRepository(context.getApplicationContext());
                    }
                }
            }
            return instance;
        }

        List<Routine> getRoutines() {
            return loadRoutines();
        }

        void upsertRoutine(Routine routine) {
            List<Routine> routines = loadRoutines();
            boolean replaced = false;
            for (int index = 0; index < routines.size(); index++) {
                if (routines.get(index).id.equals(routine.id)) {
                    routines.set(index, routine);
                    replaced = true;
                    break;
                }
            }
            if (!replaced) {
                routines.add(routine);
            }
            saveRoutines(routines);
        }

        Routine routineById(String routineId) {
            for (Routine routine : loadRoutines()) {
                if (routine.id.equals(routineId)) return routine;
            }
            return null;
        }

        RoutineExecution createPendingExecution(String routineId, long nowMillis) {
            Routine routine = routineById(routineId);
            if (routine == null) return null;

            List<GroupExecution> groups = new ArrayList<>();
            for (GroupTarget group : routine.groups) {
                groups.add(new GroupExecution(group.id, group.name, null));
            }

            RoutineExecution execution = new RoutineExecution(
                UUID.randomUUID().toString(),
                routine.id,
                routine.name,
                routine.message,
                routine.deliveryApp,
                nowMillis,
                ExecutionStatus.PENDING,
                null,
                null,
                groups
            );

            List<RoutineExecution> updated = new ArrayList<>();
            updated.add(execution);
            updated.addAll(loadExecutions());
            saveExecutions(updated);
            return execution;
        }

        void confirmExecution(String executionId) {
            updateExecution(executionId, execution -> new RoutineExecution(
                execution.id,
                execution.routineId,
                execution.routineName,
                execution.message,
                execution.deliveryApp,
                execution.scheduledAtMillis,
                ExecutionStatus.CONFIRMED,
                System.currentTimeMillis(),
                execution.completedAtMillis,
                execution.groups
            ));
        }

        void cancelExecution(String executionId) {
            updateExecution(executionId, execution -> new RoutineExecution(
                execution.id,
                execution.routineId,
                execution.routineName,
                execution.message,
                execution.deliveryApp,
                execution.scheduledAtMillis,
                ExecutionStatus.CANCELED,
                execution.confirmedAtMillis,
                execution.completedAtMillis,
                execution.groups
            ));
        }

        void markGroupSent(String executionId, String groupId) {
            updateExecution(executionId, execution -> {
                List<GroupExecution> updatedGroups = new ArrayList<>();
                boolean completed = true;
                for (GroupExecution group : execution.groups) {
                    GroupExecution updated = group;
                    if (group.groupId.equals(groupId) && group.sentAtMillis == null) {
                        updated = new GroupExecution(group.groupId, group.groupName, System.currentTimeMillis());
                    }
                    if (updated.sentAtMillis == null) completed = false;
                    updatedGroups.add(updated);
                }
                Long completedAt = completed ? System.currentTimeMillis() : execution.completedAtMillis;
                return new RoutineExecution(
                    execution.id,
                    execution.routineId,
                    execution.routineName,
                    execution.message,
                    execution.deliveryApp,
                    execution.scheduledAtMillis,
                    completed ? ExecutionStatus.COMPLETED : ExecutionStatus.CONFIRMED,
                    execution.confirmedAtMillis,
                    completedAt,
                    updatedGroups
                );
            });
        }

        List<RoutineExecution> getPendingAndConfirmedExecutions(String highlightedId) {
            List<RoutineExecution> result = new ArrayList<>();
            for (RoutineExecution execution : loadExecutions()) {
                if (execution.status == ExecutionStatus.PENDING || execution.status == ExecutionStatus.CONFIRMED) {
                    result.add(execution);
                }
            }
            result.sort((a, b) -> {
                if (highlightedId != null) {
                    if (a.id.equals(highlightedId) && !b.id.equals(highlightedId)) return -1;
                    if (!a.id.equals(highlightedId) && b.id.equals(highlightedId)) return 1;
                }
                return Long.compare(b.scheduledAtMillis, a.scheduledAtMillis);
            });
            return result;
        }

        List<RoutineExecution> getHistoryExecutions() {
            List<RoutineExecution> result = new ArrayList<>();
            for (RoutineExecution execution : loadExecutions()) {
                if (execution.status == ExecutionStatus.COMPLETED || execution.status == ExecutionStatus.CANCELED) {
                    result.add(execution);
                }
            }
            return result;
        }

        private interface ExecutionTransformer {
            RoutineExecution transform(RoutineExecution execution);
        }

        private void updateExecution(String executionId, ExecutionTransformer transformer) {
            List<RoutineExecution> updated = new ArrayList<>();
            for (RoutineExecution execution : loadExecutions()) {
                if (execution.id.equals(executionId)) {
                    updated.add(transformer.transform(execution));
                } else {
                    updated.add(execution);
                }
            }
            saveExecutions(updated);
        }

        private List<Routine> loadRoutines() {
            List<Routine> routines = new ArrayList<>();
            String json = prefs.getString(KEY_ROUTINES, null);
            if (json == null) return routines;

            try {
                JSONArray array = new JSONArray(json);
                for (int i = 0; i < array.length(); i++) {
                    JSONObject item = array.getJSONObject(i);
                    routines.add(new Routine(
                        item.getString("id"),
                        item.getString("name"),
                        item.getString("message"),
                        item.getInt("hour"),
                        item.getInt("minute"),
                        AppUtils.readIntSet(item.getJSONArray("days")),
                        DeliveryApp.valueOf(item.getString("deliveryApp")),
                        readGroups(item.getJSONArray("groups")),
                        item.optBoolean("enabled", true)
                    ));
                }
                return routines;
            } catch (JSONException e) {
                throw new RuntimeException(e);
            }
        }

        private List<RoutineExecution> loadExecutions() {
            List<RoutineExecution> executions = new ArrayList<>();
            String json = prefs.getString(KEY_EXECUTIONS, null);
            if (json == null) return executions;

            try {
                JSONArray array = new JSONArray(json);
                for (int i = 0; i < array.length(); i++) {
                    JSONObject item = array.getJSONObject(i);
                    executions.add(new RoutineExecution(
                        item.getString("id"),
                        item.getString("routineId"),
                        item.getString("routineName"),
                        item.getString("message"),
                        DeliveryApp.valueOf(item.getString("deliveryApp")),
                        item.getLong("scheduledAtMillis"),
                        ExecutionStatus.valueOf(item.getString("status")),
                        AppUtils.optLongOrNull(item, "confirmedAtMillis"),
                        AppUtils.optLongOrNull(item, "completedAtMillis"),
                        readExecutionGroups(item.getJSONArray("groups"))
                    ));
                }
                return executions;
            } catch (JSONException e) {
                throw new RuntimeException(e);
            }
        }

        private void saveRoutines(List<Routine> routines) {
            JSONArray array = new JSONArray();
            try {
                for (Routine routine : routines) {
                    JSONObject item = new JSONObject();
                    item.put("id", routine.id);
                    item.put("name", routine.name);
                    item.put("message", routine.message);
                    item.put("hour", routine.hour);
                    item.put("minute", routine.minute);
                    item.put("days", new JSONArray(routine.daysOfWeek));
                    item.put("deliveryApp", routine.deliveryApp.name());
                    item.put("enabled", routine.enabled);

                    JSONArray groups = new JSONArray();
                    for (GroupTarget group : routine.groups) {
                        groups.put(new JSONObject().put("id", group.id).put("name", group.name));
                    }
                    item.put("groups", groups);
                    array.put(item);
                }
            } catch (JSONException e) {
                throw new RuntimeException(e);
            }
            prefs.edit().putString(KEY_ROUTINES, array.toString()).apply();
        }

        private void saveExecutions(List<RoutineExecution> executions) {
            JSONArray array = new JSONArray();
            try {
                for (RoutineExecution execution : executions) {
                    JSONObject item = new JSONObject();
                    item.put("id", execution.id);
                    item.put("routineId", execution.routineId);
                    item.put("routineName", execution.routineName);
                    item.put("message", execution.message);
                    item.put("deliveryApp", execution.deliveryApp.name());
                    item.put("scheduledAtMillis", execution.scheduledAtMillis);
                    item.put("status", execution.status.name());
                    item.put("confirmedAtMillis", execution.confirmedAtMillis);
                    item.put("completedAtMillis", execution.completedAtMillis);

                    JSONArray groups = new JSONArray();
                    for (GroupExecution group : execution.groups) {
                        JSONObject groupItem = new JSONObject();
                        groupItem.put("groupId", group.groupId);
                        groupItem.put("groupName", group.groupName);
                        groupItem.put("sentAtMillis", group.sentAtMillis);
                        groups.put(groupItem);
                    }
                    item.put("groups", groups);
                    array.put(item);
                }
            } catch (JSONException e) {
                throw new RuntimeException(e);
            }
            prefs.edit().putString(KEY_EXECUTIONS, array.toString()).apply();
        }

        private List<Routine> seedRoutines() {
            List<GroupTarget> groups = new ArrayList<>();
            groups.add(new GroupTarget("grupo_motoristas", "Motoristas"));
            groups.add(new GroupTarget("grupo_expedicao", "Expedicao"));
            groups.add(new GroupTarget("grupo_conferencia", "Conferencia"));

            Set<Integer> days = new HashSet<>();
            days.add(1);
            days.add(2);
            days.add(3);
            days.add(4);
            days.add(5);
            days.add(6);

            List<Routine> routines = new ArrayList<>();
            routines.add(new Routine(
                "rotina_21h",
                "Aviso noturno",
                "Boa noite. Segue o aviso operacional de hoje. Favor confirmar leitura no grupo.",
                21,
                0,
                days,
                DeliveryApp.BUSINESS,
                groups,
                true
            ));
            return routines;
        }

        private List<GroupTarget> readGroups(JSONArray array) throws JSONException {
            List<GroupTarget> groups = new ArrayList<>();
            for (int i = 0; i < array.length(); i++) {
                JSONObject item = array.getJSONObject(i);
                groups.add(new GroupTarget(item.getString("id"), item.getString("name")));
            }
            return groups;
        }

        private List<GroupExecution> readExecutionGroups(JSONArray array) throws JSONException {
            List<GroupExecution> groups = new ArrayList<>();
            for (int i = 0; i < array.length(); i++) {
                JSONObject item = array.getJSONObject(i);
                groups.add(new GroupExecution(
                    item.getString("groupId"),
                    item.getString("groupName"),
                    AppUtils.optLongOrNull(item, "sentAtMillis")
                ));
            }
            return groups;
        }
    }

    static class RoutineScheduler {
        static void scheduleAll(Context context) {
            RoutineRepository repository = RoutineRepository.from(context);
            for (Routine routine : repository.getRoutines()) {
                cancelRoutine(context, routine);
                if (routine.enabled) {
                    scheduleRoutine(context, routine, System.currentTimeMillis());
                }
            }
        }

        static void scheduleRoutine(Context context, Routine routine, long fromTimeMillis) {
            long nextTrigger = computeNextTrigger(routine, fromTimeMillis);
            AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
            Intent intent = new Intent(context, RoutineAlarmReceiver.class);
            intent.setAction(ACTION_TRIGGER);
            intent.putExtra(EXTRA_ROUTINE_ID, routine.id);
            PendingIntent pendingIntent = PendingIntent.getBroadcast(
                context,
                routine.id.hashCode(),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
            );

            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !AppUtils.canScheduleExactAlarms(context)) {
                    scheduleInexactAlarm(alarmManager, nextTrigger, pendingIntent);
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextTrigger, pendingIntent);
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT) {
                    alarmManager.setExact(AlarmManager.RTC_WAKEUP, nextTrigger, pendingIntent);
                } else {
                    alarmManager.set(AlarmManager.RTC_WAKEUP, nextTrigger, pendingIntent);
                }
            } catch (SecurityException exception) {
                Log.w(TAG, "Exact alarm blocked, falling back to inexact schedule.", exception);
                scheduleInexactAlarm(alarmManager, nextTrigger, pendingIntent);
            }
        }

        static void cancelRoutine(Context context, Routine routine) {
            AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
            Intent intent = new Intent(context, RoutineAlarmReceiver.class);
            intent.setAction(ACTION_TRIGGER);
            intent.putExtra(EXTRA_ROUTINE_ID, routine.id);
            PendingIntent pendingIntent = PendingIntent.getBroadcast(
                context,
                routine.id.hashCode(),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
            );
            alarmManager.cancel(pendingIntent);
        }

        private static void scheduleInexactAlarm(
            AlarmManager alarmManager,
            long nextTrigger,
            PendingIntent pendingIntent
        ) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextTrigger, pendingIntent);
            } else {
                alarmManager.set(AlarmManager.RTC_WAKEUP, nextTrigger, pendingIntent);
            }
        }

        private static long computeNextTrigger(Routine routine, long fromTimeMillis) {
            ZonedDateTime from = Instant.ofEpochMilli(fromTimeMillis).atZone(ZoneId.systemDefault());
            for (int offset = 0; offset <= 7; offset++) {
                ZonedDateTime candidate = from.toLocalDate()
                    .plusDays(offset)
                    .atTime(routine.hour, routine.minute)
                    .atZone(ZoneId.systemDefault());
                if (!routine.daysOfWeek.contains(candidate.getDayOfWeek().getValue())) continue;
                if (candidate.toInstant().toEpochMilli() > fromTimeMillis + 1000) {
                    return candidate.toInstant().toEpochMilli();
                }
            }
            return from.plusDays(1)
                .withHour(routine.hour)
                .withMinute(routine.minute)
                .toInstant()
                .toEpochMilli();
        }
    }

    static class Notifications {
        static void showConfirmationNotification(Context context, Routine routine, RoutineExecution execution) {
            createChannelIfNeeded(context);

            Intent openIntent = new Intent(context, MainActivity.class);
            openIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            openIntent.putExtra(EXTRA_EXECUTION_ID, execution.id);

            PendingIntent pendingIntent = PendingIntent.getActivity(
                context,
                execution.id.hashCode(),
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
            );

            NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(routine.name + " pronta para confirmar")
                .setContentText(routine.groups.size() + " grupos aguardando confirmacao")
                .setStyle(new NotificationCompat.BigTextStyle().bigText(routine.message))
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .setPriority(NotificationCompat.PRIORITY_HIGH);

            NotificationManagerCompat.from(context).notify(execution.id.hashCode(), builder.build());
        }

        private static void createChannelIfNeeded(Context context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
            NotificationManager manager = context.getSystemService(NotificationManager.class);
            NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID,
                "Confirmacoes de rotinas",
                NotificationManager.IMPORTANCE_HIGH
            );
            manager.createNotificationChannel(channel);
        }
    }

    static class AppUtils {
        static String twoDigits(int value) {
            return String.format(Locale.US, "%02d", value);
        }

        static String dayName(int day) {
            switch (day) {
                case 1: return "Seg";
                case 2: return "Ter";
                case 3: return "Qua";
                case 4: return "Qui";
                case 5: return "Sex";
                case 6: return "Sab";
                default: return "Dom";
            }
        }

        static String joinDays(Set<Integer> days) {
            List<Integer> ordered = new ArrayList<>(days);
            ordered.sort(Integer::compareTo);
            List<String> names = new ArrayList<>();
            for (Integer day : ordered) {
                names.add(dayName(day));
            }
            return String.join(", ", names);
        }

        static String joinGroupNames(List<GroupTarget> groups) {
            List<String> names = new ArrayList<>();
            for (GroupTarget group : groups) {
                names.add(group.name);
            }
            return String.join(", ", names);
        }

        static String joinGroupNamesMultiline(List<GroupTarget> groups) {
            List<String> names = new ArrayList<>();
            for (GroupTarget group : groups) {
                names.add(group.name);
            }
            return String.join("\n", names);
        }

        static String formatDateTime(Long timeMillis) {
            if (timeMillis == null) return "-";
            return new SimpleDateFormat("dd/MM/yyyy HH:mm", new Locale("pt", "BR"))
                .format(new Date(timeMillis));
        }

        static void openExactAlarmSettings(Context context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Intent intent = new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM);
                intent.setData(Uri.parse("package:" + context.getPackageName()));
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                context.startActivity(intent);
            }
        }

        static boolean canScheduleExactAlarms(Context context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true;
            AlarmManager alarmManager = context.getSystemService(AlarmManager.class);
            return alarmManager.canScheduleExactAlarms();
        }

        static void openWhatsApp(Context context, DeliveryApp app) {
            Intent launchIntent = context.getPackageManager().getLaunchIntentForPackage(app.packageName);
            if (launchIntent == null) {
                DeliveryApp fallbackApp = app == DeliveryApp.BUSINESS ? DeliveryApp.WHATSAPP : DeliveryApp.BUSINESS;
                launchIntent = context.getPackageManager().getLaunchIntentForPackage(fallbackApp.packageName);
                if (launchIntent != null) {
                    Toast.makeText(
                        context,
                        app.label + " nao esta instalado. Abrindo " + fallbackApp.label + ".",
                        Toast.LENGTH_LONG
                    ).show();
                }
            }
            if (launchIntent == null) {
                Toast.makeText(context, "Nenhuma versao do WhatsApp foi encontrada neste aparelho.", Toast.LENGTH_LONG).show();
                return;
            }
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(launchIntent);
        }

        static void openWhatsAppWithMessage(Context context, DeliveryApp app, String message) {
            Intent sendIntent = new Intent(Intent.ACTION_SEND);
            sendIntent.setType("text/plain");
            sendIntent.putExtra(Intent.EXTRA_TEXT, message);

            if (context.getPackageManager().getLaunchIntentForPackage(app.packageName) != null) {
                sendIntent.setPackage(app.packageName);
            } else {
                DeliveryApp fallbackApp = app == DeliveryApp.BUSINESS ? DeliveryApp.WHATSAPP : DeliveryApp.BUSINESS;
                if (context.getPackageManager().getLaunchIntentForPackage(fallbackApp.packageName) != null) {
                    sendIntent.setPackage(fallbackApp.packageName);
                    Toast.makeText(
                        context,
                        app.label + " nao esta instalado. Abrindo " + fallbackApp.label + ".",
                        Toast.LENGTH_LONG
                    ).show();
                }
            }

            try {
                sendIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                context.startActivity(sendIntent);
            } catch (Exception exception) {
                Toast.makeText(context, "Nenhuma versao do WhatsApp foi encontrada neste aparelho.", Toast.LENGTH_LONG).show();
            }
        }

        static Set<Integer> readIntSet(JSONArray array) throws JSONException {
            Set<Integer> result = new HashSet<>();
            for (int i = 0; i < array.length(); i++) {
                result.add(array.getInt(i));
            }
            return result;
        }

        static Long optLongOrNull(JSONObject object, String name) {
            if (!object.has(name) || object.isNull(name)) return null;
            return object.optLong(name);
        }

        static int parseInt(String value, int defaultValue) {
            try {
                return Integer.parseInt(value);
            } catch (NumberFormatException exception) {
                return defaultValue;
            }
        }

        static List<String> readNonEmptyLines(String rawValue) {
            List<String> result = new ArrayList<>();
            String[] lines = rawValue.split("\\r?\\n");
            for (String line : lines) {
                String trimmed = line.trim();
                if (!trimmed.isEmpty()) {
                    result.add(trimmed);
                }
            }
            return result;
        }

        static String groupIdFromName(String name, int index) {
            String normalized = name.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "_")
                .replaceAll("^_+", "")
                .replaceAll("_+$", "");
            if (normalized.isEmpty()) {
                normalized = "grupo";
            }
            return normalized + "_" + index;
        }
    }

    static class UpdateInfo {
        private static final String LATEST_RELEASE_URL =
            "https://api.github.com/repos/ccsouza-dev/MenssagemAutomatica/releases/latest";

        final String versionName;
        final String downloadUrl;

        UpdateInfo(String versionName, String downloadUrl) {
            this.versionName = versionName;
            this.downloadUrl = downloadUrl;
        }

        static UpdateInfo fetchLatest() throws Exception {
            HttpURLConnection connection = (HttpURLConnection) new URL(LATEST_RELEASE_URL).openConnection();
            connection.setRequestProperty("Accept", "application/vnd.github+json");
            connection.setRequestProperty("User-Agent", "MenssagemAutomatica");
            connection.setConnectTimeout(8000);
            connection.setReadTimeout(8000);

            int code = connection.getResponseCode();
            InputStream stream = code >= 200 && code < 300 ? connection.getInputStream() : connection.getErrorStream();
            if (stream == null) return null;

            String body = readAll(stream);
            if (code < 200 || code >= 300) {
                throw new RuntimeException("GitHub API error " + code + ": " + body);
            }

            JSONObject json = new JSONObject(body);
            String tag = json.optString("tag_name", null);
            String version = normalizeVersion(tag);
            String releaseHtml = json.optString("html_url", null);

            String downloadUrl = releaseHtml;
            JSONArray assets = json.optJSONArray("assets");
            if (assets != null) {
                for (int i = 0; i < assets.length(); i++) {
                    JSONObject asset = assets.optJSONObject(i);
                    if (asset == null) continue;
                    String name = asset.optString("name", "");
                    if ("app-debug.apk".equalsIgnoreCase(name) || name.toLowerCase(Locale.ROOT).endsWith(".apk")) {
                        String url = asset.optString("browser_download_url", null);
                        if (url != null) {
                            downloadUrl = url;
                            break;
                        }
                    }
                }
            }

            if (downloadUrl == null) {
                downloadUrl = "https://github.com/ccsouza-dev/MenssagemAutomatica/releases/latest";
            }

            return new UpdateInfo(version, downloadUrl);
        }

        static boolean isVersionNewer(String latest, String current) {
            int[] latestParts = parseVersion(latest);
            int[] currentParts = parseVersion(current);
            for (int i = 0; i < 3; i++) {
                if (latestParts[i] > currentParts[i]) return true;
                if (latestParts[i] < currentParts[i]) return false;
            }
            return false;
        }

        private static int[] parseVersion(String version) {
            int[] result = new int[] { 0, 0, 0 };
            if (version == null) return result;
            String normalized = normalizeVersion(version);
            if (normalized == null) return result;
            String[] parts = normalized.split("\\.");
            for (int i = 0; i < Math.min(parts.length, 3); i++) {
                try {
                    result[i] = Integer.parseInt(parts[i]);
                } catch (NumberFormatException ignored) {
                    result[i] = 0;
                }
            }
            return result;
        }

        private static String normalizeVersion(String raw) {
            if (raw == null) return null;
            String trimmed = raw.trim();
            if (trimmed.startsWith("v") || trimmed.startsWith("V")) {
                trimmed = trimmed.substring(1);
            }
            String cleaned = trimmed.replaceAll("[^0-9.]", ".");
            cleaned = cleaned.replaceAll("\\.+", ".");
            cleaned = cleaned.replaceAll("^\\.", "").replaceAll("\\.$", "");
            if (cleaned.isEmpty()) return null;
            String[] parts = cleaned.split("\\.");
            if (parts.length == 1) return parts[0] + ".0.0";
            if (parts.length == 2) return parts[0] + "." + parts[1] + ".0";
            return parts[0] + "." + parts[1] + "." + parts[2];
        }

        private static String readAll(InputStream stream) throws Exception {
            BufferedReader reader = new BufferedReader(new InputStreamReader(stream));
            StringBuilder builder = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                builder.append(line);
            }
            return builder.toString();
        }
    }
}

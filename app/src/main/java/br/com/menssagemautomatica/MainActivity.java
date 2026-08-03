package br.com.menssagemautomatica;

import android.Manifest;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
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
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class MainActivity extends ComponentActivity {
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
        checkForUpdates();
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
        highlightedExecutionId = intent.getStringExtra(AppConstants.EXTRA_EXECUTION_ID);
        refreshUi();
    }

    private View createLoadingView() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setBackgroundColor(Color.parseColor("#0F172A"));
        root.setPadding(dp(20), dp(20), dp(20), dp(20));

        TextView title = new TextView(this);
        title.setText("Carregando...");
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
        highlightedExecutionId = getIntent().getStringExtra(AppConstants.EXTRA_EXECUTION_ID);
        RoutineScheduler.scheduleAll(getApplicationContext());
        setContentView(createContentView());
        uiReady = true;
        refreshUi();
    }

    private void checkForUpdates() {
        new Thread(() -> {
            try {
                UpdateInfo latest = UpdateInfo.fetchLatest();
                if (latest == null || latest.versionName == null) {
                    runOnUiThread(this::initMainUi);
                    return;
                }

                String currentVersion = "0.0.0";
                try {
                    currentVersion = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
                } catch (Exception ignored) {
                }
                String currentFinal = currentVersion;

                if (UpdateInfo.isVersionNewer(latest.versionName, currentVersion)) {
                    runOnUiThread(() -> {
                        initMainUi();
                        showOptionalUpdateDialog(latest, currentFinal);
                    });
                    return;
                }

                runOnUiThread(this::initMainUi);
            } catch (Exception exception) {
                Log.w(AppConstants.TAG, "Update check failed, continuing offline.", exception);
                runOnUiThread(this::initMainUi);
            }
        }).start();
    }

    private void showOptionalUpdateDialog(UpdateInfo latest, String currentVersion) {
        String message = "Uma nova versao esta disponivel.\n\n"
            + "Versao instalada: " + currentVersion + "\n"
            + "Versao nova: " + latest.versionName + "\n\n"
            + "Voce pode continuar usando o app normalmente.";

        new AlertDialog.Builder(this)
            .setTitle("Atualizacao disponivel")
            .setMessage(message)
            .setPositiveButton("Baixar atualizacao", (d, which) -> {
                Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(latest.downloadUrl));
                startActivity(intent);
            })
            .setNegativeButton("Agora nao", null)
            .show();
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
                actions.addView(actionButton("Confirmar e abrir WhatsApp", 0, () -> {
                    repository.confirmExecution(execution.id);
                    AppUtils.openWhatsAppWithMessage(this, execution.deliveryApp, execution.message);
                    toast("Mensagem pronta. Selecione os grupos no WhatsApp.");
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
                actions.addView(actionButton("Abrir WhatsApp com mensagem", 0, () ->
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
            toast("Ja existe uma execucao pendente ou confirmada para esta rotina hoje.");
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
        return AppUtils.canPostNotifications(this);
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density);
    }
}

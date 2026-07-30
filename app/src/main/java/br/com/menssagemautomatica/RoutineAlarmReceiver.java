package br.com.menssagemautomatica;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class RoutineAlarmReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (!"br.com.menssagemautomatica.TRIGGER".equals(intent.getAction())) return;
        String routineId = intent.getStringExtra("routine_id");
        if (routineId == null) return;

        MainActivity.RoutineRepository repository = MainActivity.RoutineRepository.from(context);
        MainActivity.Routine routine = repository.routineById(routineId);
        if (routine == null) return;

        MainActivity.RoutineExecution execution =
            repository.createPendingExecution(routine.id, System.currentTimeMillis());
        if (execution == null) return;

        MainActivity.Notifications.showConfirmationNotification(context, routine, execution);
        MainActivity.RoutineScheduler.scheduleRoutine(context, routine, System.currentTimeMillis() + 60_000L);
    }
}

package br.com.menssagemautomatica;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class RoutineAlarmReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (!AppConstants.ACTION_TRIGGER.equals(intent.getAction())) return;
        String routineId = intent.getStringExtra(AppConstants.EXTRA_ROUTINE_ID);
        if (routineId == null) return;

        RoutineRepository repository = RoutineRepository.from(context);
        Routine routine = repository.routineById(routineId);
        if (routine == null) return;

        RoutineExecution execution =
            repository.createPendingExecution(routine.id, System.currentTimeMillis());
        if (execution == null) {
            RoutineScheduler.scheduleRoutine(context, routine, System.currentTimeMillis() + 60_000L);
            return;
        }

        Notifications.showConfirmationNotification(context, routine, execution);
        RoutineScheduler.scheduleRoutine(context, routine, System.currentTimeMillis() + 60_000L);
    }
}

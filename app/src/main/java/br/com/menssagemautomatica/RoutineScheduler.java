package br.com.menssagemautomatica;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.util.Log;

import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;

public final class RoutineScheduler {
    private RoutineScheduler() {
    }

    public static void scheduleAll(Context context) {
        RoutineRepository repository = RoutineRepository.from(context);
        for (Routine routine : repository.getRoutines()) {
            cancelRoutine(context, routine);
            if (routine.enabled) {
                scheduleRoutine(context, routine, System.currentTimeMillis());
            }
        }
    }

    public static void scheduleRoutine(Context context, Routine routine, long fromTimeMillis) {
        long nextTrigger = computeNextTrigger(routine, fromTimeMillis);
        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        Intent intent = new Intent(context, RoutineAlarmReceiver.class);
        intent.setAction(AppConstants.ACTION_TRIGGER);
        intent.putExtra(AppConstants.EXTRA_ROUTINE_ID, routine.id);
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
            Log.w(AppConstants.TAG, "Exact alarm blocked, falling back to inexact schedule.", exception);
            scheduleInexactAlarm(alarmManager, nextTrigger, pendingIntent);
        }
    }

    public static void cancelRoutine(Context context, Routine routine) {
        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        Intent intent = new Intent(context, RoutineAlarmReceiver.class);
        intent.setAction(AppConstants.ACTION_TRIGGER);
        intent.putExtra(AppConstants.EXTRA_ROUTINE_ID, routine.id);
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

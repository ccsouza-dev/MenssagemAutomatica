package br.com.menssagemautomatica;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.util.Log;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

public final class Notifications {
    private Notifications() {
    }

    public static void showConfirmationNotification(Context context, Routine routine, RoutineExecution execution) {
        if (!AppUtils.canPostNotifications(context)) {
            Log.w(AppConstants.TAG, "Notification permission not granted, skipping notification.");
            return;
        }

        createChannelIfNeeded(context);

        Intent openIntent = new Intent(context, MainActivity.class);
        openIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        openIntent.putExtra(AppConstants.EXTRA_EXECUTION_ID, execution.id);

        PendingIntent pendingIntent = PendingIntent.getActivity(
            context,
            execution.id.hashCode(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, AppConstants.CHANNEL_ID)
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
            AppConstants.CHANNEL_ID,
            "Confirmacoes de rotinas",
            NotificationManager.IMPORTANCE_HIGH
        );
        manager.createNotificationChannel(channel);
    }
}

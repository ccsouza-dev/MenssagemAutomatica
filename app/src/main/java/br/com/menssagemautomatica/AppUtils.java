package br.com.menssagemautomatica;

import android.Manifest;
import android.app.AlarmManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.widget.Toast;

import androidx.core.content.ContextCompat;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class AppUtils {
    private AppUtils() {
    }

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

    static boolean canPostNotifications(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true;
        return ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            == PackageManager.PERMISSION_GRANTED;
    }

    static void openWhatsAppWithMessage(Context context, DeliveryApp app, String message) {
        DeliveryApp targetApp = resolveInstalledApp(context, app);
        if (targetApp == null) {
            Toast.makeText(context, "Nenhuma versao do WhatsApp foi encontrada neste aparelho.", Toast.LENGTH_LONG).show();
            return;
        }

        if (targetApp != app) {
            Toast.makeText(
                context,
                app.label + " nao esta instalado. Abrindo " + targetApp.label + ".",
                Toast.LENGTH_LONG
            ).show();
        }

        String encodedMessage = Uri.encode(message);
        Uri deepLink = Uri.parse(targetApp.uriScheme + "://send?text=" + encodedMessage);
        Intent intent = new Intent(Intent.ACTION_VIEW, deepLink);
        intent.setPackage(targetApp.packageName);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);

        try {
            context.startActivity(intent);
            return;
        } catch (Exception ignored) {
        }

        Uri webLink = Uri.parse("https://api.whatsapp.com/send?text=" + encodedMessage);
        Intent fallbackIntent = new Intent(Intent.ACTION_VIEW, webLink);
        fallbackIntent.setPackage(targetApp.packageName);
        fallbackIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);

        try {
            context.startActivity(fallbackIntent);
        } catch (Exception exception) {
            Toast.makeText(context, "Nao foi possivel abrir o WhatsApp com a mensagem pronta.", Toast.LENGTH_LONG).show();
        }
    }

    private static DeliveryApp resolveInstalledApp(Context context, DeliveryApp preferredApp) {
        if (context.getPackageManager().getLaunchIntentForPackage(preferredApp.packageName) != null) {
            return preferredApp;
        }
        DeliveryApp fallbackApp = preferredApp == DeliveryApp.BUSINESS ? DeliveryApp.WHATSAPP : DeliveryApp.BUSINESS;
        if (context.getPackageManager().getLaunchIntentForPackage(fallbackApp.packageName) != null) {
            return fallbackApp;
        }
        return null;
    }

    static Set<Integer> readIntSet(JSONArray array) throws JSONException {
        java.util.HashSet<Integer> result = new java.util.HashSet<>();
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

    static boolean isSameDay(long millisA, long millisB) {
        ZoneId zone = ZoneId.systemDefault();
        return Instant.ofEpochMilli(millisA).atZone(zone).toLocalDate()
            .equals(Instant.ofEpochMilli(millisB).atZone(zone).toLocalDate());
    }
}

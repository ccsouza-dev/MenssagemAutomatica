package br.com.menssagemautomatica;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Locale;

public class UpdateInfo {
    private static final String LATEST_RELEASE_URL =
        "https://api.github.com/repos/ccsouza-dev/MenssagemAutomatica/releases/latest";

    public final String versionName;
    public final String downloadUrl;

    public UpdateInfo(String versionName, String downloadUrl) {
        this.versionName = versionName;
        this.downloadUrl = downloadUrl;
    }

    public static UpdateInfo fetchLatest() throws Exception {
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

    public static boolean isVersionNewer(String latest, String current) {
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

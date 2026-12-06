package com.skystack.game;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Anonymous global leaderboard backed by a Google Apps Script Web App.
 * No player account, e-mail, phone or device identifier is used. The app sends
 * only a random display name (SKY-123456), the score and a timestamp.
 *
 * If global_leaderboard_url/secret are placeholders, this class is dormant and
 * the game uses the local top-10.
 */
public final class GlobalLeaderboard {
    private static final String TAG = "SKYSTACK_GLOBAL";
    private static final int TIMEOUT_MS = 8000;

    public static final class Entry {
        public final String name;
        public final int score;
        public final int rank;

        Entry(String name, int score, int rank) {
            this.name = name;
            this.score = score;
            this.rank = rank;
        }
    }

    public interface FetchCallback {
        void onLoaded(List<Entry> top, int total);

        void onError(String message);
    }

    private final Context context;
    private final SharedPreferences prefs;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private final AtomicBoolean submitting = new AtomicBoolean(false);
    private final String url;
    private final String secret;
    private final String playerName;
    private volatile boolean closed;

    public GlobalLeaderboard(Context context) {
        this.context = context.getApplicationContext();
        this.prefs = this.context.getSharedPreferences("skystack_global", Context.MODE_PRIVATE);
        this.url = this.context.getString(R.string.global_leaderboard_url).trim();
        this.secret = this.context.getString(R.string.global_leaderboard_secret).trim();

        String name = prefs.getString("name", null);
        if (name == null || !name.startsWith("SKY-")) {
            name = "SKY-" + (100000 + new Random().nextInt(900000));
            prefs.edit().putString("name", name).apply();
        }
        this.playerName = name;
    }

    public boolean isConfigured() {
        return url.startsWith("https://")
                && !url.contains("REPLACE_WITH")
                && secret.length() >= 8
                && !secret.contains("REPLACE_WITH");
    }

    public String getPlayerName() {
        return playerName;
    }

    /** Store the best score and try to upload it in the background. */
    public void submit(int score) {
        if (!isConfigured() || score <= 0) return;
        int pending = prefs.getInt("pending", 0);
        if (score > pending) {
            prefs.edit().putInt("pending", score).apply();
        }
        flushPending();
    }

    /** Retry an upload that failed while offline. */
    public void flushPending() {
        if (!isConfigured() || closed) return;
        final int score = prefs.getInt("pending", 0);
        if (score <= 0) return;
        if (!submitting.compareAndSet(false, true)) return;

        executor.execute(() -> {
            boolean ok = false;
            try {
                JSONObject body = new JSONObject();
                body.put("secret", secret);
                body.put("name", playerName);
                body.put("score", score);
                String response = request("POST", body.toString());
                JSONObject root = new JSONObject(response);
                if (!root.optBoolean("ok")) {
                    throw new IOException(root.optString("error", "server rejected score"));
                }
                int best = root.optInt("best", score);
                int current = prefs.getInt("pending", 0);
                SharedPreferences.Editor e = prefs.edit().putInt("best", best);
                if (current <= score) e.putInt("pending", 0);
                e.apply();
                ok = true;
                Log.i(TAG, "Score uploaded: " + score + " best=" + best);
            } catch (Throwable t) {
                Log.w(TAG, "Upload failed: " + t.getMessage());
            } finally {
                submitting.set(false);
                if (ok && prefs.getInt("pending", 0) > 0 && !closed) {
                    flushPending();
                }
            }
        });
    }

    /** Fetch the global top. Callback is delivered on the main thread. */
    public void fetchTop(final FetchCallback callback) {
        if (!isConfigured()) {
            main.post(() -> callback.onError("not configured"));
            return;
        }
        executor.execute(() -> {
            try {
                String separator = url.contains("?") ? "&" : "?";
                String query = separator + "limit=50&name="
                        + URLEncoder.encode(playerName, "UTF-8");
                String response = request("GET", query);
                JSONObject root = new JSONObject(response);
                if (!root.optBoolean("ok")) {
                    throw new IOException(root.optString("error", "bad response"));
                }
                JSONArray arr = root.optJSONArray("top");
                List<Entry> list = new ArrayList<>();
                if (arr != null) {
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject o = arr.getJSONObject(i);
                        String name = o.optString("name", "SKY-???");
                        int score = o.optInt("score", 0);
                        list.add(new Entry(name, score, i + 1));
                    }
                }
                final List<Entry> top = list;
                final int total = root.optInt("total", list.size());
                main.post(() -> {
                    if (!closed) callback.onLoaded(top, total);
                });
            } catch (Throwable t) {
                Log.w(TAG, "Fetch failed: " + t.getMessage());
                main.post(() -> {
                    if (!closed) callback.onError(t.getMessage());
                });
            }
        });
    }

    public void shutdown() {
        closed = true;
        executor.shutdownNow();
    }

    // ------------------------------------------------------------------ HTTP

    private String request(String method, String bodyOrQuery) throws IOException {
        String currentUrl = bodyOrQuery != null && method.equals("GET")
                ? url + bodyOrQuery : url;
        String body = method.equals("POST") ? bodyOrQuery : null;

        for (int redirect = 0; redirect < 4; redirect++) {
            HttpURLConnection connection = null;
            try {
                connection = (HttpURLConnection) new URL(currentUrl).openConnection();
                connection.setConnectTimeout(TIMEOUT_MS);
                connection.setReadTimeout(TIMEOUT_MS);
                connection.setRequestMethod(method);
                connection.setInstanceFollowRedirects(false);
                connection.setRequestProperty("Accept", "application/json");

                if ("POST".equals(method) && body != null) {
                    byte[] bytes = body.getBytes("UTF-8");
                    connection.setDoOutput(true);
                    connection.setRequestProperty("Content-Type",
                            "application/json; charset=utf-8");
                    connection.setFixedLengthStreamingMode(bytes.length);
                    try (OutputStream os = connection.getOutputStream()) {
                        os.write(bytes);
                    }
                }

                int code = connection.getResponseCode();
                if (code >= 300 && code < 400) {
                    String location = connection.getHeaderField("Location");
                    if (location == null) throw new IOException("redirect without location");
                    currentUrl = new URL(new URL(currentUrl), location).toString();
                    method = "GET";
                    body = null;
                    continue;
                }

                InputStream stream = code >= 200 && code < 300
                        ? connection.getInputStream() : connection.getErrorStream();
                String text = read(stream);
                if (code < 200 || code >= 300) {
                    throw new IOException("HTTP " + code + ": " + text);
                }
                return text;
            } finally {
                if (connection != null) connection.disconnect();
            }
        }
        throw new IOException("too many redirects");
    }

    private static String read(InputStream stream) throws IOException {
        if (stream == null) return "";
        try (InputStream in = stream) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int read;
            int total = 0;
            while ((read = in.read(buffer)) != -1) {
                total += read;
                if (total > 512 * 1024) throw new IOException("response too large");
                out.write(buffer, 0, read);
            }
            return out.toString("UTF-8");
        }
    }
}

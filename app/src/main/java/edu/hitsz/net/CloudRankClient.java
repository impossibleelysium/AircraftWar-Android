package edu.hitsz.net;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import edu.hitsz.dao.PlayerScore;

/** 云排行榜客户端：HTTP 查询与成绩上传，回调统一切回主线程。 */
public final class CloudRankClient {
    public interface Callback {
        void onResult(List<PlayerScore> scores, String error);
    }

    private static final int PORT = 8080;
    private static final int TIMEOUT_MS = 4000;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    /** 查询某个难度的云榜单。 */
    public static void fetch(Context context, String difficulty,
                             Callback callback) {
        Context app = context.getApplicationContext();
        new Thread(() -> {
            List<PlayerScore> scores = new ArrayList<>();
            String error = null;
            HttpURLConnection connection = null;
            try {
                String query = URLEncoder.encode(
                        difficulty == null ? "普通" : difficulty, "UTF-8");
                connection = open(baseUrl(app) + "/rank?difficulty=" + query);
                String body = read(connection);
                JSONArray items = new JSONObject(body).getJSONArray("items");
                for (int i = 0; i < items.length(); i++) {
                    JSONObject item = items.getJSONObject(i);
                    scores.add(new PlayerScore(
                            i + 1,
                            item.optString("name", "Player"),
                            item.optInt("score", 0),
                            parseTime(item.optString("time", ""))));
                }
            } catch (Exception e) {
                error = e.getMessage() == null
                        ? e.getClass().getSimpleName() : e.getMessage();
            } finally {
                if (connection != null) {
                    connection.disconnect();
                }
            }
            final List<PlayerScore> result = scores;
            final String message = error;
            MAIN.post(() -> callback.onResult(result, message));
        }, "cloud-rank-fetch").start();
    }

    /** 上报一条成绩，失败不影响本地排行榜。 */
    public static void upload(Context context, String name, int score,
                              String difficulty) {
        Context app = context.getApplicationContext();
        new Thread(() -> {
            HttpURLConnection connection = null;
            try {
                String form = "name=" + URLEncoder.encode(
                        name == null || name.isEmpty() ? "Player" : name, "UTF-8")
                        + "&score=" + score
                        + "&difficulty=" + URLEncoder.encode(
                        difficulty == null ? "普通" : difficulty, "UTF-8");
                connection = open(baseUrl(app) + "/rank");
                connection.setRequestMethod("POST");
                connection.setDoOutput(true);
                connection.setRequestProperty("Content-Type",
                        "application/x-www-form-urlencoded");
                try (OutputStream output = connection.getOutputStream()) {
                    output.write(form.getBytes(StandardCharsets.UTF_8));
                }
                read(connection);
            } catch (Exception ignored) {
                // 云端不可用时静默失败，本地榜单仍然可用
            } finally {
                if (connection != null) {
                    connection.disconnect();
                }
            }
        }, "cloud-rank-upload").start();
    }

    private static HttpURLConnection open(String url) throws Exception {
        HttpURLConnection connection =
                (HttpURLConnection) new URL(url).openConnection();
        connection.setConnectTimeout(TIMEOUT_MS);
        connection.setReadTimeout(TIMEOUT_MS);
        return connection;
    }

    private static String baseUrl(Context context) {
        String host = context
                .getSharedPreferences("game_menu", Context.MODE_PRIVATE)
                .getString("match_server_host", "127.0.0.1");
        if (host == null || host.isEmpty()) {
            host = "127.0.0.1";
        }
        return "http://" + host + ":" + PORT;
    }

    private static String read(HttpURLConnection connection) throws Exception {
        StringBuilder builder = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                connection.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                builder.append(line);
            }
        }
        return builder.toString();
    }

    private static LocalDateTime parseTime(String time) {
        try {
            return LocalDateTime.parse(time);
        } catch (Exception e) {
            return null;
        }
    }

    private CloudRankClient() {
    }
}

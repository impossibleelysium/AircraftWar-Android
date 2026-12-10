package edu.hitsz.util;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.Proxy;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import edu.hitsz.dao.PlayerScore;
import edu.hitsz.account.AccountClient;

/** 云排行榜客户端：HTTP 查询，回调统一切回主线程。 */
public final class CloudRankClient {
    public interface Callback {
        void onResult(List<PlayerScore> scores, String error);
    }

    private static final int TIMEOUT_MS = 4000;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    /** 查询某个难度的云榜单。 */
    public static void fetch(Context context, String difficulty,
                             Callback callback) {
        AccountClient.initialize(context);
        String origin = AccountClient.origin();
        new Thread(() -> {
            List<PlayerScore> scores = new ArrayList<>();
            String error = null;
            HttpURLConnection connection = null;
            try {
                String query = URLEncoder.encode(
                        difficulty == null ? "普通" : difficulty, "UTF-8");
                connection = open(origin + "/rank?difficulty=" + query);
                String body = read(connection);
                JSONArray items = new JSONObject(body).getJSONArray("items");
                for (int i = 0; i < items.length(); i++) {
                    JSONObject item = items.getJSONObject(i);
                    PlayerScore score = new PlayerScore(
                            i + 1,
                            item.optString("name", "Player"),
                            item.optInt("score", 0),
                            parseTime(item.optString("time", "")));
                    score.setAccountName(item.optString("account", ""));
                    scores.add(score);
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

    private static HttpURLConnection open(String url) throws Exception {
        URL address = new URL(url);
        HttpURLConnection connection = (HttpURLConnection) ("http".equals(address.getProtocol())
                ? address.openConnection(Proxy.NO_PROXY) : address.openConnection());
        connection.setConnectTimeout(TIMEOUT_MS);
        connection.setReadTimeout(TIMEOUT_MS);
        connection.setInstanceFollowRedirects(false);
        return connection;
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

package edu.hitsz.account;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

import edu.hitsz.dao.SQLiteScoreDao;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.Proxy;
import java.net.URI;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/** Local HTTP and HTTPS account requests and owner-scoped score uploads. */
public final class AccountClient {
    public interface Completion {
        void complete(String error);
    }

    static final class Session {
        final String origin;
        final long id;
        final String username;
        final String token;

        Session(String origin, long id, String username, String token) {
            this.origin = origin;
            this.id = id;
            this.username = username;
            this.token = token;
        }

        String owner() {
            return AccountClient.owner(origin, id);
        }
    }

    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final ScheduledExecutorService IO = Executors.newSingleThreadScheduledExecutor();
    private static volatile boolean checkingUploads;
    private static final String ORIGIN_KEY = "account_https_origin";
    private static volatile Session session;
    public enum LoginState { GUEST, VERIFYING, ONLINE, OFFLINE }

    public static final String OFFLINE_MESSAGE = "服务器暂不可用，可继续单机";
    private static volatile LoginState loginState = LoginState.GUEST;
    private static Context app;

    public static synchronized void initialize(Context context) {
        if (app != null) return;
        app = context.getApplicationContext();
        try (AccountSessionStore store = new AccountSessionStore(app)) {
            Session stored = store.load();
            if (stored != null) {
                session = stored;
                loginState = LoginState.VERIFYING;
            }
        } catch (Exception e) {
            // For example, a restored database can outlive its device-only encryption key.
            try (AccountSessionStore store = new AccountSessionStore(app)) {
                store.clear();
            } catch (RuntimeException ignored) {
                // Continue in guest mode if local storage is unavailable.
            }
        }
        IO.scheduleWithFixedDelay(AccountClient::flushScores, 0, 30, TimeUnit.SECONDS);
    }

    public static String origin() {
        Session current = session;
        if (current != null) return current.origin;
        android.content.SharedPreferences settings =
                app.getSharedPreferences("game_menu", Context.MODE_PRIVATE);
        String saved = settings.getString(ORIGIN_KEY, "");
        if (!saved.isEmpty()) return saved;
        String host = settings.getString("match_server_host", "127.0.0.1");
        return isLocalIpv4(host) ? "http://" + host + ":8080" : "";
    }

    /** Plain HTTP is available only for explicit loopback or private IPv4 addresses. */
    public static String normalizeOrigin(String value) {
        String address = value.trim();
        URI uri = URI.create(address.contains("://") ? address : "http://" + address);
        String scheme = uri.getScheme().toLowerCase(Locale.ROOT);
        if (!("https".equals(scheme) || ("http".equals(scheme) && isLocalIpv4(uri.getHost())))
                || uri.getHost() == null
                || uri.getUserInfo() != null || uri.getQuery() != null || uri.getFragment() != null
                || !(uri.getPath().isEmpty() || "/".equals(uri.getPath()))
                || (uri.getPort() != -1 && (uri.getPort() < 1 || uri.getPort() > 65535))) {
            throw new IllegalArgumentException("请输入局域网 IP 或 HTTPS 服务地址");
        }
        int port = uri.getPort();
        if ("http".equals(scheme) && port == -1) port = 8080;
        return scheme + "://" + uri.getHost().toLowerCase(Locale.ROOT)
                + (port == -1 || ("https".equals(scheme) && port == 443) ? "" : ":" + port);
    }

    private static boolean isLocalIpv4(String host) {
        if (host == null || !host.matches("(0|[1-9][0-9]{0,2})([.](0|[1-9][0-9]{0,2})){3}")) return false;
        String[] parts = host.split("[.]");
        for (String part : parts) {
            if (Integer.parseInt(part) > 255) return false;
        }
        int first = Integer.parseInt(parts[0]);
        int second = Integer.parseInt(parts[1]);
        return first == 127 || first == 10 || (first == 172 && second >= 16 && second <= 31)
                || (first == 192 && second == 168);
    }

    static String owner(String origin, long id) {
        return origin + "|" + id;
    }

    public static String currentOwner() {
        Session current = session;
        return current == null ? "" : current.owner();
    }

    /** 账号金币查询/变动结果。 */
    public interface CoinCompletion {
        void complete(int coins, String error);
    }

    public static boolean signedIn() {
        return session != null;
    }

    public static void fetchCoins(CoinCompletion completion) {
        coinRequest("GET", "/coins", null, completion);
    }

    public static void earnCoins(int amount, CoinCompletion completion) {
        coinRequest("POST", "/coins/earn", "amount=" + amount, completion);
    }

    public static void spendCoins(int amount, CoinCompletion completion) {
        coinRequest("POST", "/coins/spend", "amount=" + amount, completion);
    }

    private static void coinRequest(String method, String path, String form,
                                    CoinCompletion completion) {
        Session current = session;
        if (current == null) {
            MAIN.post(() -> completion.complete(-1, "请先登录账号"));
            return;
        }
        IO.execute(() -> {
            int coins = -1;
            String error = null;
            try {
                if (session != current) {
                    MAIN.post(() -> completion.complete(-1, "账号已切换，请重试"));
                    return;
                }
                Response response = request(current.origin, path,
                        current.token, form, method);
                if (response.code == 401) {
                    invalidate(current);
                    error = "登录已失效，请重新登录";
                } else if (response.code == 409) {
                    error = "金币不足";
                    if (!response.body.isEmpty()) coins = response.json().optInt("coins", -1);
                } else if (response.code != 200) {
                    if (response.code >= 500) setLoginState(current, LoginState.OFFLINE);
                    error = "金币服务暂时不可用";
                } else {
                    coins = response.json().optInt("coins", -1);
                    if (coins < 0) {
                        error = "金币数据异常";
                    }
                }
            } catch (IOException e) {
                setLoginState(current, LoginState.OFFLINE);
                error = OFFLINE_MESSAGE;
            } catch (Exception e) {
                error = "金币服务暂时不可用";
            }
            int value = coins;
            String message = error;
            MAIN.post(() -> completion.complete(value, message));
        });
    }

    public static LoginState loginState() {
        return loginState;
    }

    public static String username() {
        Session current = session;
        return current == null ? "" : current.username.toLowerCase(Locale.ROOT);
    }

    public static void signIn(String endpoint, boolean register, String username, String password,
                              Completion completion) {
        IO.execute(() -> {
            String error = null;
            try {
                String address = normalizeOrigin(endpoint);
                Response response = request(address, register ? "/accounts" : "/sessions", null,
                        "username=" + encode(username) + "&password=" + encode(password));
                if (response.code == 409) {
                    error = "账号已存在，请切换到登录";
                } else if (response.code == 401) {
                    error = "账号或密码不正确";
                } else if (response.code == 400) {
                    error = "账号需为 3–32 位字母、数字或下划线，密码需为 8–128 位";
                } else if (response.code != (register ? 201 : 200)) {
                    error = "账号服务暂时不可用";
                } else {
                    JSONObject body = response.json();
                    long id = body.getLong("accountId");
                    String token = body.getString("token");
                    if (id <= 0 || !token.matches("[A-Za-z0-9_-]{43}")) throw new IOException();
                    synchronized (AccountClient.class) {
                        Session next = new Session(address, id, username, token);
                        try (AccountSessionStore store = new AccountSessionStore(app)) {
                            store.save(next);
                        }
                        session = next;
                        loginState = LoginState.ONLINE;
                        app.getSharedPreferences("game_menu", Context.MODE_PRIVATE).edit()
                                .putString(ORIGIN_KEY, address).apply();
                    }
                }
            } catch (Exception e) {
                error = "无法完成登录，请检查账号服务器地址及网络";
            }
            String result = error;
            MAIN.post(() -> completion.complete(result));
            if (result == null) flushScores();
        });
    }

    public static void checkSession(Completion completion) {
        Session current = session;
        if (current != null) setLoginState(current, LoginState.VERIFYING);
        IO.execute(() -> {
            String error = current == null ? "请先登录" : validate(current);
            MAIN.post(() -> completion.complete(resultFor(current, error)));
        });
    }

    private static String resultFor(Session expected, String error) {
        return error == null && session != expected ? "账号已切换，请重试" : error;
    }

    private static synchronized void setLoginState(Session expected, LoginState state) {
        if (session == expected) loginState = state;
    }

    private static String validate(Session current) {
        if (session != current) return "账号已切换，请重试";
        try {
            Response response = request(current.origin, "/sessions", current.token, null);
            if (response.code == 401) {
                invalidate(current);
                return "登录已失效，请重新登录";
            }
            if (response.code == 200 && response.json().getLong("accountId") == current.id && session == current) {
                setLoginState(current, LoginState.ONLINE);
                return null;
            }
        } catch (Exception ignored) {
            // Keep the account for single-player play while the network is unavailable.
        }
        setLoginState(current, LoginState.OFFLINE);
        return OFFLINE_MESSAGE;
    }

    /** Clears this device's session immediately, then revokes only that token if reachable. */
    public static synchronized boolean signOut() {
        Session leaving = session;
        if (leaving == null) return true;
        try {
            clearSession();
        } catch (RuntimeException e) {
            return false;
        }
        IO.execute(() -> {
            try {
                request(leaving.origin, "/sessions", leaving.token, null, "DELETE");
            } catch (IOException ignored) {
                // Local sign-out also works offline. The remote session will expire normally.
            }
        });
        return true;
    }

    private static synchronized void invalidate(Session expected) {
        if (session != expected) return;
        clearSession();
        MAIN.post(() -> Toast.makeText(app, "登录已失效，请重新登录", Toast.LENGTH_LONG).show());
    }

    private static void clearSession() {
        try (AccountSessionStore store = new AccountSessionStore(app)) {
            store.clear();
        }
        session = null;
        loginState = LoginState.GUEST;
    }

    public static void retryScores() {
        if (!checkingUploads) IO.execute(AccountClient::flushScores);
    }

    private static void flushScores() {
        Session current = session;
        if (current == null) return;
        checkingUploads = true;
        try {
            if (loginState != LoginState.ONLINE && validate(current) != null) return;
            try (SQLiteScoreDao dao = new SQLiteScoreDao(app, null, current.owner())) {
                for (SQLiteScoreDao.PendingScore row : dao.pendingScores()) {
                    if (session != current) return;
                    Response response = request(current.origin, "/rank", current.token,
                            "recordId=" + encode(row.recordId) + "&name=" + encode(cloudName(row.name))
                                    + "&score=" + row.score + "&difficulty=" + encode(row.difficulty));
                    if (response.code == 401) {
                        invalidate(current);
                        return;
                    }
                    if (response.code >= 500) setLoginState(current, LoginState.OFFLINE);
                    if (response.code != 200 || !response.json().optBoolean("ok")) return;
                    dao.markUploaded(row.recordId);
                }
            }
        } catch (IOException ignored) {
            setLoginState(current, LoginState.OFFLINE);
        } catch (Exception ignored) {
            // The durable queue remains available for the next retry.
        } finally {
            checkingUploads = false;
        }
    }

    private static Response request(String origin, String path, String token, String form) throws IOException {
        return request(origin, path, token, form, form == null ? "GET" : "POST");
    }

    private static Response request(String origin, String path, String token, String form,
                                    String method) throws IOException {
        URL url = new URL(origin + path);
        HttpURLConnection connection = (HttpURLConnection) ("http".equals(url.getProtocol())
                ? url.openConnection(Proxy.NO_PROXY) : url.openConnection());
        connection.setConnectTimeout(4000);
        connection.setReadTimeout(4000);
        connection.setInstanceFollowRedirects(false);
        connection.setUseCaches(false);
        if (token != null) connection.setRequestProperty("Authorization", "Bearer " + token);
        try {
            connection.setRequestMethod(method);
            if (form != null) {
                byte[] bytes = form.getBytes(StandardCharsets.UTF_8);
                connection.setDoOutput(true);
                connection.setFixedLengthStreamingMode(bytes.length);
                connection.setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=utf-8");
                try (OutputStream output = connection.getOutputStream()) {
                    output.write(bytes);
                }
            }
            int code = connection.getResponseCode();
            boolean success = code >= 200 && code < 300;
            if (!success && code != 409) return new Response(code, "");
            InputStream response = success ? connection.getInputStream() : connection.getErrorStream();
            if (response == null) return new Response(code, "");
            try (InputStream input = response;
                 ByteArrayOutputStream body = new ByteArrayOutputStream()) {
                byte[] buffer = new byte[1024];
                for (int n; (n = input.read(buffer)) != -1; ) {
                    if (body.size() + n > 4096) throw new IOException("Response too large");
                    body.write(buffer, 0, n);
                }
                return new Response(code, body.toString("UTF-8"));
            }
        } finally {
            connection.disconnect();
        }
    }

    private static String cloudName(String name) {
        int count = Math.min(24, name.codePointCount(0, name.length()));
        return name.substring(0, name.offsetByCodePoints(0, count));
    }

    private static String encode(String value) throws IOException {
        return URLEncoder.encode(value, "UTF-8");
    }

    private static final class Response {
        final int code;
        final String body;

        Response(int code, String body) {
            this.code = code;
            this.body = body;
        }

        JSONObject json() throws Exception {
            return new JSONObject(body);
        }
    }

    private AccountClient() {}
}

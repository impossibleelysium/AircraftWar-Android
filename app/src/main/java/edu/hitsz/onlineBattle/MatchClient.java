package edu.hitsz.onlineBattle;

import android.util.Log;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** 维护一局对战的 TCP 连接，网络回调由读取线程触发。 */
final class MatchClient {
    /** 接收单条 TCP 连接的网络事件，两个方法均由后台读取线程调用。 */
    interface Listener {
        /** 从服务端读到一整行消息时调用，参数是尚未解析的消息。 */
        void onMessageReceived(String message);

        /** 连接失败、对端关闭或网络异常时调用。应用主动关闭时跳过此回调。 */
        void onConnectionClosed();
    }

    private static final int PORT = 8888;
    private static final int CONNECT_TIMEOUT_MS = 5000;

    private final Socket socket = new Socket();
    private final ExecutorService sender = Executors.newSingleThreadExecutor();
    private final String serverHost;
    private final Listener listener;
    private volatile BufferedWriter writer;
    private volatile boolean closedByApp;

    /** 记录本次要连接的服务器地址和网络事件监听器。 */
    MatchClient(String serverHost, Listener listener) {
        this.serverHost = serverHost;
        this.listener = listener;
    }

    /** 在后台发起连接，避免在主线程等待服务端。 */
    void start(String firstMessage) {
        new Thread(() -> readMessages(firstMessage), "match-client").start();
    }

    /** 按行接收服务端消息，直到对端关闭连接或发生网络错误。 */
    private void readMessages(String firstMessage) {
        try (Socket connection = socket) {
            connection.connect(new InetSocketAddress(serverHost, PORT), CONNECT_TIMEOUT_MS);
            connection.setSoTimeout(CONNECT_TIMEOUT_MS);
            BufferedWriter output = new BufferedWriter(new OutputStreamWriter(
                    connection.getOutputStream(), StandardCharsets.UTF_8));
            writeLine(output, firstMessage);
            writer = output;
            BufferedReader reader = new BufferedReader(new InputStreamReader(
                    connection.getInputStream(), StandardCharsets.UTF_8));
            String firstResponse = reader.readLine();
            if (firstResponse == null || closedByApp) {
                return;
            }
            connection.setSoTimeout(0);
            listener.onMessageReceived(firstResponse);

            String message;
            // 主动退出时由发送线程在刷新 QUIT 后关闭 Socket。
            while ((message = reader.readLine()) != null) {
                if (!closedByApp) {
                    listener.onMessageReceived(message);
                }
            }
        } catch (IOException e) {
            if (!closedByApp) {
                Log.w("MatchClient", "对战连接失败", e);
            }
        } finally {
            if (!closedByApp) {
                listener.onConnectionClosed();
            }
        }
    }

    /** 把消息按提交顺序交给同一个后台线程发送。 */
    synchronized void send(String message) {
        BufferedWriter output = writer;
        if (closedByApp || output == null) {
            return;
        }
        sender.execute(() -> {
            try {
                writeLine(output, message);
            } catch (IOException e) {
                if (!closedByApp) {
                    Log.w("MatchClient", "发送对战消息失败", e);
                    disconnectSocket();
                }
            }
        });
    }

    /** 给一条消息加上分隔换行，并立即发出。 */
    private static void writeLine(BufferedWriter output, String message) throws IOException {
        output.write(message);
        output.newLine();
        output.flush();
    }

    /** 发送退出消息后关闭连接，已排队的消息仍按顺序发送。 */
    synchronized void quitAndClose() {
        if (closedByApp) {
            return;
        }
        BufferedWriter output = writer;
        if (output == null) {
            close();
            return;
        }
        closedByApp = true;
        sender.execute(() -> {
            try {
                writeLine(output, "QUIT");
            } catch (IOException e) {
                Log.w("MatchClient", "发送退出消息失败", e);
            } finally {
                disconnectSocket();
            }
        });
        sender.shutdown();
    }

    /** 主动关闭连接，并让阻塞中的读取退出。 */
    synchronized void close() {
        closedByApp = true;
        sender.shutdownNow();
        disconnectSocket();
    }

    /** 关闭 Socket，通知读取线程连接已结束。 */
    private void disconnectSocket() {
        try {
            socket.close();
        } catch (IOException e) {
            Log.w("MatchClient", "关闭对战连接失败", e);
        }
    }
}

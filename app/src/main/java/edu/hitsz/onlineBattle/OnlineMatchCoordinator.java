package edu.hitsz.onlineBattle;

import android.os.Handler;
import android.os.Looper;

/** 协调一次联机对战的匹配、重连、比分上报和结算。调用和回调均在主线程。 */
public final class OnlineMatchCoordinator implements AutoCloseable {
    public static final String DEFAULT_SERVER_HOST = "127.0.0.1";
    private static final int MAX_ATTEMPTS = 3;
    private static final long RETRY_DELAY_MS = 1000;

    public enum SearchState { CONNECTING, WAITING, RECONNECTING, FAILED }

    /** 在主线程接收匹配提示和比分的显示数据。 */
    public interface StatusListener {
        /** 正在连接、等待同难度对手、重连或连接失败时触发。 */
        void onSearchStateChanged(SearchState state, String difficulty);

        /** 提供对手比分、等待结算和对手退出状态。 */
        void onBattleStatusChanged(int opponentScore, boolean waitingForResult, boolean opponentLeft);
    }

    /** 在主线程接收开局、完成结算和意外断开事件。 */
    public interface MatchEventListener {
        /** 收到并确认服务端的 START 难度后触发。 */
        void onMatchStarted(String difficulty);

        /** 收到有效 RESULT 后触发，两个分数依次为本机和对手。 */
        void onMatchResult(int score, int finalOpponentScore, String difficulty);

        /** 对手退出后，本机结束时交付本机成绩。 */
        void onMatchFinishedAfterOpponentLeft(int score, String difficulty);

        /** 对局开始后连接意外断开时触发。 */
        void onMatchDisconnected();
    }

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable retryConnection = this::connect;
    private final String difficulty;
    private final String serverHost;
    private final StatusListener statusListener;
    private final MatchEventListener matchEventListener;
    private MatchClient client;
    private int attempts;
    private int connectionId;
    private boolean waiting;
    private boolean started;
    private Integer localFinalScore;
    private boolean opponentLeft;
    private boolean waitingForResult;
    private int opponentScore;
    private boolean closed;

    public OnlineMatchCoordinator(String difficulty, String serverHost, StatusListener statusListener,
                                  MatchEventListener matchEventListener) {
        this.difficulty = difficulty == null ? "普通" : difficulty;
        this.serverHost = serverHost == null ? DEFAULT_SERVER_HOST : serverHost;
        this.statusListener = statusListener;
        this.matchEventListener = matchEventListener;
    }

    /** 打开匹配页或手动重试时，从首次连接重新计数。 */
    public void startSearch() {
        if (closed || started) {
            return;
        }
        attempts = 0;
        connect();
    }

    /** 创建新连接、注册网络监听器，并发送当前难度的匹配请求。 */
    private void connect() {
        handler.removeCallbacks(retryConnection);
        if (closed || started) {
            return;
        }
        disconnectClient();
        // 每个监听器记住创建时的连接编号，用于识别旧连接排队中的回调。
        final int id = connectionId;
        attempts++;
        waiting = false;
        statusListener.onSearchStateChanged(SearchState.CONNECTING, difficulty);
        // 网络回调来自读取线程。会话状态和界面更新统一交给主线程。
        client = new MatchClient(serverHost, new MatchClient.Listener() {
            /** client每读取一条消息就回调 receive函数 */
            @Override
            public void onMessageReceived(String message) {
                handler.post(() -> receive(id, message));
            }

            @Override
            public void onConnectionClosed() {
                handler.post(() -> onDisconnected(id));
            }
        });
        client.start("JOIN:" + difficulty);
    }

    /** 开局前自动重试，开局后的断开则结束当前会话。 */
    private void onDisconnected(int id) {
        if (closed || id != connectionId) {
            return;
        }
        if (started) {
            close();
            matchEventListener.onMatchDisconnected();
            return;
        }
        disconnectClient();
        if (attempts < MAX_ATTEMPTS) {
            statusListener.onSearchStateChanged(SearchState.RECONNECTING, difficulty);
            handler.postDelayed(retryConnection, RETRY_DELAY_MS);
        } else {
            statusListener.onSearchStateChanged(SearchState.FAILED, difficulty);
        }
    }

    /** client回调，将协议消息转换为页面可以直接处理的事件。 */
    private void receive(int id, String message) {
        if (closed || id != connectionId) {
            return;
        }
        String[] fields = message.split(":", -1);
        if (!started) {
            receiveSearchMessage(id, fields);
        } else {
            receiveGameMessage(fields);
        }
    }

    private void receiveSearchMessage(int id, String[] fields) {
        if (fields.length == 1 && "WAIT".equals(fields[0])) {
            waiting = true;
            statusListener.onSearchStateChanged(SearchState.WAITING, difficulty);
        } else if ("START".equals(fields[0])) {
            if (fields.length == 2 && difficulty.equals(fields[1])) {
                started = true;
                matchEventListener.onMatchStarted(difficulty);
                notifyBattleStatusChanged();
            } else {
                onDisconnected(id);
            }
        } else if (!waiting) {
            onDisconnected(id);
        }
    }

    private void receiveGameMessage(String[] fields) {
        try {
            if (fields.length == 1 && "QUIT".equals(fields[0])) {
                opponentLeft = true;
                // 旧房间已结束。作废连接编号，忽略紧随 QUIT 到来的断线回调。
                close();
                notifyBattleStatusChanged();
                if (localFinalScore != null) {
                    matchEventListener.onMatchFinishedAfterOpponentLeft(localFinalScore, difficulty);
                }
            } else if ("SCORE".equals(fields[0]) && fields.length == 2) {
                opponentScore = Integer.parseInt(fields[1]);
                notifyBattleStatusChanged();
            } else if ("WAIT_RESULT".equals(fields[0]) && fields.length == 1 && localFinalScore != null) {
                waitingForResult = true;
                notifyBattleStatusChanged();
            } else if ("RESULT".equals(fields[0]) && fields.length == 3 && localFinalScore != null) {
                int score = Integer.parseInt(fields[1]); // 最终得分
                int finalOpponentScore = Integer.parseInt(fields[2]); // 对手最终得分
                close();
                opponentScore = finalOpponentScore;
                notifyBattleStatusChanged();
                matchEventListener.onMatchResult(score, finalOpponentScore, difficulty);
            }
        } catch (NumberFormatException ignored) {
            // 忽略不符合约定的分数消息。
        }
    }

    public void sendScore(int score) {
        if (!closed && started && localFinalScore == null) {
            client.send("SCORE:" + score);
        }
    }

    /** 上报本机的最终分数，等待提示由服务端确认。 */
    public void finishGame(int score) {
        if (!started || localFinalScore != null) {
            return;
        }
        if (opponentLeft) {
            localFinalScore = score;
            matchEventListener.onMatchFinishedAfterOpponentLeft(score, difficulty);
        } else if (!closed) {
            localFinalScore = score;
            client.send("END:" + score);
        }
    }

    /** 同时通知比分与是否在等待结算，页面可以直接显示。 */
    private void notifyBattleStatusChanged() {
        statusListener.onBattleStatusChanged(opponentScore, waitingForResult, opponentLeft);
    }

    /** 主动离开已开始的对局，把 QUIT 留给旧连接的发送线程。 */
    public void quitMatch() {
        if (started && !closed) {
            MatchClient leavingClient = client;
            client = null;
            close();
            leavingClient.quitAndClose();
        }
    }

    /** 关闭会话，取消计划中的重试。 */
    @Override
    public void close() {
        closed = true;
        waitingForResult = false;
        handler.removeCallbacks(retryConnection);
        disconnectClient();
    }

    private void disconnectClient() {
        connectionId++;
        if (client != null) {
            client.close();
            client = null;
        }
    }
}

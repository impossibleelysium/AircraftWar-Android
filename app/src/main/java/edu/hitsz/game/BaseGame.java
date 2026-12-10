package edu.hitsz.game;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.SurfaceHolder;
import android.view.SurfaceView;

import edu.hitsz.ImageManager;
import edu.hitsz.application.GameConfig;

import java.util.concurrent.locks.LockSupport;
import java.util.function.IntConsumer;

public class BaseGame extends SurfaceView implements SurfaceHolder.Callback, Runnable {

    private static final long FRAME_INTERVAL_NANOS =
            1_000_000_000L / 60;

    public interface OnGameOverListener {
        void onGameOver(int score, String difficulty);
    }

    private volatile boolean running;
    private volatile boolean paused = false;
    private Thread renderThread;

    private GameWorld world;
    private final String difficulty;
    private OnGameOverListener gameOverListener;
    private boolean gameOverNotified = false;
    private IntConsumer onlineScoreListener;
    private int lastReportedScore;
    private volatile boolean opponentLeft;
    private volatile int latestOpponentScore = GameWorld.NO_OPPONENT_SCORE;

    public void setOnGameOverListener(OnGameOverListener listener) {
        this.gameOverListener = listener;
    }

    /** 注册联机比分回调，开局后统一使用该难度的初始背景。 */
    public void setOnlineScoreListener(IntConsumer listener) {
        onlineScoreListener = listener;
    }

    /** 主线程接收最新的对手分数，由绘制线程在下一帧读取。 */
    public void setOpponentScore(int score) {
        latestOpponentScore = score;
    }

    /** 记录对手退出状态，供绘制线程显示。 */
    public void setOpponentLeft(boolean opponentLeft) {
        this.opponentLeft = opponentLeft;
    }

    /** 打开设置面板时暂停本机世界更新。 */
    public void setPaused(boolean value) {
        paused = value;
    }

    /** 清空当前局，从满血重新开始。 */
    public void restartGame() {
        GameWorld activeWorld = world;
        if (activeWorld == null) {
            return;
        }
        synchronized (activeWorld) {
            activeWorld.reset();
        }
        gameOverNotified = false;
    }

    public String applyLuckyDraw() {
        GameWorld activeWorld = world;
        if (activeWorld == null) {
            return null;
        }
        synchronized (activeWorld) {
            return activeWorld.applyLuckyDraw();
        }
    }

    public void applyShield() {
        GameWorld activeWorld = world;
        if (activeWorld == null) {
            return;
        }
        synchronized (activeWorld) {
            activeWorld.applyShield();
        }
    }

    public boolean applyRevive() {
        return withWorld(GameWorld::applyRevive);
    }

    public boolean hasReviveCharge() {
        return withWorld(GameWorld::hasReviveCharge);
    }

    public boolean reviveUsed() {
        return withWorld(GameWorld::reviveUsed);
    }

    private boolean withWorld(WorldAction action) {
        GameWorld activeWorld = world;
        if (activeWorld == null) {
            return false;
        }
        synchronized (activeWorld) {
            return action.run(activeWorld);
        }
    }

    private interface WorldAction {
        boolean run(GameWorld world);
    }

    private GameWorld createGameWorld() {
        switch (difficulty) {
            case "简单":
                return new EasyGameWorld(getContext());

            case "困难":
                return new HardGameWorld(getContext());

            case "普通":
            default:
                return new NormalGameWorld(getContext());
        }
    }

    public BaseGame(Context context) {
        this(context, null, "普通");
    }

    public BaseGame(Context context, String difficulty) {
        this(context, null, difficulty);
    }

    public BaseGame(Context context, AttributeSet attrs) {
        this(context, attrs, "普通");
    }

    private BaseGame(
            Context context,
            AttributeSet attrs,
            String difficulty
    ) {
        super(context, attrs);

        this.difficulty =
                difficulty == null ? "普通" : difficulty;

        getHolder().addCallback(this);
    }

    @Override
    public void surfaceCreated(SurfaceHolder holder) {
        GameConfig.configureViewport(getWidth(), getHeight());
        ImageManager.init(getContext());
        if (world == null) {
            world = createGameWorld();
        }
        running = true;
        renderThread = new Thread(this, "aircraft-war-render");
        renderThread.start();
    }

    @Override
    public void surfaceChanged(SurfaceHolder holder, int format, int width, int height) {
        GameConfig.configureViewport(width, height);
    }

    @Override
    public void surfaceDestroyed(SurfaceHolder holder) {
        running = false;
        Thread thread = renderThread;
        if (thread == null) {
            return;
        }
        thread.interrupt();

        boolean interrupted = false;
        while (thread.isAlive()) {
            try {
                thread.join();
            } catch (InterruptedException exception) {
                interrupted = true;
            }
        }
        renderThread = null;
        if (interrupted) {
            Thread.currentThread().interrupt();
        }
    }

    @Override
    public void run() {
        SurfaceHolder holder = getHolder();
        GameWorld activeWorld = world;
        if (activeWorld == null) {
            return;
        }

        long lastFrameNanos = System.nanoTime();

        while (running) {
            long frameStartNanos = System.nanoTime();
            float deltaSeconds =
                    (frameStartNanos - lastFrameNanos) / 1_000_000_000f;
            lastFrameNanos = frameStartNanos;

            if (!paused) {
                synchronized (activeWorld) {
                    activeWorld.update(deltaSeconds);
                }

                int currentScore = activeWorld.getScore();
                if (onlineScoreListener != null && currentScore != lastReportedScore) {
                    lastReportedScore = currentScore;
                    post(() -> onlineScoreListener.accept(currentScore));
                }

                if (!gameOverNotified && activeWorld.isGameOver()) {
                    gameOverNotified = true;
                    final int score = activeWorld.getScore();
                    final String gameDifficulty = activeWorld.getDifficulty();

                    post(() -> {
                        if (gameOverListener != null) {
                            gameOverListener.onGameOver(score, gameDifficulty);
                        }
                    });
                }
            }
            Canvas canvas = holder.lockCanvas();
            if (canvas != null) {
                try {
                    canvas.drawColor(Color.BLACK);
                    synchronized (activeWorld) {
                        if (activeWorld.getOpponentScore() != latestOpponentScore) {
                            activeWorld.updateOpponentScore(latestOpponentScore);
                        }
                        activeWorld.setOpponentLeft(opponentLeft);
                        activeWorld.draw(canvas, canvas.getWidth(), canvas.getHeight());
                    }
                } finally {
                    holder.unlockCanvasAndPost(canvas);
                }
            }

            long frameUsedNanos = System.nanoTime() - frameStartNanos;
            long remainingNanos = FRAME_INTERVAL_NANOS - frameUsedNanos;
            if (remainingNanos > 0) {
                LockSupport.parkNanos(remainingNanos);
            }

            if (Thread.currentThread().isInterrupted()) {
                return;
            }
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        GameWorld activeWorld = world;
        if (activeWorld == null) {
            return false;
        }
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_MOVE:
                synchronized (activeWorld) {
                    return activeWorld.onTouchEvent(event, getWidth(), getHeight());
                }
            case MotionEvent.ACTION_UP:
                performClick();
                return true;
            case MotionEvent.ACTION_CANCEL:
                return true;
            default:
                return super.onTouchEvent(event);
        }
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }


}

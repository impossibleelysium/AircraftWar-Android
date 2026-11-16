package edu.hitsz.game;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.SurfaceHolder;
import android.view.SurfaceView;

import edu.hitsz.ImageManager;
import edu.hitsz.aircraft.HeroAircraft;
import edu.hitsz.application.GameConfig;
import android.view.MotionEvent;

public class BaseGame extends SurfaceView implements SurfaceHolder.Callback, Runnable {

    private static final long FRAME_DELAY_MS = 33;

    private final RectF backgroundBounds =
            new RectF(0, 0, GameConfig.WINDOW_WIDTH, GameConfig.WINDOW_HEIGHT);
    private final RectF heroBounds = new RectF();
    private final Paint bitmapPaint = new Paint(Paint.FILTER_BITMAP_FLAG);

    private volatile boolean running;
    private Thread renderThread;

    private final GameWorld world;

    public BaseGame(Context context, AttributeSet attrs) {
        super(context, attrs);
        world = new NormalGameWorld(context);
        getHolder().addCallback(this);
    }

    @Override
    public void surfaceCreated(SurfaceHolder holder) {
        ImageManager.init(getContext());
        running = true;
        renderThread = new Thread(this, "aircraft-war-render");
        renderThread.start();
    }

    @Override
    public void surfaceChanged(SurfaceHolder holder, int format, int width, int height) {
        // drawFrame reads the current dimensions of the locked canvas.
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

        long lastFrameNanos = System.nanoTime();

        while (running) {
            long now = System.nanoTime();
            float deltaSeconds = (now - lastFrameNanos) / 1_000_000_000f;
            lastFrameNanos = now;

            synchronized (world) {
                world.update(deltaSeconds);
            }

            Canvas canvas = holder.lockCanvas();
            if (canvas != null) {
                try {
                    canvas.drawColor(Color.BLACK);
                    synchronized (world) {
                        world.draw(canvas, canvas.getWidth(), canvas.getHeight());
                    }
                } finally {
                    holder.unlockCanvasAndPost(canvas);
                }
            }

            try {
                Thread.sleep(FRAME_DELAY_MS);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_MOVE:
                synchronized (world) {
                    return world.onTouchEvent(event, getWidth(), getHeight());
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

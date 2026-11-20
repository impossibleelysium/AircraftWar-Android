package edu.hitsz.application;

/** Android 端游戏虚拟坐标系的尺寸。 */
public final class GameConfig {
    public static final int WINDOW_WIDTH = 512;
    public static volatile int WINDOW_HEIGHT = 768;

    public static void configureViewport(int viewWidth, int viewHeight) {
        if (viewWidth <= 0 || viewHeight <= 0) {
            return;
        }
        WINDOW_HEIGHT = Math.round(
                WINDOW_WIDTH * viewHeight / (float) viewWidth
        );
    }

    private GameConfig() {
    }
}

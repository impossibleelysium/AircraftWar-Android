package edu.hitsz.music;

import android.content.Context;
import android.media.MediaPlayer;

import edu.hitsz.R;

/**
 * 背景音乐管理器。
 *
 * 只负责 bgm.wav 和 bgm_boss.wav，短音效由 MySoundPool 负责。
 */
public final class MyMediaPlayer {

    private static MediaPlayer player;

    /** 音乐静音开关 */
    private static boolean muted = false;

    /** 是否因为 Activity 生命周期而暂停 */
    private static boolean paused = false;

    private MyMediaPlayer() {
    }

    /** 播放普通背景音乐。 */
    public static synchronized void startBgm(Context context) {
        switchBgm(context, R.raw.bgm);
    }

    /** 播放 Boss 背景音乐。 */
    public static synchronized void startBossBgm(Context context) {
        switchBgm(context, R.raw.bgm_boss);
    }

    /**
     * 切换背景音乐。
     * 先释放旧播放器，再创建新的 MediaPlayer。
     */
    private static void switchBgm(Context context, int resId) {
        releaseCurrent();

        paused = false;
        player = MediaPlayer.create(
                context.getApplicationContext(), resId);

        if (player == null) {
            return;
        }

        player.setLooping(true);
        applyVolume();
        player.start();
    }

    /**
     * 停止背景音乐，但不释放 MediaPlayer。
     * 之后如果要重新播放，建议调用 startBgm()/startBossBgm() 重新创建播放器。
     */
    public static synchronized void stopBgm() {
        if (player != null) {
            try {
                player.stop();
            } catch (IllegalStateException ignored) {
                // 已经停止或释放时忽略
            }
        }
        paused = false;
    }

    /** 音乐开关。true 表示静音。 */
    public static synchronized void setMuted(boolean value) {
        muted = value;
        applyVolume();
    }

    public static synchronized boolean isMuted() {
        return muted;
    }

    /** Activity 进入后台时调用。 */
    public static synchronized void pause() {
        if (player != null && player.isPlaying()) {
            player.pause();
            paused = true;
        }
    }

    /** Activity 回到前台时调用。 */
    public static synchronized void resume() {
        if (player != null && paused) {
            player.start();
            paused = false;
        }
    }

    /** 释放底层音频资源。 */
    public static synchronized void release() {
        releaseCurrent();
        paused = false;
    }

    private static void releaseCurrent() {
        if (player != null) {
            try {
                player.release();
            } catch (Exception ignored) {
                // 释放失败时不影响下次创建
            }
            player = null;
        }
        paused = false;
    }

    private static void applyVolume() {
        if (player == null) {
            return;
        }
        float volume = muted ? 0f : 1f;
        player.setVolume(volume, volume);
    }
}

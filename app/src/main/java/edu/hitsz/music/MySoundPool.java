package edu.hitsz.music;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.SoundPool;

import edu.hitsz.R;

/**
 * 短音效管理器。
 *
 * 负责子弹击中、炸弹爆炸、拾取道具和游戏结束音效。
 */
public final class MySoundPool {

    private static SoundPool soundPool;

    /** 音效静音开关 */
    private static boolean muted = false;

    private static int bulletHitId;
    private static int bombExplosionId;
    private static int getSupplyId;
    private static int gameOverId;

    private MySoundPool() {
    }

    /**
     * 初始化 SoundPool 并加载音效。
     * 建议在游戏开始时调用一次。
     */
    public static synchronized void init(Context context) {
        if (soundPool != null) {
            return;
        }

        AudioAttributes attributes = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();

        soundPool = new SoundPool.Builder()
                .setMaxStreams(4)
                .setAudioAttributes(attributes)
                .build();

        Context app = context.getApplicationContext();
        bulletHitId = soundPool.load(app, R.raw.bullet_hit, 1);
        bombExplosionId = soundPool.load(app, R.raw.bomb_explosion, 1);
        getSupplyId = soundPool.load(app, R.raw.get_supply, 1);
        gameOverId = soundPool.load(app, R.raw.game_over, 1);
    }

    /** 音效开关。true 表示静音。 */
    public static synchronized void setMuted(boolean value) {
        muted = value;
    }

    public static synchronized boolean isMuted() {
        return muted;
    }

    public static void playBulletHit() {
        play(bulletHitId);
    }

    public static void playBombExplosion() {
        play(bombExplosionId);
    }

    public static void playGetSupply() {
        play(getSupplyId);
    }

    public static void playGameOver() {
        play(gameOverId);
    }

    private static void play(int soundId) {
        if (muted || soundPool == null || soundId == 0) {
            return;
        }
        soundPool.play(soundId, 1f, 1f, 1, 0, 1f);
    }

    /** 释放 SoundPool 资源。 */
    public static synchronized void release() {
        if (soundPool != null) {
            soundPool.release();
            soundPool = null;
        }

        bulletHitId = 0;
        bombExplosionId = 0;
        getSupplyId = 0;
        gameOverId = 0;
    }
}

package edu.hitsz;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

/** 使用 Android 资源系统加载游戏图片。 */
public final class ImageManager {

    public static Bitmap BACKGROUND_EASY_IMAGE;
    public static Bitmap BACKGROUND_NORMAL_IMAGE;
    public static Bitmap BACKGROUND_NORMAL2_IMAGE;
    public static Bitmap BACKGROUND_HARD_IMAGE;
    public static Bitmap BACKGROUND_HARD2_IMAGE;

    public static Bitmap HERO_IMAGE;
    public static Bitmap HERO_BULLET_IMAGE;
    public static Bitmap ENEMY_BULLET_IMAGE;

    public static Bitmap MOB_ENEMY_IMAGE;
    public static Bitmap ELITE_ENEMY_IMAGE;
    public static Bitmap ELITE_PRO_ENEMY_IMAGE;
    public static Bitmap ELITE_PLUS_ENEMY_IMAGE;
    public static Bitmap BOSS_ENEMY_IMAGE;

    public static Bitmap PROP_BLOOD_IMAGE;
    public static Bitmap PROP_BOMB_IMAGE;
    public static Bitmap PROP_BULLET_IMAGE;
    public static Bitmap PROP_BULLET_PLUS_IMAGE;
    public static Bitmap PROP_FREEZE_IMAGE;

    private static boolean initialized = false;

    private ImageManager() {
    }

    public static synchronized void init(Context context) {
        if (initialized) {
            return;
        }
        Context app = context.getApplicationContext();
        BACKGROUND_EASY_IMAGE = load(app, R.drawable.bg);
        BACKGROUND_NORMAL_IMAGE = load(app, R.drawable.bg2);
        BACKGROUND_HARD_IMAGE = load(app, R.drawable.bg3);
        BACKGROUND_NORMAL2_IMAGE = load(app, R.drawable.bg4);
        BACKGROUND_HARD2_IMAGE = load(app, R.drawable.bg5);

        HERO_IMAGE = load(app, R.drawable.hero);
        MOB_ENEMY_IMAGE = load(app, R.drawable.mob);
        ELITE_ENEMY_IMAGE = load(app, R.drawable.elite);
        ELITE_PRO_ENEMY_IMAGE = load(app, R.drawable.elite_pro);
        ELITE_PLUS_ENEMY_IMAGE = load(app, R.drawable.elite_plus);
        BOSS_ENEMY_IMAGE = load(app, R.drawable.boss);

        HERO_BULLET_IMAGE = load(app, R.drawable.bullet_hero);
        ENEMY_BULLET_IMAGE = load(app, R.drawable.bullet_enemy);

        PROP_BLOOD_IMAGE = load(app, R.drawable.prop_blood);
        PROP_BOMB_IMAGE = load(app, R.drawable.prop_bomb);
        PROP_BULLET_IMAGE = load(app, R.drawable.prop_bullet);
        PROP_BULLET_PLUS_IMAGE = load(app, R.drawable.prop_bullet_plus);
        PROP_FREEZE_IMAGE = load(app, R.drawable.prop_freeze);

        initialized = true;
    }

    private static Bitmap load(Context context, int resId) {
        return BitmapFactory.decodeResource(context.getResources(), resId);
    }

    public static Bitmap getBackgroundByDifficulty(String difficulty) {
        switch (difficulty) {
            case "简单":
                return BACKGROUND_EASY_IMAGE;
            case "普通":
                return BACKGROUND_NORMAL_IMAGE;
            case "困难":
                return BACKGROUND_HARD_IMAGE;
            default:
                return BACKGROUND_NORMAL_IMAGE;
        }
    }
}

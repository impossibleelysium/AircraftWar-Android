// app/src/main/java/edu/hitsz/game/GameWorld.java
package edu.hitsz.game;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.MotionEvent;

import androidx.core.content.res.ResourcesCompat;

import java.util.Arrays;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

import edu.hitsz.ImageManager;
import edu.hitsz.R;
import edu.hitsz.aircraft.BossEnemy;
import edu.hitsz.aircraft.EnemyAircraft;
import edu.hitsz.aircraft.HeroAircraft;
import edu.hitsz.application.GameConfig;
import edu.hitsz.basic.AbstractFlyingObject;
import edu.hitsz.bullet.BaseBullet;
import edu.hitsz.factory.EnemyFactory;
import edu.hitsz.factory.EliteEnemyFactory;
import edu.hitsz.factory.ElitePlusEnemyFactory;
import edu.hitsz.factory.EliteProEnemyFactory;
import edu.hitsz.factory.MobEnemyFactory;
import edu.hitsz.music.MyMediaPlayer;
import edu.hitsz.music.MySoundPool;
import edu.hitsz.observer.BombSubject;
import edu.hitsz.observer.FreezeSubject;
import edu.hitsz.prop.AbstractProp;
import edu.hitsz.prop.PropBomb;
import edu.hitsz.prop.PropBullet;
import edu.hitsz.prop.PropBulletPlus;
import edu.hitsz.prop.PropFactory;
import edu.hitsz.prop.PropFreeze;
import edu.hitsz.util.CoinStore;

public abstract class GameWorld {

    // 保留原版每 40ms 一次的生成、射击和碰撞节奏。
    protected static final float TIME_INTERVAL = 0.04f;
    /** 1=科技徽章 2=极简 3=金色战利品 */
    private static final int SCORE_STYLE = 3;
    static final int NO_OPPONENT_SCORE = -1;

    private static final float SCORE_TOP = 10f;
    private static final float SCORE_RIGHT = GameConfig.WINDOW_WIDTH - 12f;
    private static final float SCORE_PADDING = 12f;
    private static final float SCORE_LABEL_GAP = 10f;
    private static final float SCORE_LABEL_SIZE = 20f;
    private static final float SCORE_VALUE_SIZE = 24f;
    private static final float SCORE_PULSE_SCALE = 0.22f;
    private static final float ONLINE_SCORE_MIN_WIDTH = 152f;
    private static final float ONLINE_SCORE_HEIGHT = 48f;
    private static final float ONLINE_VERSUS_HEIGHT = 40f;
    private static final Typeface SCORE_LABEL_FONT = Typeface.create("sans-serif", Typeface.NORMAL);
    private static final Typeface SCORE_VALUE_FONT =
            Typeface.create("sans-serif-condensed", Typeface.BOLD);

    protected final String difficulty;
    protected final HeroAircraft heroAircraft;
    protected final List<EnemyAircraft> enemyAircrafts = new LinkedList<>();
    protected final List<BaseBullet> heroBullets = new LinkedList<>();
    protected final List<BaseBullet> enemyBullets = new LinkedList<>();
    protected final List<AbstractProp> props = new LinkedList<>();
    protected final Map<EnemyAircraft, Integer> enemyShootCounters = new HashMap<>();

    protected List<EnemyFactory> enemyFactories;
    protected int enemyMaxNumber;
    protected double enemySpawnCycle;
    protected double heroShootCycle = 20;
    protected double enemyShootCycle = 80;
    protected int bossScoreThreshold;

    protected int enemySpawnCounter = 0;
    protected int heroShootCounter = 0;
    protected int score = 0;
    protected boolean gameOverFlag = false;
    protected boolean bossExists = false;
    protected int difficultyTimer = 0;
    protected int nextBossScore = -1;
    protected boolean backgroundSwitched = false;
    private boolean fixedBackground;
    protected float backGroundTop = 0;

    protected Bitmap backgroundImage;
    private final Context context;
    private final String yourScoreLabel;
    private final String opponentScoreLabel;
    private final String opponentLeftLabel;
    private boolean opponentLeft;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint heartFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint heartStrokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint scorePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint buffPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bossBarPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shieldPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private Bitmap shieldIcon;
    private final RectF shieldRect = new RectF();
    private final Shader bossBarGradient;
    private final Path bossBarPath = new Path();
    private final Path bossFillPath = new Path();
    private Typeface bossPercentTypeface;
    private final Path heartPath = new Path();
    private final Random random = new Random();
    private float accumulator = 0f;

    private float scorePulseTime = 0f;
    private int opponentScore = NO_OPPONENT_SCORE;
    private float opponentScorePulseTime;
    private float bossFlashTime = 0f;

    // Boss 血条状态
    private float bossBarAlpha = 0f;
    private float bossHpRatio = 0f;
    private float bossHpShown = 0f;
    private float bossBarFlashTime = 0f;
    private int bossLastHp = -1;
    private int bossHpNow = 0;
    private int bossHpMax = 1;
    private float bossDamageHold = 0f;

    private int lastCoinScore = 0;
    private float shieldTime = 0f;
    private float shieldAngle = 0f;
    private int reviveCharges = 0;
    private boolean revivedThisGame = false;
    private final List<BuffTimer> activeBuffs = new ArrayList<>();
    private final List<FloatingScore> floatingScores = new ArrayList<>();

    private static final float SCORE_PULSE_DURATION = 0.18f;
    private static final float BOSS_FLASH_DURATION = 0.8f;
    private static final float FLOATING_SCORE_LIFE = 0.8f;

    private static final int BUFF_SCATTER = 1;
    private static final int BUFF_CIRCLE = 2;
    private static final int BUFF_FREEZE = 3;

    private static final float BOSS_BAR_HEIGHT = 7f;
    private static final float BOSS_BAR_WIDTH_RATIO = 4f / 9f;
    private static final float BOSS_BAR_RIGHT_MARGIN = 16f;
    private static final float BOSS_BAR_BOTTOM_MARGIN = 52f;
    private static final int BOSS_BAR_CELLS = 4;
    private static final float BOSS_BAR_SLANT = 6f;
    private static final float BOSS_BAR_DAMAGE_HOLD = 0.3f;
    private static final float BOSS_BAR_FADE_SPEED = 9f;
    private static final float BOSS_BAR_DRAIN_SPEED = 0.5f;
    private static final float BOSS_BAR_FLASH_TIME = 0.18f;

    // 本地商城
    private static final int PRICE_LUCKY_DRAW = 1;
    private static final int PRICE_SHIELD = 3;
    private static final int PRICE_REVIVE = 5;
    private static final float SHIELD_DURATION = 10f;
    private static final float SHIELD_ORBIT_RADIUS = 62f;
    private static final float SHIELD_ICON_RADIUS = 14f;
    private static final int COIN_PER_SCORE = 100;

    protected GameWorld(Context context, String difficulty) {
        this.context = context.getApplicationContext();
        this.difficulty = difficulty;
        yourScoreLabel = context.getString(R.string.your_score_label);
        opponentScoreLabel = context.getString(R.string.opponent_score_label);
        opponentLeftLabel = context.getString(R.string.match_opponent_left);
        ImageManager.init(context);
        shieldIcon = BitmapFactory.decodeResource(
                context.getResources(), R.drawable.shield_hit);
        shieldPaint.setFilterBitmap(true);

        EnemyAircraft.resetBonus();
        HeroAircraft.resetBonus();
        heroAircraft = HeroAircraft.getInstance();
        heroAircraft.reset();

        backgroundImage = ImageManager.getBackgroundByDifficulty(difficulty);
        paint.setFilterBitmap(true);
        bossPercentTypeface = ResourcesCompat.getFont(
                this.context, R.font.mgs_metalgear);
        bossBarGradient = new LinearGradient(
                GameConfig.WINDOW_WIDTH - BOSS_BAR_RIGHT_MARGIN
                        - GameConfig.WINDOW_WIDTH * BOSS_BAR_WIDTH_RATIO, 0f,
                GameConfig.WINDOW_WIDTH - BOSS_BAR_RIGHT_MARGIN, 0f,
                0xFFFFD54F, 0xFFFFA000,
                Shader.TileMode.CLAMP);
        initSettings();

        MySoundPool.init(this.context);
        MyMediaPlayer.startBgm(this.context);
    }

    protected abstract void initSettings();

    protected abstract boolean canSpawnBoss();

    protected abstract int getBossHp();

    protected abstract void increaseDifficulty();

    protected void resetExtraState() {
    }

    /**
     * deltaSeconds 单位是秒，不是毫秒。
     */
    public void update(float deltaSeconds) {
        float frameSeconds = Math.min(deltaSeconds, 0.05f);
        // 本机结束后仍继续播放对手涨分动画。
        opponentScorePulseTime = Math.max(0f, opponentScorePulseTime - frameSeconds);
        if (gameOverFlag) {
            return;
        }

        float movementScale = frameSeconds / TIME_INTERVAL;

        updateEffects(frameSeconds);

        bulletsMoveAction(movementScale);
        aircraftsMoveAction(movementScale);
        propsMoveAction(movementScale);

        backGroundTop += movementScale;
        if (backGroundTop >= GameConfig.WINDOW_HEIGHT) {
            backGroundTop -= GameConfig.WINDOW_HEIGHT;
        }

        accumulator += frameSeconds;

        while (accumulator >= TIME_INTERVAL) {
            step();
            accumulator -= TIME_INTERVAL;
            if (gameOverFlag) {
                break;
            }
        }
    }

    /** 绘制线程接收当前比分，联机开局显示零分时跳过放大动画。 */
    int getOpponentScore() {
        return opponentScore;
    }

    void setOpponentLeft(boolean opponentLeft) {
        this.opponentLeft = opponentLeft;
    }

    void updateOpponentScore(int latestScore) {
        if (opponentScore != NO_OPPONENT_SCORE && latestScore > opponentScore) {
            opponentScorePulseTime = SCORE_PULSE_DURATION;
        }
        opponentScore = latestScore;
    }

    private void updateEffects(float deltaSeconds) {
        updateBossBar(deltaSeconds);

        if (shieldTime > 0f) {
            shieldTime = Math.max(0f, shieldTime - deltaSeconds);
            shieldAngle += deltaSeconds * 2.4f;
        }

        if (scorePulseTime > 0f) {
            scorePulseTime = Math.max(0f, scorePulseTime - deltaSeconds);
        }
        if (bossFlashTime > 0f) {
            bossFlashTime = Math.max(0f, bossFlashTime - deltaSeconds);
        }
        Iterator<BuffTimer> buffIterator = activeBuffs.iterator();
        while (buffIterator.hasNext()) {
            BuffTimer buff = buffIterator.next();
            buff.remaining -= deltaSeconds;
            if (buff.remaining <= 0f) {
                buffIterator.remove();
            }
        }

        Iterator<FloatingScore> iterator = floatingScores.iterator();
        while (iterator.hasNext()) {
            FloatingScore item = iterator.next();
            item.life -= deltaSeconds;
            item.y -= 34f * deltaSeconds;
            if (item.life <= 0f) {
                iterator.remove();
            }
        }
    }

    // ================= Boss 血条 =================

    private void updateBossBar(float deltaSeconds) {
        BossEnemy boss = findBoss();

        if (boss != null) {
            if (bossLastHp < 0) {
                // 新 Boss 出现，血条从满格开始
                bossHpShown = 1f;
            } else if (boss.getHp() < bossLastHp) {
                bossBarFlashTime = BOSS_BAR_FLASH_TIME;
                // 刚受到的伤害，红色残段先保留一秒
                bossDamageHold = BOSS_BAR_DAMAGE_HOLD;
            }
            bossLastHp = boss.getHp();

            int maxHp = Math.max(1, boss.getMaxHp());
            bossHpMax = maxHp;
            bossHpNow = Math.max(0, boss.getHp());
            bossHpRatio = Math.max(0f, Math.min(1f,
                    bossHpNow / (float) maxHp));

            if (bossHpShown < bossHpRatio) {
                bossHpShown = bossHpRatio;
            }
            if (bossDamageHold > 0f) {
                bossDamageHold = Math.max(0f,
                        bossDamageHold - deltaSeconds);
            } else {
                // 一秒后红色残段快速收掉
                bossHpShown = Math.max(bossHpRatio,
                        bossHpShown - BOSS_BAR_DRAIN_SPEED * 5f * deltaSeconds);
            }
        } else {
            // Boss 被击毁：血条快速抽干，再整体淡出
            bossHpRatio = Math.max(0f,
                    bossHpRatio - BOSS_BAR_DRAIN_SPEED * 7f * deltaSeconds);
            bossHpShown = Math.max(0f,
                    bossHpShown - BOSS_BAR_DRAIN_SPEED * 2f * deltaSeconds);
            bossDamageHold = 0f;
        }

        float targetAlpha = boss != null ? 1f : 0f;
        bossBarAlpha += (targetAlpha - bossBarAlpha)
                * Math.min(1f, BOSS_BAR_FADE_SPEED * deltaSeconds);

        if (bossBarAlpha < 0.02f) {
            bossBarAlpha = 0f;
            bossHpRatio = 0f;
            bossHpShown = 0f;
            bossLastHp = -1;
        }

        bossBarFlashTime = Math.max(0f,
                bossBarFlashTime - deltaSeconds);
    }

    private BossEnemy findBoss() {
        for (EnemyAircraft enemy : enemyAircrafts) {
            if (enemy instanceof BossEnemy && !enemy.notValid()) {
                return (BossEnemy) enemy;
            }
        }
        return null;
    }

    private void drawBossHealthBar(Canvas canvas) {
        if (bossBarAlpha <= 0.01f) {
            return;
        }

        float alpha = Math.min(1f, bossBarAlpha);
        float width = GameConfig.WINDOW_WIDTH * BOSS_BAR_WIDTH_RATIO;
        float left = GameConfig.WINDOW_WIDTH - BOSS_BAR_RIGHT_MARGIN - width;
        float bottom = GameConfig.WINDOW_HEIGHT - BOSS_BAR_BOTTOM_MARGIN;
        float top = bottom - BOSS_BAR_HEIGHT;
        float slant = BOSS_BAR_SLANT;

        buildBossBarPath(left, top, bottom, width, slant);

        drawBossPercent(canvas, left, top - 8f, alpha);

        // 空槽
        bossBarPaint.setStyle(Paint.Style.FILL);
        bossBarPaint.setColor(fadeColor(0xD9000000, alpha));
        canvas.drawPath(bossBarPath, bossBarPaint);

        float shown = Math.max(0f, Math.min(1f, bossHpShown));
        float ratio = Math.max(0f, Math.min(1f, bossHpRatio));

        // 一秒内受到的伤害：红色
        if (shown > ratio + 0.001f) {
            buildBossFillPath(left, top, bottom, width, slant,
                    ratio, shown);
            bossBarPaint.setColor(fadeColor(0xFFFF3D00, alpha));
            canvas.drawPath(bossFillPath, bossBarPaint);
        }

        // 当前血量
        if (ratio > 0.002f) {
            buildBossFillPath(left, top, bottom, width, slant,
                    0f, ratio);
            bossBarPaint.setShader(bossBarGradient);
            bossBarPaint.setAlpha((int) (255f * alpha));
            canvas.drawPath(bossFillPath, bossBarPaint);
            bossBarPaint.setShader(null);
            bossBarPaint.setAlpha(255);
        }

        // 斜向分割线
        bossBarPaint.setStyle(Paint.Style.STROKE);
        bossBarPaint.setStrokeWidth(1f);
        bossBarPaint.setColor(fadeColor(0x59000000, alpha));
        canvas.save();
        canvas.clipPath(bossBarPath);
        for (int i = 1; i < BOSS_BAR_CELLS; i++) {
            float f = i / (float) BOSS_BAR_CELLS;
            float topX = left + slant + (width - slant) * f;
            float bottomX = left + (width - slant) * f;
            canvas.drawLine(topX, top, bottomX, bottom, bossBarPaint);
        }
        canvas.restore();

        // 外框
        bossBarPaint.setStrokeWidth(1.2f);
        bossBarPaint.setColor(fadeColor(0xB3CFE8FF, alpha));
        canvas.drawPath(bossBarPath, bossBarPaint);
        bossBarPaint.setStyle(Paint.Style.FILL);
    }

    /** 整条血条是平行四边形，内部用斜线分格。 */
    private void buildBossBarPath(float left, float top, float bottom,
                                  float width, float slant) {
        bossBarPath.reset();
        bossBarPath.moveTo(left + slant, top);
        bossBarPath.lineTo(left + width, top);
        bossBarPath.lineTo(left + width - slant, bottom);
        bossBarPath.lineTo(left, bottom);
        bossBarPath.close();
    }

    /** 从 from 到 to 的一段，两端都是斜边。 */
    private void buildBossFillPath(float left, float top, float bottom,
                                   float width, float slant,
                                   float from, float to) {
        float usable = width - slant;
        bossFillPath.reset();
        bossFillPath.moveTo(left + slant + usable * from, top);
        bossFillPath.lineTo(left + slant + usable * to, top);
        bossFillPath.lineTo(left + usable * to, bottom);
        bossFillPath.lineTo(left + usable * from, bottom);
        bossFillPath.close();
    }

    /** 百分比：粗斜体、金色描黑边，参照灾厄截图。 */
    private void drawBossPercent(Canvas canvas, float x, float y,
                                 float alpha) {
        String text = String.format(Locale.US, "%.1f%%",
                bossHpRatio * 100f);
        Typeface pixels = bossPercentTypeface != null
                ? bossPercentTypeface
                : Typeface.create("monospace", Typeface.BOLD);

        bossBarPaint.setTypeface(pixels);
        bossBarPaint.setTextSize(14f);
        bossBarPaint.setTextAlign(Paint.Align.LEFT);

        bossBarPaint.setStyle(Paint.Style.FILL);
        bossBarPaint.setColor(fadeColor(0xFFFFCF2E, alpha));
        canvas.drawText(text, x, y, bossBarPaint);
    }

    private int fadeColor(int color, float factor) {
        int alpha = (int) (((color >>> 24) & 0xFF) * factor);
        return (color & 0x00FFFFFF) | (alpha << 24);
    }

    private void addScore(int points, float x, float y, boolean boss) {
        score += points;
        int coinLevel = score / COIN_PER_SCORE;
        while (lastCoinScore < coinLevel) {
            lastCoinScore++;
            CoinStore.add(context, 1);
        }
        scorePulseTime = SCORE_PULSE_DURATION;
        floatingScores.add(new FloatingScore(
                "+" + points, x, y, FLOATING_SCORE_LIFE));

        if (boss) {
            bossFlashTime = BOSS_FLASH_DURATION;
        }
    }

    // ================= 本地商城 =================

    /** 当前金币余额。 */
    synchronized int coinBalance() {
        return CoinStore.get(context);
    }

    /** 幸运抽奖：花 1 币，从现有道具池随机抽一个，返回抽到的道具名。 */
    synchronized String buyLuckyDraw() {
        if (!CoinStore.spend(context, PRICE_LUCKY_DRAW)) {
            return null;
        }
        String[] types = {"Blood", "Bullet", "BulletPlus", "Bomb", "Freeze"};
        String type = types[random.nextInt(types.length)];
        try {
            props.add(PropFactory.createProp(type,
                    Math.round(heroAircraft.getPreciseLocationX()),
                    Math.round(heroAircraft.getPreciseLocationY()),
                    0, 0));
        } catch (IllegalAccessException e) {
            CoinStore.add(context, PRICE_LUCKY_DRAW);
            return null;
        }
        return propLabel(type);
    }

    /** 抽奖结果的中文名。 */
    private static String propLabel(String type) {
        switch (type) {
            case "Blood":
                return "回血道具";
            case "Bullet":
                return "散射道具";
            case "BulletPlus":
                return "环形弹幕";
            case "Bomb":
                return "炸弹";
            case "Freeze":
                return "冻结";
            default:
                return type;
        }
    }

    /** hit 的庇护：花 3 币，三个无敌图标环绕 10 秒挡子弹。 */
    synchronized boolean buyShield() {
        if (!CoinStore.spend(context, PRICE_SHIELD)) {
            return false;
        }
        shieldTime = SHIELD_DURATION;
        shieldAngle = 0f;
        return true;
    }

    /** 复活券：花 5 币，本局死亡时自动复活一次。 */
    synchronized boolean buyRevive() {
        if (revivedThisGame || reviveCharges > 0) {
            return false;
        }
        if (!CoinStore.spend(context, PRICE_REVIVE)) {
            return false;
        }
        reviveCharges = 1;
        return true;
    }

    synchronized boolean hasReviveCharge() {
        return reviveCharges > 0;
    }

    synchronized boolean reviveUsed() {
        return revivedThisGame;
    }

    /** 子弹是否撞在三个环绕图标之一上。 */
    private boolean blockedByShield(BaseBullet bullet) {
        float heroX = heroAircraft.getPreciseLocationX();
        float heroY = heroAircraft.getPreciseLocationY();
        float limit = SHIELD_ICON_RADIUS
                + Math.max(1f, bullet.getWidth() / 2f);

        for (int i = 0; i < 3; i++) {
            double angle = shieldAngle + i * (2 * Math.PI / 3);
            float iconX = heroX + (float) Math.cos(angle) * SHIELD_ORBIT_RADIUS;
            float iconY = heroY + (float) Math.sin(angle) * SHIELD_ORBIT_RADIUS;
            float dx = bullet.getPreciseLocationX() - iconX;
            float dy = bullet.getPreciseLocationY() - iconY;
            if (dx * dx + dy * dy <= limit * limit) {
                return true;
            }
        }
        return false;
    }

    /** 画三个环绕的无敌图标。 */
    private void drawShield(Canvas canvas) {
        if (shieldTime <= 0f || heroAircraft.notValid()) {
            return;
        }
        float alpha = shieldTime < 1.5f
                ? (float) (0.45 + 0.55 * Math.abs(Math.sin(shieldTime * 12f)))
                : 1f;
        float heroX = heroAircraft.getPreciseLocationX();
        float heroY = heroAircraft.getPreciseLocationY();

        if (shieldIcon == null) {
            return;
        }
        float bubbleRadius = SHIELD_ICON_RADIUS + 5f;
        float iconWidth = bubbleRadius * 1.9f;
        float iconHeight = iconWidth * shieldIcon.getHeight()
                / (float) shieldIcon.getWidth();
        int bubbleAlpha = (int) (220 * alpha);
        int iconAlpha = (int) (255 * alpha);

        for (int i = 0; i < 3; i++) {
            double angle = shieldAngle + i * (2 * Math.PI / 3);
            float iconX = heroX + (float) Math.cos(angle) * SHIELD_ORBIT_RADIUS;
            float iconY = heroY + (float) Math.sin(angle) * SHIELD_ORBIT_RADIUS;

            // 深色底 + 青色描边，保证浅色背景上也能看清校徽
            shieldPaint.setStyle(Paint.Style.FILL);
            shieldPaint.setColor(0xCC06122C);
            shieldPaint.setAlpha(bubbleAlpha);
            canvas.drawCircle(iconX, iconY, bubbleRadius, shieldPaint);

            shieldPaint.setStyle(Paint.Style.STROKE);
            shieldPaint.setStrokeWidth(1.8f);
            shieldPaint.setColor(0xFF64E6FA);
            shieldPaint.setAlpha(bubbleAlpha);
            canvas.drawCircle(iconX, iconY, bubbleRadius, shieldPaint);

            shieldPaint.setStyle(Paint.Style.FILL);
            shieldPaint.setAlpha(iconAlpha);
            shieldRect.set(iconX - iconWidth / 2f, iconY - iconHeight / 2f,
                    iconX + iconWidth / 2f, iconY + iconHeight / 2f);
            canvas.drawBitmap(shieldIcon, null, shieldRect, shieldPaint);
        }
        shieldPaint.setAlpha(255);
    }

    private void startBuff(int type, float seconds) {
        // 商城购买的道具最终也走这里的 Buff 计时
        if (type == BUFF_SCATTER || type == BUFF_CIRCLE) {
            // 散射和环形占用同一个射击 Buff 槽位
            activeBuffs.removeIf(buff ->
                    buff.type == BUFF_SCATTER
                            || buff.type == BUFF_CIRCLE);
        } else {
            for (BuffTimer buff : activeBuffs) {
                if (buff.type == type) {
                    buff.remaining = seconds;
                    buff.total = seconds;
                    return;
                }
            }
        }

        Bitmap icon;
        String label;
        if (type == BUFF_CIRCLE) {
            icon = ImageManager.PROP_BULLET_PLUS_IMAGE;
            label = "环形";
        } else if (type == BUFF_FREEZE) {
            icon = ImageManager.PROP_FREEZE_IMAGE;
            label = "冻结";
        } else {
            icon = ImageManager.PROP_BULLET_IMAGE;
            label = "散射";
        }

        activeBuffs.add(new BuffTimer(type, seconds, icon, label));
    }

    private void step() {
        increaseDifficulty();

        // 敌机生成
        enemySpawnCounter++;
        if (enemySpawnCounter >= enemySpawnCycle) {
            enemySpawnCounter = 0;
            if (enemyAircrafts.size() < enemyMaxNumber) {
                int type = random.nextInt(enemyFactories.size());
                EnemyFactory factory = enemyFactories.get(type);
                enemyAircrafts.add(factory.createEnemy());
            }
        }

        shootAction();
        checkBossSpawn();
        crashCheckAction();
        postProcessAction();
        checkResultAction();

    }

    private void shootAction() {
        heroShootCounter++;
        if (heroShootCounter >= heroShootCycle) {
            heroShootCounter = 0;
            heroBullets.addAll(heroAircraft.shoot());
        }

        // 敌机独立射击冷却
        for (EnemyAircraft enemy : enemyAircrafts) {
            int counter = enemyShootCounters.getOrDefault(enemy, 0);
            counter++;
            if (counter >= enemyShootCycle) {
                enemyBullets.addAll(enemy.shoot());
                counter = 0;
            }
            enemyShootCounters.put(enemy, counter);
        }
    }

    private void bulletsMoveAction(float movementScale) {
        for (BaseBullet bullet : heroBullets) {
            bullet.forward(movementScale);
        }
        for (BaseBullet bullet : enemyBullets) {
            bullet.forward(movementScale);
        }
    }

    private void aircraftsMoveAction(float movementScale) {
        for (EnemyAircraft enemy : enemyAircrafts) {
            enemy.forward(movementScale);
        }
    }

    private void propsMoveAction(float movementScale) {
        for (AbstractProp prop : props) {
            prop.forward(movementScale);
        }
    }

    private void checkBossSpawn() {
        if (nextBossScore == -1) {
            nextBossScore = bossScoreThreshold;
        }
        if (!bossExists && canSpawnBoss() && score >= nextBossScore) {
            int[] values = {-3, -2, -1, 1, 2, 3};
            BossEnemy boss = new BossEnemy(
                    GameConfig.WINDOW_WIDTH / 2,
                    ImageManager.BOSS_ENEMY_IMAGE.getHeight() / 2,
                    values[random.nextInt(values.length)],
                    0,
                    getBossHp());
            enemyAircrafts.add(boss);
            bossExists = true;
            MyMediaPlayer.startBossBgm(context);
        }
    }

    private void crashCheckAction() {
        // hit 的庇护：环绕图标先挡子弹
        if (shieldTime > 0f) {
            for (BaseBullet bullet : enemyBullets) {
                if (!bullet.notValid() && blockedByShield(bullet)) {
                    bullet.vanish();
                    MySoundPool.playBulletHit();
                }
            }
        }

        // 敌机子弹攻击英雄机
        for (BaseBullet bullet : enemyBullets) {
            if (bullet.notValid()) {
                continue;
            }
            if (heroAircraft.crash(bullet)) {
                heroAircraft.decreaseHp(bullet.getPower());
                bullet.vanish();
                MySoundPool.playBulletHit();
            }
        }

        // 英雄机子弹攻击敌机
        for (BaseBullet bullet : heroBullets) {
            if (bullet.notValid()) {
                continue;
            }
            for (EnemyAircraft enemy : enemyAircrafts) {
                if (enemy.notValid()) {
                    continue;
                }
                if (enemy.crash(bullet)) {
                    enemy.decreaseHp(bullet.getPower());
                    bullet.vanish();
                    MySoundPool.playBulletHit();

                    if (enemy.notValid()) {
                        addScore(enemy.getScore(),
                                enemy.getLocationX(),
                                enemy.getLocationY(),
                                enemy instanceof BossEnemy);

                        if (enemy instanceof BossEnemy) {
                            bossExists = false;
                            nextBossScore += 1000;
                            MyMediaPlayer.startBgm(context);
                            String[] types = ((BossEnemy) enemy).getDropPropTypes();
                            for (int i = 0; i < 3; i++) {
                                String type = types[random.nextInt(types.length)];
                                try {
                                    props.add(PropFactory.createProp(
                                            type,
                                            enemy.getLocationX(),
                                            enemy.getLocationY(),
                                            0, 5));
                                } catch (IllegalAccessException e) {
                                    e.printStackTrace();
                                }
                            }
                        } else {
                            AbstractProp prop = enemy.dropProp();
                            if (prop != null) {
                                props.add(prop);
                            }
                        }
                    }
                }
            }
        }

        // 英雄机与敌机相撞
        // 原版这段在子弹循环内，这里修正为独立检查
        for (EnemyAircraft enemy : enemyAircrafts) {
            if (!enemy.notValid()
                    && (enemy.crash(heroAircraft) || heroAircraft.crash(enemy))) {
                enemy.vanish();
                heroAircraft.decreaseHp(Integer.MAX_VALUE);
            }
        }

        // 英雄机拾取道具
        Iterator<AbstractProp> propIterator = props.iterator();
        while (propIterator.hasNext()) {
            AbstractProp prop = propIterator.next();
            if (!heroAircraft.crash(prop)) {
                continue;
            }

            if (prop instanceof PropBomb) {
                MySoundPool.playBombExplosion();
                BombSubject bombSubject = new BombSubject();
                for (EnemyAircraft enemy : enemyAircrafts) {
                    bombSubject.addObserver(enemy);
                }
                for (BaseBullet bullet : enemyBullets) {
                    bombSubject.addObserver(bullet);
                }
                bombSubject.trigger();

                Iterator<EnemyAircraft> enemyIterator = enemyAircrafts.iterator();
                while (enemyIterator.hasNext()) {
                    EnemyAircraft enemy = enemyIterator.next();
                    if (enemy.notValid()) {
                        addScore(enemy.getScore(),
                                enemy.getLocationX(),
                                enemy.getLocationY(),
                                enemy instanceof BossEnemy);
                        enemyIterator.remove();
                    }
                }
            } else if (prop instanceof PropFreeze) {
                MySoundPool.playGetSupply();
                startBuff(BUFF_FREEZE, 5f);
                FreezeSubject freezeSubject = new FreezeSubject();
                for (EnemyAircraft enemy : enemyAircrafts) {
                    freezeSubject.addObserver(enemy);
                }
                for (BaseBullet bullet : enemyBullets) {
                    freezeSubject.addObserver(bullet);
                }
                freezeSubject.trigger();
            } else {
                MySoundPool.playGetSupply();
                if (prop instanceof PropBullet) {
                    startBuff(BUFF_SCATTER, 15f);
                } else if (prop instanceof PropBulletPlus) {
                    startBuff(BUFF_CIRCLE, 8f);
                }
                prop.effect(heroAircraft);
            }

            prop.vanish();
            propIterator.remove();
        }

        // 分数达到 2000 切换背景
        if (!fixedBackground && !backgroundSwitched && score >= 2000) {
            if ("普通".equals(difficulty)) {
                backgroundImage = ImageManager.BACKGROUND_NORMAL2_IMAGE;
            } else if ("困难".equals(difficulty)) {
                backgroundImage = ImageManager.BACKGROUND_HARD2_IMAGE;
            }
            backgroundSwitched = true;
        }
    }

    private void postProcessAction() {
        enemyBullets.removeIf(AbstractFlyingObject::notValid);
        heroBullets.removeIf(AbstractFlyingObject::notValid);
        enemyAircrafts.removeIf(AbstractFlyingObject::notValid);
        props.removeIf(AbstractFlyingObject::notValid);
        enemyShootCounters.keySet().removeIf(EnemyAircraft::notValid);
    }

    private void checkResultAction() {
        if (heroAircraft.getHp() <= 0 && !gameOverFlag) {
            if (reviveCharges > 0 && !revivedThisGame) {
                revivedThisGame = true;
                reviveCharges = 0;
                score = Math.max(0, Math.round(score * 0.85f));
                lastCoinScore = Math.min(lastCoinScore, score / COIN_PER_SCORE);
                heroAircraft.revive(0.5f);
                MySoundPool.playGetSupply();
                floatingScores.add(new FloatingScore(
                        "复活", heroAircraft.getPreciseLocationX(),
                        heroAircraft.getPreciseLocationY(),
                        FLOATING_SCORE_LIFE));
                return;
            }
            gameOverFlag = true;
            MyMediaPlayer.stopBgm();
            MySoundPool.playGameOver();
        }
    }

    // ================= 绘制 =================

    public void draw(Canvas canvas, int viewWidth, int viewHeight) {
        float scale = viewWidth / (float) GameConfig.WINDOW_WIDTH;

        canvas.save();
        canvas.scale(scale, scale);

        drawVirtualWorld(canvas);

        canvas.restore();

        if (gameOverFlag) {
            drawGameOver(canvas, viewWidth, viewHeight);
        }
        if (opponentScore != NO_OPPONENT_SCORE) {
            // 等待结算期间也把比分画在结束遮罩上方。
            canvas.save();
            canvas.scale(scale, scale);
            drawOnlineScores(canvas);
            canvas.restore();
        }
    }

    private void drawVirtualWorld(Canvas canvas) {
        if (backgroundImage != null) {
            Rect src = new Rect(
                    0, 0,
                    backgroundImage.getWidth(),
                    backgroundImage.getHeight());

            RectF dstTop = new RectF(
                    0,
                    backGroundTop - GameConfig.WINDOW_HEIGHT,
                    GameConfig.WINDOW_WIDTH,
                    backGroundTop);

            RectF dstBottom = new RectF(
                    0,
                    backGroundTop,
                    GameConfig.WINDOW_WIDTH,
                    backGroundTop + GameConfig.WINDOW_HEIGHT);

            canvas.drawBitmap(backgroundImage, src, dstTop, paint);
            canvas.drawBitmap(backgroundImage, src, dstBottom, paint);
        } else {
            canvas.drawColor(Color.BLACK);
        }

        for (BaseBullet bullet : enemyBullets) {
            drawObject(canvas, bullet);
        }
        for (BaseBullet bullet : heroBullets) {
            drawObject(canvas, bullet);
        }
        for (EnemyAircraft enemy : enemyAircrafts) {
            drawObject(canvas, enemy);
        }
        for (AbstractProp prop : props) {
            drawObject(canvas, prop);
        }
        drawObject(canvas, heroAircraft);
        drawShield(canvas);

        drawFloatingScores(canvas);
        if (opponentScore == NO_OPPONENT_SCORE) {
            drawScore(canvas);
        }
        drawHealthBar(canvas);
        drawBuffTimers(canvas);
        drawBossHealthBar(canvas);

    }

    private void drawHealthBar(Canvas canvas) {
        int maxHp = Math.max(1, heroAircraft.getMaxHp());
        int hp = Math.max(0, heroAircraft.getHp());

        final int heartCount = 10;
        final float heartSize = 24f;
        final float gap = 4f;
        final float top = 10f;
        final float startX = 12f;
        final int hpPerHeart = Math.max(1,
                (maxHp + heartCount - 1) / heartCount);

        for (int i = 0; i < heartCount; i++) {
            int heartStart = i * hpPerHeart;
            int heartCapacity = Math.min(hpPerHeart,
                    Math.max(0, maxHp - heartStart));

            float fraction = heartCapacity <= 0
                    ? 0f
                    : (hp - heartStart) / (float) heartCapacity;
            fraction = Math.max(0f, Math.min(1f, fraction));

            drawHeart(canvas,
                    startX + i * (heartSize + gap),
                    top,
                    heartSize,
                    fraction);
        }

        paint.setColor(Color.WHITE);
        paint.setTextSize(16);
        paint.setTextAlign(Paint.Align.LEFT);
        canvas.drawText(hp + " / " + maxHp,
                12f,
                top + heartSize + 14f,
                paint);
        paint.setTextAlign(Paint.Align.LEFT);
    }

    private void drawHeart(Canvas canvas, float left, float top,
                           float size, float fraction) {
        float w = size;
        float h = size;

        heartPath.reset();
        heartPath.moveTo(w * 0.50f, h * 0.92f);
        heartPath.cubicTo(w * 0.05f, h * 0.60f,
                w * 0.02f, h * 0.16f, w * 0.30f, h * 0.16f);
        heartPath.cubicTo(w * 0.43f, h * 0.16f,
                w * 0.50f, h * 0.27f, w * 0.50f, h * 0.34f);
        heartPath.cubicTo(w * 0.50f, h * 0.27f,
                w * 0.57f, h * 0.16f, w * 0.70f, h * 0.16f);
        heartPath.cubicTo(w * 0.98f, h * 0.16f,
                w * 0.95f, h * 0.60f, w * 0.50f, h * 0.92f);
        heartPath.close();

        canvas.save();
        canvas.translate(left, top);

        heartFillPaint.setStyle(Paint.Style.FILL);
        heartFillPaint.setColor(0xFF3A1018);
        canvas.drawPath(heartPath, heartFillPaint);

        if (fraction > 0f) {
            canvas.save();
            canvas.clipRect(0, 0, w * fraction, h);
            heartFillPaint.setColor(0xFFFF3B4E);
            canvas.drawPath(heartPath, heartFillPaint);
            canvas.restore();
        }

        heartStrokePaint.setStyle(Paint.Style.STROKE);
        heartStrokePaint.setStrokeWidth(1.2f);
        heartStrokePaint.setColor(0xFFFFB3B3);
        canvas.drawPath(heartPath, heartStrokePaint);

        canvas.restore();
    }

    private void drawScore(Canvas canvas) {
        switch (SCORE_STYLE) {
            case 2:
                drawMinimalScore(canvas);
                break;
            case 3:
                drawGoldScore(canvas);
                break;
            case 1:
            default:
                drawBadgeScore(canvas);
                break;
        }
    }

    private void drawBadgeScore(Canvas canvas) {
        float right = GameConfig.WINDOW_WIDTH - 12f;
        float top = 10f;
        float width = 132f;
        float height = 52f;
        RectF badge = new RectF(right - width, top, right, top + height);

        scorePaint.setStyle(Paint.Style.FILL);
        scorePaint.setColor(0x9906122C);
        canvas.drawRoundRect(badge, 14f, 14f, scorePaint);

        scorePaint.setStyle(Paint.Style.STROKE);
        scorePaint.setStrokeWidth(1.2f);
        scorePaint.setColor(0x8064E6FA);
        canvas.drawRoundRect(badge, 14f, 14f, scorePaint);

        scorePaint.setStyle(Paint.Style.FILL);
        scorePaint.setTextAlign(Paint.Align.LEFT);
        scorePaint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        scorePaint.setTextSize(11f);
        scorePaint.setColor(0xFF9AAFCA);
        canvas.drawText(yourScoreLabel, badge.left + 12f, badge.top + 18f, scorePaint);

        scorePaint.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
        scorePaint.setTextSize(24f);
        scorePaint.setColor(0xFFECFDFF);
        scorePaint.setShadowLayer(3f, 0f, 1f, 0xAA000000);
        canvas.drawText(String.valueOf(score),
                badge.left + 12f, badge.bottom - 12f, scorePaint);
        scorePaint.clearShadowLayer();
    }

    private void drawMinimalScore(Canvas canvas) {
        float right = GameConfig.WINDOW_WIDTH - 12f;

        scorePaint.setStyle(Paint.Style.FILL);
        scorePaint.setTextAlign(Paint.Align.RIGHT);
        scorePaint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        scorePaint.setTextSize(11f);
        scorePaint.setColor(0xFF9AAFCA);
        canvas.drawText(yourScoreLabel, right, 20f, scorePaint);

        scorePaint.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
        scorePaint.setTextSize(24f);
        scorePaint.setColor(0xFFECFDFF);
        scorePaint.setShadowLayer(4f, 0f, 2f, 0xCC000000);
        canvas.drawText(String.valueOf(score), right, 45f, scorePaint);
        scorePaint.clearShadowLayer();
    }

    private void drawGoldScore(Canvas canvas) {
        String value = String.valueOf(score);
        float valueSize = scoreValueSize(scorePulseTime);
        float width = measureScoreWidth(yourScoreLabel, value, valueSize);
        RectF badge = new RectF(SCORE_RIGHT - width, SCORE_TOP, SCORE_RIGHT, SCORE_TOP + 44f);
        drawScoreBadge(canvas, badge, yourScoreLabel, value, valueSize, false);
    }

    /** 使用两边分数放大时所需的共同宽度，保持徽章和 V.S 对齐。 */
    private void drawOnlineScores(Canvas canvas) {
        String yourValue = String.valueOf(score);
        String opponentValue = String.valueOf(opponentScore);
        float maxValueSize = scoreValueSize(SCORE_PULSE_DURATION);
        float yourWidth = measureScoreWidth(yourScoreLabel, yourValue, maxValueSize);
        float opponentWidth = measureScoreWidth(opponentScoreLabel, opponentValue, maxValueSize);
        float width = Math.max(ONLINE_SCORE_MIN_WIDTH, Math.max(yourWidth, opponentWidth));
        RectF badge = new RectF(SCORE_RIGHT - width, SCORE_TOP,
                SCORE_RIGHT, SCORE_TOP + ONLINE_SCORE_HEIGHT);
        drawScoreBadge(canvas, badge, yourScoreLabel, yourValue, scoreValueSize(scorePulseTime), false);

        scorePaint.setTextAlign(Paint.Align.CENTER);
        scorePaint.setTypeface(SCORE_VALUE_FONT);
        scorePaint.setTextSize(26f);
        float versusCenterY = badge.bottom + ONLINE_VERSUS_HEIGHT / 2f;
        float versusBaseline = versusCenterY
                - (scorePaint.ascent() + scorePaint.descent()) / 2f;
        // 浅色细描边让黑色文字在深色地图上也能辨认。
        scorePaint.setStyle(Paint.Style.STROKE);
        scorePaint.setStrokeWidth(2f);
        scorePaint.setColor(0xB3FFFFFF);
        canvas.drawText("V.S", badge.centerX(), versusBaseline, scorePaint);
        scorePaint.setStyle(Paint.Style.FILL);
        scorePaint.setColor(Color.BLACK);
        canvas.drawText("V.S", badge.centerX(), versusBaseline, scorePaint);

        badge.offset(0f, ONLINE_SCORE_HEIGHT + ONLINE_VERSUS_HEIGHT);
        drawScoreBadge(canvas, badge, opponentScoreLabel, opponentValue,
                scoreValueSize(opponentScorePulseTime), true);
        if (opponentLeft) {
            scorePaint.setTextAlign(Paint.Align.CENTER);
            scorePaint.setTextSize(17f);
            scorePaint.setColor(0xFFD0D4DC);
            scorePaint.setShadowLayer(3f, 0f, 1f, Color.BLACK);
            canvas.drawText(opponentLeftLabel, badge.centerX(), badge.bottom + 8f - scorePaint.ascent(),
                    scorePaint);
            scorePaint.clearShadowLayer();
        }
    }

    private float scoreValueSize(float pulseTime) {
        return SCORE_VALUE_SIZE * (1f + SCORE_PULSE_SCALE * pulseTime / SCORE_PULSE_DURATION);
    }

    private float measureScoreWidth(String label, String value, float valueSize) {
        scorePaint.setTypeface(SCORE_LABEL_FONT);
        scorePaint.setTextSize(SCORE_LABEL_SIZE);
        float labelWidth = scorePaint.measureText(label);

        scorePaint.setTypeface(SCORE_VALUE_FONT);
        scorePaint.setTextSize(valueSize);
        return SCORE_PADDING * 2f + labelWidth + SCORE_LABEL_GAP + scorePaint.measureText(value);
    }

    private void drawScoreBadge(Canvas canvas, RectF badge, String label, String value,
                                float valueSize, boolean opponent) {
        scorePaint.setStyle(Paint.Style.FILL);
        scorePaint.setColor(0xAA06122C);
        canvas.drawRoundRect(badge, 14f, 14f, scorePaint);

        scorePaint.setStyle(Paint.Style.STROKE);
        scorePaint.setStrokeWidth(1.2f);
        scorePaint.setColor(opponent ? 0xB3FF6B6B : 0xB3FFD54F);
        canvas.drawRoundRect(badge, 14f, 14f, scorePaint);

        scorePaint.setStyle(Paint.Style.FILL);
        scorePaint.setTextAlign(Paint.Align.LEFT);
        scorePaint.setTypeface(SCORE_LABEL_FONT);
        scorePaint.setTextSize(SCORE_LABEL_SIZE);
        scorePaint.setColor(opponent ? 0xFFFFB3B3 : 0xFFC9B98A);
        float labelBaseline = badge.centerY()
                - (scorePaint.ascent() + scorePaint.descent()) / 2f;
        float labelX = badge.left + SCORE_PADDING;
        canvas.drawText(label, labelX, labelBaseline, scorePaint);
        float valueX = labelX + scorePaint.measureText(label) + SCORE_LABEL_GAP;

        scorePaint.setTypeface(SCORE_VALUE_FONT);
        scorePaint.setTextSize(valueSize);
        boolean bossFlash = !opponent && bossFlashTime > 0f;
        int normalValueColor = opponent ? 0xFFFF6B6B : 0xFFFFD54F;
        scorePaint.setColor(bossFlash ? 0xFFFFEB3B : normalValueColor);
        scorePaint.setShadowLayer(
                bossFlash ? 7f : 4f,
                0f, 2f,
                bossFlash ? 0xAAFFD54F : 0xCC000000);
        float valueBaseline = badge.centerY()
                - (scorePaint.ascent() + scorePaint.descent()) / 2f;
        canvas.drawText(value, valueX, valueBaseline, scorePaint);
        scorePaint.clearShadowLayer();
    }

    private void drawFloatingScores(Canvas canvas) {
        if (floatingScores.isEmpty()) {
            return;
        }

        scorePaint.setStyle(Paint.Style.FILL);
        scorePaint.setTextAlign(Paint.Align.CENTER);
        scorePaint.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
        scorePaint.setTextSize(16f);
        scorePaint.setColor(0xFFFFD54F);
        scorePaint.setShadowLayer(4f, 0f, 2f, 0xCC000000);

        for (FloatingScore item : floatingScores) {
            int alpha = (int) (255f * item.life / FLOATING_SCORE_LIFE);
            scorePaint.setAlpha(Math.max(0, Math.min(255, alpha)));
            canvas.drawText(item.text, item.x, item.y, scorePaint);
        }

        scorePaint.setAlpha(255);
        scorePaint.clearShadowLayer();
        scorePaint.setTextAlign(Paint.Align.LEFT);
    }

    private void drawBuffTimers(Canvas canvas) {
        if (activeBuffs.isEmpty()) {
            return;
        }

        float baseX = 34f;
        float cy = 82f;
        float radius = 18f;
        float spacing = 54f;

        for (int i = 0; i < activeBuffs.size(); i++) {
            BuffTimer buff = activeBuffs.get(i);
            float cx = baseX + i * spacing;
            RectF oval = new RectF(
                    cx - radius, cy - radius,
                    cx + radius, cy + radius);

            buffPaint.setStyle(Paint.Style.FILL);
            buffPaint.setColor(0x9906122C);
            canvas.drawCircle(cx, cy, radius + 3f, buffPaint);

            buffPaint.setStyle(Paint.Style.STROKE);
            buffPaint.setStrokeWidth(3.5f);
            buffPaint.setColor(0xFFFFD54F);
            float sweep = 360f * (buff.remaining / buff.total);
            canvas.drawArc(oval, -90f, sweep, false, buffPaint);

            if (buff.icon != null) {
                RectF iconBounds = new RectF(
                        cx - 10f, cy - 10f,
                        cx + 10f, cy + 10f);
                paint.setFilterBitmap(true);
                canvas.drawBitmap(buff.icon, null, iconBounds, paint);
            }

            scorePaint.setStyle(Paint.Style.FILL);
            scorePaint.setTextAlign(Paint.Align.CENTER);
            scorePaint.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
            scorePaint.setTextSize(9f);
            scorePaint.setColor(0xFFC9B98A);
            canvas.drawText(buff.label, cx, cy + radius + 16f, scorePaint);
            canvas.drawText(String.format("%.0fs", buff.remaining),
                    cx, cy + radius + 27f, scorePaint);
        }

        scorePaint.setTextAlign(Paint.Align.LEFT);
    }

    private void drawGameOver(Canvas canvas, int viewWidth, int viewHeight) {
        paint.setColor(0xB3000000);
        canvas.drawRect(0, 0, viewWidth, viewHeight, paint);

        paint.setColor(Color.WHITE);
        paint.setTextSize(48);
        paint.setTextAlign(Paint.Align.CENTER);
        canvas.drawText(
                "GAME OVER",
                viewWidth / 2f,
                viewHeight / 2f,
                paint
        );
        paint.setTextAlign(Paint.Align.LEFT);
    }

    private void drawObject(Canvas canvas, AbstractFlyingObject object) {
        if (object == null || object.notValid()) {
            return;
        }
        Bitmap bitmap = object.getImage();
        if (bitmap == null) {
            return;
        }
        float left = object.getPreciseLocationX() - object.getWidth() / 2f;
        float top = object.getPreciseLocationY() - object.getHeight() / 2f;
        canvas.drawBitmap(bitmap, left, top, paint);
    }

    // ================= 触摸 =================

    public boolean onTouchEvent(MotionEvent event, int viewWidth, int viewHeight) {
        if (gameOverFlag) {
            return false;
        }

        int action = event.getActionMasked();
        if (action != MotionEvent.ACTION_DOWN
                && action != MotionEvent.ACTION_MOVE) {
            return false;
        }

        float scale = viewWidth / (float) GameConfig.WINDOW_WIDTH;
        float gameX = event.getX() / scale;
        float gameY = event.getY() / scale;

        float halfWidth = heroAircraft.getWidth() / 2f;
        float halfHeight = heroAircraft.getHeight() / 2f;

        gameX = Math.max(halfWidth,
                Math.min(GameConfig.WINDOW_WIDTH - halfWidth, gameX));
        gameY = Math.max(halfHeight,
                Math.min(GameConfig.WINDOW_HEIGHT - halfHeight, gameY));

        heroAircraft.setLocation(gameX, gameY);
        return true;
    }

    /** 联机时固定背景，避免双方各自达到分数阈值后看到不同场景。 */
    void setFixedBackground(boolean fixedBackground) {
        this.fixedBackground = fixedBackground;
    }

    public int getScore() {
        return score;
    }

    public boolean isGameOver() {
        return gameOverFlag;
    }

    public String getDifficulty() {
        return difficulty;
    }

    public void reset() {
        enemyAircrafts.clear();
        heroBullets.clear();
        enemyBullets.clear();
        props.clear();
        enemyShootCounters.clear();

        EnemyAircraft.resetBonus();
        HeroAircraft.resetBonus();
        heroAircraft.reset();

        score = 0;
        enemySpawnCounter = 0;
        heroShootCounter = 0;
        difficultyTimer = 0;
        nextBossScore = -1;
        bossExists = false;
        backgroundSwitched = false;
        gameOverFlag = false;
        backGroundTop = 0;
        accumulator = 0f;
        scorePulseTime = 0f;
        opponentScore = NO_OPPONENT_SCORE;
        opponentScorePulseTime = 0f;
        bossFlashTime = 0f;
        bossBarAlpha = 0f;
        bossHpRatio = 0f;
        bossHpShown = 0f;
        bossBarFlashTime = 0f;
        bossLastHp = -1;
        lastCoinScore = 0;
        shieldTime = 0f;
        shieldAngle = 0f;
        reviveCharges = 0;
        revivedThisGame = false;
        activeBuffs.clear();
        floatingScores.clear();

        backgroundImage = ImageManager.getBackgroundByDifficulty(difficulty);
        initSettings();
        resetExtraState();
        MyMediaPlayer.startBgm(context);
    }
    public void pauseAudio() {
        MyMediaPlayer.pause();
    }

    public void resumeAudio() {
        MyMediaPlayer.resume();
    }

    public void releaseAudio() {
        MyMediaPlayer.release();
        MySoundPool.release();
    }

    private static class FloatingScore {
        final String text;
        final float x;
        float y;
        float life;

        FloatingScore(String text, float x, float y, float life) {
            this.text = text;
            this.x = x;
            this.y = y;
            this.life = life;
        }
    }

    private static class BuffTimer {
        final int type;
        final Bitmap icon;
        final String label;
        float total;
        float remaining;

        BuffTimer(int type, float seconds, Bitmap icon, String label) {
            this.type = type;
            this.icon = icon;
            this.label = label;
            this.total = seconds;
            this.remaining = seconds;
        }
    }
}

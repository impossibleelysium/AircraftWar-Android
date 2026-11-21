// app/src/main/java/edu/hitsz/game/GameWorld.java
package edu.hitsz.game;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.view.MotionEvent;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Random;

import edu.hitsz.ImageManager;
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
import edu.hitsz.prop.PropFactory;
import edu.hitsz.prop.PropFreeze;

public abstract class GameWorld {

    // 原版 timeInterval = 40ms
    protected static final float TIME_INTERVAL = 0.04f;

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
    protected int backGroundTop = 0;

    protected Bitmap backgroundImage;
    private final Context context;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Random random = new Random();
    private float accumulator = 0f;

    protected GameWorld(Context context, String difficulty) {
        this.context = context.getApplicationContext();
        this.difficulty = difficulty;
        ImageManager.init(context);

        EnemyAircraft.resetBonus();
        HeroAircraft.resetBonus();
        heroAircraft = HeroAircraft.getInstance();
        heroAircraft.reset();

        backgroundImage = ImageManager.getBackgroundByDifficulty(difficulty);
        paint.setFilterBitmap(true);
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
        if (gameOverFlag) {
            return;
        }

        accumulator += Math.min(deltaSeconds, 0.2f);

        while (accumulator >= TIME_INTERVAL) {
            step();
            accumulator -= TIME_INTERVAL;
            if (gameOverFlag) {
                break;
            }
        }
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
        bulletsMoveAction();
        aircraftsMoveAction();
        propsMoveAction();
        checkBossSpawn();
        crashCheckAction();
        postProcessAction();
        checkResultAction();

        // 原版在 paint() 中滚动背景
        backGroundTop++;
        if (backGroundTop >= GameConfig.WINDOW_HEIGHT) {
            backGroundTop = 0;
        }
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

    private void bulletsMoveAction() {
        for (BaseBullet bullet : heroBullets) {
            bullet.forward();
        }
        for (BaseBullet bullet : enemyBullets) {
            bullet.forward();
        }
    }

    private void aircraftsMoveAction() {
        for (EnemyAircraft enemy : enemyAircrafts) {
            enemy.forward();
        }
    }

    private void propsMoveAction() {
        for (AbstractProp prop : props) {
            prop.forward();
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
                    100,
                    values[random.nextInt(values.length)],
                    0,
                    getBossHp());
            enemyAircrafts.add(boss);
            bossExists = true;
            MyMediaPlayer.startBossBgm(context);
        }
    }

    private void crashCheckAction() {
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
                        score += enemy.getScore();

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
                        score += enemy.getScore();
                        enemyIterator.remove();
                    }
                }
            } else if (prop instanceof PropFreeze) {
                MySoundPool.playGetSupply();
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
                prop.effect(heroAircraft);
            }

            prop.vanish();
            propIterator.remove();
        }

        // 分数达到 2000 切换背景
        if (!backgroundSwitched && score >= 2000) {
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
            gameOverFlag = true;
            MyMediaPlayer.stopBgm();
            MySoundPool.playGameOver();
        }
    }

    // ================= 绘制 =================

    public void draw(Canvas canvas, int viewWidth, int viewHeight) {
        float scale = Math.min(
                viewWidth / (float) GameConfig.WINDOW_WIDTH,
                viewHeight / (float) GameConfig.WINDOW_HEIGHT);
        float offsetX = (viewWidth - GameConfig.WINDOW_WIDTH * scale) / 2f;
        float offsetY = (viewHeight - GameConfig.WINDOW_HEIGHT * scale) / 2f;

        canvas.save();
        canvas.translate(offsetX, offsetY);
        canvas.scale(scale, scale);
        drawVirtualWorld(canvas);
        canvas.restore();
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

        paint.setColor(Color.RED);
        paint.setTextSize(22);
        paint.setTextAlign(Paint.Align.LEFT);
        canvas.drawText("SCORE: " + score, 10, 25, paint);
        canvas.drawText("LIFE: " + heroAircraft.getHp(), 10, 47, paint);

        if (gameOverFlag) {
            paint.setColor(0x99000000);
            canvas.drawRect(0, 0,
                    GameConfig.WINDOW_WIDTH, GameConfig.WINDOW_HEIGHT, paint);
            paint.setColor(Color.WHITE);
            paint.setTextSize(48);
            paint.setTextAlign(Paint.Align.CENTER);
            canvas.drawText("GAME OVER",
                    GameConfig.WINDOW_WIDTH / 2f,
                    GameConfig.WINDOW_HEIGHT / 2f, paint);
            paint.setTextAlign(Paint.Align.LEFT);
        }
    }

    private void drawObject(Canvas canvas, AbstractFlyingObject object) {
        if (object == null || object.notValid()) {
            return;
        }
        Bitmap bitmap = object.getImage();
        if (bitmap == null) {
            return;
        }
        float left = object.getLocationX() - object.getWidth() / 2f;
        float top = object.getLocationY() - object.getHeight() / 2f;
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

        float scale = Math.min(
                viewWidth / (float) GameConfig.WINDOW_WIDTH,
                viewHeight / (float) GameConfig.WINDOW_HEIGHT);
        float offsetX = (viewWidth - GameConfig.WINDOW_WIDTH * scale) / 2f;
        float offsetY = (viewHeight - GameConfig.WINDOW_HEIGHT * scale) / 2f;

        float gameX = (event.getX() - offsetX) / scale;
        float gameY = (event.getY() - offsetY) / scale;

        float halfWidth = heroAircraft.getWidth() / 2f;
        float halfHeight = heroAircraft.getHeight() / 2f;

        gameX = Math.max(halfWidth,
                Math.min(GameConfig.WINDOW_WIDTH - halfWidth, gameX));
        gameY = Math.max(halfHeight,
                Math.min(GameConfig.WINDOW_HEIGHT - halfHeight, gameY));

        heroAircraft.setLocation(gameX, gameY);
        return true;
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
}

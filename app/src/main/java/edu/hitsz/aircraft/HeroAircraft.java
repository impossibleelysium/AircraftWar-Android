package edu.hitsz.aircraft;

import edu.hitsz.ImageManager;
import edu.hitsz.application.GameConfig;
import edu.hitsz.strategy.LinearShotStrategy;
import edu.hitsz.strategy.ShootStrategy;

import java.util.concurrent.*;

public class HeroAircraft extends AbstractAircraft {

    private static volatile HeroAircraft instance = null;
    private static int damageBonus = 0;          // 静态伤害加成

    private HeroAircraft(int locationX, int locationY, int speedX, int speedY, int hp) {
        super(locationX, locationY, speedX, speedY, hp);
        setShootStrategy(new LinearShotStrategy(1, 30, speedY - 5));
    }

    public static HeroAircraft getInstance() {
        if (instance == null) {
            synchronized (HeroAircraft.class) {
                if (instance == null) {
                    instance = new HeroAircraft(
                            GameConfig.WINDOW_WIDTH / 2,
                            GameConfig.WINDOW_HEIGHT - ImageManager.HERO_IMAGE.getHeight(),
                            0, 0, 1000
                    );
                }
            }
        }
        return instance;
    }

    @Override
    public void forward() { /* 鼠标控制 */ }

    @Override
    public boolean isHero() { return true; }

    /** 重写，返回伤害加成 */
    @Override
    public int getDamageBonus() {
        return damageBonus;
    }

    /** 增加伤害加成（静态方法，影响所有英雄机子弹） */
    public static void addDamageBonus(int amount) {
        damageBonus += amount;
        System.out.println("英雄机子弹伤害 +" + amount + "，当前伤害加成：" + damageBonus);
    }

    /** 重置静态伤害加成 */
    public static void resetBonus() {
        damageBonus = 0;
    }


    // 恢复射击策略相关方法保持不变（scheduleRecover 等）
    private static final ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(1);
    private ScheduledFuture<?> recoverTask;

    public void scheduleRecover(ShootStrategy originalStrategy, long delaySeconds) {
        if (recoverTask != null && !recoverTask.isDone()) {
            recoverTask.cancel(false);
        }
        Runnable recoverRunnable = () -> {
            setShootStrategy(originalStrategy);
            System.out.println("Fire supply expired, back to normal.");
        };
        recoverTask = scheduler.schedule(recoverRunnable, delaySeconds, TimeUnit.SECONDS);
    }


    public void reset() {
        // 重新进入游戏时恢复对象的有效状态
        this.isValid = true;

        // 1. 恢复满血
        this.hp = maxHp;

        // 2. 清除静态伤害加成
        damageBonus = 0;

        // 3. 取消未执行的恢复任务，并重置射击策略为默认
        if (recoverTask != null && !recoverTask.isDone()) {
            recoverTask.cancel(false);
        }
        setShootStrategy(new LinearShotStrategy(1, 30, getSpeedY() - 5));

        // 4. 重置位置到屏幕底部中央（与初次创建时相同）
        this.locationX = GameConfig.WINDOW_WIDTH / 2;
        this.locationY = GameConfig.WINDOW_HEIGHT - ImageManager.HERO_IMAGE.getHeight();
    }

    /** 复活券：按比例恢复血量并重新参与游戏。 */
    public void revive(float fraction) {
        this.isValid = true;
        this.hp = Math.max(1, Math.round(maxHp * fraction));
    }
}

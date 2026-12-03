package edu.hitsz.aircraft;

import edu.hitsz.application.GameConfig;
import edu.hitsz.bullet.BaseBullet;
import edu.hitsz.observer.PropObserver;
import edu.hitsz.prop.AbstractProp;
import edu.hitsz.prop.PropFactory;

import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public abstract class EnemyAircraft extends AbstractAircraft implements PropObserver {

    private static final ScheduledExecutorService FREEZE_SCHEDULER =
            Executors.newScheduledThreadPool(1);

    private static int hpBonus = 0;
    private static int speedBonus = 0;

    private boolean frozen = false;
    private int frozenSpeedX = 0;
    private int frozenSpeedY = 0;

    public EnemyAircraft(int locationX, int locationY, int speedX, int speedY, int hp) {
        super(locationX, locationY, speedX, speedY, hp);

        int baseHp = hp;
        int baseSpeedY = speedY;

        // 血量加成，上限为基础血量的 3 倍
        int newHp = baseHp + hpBonus;
        if (newHp > 3 * baseHp) {
            newHp = 3 * baseHp;
        }
        this.maxHp = newHp;
        this.hp = newHp;

        // 速度加成：仅对原本向下移动的敌机生效，上限为基础速度的 1.5 倍
        if (baseSpeedY > 0) {
            double limitSpeed = 1.5 * baseSpeedY;
            int newSpeedY = baseSpeedY + speedBonus;
            if (newSpeedY > limitSpeed) {
                newSpeedY = (int) limitSpeed;
            }
            this.speedY = newSpeedY;
        }
        // 对于水平移动或静止的敌机（speedY <= 0），不改变其速度
    }

    public static void addHpBonus(int amount) {
        hpBonus += amount;
        System.out.println("敌机血量上限 +" + amount + "，当前总加成：" + hpBonus);
    }

    public static void addSpeedBonus(int amount) {
        speedBonus += amount;
        System.out.println("敌机速度加成 +" + amount + "，当前总加成：" + speedBonus);
    }

    public static void resetBonus() {
        hpBonus = 0;
        speedBonus = 0;
    }

    public void forward() {
        forward(1f);
    }

    @Override
    public void forward(float movementScale) {
        super.forward(movementScale);
        if (locationY >= GameConfig.WINDOW_HEIGHT) {
            vanish();
        }
    }

    protected abstract String[] getDropPropTypes();

    public AbstractProp dropProp() {
        String[] types = getDropPropTypes();
        if (types.length == 0) {
            return null;
        }
        double rate = 0.3;
        if (Math.random() > rate) {
            return null;
        }
        int i = (int) (Math.random() * types.length);
        String type = types[i];
        try {
            return PropFactory.createProp(type, getLocationX(), getLocationY(), 0, 5);
        } catch (IllegalAccessException e) {
            throw new RuntimeException(e);
        }
    }

    @Override
    public void onBomb() {
        vanish();
    }

    @Override
    public void onFreeze() {
        if (frozen) {
            return;
        }

        frozen = true;
        frozenSpeedX = speedX;
        frozenSpeedY = speedY;
        speedX = 0;
        speedY = 0;

        FREEZE_SCHEDULER.schedule(() -> {
            if (isValid && frozen) {
                speedX = frozenSpeedX;
                speedY = frozenSpeedY;
                frozen = false;
            }
        }, 5, TimeUnit.SECONDS);
    }

    /** 击毁该敌机获得的基础分数 */
    public abstract int getScore();
}

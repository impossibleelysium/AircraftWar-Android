package edu.hitsz.bullet;

import edu.hitsz.application.GameConfig;
import edu.hitsz.basic.AbstractFlyingObject;
import edu.hitsz.observer.PropObserver;

/**
 * 子弹基类
 * @author hitsz
 */
public abstract class BaseBullet extends AbstractFlyingObject implements PropObserver {

    private int power = 0;

    private int originalSpeedX = 0;
    private int originalSpeedY = 0;
    private boolean isFrozen = false;

    public BaseBullet(int locationX, int locationY, int speedX, int speedY, int power) {
        super(locationX, locationY, speedX, speedY);
        this.power = power;
        this.originalSpeedX = speedX;
        this.originalSpeedY = speedY;
    }

    @Override
    public void forward() {
        forward(1f);
    }

    @Override
    public void forward(float movementScale) {
        if (isFrozen) {
            return;
        }
        super.forward(movementScale);

        // 判定 x 轴出界
        if (locationX <= 0 || locationX >= GameConfig.WINDOW_WIDTH) {
            vanish();
        }

        // 判定 y 轴出界
        if (speedY > 0 && locationY >= GameConfig.WINDOW_HEIGHT ) {
            // 向下飞行出界
            vanish();
        }else if (locationY <= 0){
            // 向上飞行出界
            vanish();
        }
    }

    public void freezeAndScheduleRecover() {
        if (isFrozen) return;
        isFrozen = true;
        this.originalSpeedX = speedX;
        this.originalSpeedY = speedY;
        speedX = 0;
        speedY = 0;

        // 5秒后恢复原速度
        java.util.concurrent.Executors.newSingleThreadScheduledExecutor()
                .schedule(() -> {
                    if (isValid && isFrozen) {
                        speedX = originalSpeedX;
                        speedY = originalSpeedY;
                        isFrozen = false;
                    }
                }, 5, java.util.concurrent.TimeUnit.SECONDS);
    }
    
    public int getPower() {
        return power;
    }

    @Override
    public void onBomb() {
        this.vanish();   // 炸弹爆炸，子弹直接消失
    }

    @Override
    public void onFreeze() {
        this.freezeAndScheduleRecover();   // 冰冻道具生效，子弹冻结5秒后恢复
    }
}

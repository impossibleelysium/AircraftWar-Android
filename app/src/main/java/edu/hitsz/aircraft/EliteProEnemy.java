package edu.hitsz.aircraft;

import edu.hitsz.observer.PropObserver;
import edu.hitsz.strategy.ScatterShotStrategy;


//王牌战机
public class EliteProEnemy extends EnemyAircraft{
    public EliteProEnemy(int locationX, int locationY, int speedX, int speedY, int hp) {
        super(locationX, locationY, speedX, speedY, hp);
        setShootStrategy(new ScatterShotStrategy(3,15,speedY));
    }

    @Override
    protected String[] getDropPropTypes(){
        return new String[]{"Blood","Bullet","BulletPlus","Bomb","Freeze"};
    }

    @Override
    public void onBomb(){
        decreaseHp(20);
    }

    @Override
    public void onFreeze(){
        int originalSpeedX = this.speedX;
        int originalSpeedY = this.speedY;
        this.speedX /= 2;
        this.speedY /= 2;
        // 3秒后恢复
        new Thread(() -> {
            try {
                Thread.sleep(5000);
            } catch (InterruptedException e) {
                e.printStackTrace();
            }
            this.speedX = originalSpeedX;
            this.speedY = originalSpeedY;
        }).start();
    }

    @Override
    public int getScore() {
        return 60;   // 王牌敌机 50 分
    }
}
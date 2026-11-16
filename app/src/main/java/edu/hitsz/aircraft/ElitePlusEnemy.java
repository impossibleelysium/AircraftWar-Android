package edu.hitsz.aircraft;

import edu.hitsz.observer.PropObserver;
import edu.hitsz.strategy.LinearShotStrategy;


//精锐战机
public class ElitePlusEnemy extends EnemyAircraft{
    public ElitePlusEnemy(int locationX, int locationY, int speedX, int speedY, int hp) {
        super(locationX, locationY, speedX, speedY, hp);
        setShootStrategy(new LinearShotStrategy(2,10,speedY));
    }


    @Override
    protected String[] getDropPropTypes(){
        return new String[]{"Blood","Bullet","BulletPlus","Bomb"};
    }


    @Override
    public void onFreeze(){
        int originalSpeedX = this.speedX;
        int originalSpeedY = this.speedY;
        this.speedX = 0;
        this.speedY = 0;
        // 3秒后恢复
        new Thread(() -> {
            try {
                Thread.sleep(3000);
            } catch (InterruptedException e) {
                e.printStackTrace();
            }
            this.speedX = originalSpeedX;
            this.speedY = originalSpeedY;
        }).start();
    }

    @Override
    public int getScore() {
        return 40;   // 精锐敌机 40 分
    }
}
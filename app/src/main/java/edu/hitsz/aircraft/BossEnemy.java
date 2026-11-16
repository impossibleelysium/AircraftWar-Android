package edu.hitsz.aircraft;

import edu.hitsz.strategy.CircleShotStrategy;

public class BossEnemy extends EnemyAircraft {
    private int direction = 1;
    private int moveSpeedX = 2;
    public BossEnemy(int locationX, int locationY, int speedX, int speedY, int hp) {
        super(locationX, locationY, speedX, speedY, hp);
        setShootStrategy(new CircleShotStrategy(20,10,speedY,5));
    }


    @Override
    public String[] getDropPropTypes(){
        return new String[]{"Blood","Bullet","BulletPlus","Bomb","Freeze"};
    }

    @Override
    public void onBomb() {
        // Boss 不受炸弹影响
    }

    @Override
    public void onFreeze() {
        // Boss 不受冰冻影响
    }

    @Override
    public int getScore() {
        return 150;  // Boss 150 分
    }
}
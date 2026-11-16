package edu.hitsz.aircraft;

import edu.hitsz.strategy.NoShotStrategy;

/**
 * 普通敌机
 * 不可射击、不掉落道具
 * @author hitsz
 */
public class MobEnemy extends EnemyAircraft {

    public MobEnemy(int locationX, int locationY, int speedX, int speedY, int hp) {
        super(locationX, locationY, speedX, speedY, hp);
        setShootStrategy(new NoShotStrategy());
    }

    @Override
    protected String[] getDropPropTypes(){
        return new String[0];
    }

    @Override
    public int getScore() {
        return 10;   // 普通敌机 10 分
    }
}

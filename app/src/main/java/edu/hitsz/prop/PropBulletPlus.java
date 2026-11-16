package edu.hitsz.prop;

import edu.hitsz.strategy.CircleShotStrategy;
import edu.hitsz.aircraft.HeroAircraft;
import edu.hitsz.strategy.LinearShotStrategy;

public class PropBulletPlus extends AbstractProp{
    public PropBulletPlus(int locationX, int locationY, int speedX, int speedY) {
        super(locationX, locationY, speedX, speedY);
    }
    @Override
    public void effect(HeroAircraft hero) {
        System.out.println("FirePlusSupply active!");
        LinearShotStrategy linear = new LinearShotStrategy(1, 30, hero.getSpeedY());
        hero.setShootStrategy(new CircleShotStrategy(8, 20, hero.getSpeedY(), 3));
        hero.scheduleRecover(linear, 8);
    }
}

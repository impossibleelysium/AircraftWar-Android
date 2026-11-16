package edu.hitsz.prop;

import edu.hitsz.aircraft.HeroAircraft;
import edu.hitsz.strategy.LinearShotStrategy;
import edu.hitsz.strategy.ScatterShotStrategy;

public class PropBullet extends AbstractProp{
    public PropBullet(int locationX, int locationY, int speedX, int speedY) {
        super(locationX, locationY, speedX, speedY);
    }
    @Override
    public void effect(HeroAircraft hero) {
        System.out.println("FireSupply active!");
        LinearShotStrategy linear = new LinearShotStrategy(1, 30, hero.getSpeedY());
        hero.setShootStrategy(new ScatterShotStrategy(3,30,hero.getSpeedY()));
        hero.scheduleRecover(linear, 15);
    }
}

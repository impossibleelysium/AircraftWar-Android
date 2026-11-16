package edu.hitsz.strategy;

import edu.hitsz.bullet.BaseBullet;
import edu.hitsz.aircraft.AbstractAircraft;
import edu.hitsz.bullet.EnemyBullet;
import edu.hitsz.bullet.HeroBullet;


import java.util.LinkedList;
import java.util.List;

public class ScatterShotStrategy implements ShootStrategy {
    private int shootNum;
    private int Power;
    private int SpeedY;

    public ScatterShotStrategy(int shootNum,int power,int speedY){
        this.shootNum = shootNum;
        this.Power = power;
        this.SpeedY = speedY;
    }

    @Override
    public List<BaseBullet> shoot(AbstractAircraft aircraft){
        List<BaseBullet> bullets=new LinkedList<>();
        boolean isHero = aircraft.isHero();
        int x = aircraft.getLocationX();
        int y = aircraft.getLocationY();
        int speedX = 0;
        for (int i = 0; i < shootNum;i++){
            int offset = (i*2 - shootNum + 1)*10;
            int acceleration = (i*2 - shootNum + 1);
            if(isHero)bullets.add(new HeroBullet(x + offset,y-2,speedX + acceleration,SpeedY-10,Power + aircraft.getDamageBonus()));
            else bullets.add(new EnemyBullet(x+offset,y+2,speedX + acceleration,SpeedY+5,Power));
        }
        return bullets;
    }

}
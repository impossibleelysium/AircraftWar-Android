package edu.hitsz.strategy;

import edu.hitsz.bullet.BaseBullet;
import edu.hitsz.aircraft.AbstractAircraft;
import edu.hitsz.bullet.EnemyBullet;
import edu.hitsz.bullet.HeroBullet;


import java.util.LinkedList;
import java.util.List;

public class CircleShotStrategy implements ShootStrategy {
    private int shootNum;
    private int Power;
    private int SpeedY;
    private int RadialSpeed;

    public CircleShotStrategy(int shootNum,int power,int speedY,int radialSpeed){
        this.shootNum = shootNum;
        this.Power = power;
        this.SpeedY = speedY;
        this.RadialSpeed = radialSpeed;
    }

    @Override
    public List<BaseBullet> shoot(AbstractAircraft aircraft){
        List<BaseBullet> bullets=new LinkedList<>();
        boolean isHero = aircraft.isHero();
        int x = aircraft.getLocationX();
        int y = aircraft.getLocationY() + aircraft.getHeight()/2;
        int speedX = 0;
        double angleStep = 360.0/shootNum;
        for (int i = 0; i < shootNum;i++){
            double angle = Math.toRadians(i * angleStep);
            int radialSpeedX = (int)(RadialSpeed * Math.cos(angle));
            int radialSpeedY = (int)(RadialSpeed * Math.sin(angle));
            if(isHero)bullets.add(new HeroBullet(x,y-2,speedX + radialSpeedX,SpeedY-10-radialSpeedY,Power + aircraft.getDamageBonus()));
            else bullets.add(new EnemyBullet(x,y+2,speedX + radialSpeedX,SpeedY+15+radialSpeedY,Power));
        }
        return bullets;
    }

}
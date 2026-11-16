package edu.hitsz.prop;

import edu.hitsz.aircraft.HeroAircraft;

public class PropFactory {
    public static AbstractProp createProp(String type,int x,int y,int speedX,int speedY) throws IllegalAccessException {
        switch (type){
            case "Blood":
                return new PropBlood(x,y,speedX,speedY);
            case "Bullet":
                return new PropBullet(x,y,speedX,speedY);
            case "BulletPlus":
                return new PropBulletPlus(x,y,speedX,speedY);
            case "Bomb":
                return new PropBomb(x,y,speedX,speedY);
            case "Freeze":
                return new PropFreeze(x,y,speedX,speedY);
            default:
                return null;
        }
    }
}

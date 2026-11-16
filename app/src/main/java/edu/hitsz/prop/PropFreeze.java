package edu.hitsz.prop;

import edu.hitsz.aircraft.HeroAircraft;

public class PropFreeze extends AbstractProp{
    public PropFreeze(int locationX, int locationY, int speedX, int speedY) {
        super(locationX, locationY, speedX, speedY);
    }
    @Override
    public void effect(HeroAircraft hero) {
        System.out.println("Freezing!");
    }
}
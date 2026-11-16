package edu.hitsz.observer;

public class FreezeSubject extends PropSubject {

    @Override
    public void notifyObservers() {
        for (PropObserver observer : observers) {
            observer.onFreeze();
        }
    }

    public void trigger() {
        System.out.println("==== 冰冻道具生效！====");
        notifyObservers();
    }
}
package edu.hitsz.observer;

public class BombSubject extends PropSubject {

    @Override
    public void notifyObservers() {
        for (PropObserver observer : observers) {
            observer.onBomb();
        }
    }

    public void trigger() {
        System.out.println("==== 炸弹爆炸！====");
        notifyObservers();
    }
}
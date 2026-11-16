package edu.hitsz.factory;

import edu.hitsz.aircraft.EliteEnemy;
import edu.hitsz.aircraft.EnemyAircraft;
import edu.hitsz.ImageManager;
import edu.hitsz.application.GameConfig;

public class EliteEnemyFactory implements EnemyFactory{

    @Override
    public EnemyAircraft createEnemy(){
        int x = (int) (Math.random() * (GameConfig.WINDOW_WIDTH - ImageManager.MOB_ENEMY_IMAGE.getWidth()));
        int y = (int) (Math.random() * GameConfig.WINDOW_HEIGHT * 0.05);
        return new EliteEnemy(x,y, 0,10,30);
    }
}
package edu.hitsz.factory;

import edu.hitsz.aircraft.EnemyAircraft;
import edu.hitsz.aircraft.MobEnemy;
import edu.hitsz.ImageManager;
import edu.hitsz.application.GameConfig;

public class MobEnemyFactory implements EnemyFactory{

    @Override
    public EnemyAircraft createEnemy(){
        int x = (int) (Math.random() * (GameConfig.WINDOW_WIDTH - ImageManager.MOB_ENEMY_IMAGE.getWidth()));
        int y = (int) (Math.random() * GameConfig.WINDOW_HEIGHT * 0.05);
        return new MobEnemy(x,y,0,10,30);
    }
}

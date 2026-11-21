package edu.hitsz.factory;

import edu.hitsz.aircraft.EnemyAircraft;
import edu.hitsz.aircraft.MobEnemy;
import edu.hitsz.ImageManager;
import edu.hitsz.application.GameConfig;

public class MobEnemyFactory implements EnemyFactory{

    @Override
    public EnemyAircraft createEnemy(){
        int halfWidth = ImageManager.MOB_ENEMY_IMAGE.getWidth() / 2;
        int x = halfWidth + (int) (Math.random()
                * (GameConfig.WINDOW_WIDTH - 2 * halfWidth));
        int y = ImageManager.MOB_ENEMY_IMAGE.getHeight() / 2;
        return new MobEnemy(x,y,0,10,30);
    }
}

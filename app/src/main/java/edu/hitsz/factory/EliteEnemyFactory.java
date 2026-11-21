package edu.hitsz.factory;

import edu.hitsz.aircraft.EliteEnemy;
import edu.hitsz.aircraft.EnemyAircraft;
import edu.hitsz.ImageManager;
import edu.hitsz.application.GameConfig;

public class EliteEnemyFactory implements EnemyFactory{

    @Override
    public EnemyAircraft createEnemy(){
        int halfWidth = ImageManager.ELITE_ENEMY_IMAGE.getWidth() / 2;
        int x = halfWidth + (int) (Math.random()
                * (GameConfig.WINDOW_WIDTH - 2 * halfWidth));
        int y = ImageManager.ELITE_ENEMY_IMAGE.getHeight() / 2;
        return new EliteEnemy(x,y, 0,10,30);
    }
}

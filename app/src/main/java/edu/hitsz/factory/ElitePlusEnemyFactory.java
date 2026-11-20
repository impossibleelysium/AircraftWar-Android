package edu.hitsz.factory;

import edu.hitsz.aircraft.ElitePlusEnemy;
import edu.hitsz.aircraft.EnemyAircraft;
import edu.hitsz.ImageManager;
import edu.hitsz.application.GameConfig;

public class ElitePlusEnemyFactory implements EnemyFactory{

    @Override
    public EnemyAircraft createEnemy(){
        int halfWidth = ImageManager.ELITE_PLUS_ENEMY_IMAGE.getWidth() / 2;
        int x = halfWidth + (int) (Math.random()
                * (GameConfig.WINDOW_WIDTH - 2 * halfWidth));
        int y = ImageManager.ELITE_PLUS_ENEMY_IMAGE.getHeight() / 2;
        return new ElitePlusEnemy(x,y, (int) (Math.random() * 7) - 3,10,30);
    }
}

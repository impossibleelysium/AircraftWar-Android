package edu.hitsz.factory;

import edu.hitsz.aircraft.EliteProEnemy;
import edu.hitsz.aircraft.EnemyAircraft;
import edu.hitsz.ImageManager;
import edu.hitsz.application.GameConfig;

public class EliteProEnemyFactory implements EnemyFactory{

    @Override
    public EnemyAircraft createEnemy(){
        int halfWidth = ImageManager.ELITE_PRO_ENEMY_IMAGE.getWidth() / 2;
        int x = halfWidth + (int) (Math.random()
                * (GameConfig.WINDOW_WIDTH - 2 * halfWidth));
        int y = ImageManager.ELITE_PRO_ENEMY_IMAGE.getHeight() / 2;
        return new EliteProEnemy(x,y,(int) (Math.random() * 7) - 3,10,50);
    }
}

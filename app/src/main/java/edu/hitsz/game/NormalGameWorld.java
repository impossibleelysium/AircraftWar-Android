// app/src/main/java/edu/hitsz/game/NormalGameWorld.java
package edu.hitsz.game;

import android.content.Context;

import java.util.Arrays;

import edu.hitsz.aircraft.EnemyAircraft;
import edu.hitsz.aircraft.HeroAircraft;
import edu.hitsz.factory.EliteEnemyFactory;
import edu.hitsz.factory.ElitePlusEnemyFactory;
import edu.hitsz.factory.EliteProEnemyFactory;
import edu.hitsz.factory.MobEnemyFactory;

public class NormalGameWorld extends GameWorld {

    public NormalGameWorld(Context context) {
        super(context, "普通");
    }

    @Override
    protected void initSettings() {
        enemyMaxNumber = 7;
        enemySpawnCycle = 20;
        heroShootCycle = 20;
        enemyShootCycle = 24;
        bossScoreThreshold = 500;

        enemyFactories = Arrays.asList(
                new MobEnemyFactory(),
                new EliteEnemyFactory(),
                new ElitePlusEnemyFactory(),
                new EliteProEnemyFactory()
        );
    }

    @Override
    protected boolean canSpawnBoss() {
        return true;
    }

    @Override
    protected int getBossHp() {
        return 500;
    }

    @Override
    protected void increaseDifficulty() {
        difficultyTimer++;
        if (difficultyTimer % 500 == 0) {
            enemySpawnCycle = Math.max(10, enemySpawnCycle - 0.5);
            EnemyAircraft.addHpBonus(10);
            EnemyAircraft.addSpeedBonus(1);

            if (HeroAircraft.getInstance().getDamageBonus() < 50) {
                HeroAircraft.addDamageBonus(5);
            }
        }
    }
}

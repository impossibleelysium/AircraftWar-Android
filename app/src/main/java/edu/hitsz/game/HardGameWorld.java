package edu.hitsz.game;

import android.content.Context;

import java.util.Arrays;

import edu.hitsz.aircraft.EnemyAircraft;
import edu.hitsz.factory.EliteEnemyFactory;
import edu.hitsz.factory.ElitePlusEnemyFactory;
import edu.hitsz.factory.EliteProEnemyFactory;
import edu.hitsz.factory.MobEnemyFactory;

public class HardGameWorld extends GameWorld {

    public HardGameWorld(Context context) {
        super(context, "困难");
    }

    @Override
    protected void initSettings() {
        enemyMaxNumber = 10;
        enemySpawnCycle = 15;
        heroShootCycle = 20;
        enemyShootCycle = 18;
        bossScoreThreshold = 400;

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
        return 800;
    }

    @Override
    protected void increaseDifficulty() {
        difficultyTimer++;

        // 约每 300 个逻辑周期增强一次敌机
        if (difficultyTimer % 300 == 0) {
            enemySpawnCycle = Math.max(8, enemySpawnCycle - 0.5);
            EnemyAircraft.addHpBonus(15);
            EnemyAircraft.addSpeedBonus(1);
        }
    }
}
package edu.hitsz.game;

import android.content.Context;

import java.util.Arrays;

import edu.hitsz.factory.EliteEnemyFactory;
import edu.hitsz.factory.MobEnemyFactory;

public class EasyGameWorld extends GameWorld {

    public EasyGameWorld(Context context) {
        super(context, "简单");
    }

    @Override
    protected void initSettings() {
        // 同屏敌机较少
        enemyMaxNumber = 5;

        // 数值越大，生成间隔越长
        enemySpawnCycle = 30;

        heroShootCycle = 20;

        // 敌机射击较慢
        enemyShootCycle = 35;

        // 简单模式不会生成 Boss，这个值暂时不会使用
        bossScoreThreshold = 1000;

        // 简单模式只生成普通敌机和精英敌机
        enemyFactories = Arrays.asList(
                new MobEnemyFactory(),
                new EliteEnemyFactory()
        );
    }

    @Override
    protected boolean canSpawnBoss() {
        return false;
    }

    @Override
    protected int getBossHp() {
        return 0;
    }

    @Override
    protected void increaseDifficulty() {
        // 简单模式不随时间提升难度
    }
}
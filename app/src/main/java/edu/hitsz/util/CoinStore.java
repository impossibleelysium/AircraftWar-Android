package edu.hitsz.util;

import android.content.Context;
import android.content.SharedPreferences;

/** 本地金币账户，商城消费与对局奖励都走这里。 */
public final class CoinStore {
    private static final String PREFS = "game_menu";
    private static final String KEY = "coins";
    /** 首次进入游戏的初始金币，方便体验商城。 */
    private static final int INITIAL_COINS = 10;

    public static int get(Context context) {
        return prefs(context).getInt(KEY, INITIAL_COINS);
    }

    public static void add(Context context, int amount) {
        if (amount <= 0) {
            return;
        }
        prefs(context).edit().putInt(KEY, get(context) + amount).apply();
    }

    public static boolean spend(Context context, int amount) {
        int current = get(context);
        if (amount <= 0 || current < amount) {
            return false;
        }
        prefs(context).edit().putInt(KEY, current - amount).apply();
        return true;
    }

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext()
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private CoinStore() {
    }
}

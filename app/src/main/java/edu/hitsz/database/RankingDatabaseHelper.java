package edu.hitsz.database;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

public class RankingDatabaseHelper extends SQLiteOpenHelper {

    // 数据库文件名
    private static final String DATABASE_NAME =
            "ranking.db";

    // 数据库结构版本
    private static final int DATABASE_VERSION = 2;

    // 表名和字段名交给 SQLiteScoreDao 复用
    public static final String TABLE_SCORES =
            "scores";

    public static final String COLUMN_ID =
            "_id";

    public static final String COLUMN_PLAYER_NAME =
            "player_name";

    public static final String COLUMN_SCORE =
            "score";

    public static final String COLUMN_RECORD_TIME =
            "record_time";

    public static final String COLUMN_DIFFICULTY =
            "difficulty";

    public RankingDatabaseHelper(Context context) {
        super(
                context.getApplicationContext(),
                DATABASE_NAME,
                null,
                DATABASE_VERSION
        );
    }

    @Override
    public void onCreate(SQLiteDatabase database) {
        String createTableSql =
                "CREATE TABLE " + TABLE_SCORES + " ("
                        + COLUMN_ID
                        + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                        + COLUMN_PLAYER_NAME
                        + " TEXT NOT NULL, "
                        + COLUMN_SCORE
                        + " INTEGER NOT NULL, "
                        + COLUMN_RECORD_TIME
                        + " TEXT NOT NULL, "
                        + COLUMN_DIFFICULTY
                        + " TEXT NOT NULL"
                        + ")";

        database.execSQL(createTableSql);
        addOwnershipColumns(database);
    }

    @Override
    public void onUpgrade(
            SQLiteDatabase database,
            int oldVersion,
            int newVersion
    ) {
        if (oldVersion < 2) addOwnershipColumns(database);
    }

    private void addOwnershipColumns(SQLiteDatabase database) {
        database.execSQL("ALTER TABLE scores ADD COLUMN owner TEXT NOT NULL DEFAULT ''");
        database.execSQL("ALTER TABLE scores ADD COLUMN cloud_record_id TEXT");
        database.execSQL("ALTER TABLE scores ADD COLUMN cloud_uploaded INTEGER NOT NULL DEFAULT 0");
    }
}

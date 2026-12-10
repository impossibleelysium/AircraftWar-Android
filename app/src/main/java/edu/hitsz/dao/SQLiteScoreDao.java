package edu.hitsz.dao;

import android.content.ContentValues;
import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.util.Log;
import android.database.Cursor;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import edu.hitsz.account.AccountClient;

import edu.hitsz.database.RankingDatabaseHelper;

public class SQLiteScoreDao implements ScoreDao, AutoCloseable {

    private static final String TAG = "SQLiteScoreDao";

    private static final DateTimeFormatter TIME_FORMATTER =
            DateTimeFormatter.ISO_LOCAL_DATE_TIME;

    private final RankingDatabaseHelper databaseHelper;
    private final String difficulty;
    private final String owner;

    public SQLiteScoreDao(
            Context context,
            String difficulty
    ) {
        this(context, difficulty, AccountClient.currentOwner());
    }

    public SQLiteScoreDao(Context context, String difficulty, String owner) {
        this.owner = owner == null ? "" : owner;
        databaseHelper =
                new RankingDatabaseHelper(context);

        this.difficulty =
                difficulty == null ? "普通" : difficulty;
    }

    @Override
    public void AddScore(int score, String playerName) {
        SQLiteDatabase database =
                databaseHelper.getWritableDatabase();

        ContentValues values = new ContentValues();

        values.put(
                RankingDatabaseHelper.COLUMN_PLAYER_NAME,
                playerName
        );

        values.put(
                RankingDatabaseHelper.COLUMN_SCORE,
                score
        );

        values.put(
                RankingDatabaseHelper.COLUMN_RECORD_TIME,
                LocalDateTime.now().format(TIME_FORMATTER)
        );

        values.put(
                RankingDatabaseHelper.COLUMN_DIFFICULTY,
                difficulty
        );

        values.put("owner", owner);
        if (!owner.isEmpty()) {
            values.put("cloud_record_id", UUID.randomUUID().toString());
        }

        long newId = database.insert(
                RankingDatabaseHelper.TABLE_SCORES,
                null,
                values
        );

        if (newId == -1) {
            Log.e(TAG, "保存成绩失败");
        } else {
            Log.d(TAG, "保存成绩成功，id=" + newId);
        }
    }

    @Override
    public List<PlayerScore> getAllScores() {
        List<PlayerScore> scores = new ArrayList<>();
        String accountName = !owner.isEmpty() && owner.equals(AccountClient.currentOwner())
                ? AccountClient.username() : "";

        SQLiteDatabase database =
                databaseHelper.getReadableDatabase();

        String[] columns = {
                RankingDatabaseHelper.COLUMN_ID,
                RankingDatabaseHelper.COLUMN_PLAYER_NAME,
                RankingDatabaseHelper.COLUMN_SCORE,
                RankingDatabaseHelper.COLUMN_RECORD_TIME
        };

        String selection =
                RankingDatabaseHelper.COLUMN_DIFFICULTY + "=? AND owner=?";

        String[] selectionArgs = {
                difficulty, owner
        };

        String orderBy =
                RankingDatabaseHelper.COLUMN_SCORE + " DESC, "
                        + RankingDatabaseHelper.COLUMN_RECORD_TIME
                        + " ASC";

        try (Cursor cursor = database.query(
                RankingDatabaseHelper.TABLE_SCORES,
                columns,
                selection,
                selectionArgs,
                null,
                null,
                orderBy
        )) {
            int idIndex = cursor.getColumnIndexOrThrow(
                    RankingDatabaseHelper.COLUMN_ID
            );

            int nameIndex = cursor.getColumnIndexOrThrow(
                    RankingDatabaseHelper.COLUMN_PLAYER_NAME
            );

            int scoreIndex = cursor.getColumnIndexOrThrow(
                    RankingDatabaseHelper.COLUMN_SCORE
            );

            int timeIndex = cursor.getColumnIndexOrThrow(
                    RankingDatabaseHelper.COLUMN_RECORD_TIME
            );

            int rank = 1;

            while (cursor.moveToNext()) {
                long id = cursor.getLong(idIndex);
                String playerName = cursor.getString(nameIndex);
                int score = cursor.getInt(scoreIndex);
                String timeText = cursor.getString(timeIndex);

                LocalDateTime recordTime =
                        LocalDateTime.parse(
                                timeText,
                                TIME_FORMATTER
                        );

                PlayerScore playerScore =
                        new PlayerScore(
                                rank,
                                playerName,
                                score,
                                recordTime
                        );

                playerScore.setId(id);
                playerScore.setAccountName(accountName);
                scores.add(playerScore);

                rank++;
            }
        }

        return scores;
    }

    @Override
    public boolean deleteScore(PlayerScore score) {
        if (score == null || score.getId() <= 0) {
            return false;
        }

        SQLiteDatabase database =
                databaseHelper.getWritableDatabase();

        String whereClause =
                RankingDatabaseHelper.COLUMN_ID + "=? AND "
                        + RankingDatabaseHelper.COLUMN_DIFFICULTY
                        + "=? AND owner=?";

        String[] whereArgs = {
                String.valueOf(score.getId()),
                difficulty, owner
        };

        int deletedRows = database.delete(
                RankingDatabaseHelper.TABLE_SCORES,
                whereClause,
                whereArgs
        );

        return deletedRows > 0;
    }

    public static final class PendingScore {
        public final String recordId;
        public final String name;
        public final int score;
        public final String difficulty;

        PendingScore(String recordId, String name, int score, String difficulty) {
            this.recordId = recordId;
            this.name = name;
            this.score = score;
            this.difficulty = difficulty;
        }
    }

    public List<PendingScore> pendingScores() {
        List<PendingScore> pending = new ArrayList<>();
        try (Cursor rows = databaseHelper.getReadableDatabase().rawQuery(
                "SELECT cloud_record_id, player_name, score, difficulty FROM scores"
                        + " WHERE owner=? AND cloud_record_id IS NOT NULL AND cloud_uploaded=0"
                        + " ORDER BY _id LIMIT 20", new String[]{owner})) {
            while (rows.moveToNext()) {
                pending.add(new PendingScore(rows.getString(0), rows.getString(1),
                        rows.getInt(2), rows.getString(3)));
            }
        }
        return pending;
    }

    public void markUploaded(String recordId) {
        ContentValues values = new ContentValues();
        values.put("cloud_uploaded", 1);
        databaseHelper.getWritableDatabase().update(RankingDatabaseHelper.TABLE_SCORES, values,
                "owner=? AND cloud_record_id=?", new String[]{owner, recordId});
    }

    @Override
    public void close() {
        databaseHelper.close();
    }

    @Override
    public void printRanking() {
        List<PlayerScore> scores = getAllScores();

        if (scores.isEmpty()) {
            Log.d(TAG, difficulty + "模式排行榜为空");
            return;
        }

        Log.d(TAG, "===== " + difficulty + "模式排行榜 =====");

        for (PlayerScore score : scores) {
            Log.d(TAG, score.toString());
        }
    }
}
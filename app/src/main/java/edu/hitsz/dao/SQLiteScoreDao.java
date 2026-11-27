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

import edu.hitsz.database.RankingDatabaseHelper;

public class SQLiteScoreDao implements ScoreDao {

    private static final String TAG = "SQLiteScoreDao";

    private static final DateTimeFormatter TIME_FORMATTER =
            DateTimeFormatter.ISO_LOCAL_DATE_TIME;

    private final RankingDatabaseHelper databaseHelper;
    private final String difficulty;

    public SQLiteScoreDao(
            Context context,
            String difficulty
    ) {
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

        SQLiteDatabase database =
                databaseHelper.getReadableDatabase();

        String[] columns = {
                RankingDatabaseHelper.COLUMN_ID,
                RankingDatabaseHelper.COLUMN_PLAYER_NAME,
                RankingDatabaseHelper.COLUMN_SCORE,
                RankingDatabaseHelper.COLUMN_RECORD_TIME
        };

        String selection =
                RankingDatabaseHelper.COLUMN_DIFFICULTY + "=?";

        String[] selectionArgs = {
                difficulty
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
                        + "=?";

        String[] whereArgs = {
                String.valueOf(score.getId()),
                difficulty
        };

        int deletedRows = database.delete(
                RankingDatabaseHelper.TABLE_SCORES,
                whereClause,
                whereArgs
        );

        return deletedRows > 0;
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
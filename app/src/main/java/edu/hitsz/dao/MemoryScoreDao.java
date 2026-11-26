package edu.hitsz.dao;

import android.util.Log;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class MemoryScoreDao implements ScoreDao {

    private static final MemoryScoreDao INSTANCE = new MemoryScoreDao();

    private final List<PlayerScore> scores = new ArrayList<>();
    private long nextId = 1;

    private MemoryScoreDao() {
        addSample("胡欢欢", 980);
        addSample("李烨萍", 865);
        addSample("张伟", 742);
        addSample("王芳", 690);
    }

    public static MemoryScoreDao getInstance() {
        return INSTANCE;
    }

    private void addSample(String name, int score) {
        PlayerScore item = new PlayerScore(
                0, name, score, LocalDateTime.now());
        item.setId(nextId++);
        scores.add(item);
    }

    @Override
    public void AddScore(int score, String playerName) {
        PlayerScore item = new PlayerScore(
                0, playerName, score, LocalDateTime.now());
        item.setId(nextId++);
        scores.add(item);
        printRanking();
    }

    @Override
    public List<PlayerScore> getAllScores() {
        return new ArrayList<>(scores);
    }

    @Override
    public boolean deleteScore(PlayerScore score) {
        if (score == null) {
            return false;
        }

        return scores.removeIf(item -> item.getId() == score.getId());
    }

    @Override
    public void printRanking() {
        List<PlayerScore> copy = new ArrayList<>(scores);
        copy.sort((a, b) -> Integer.compare(b.getScore(), a.getScore()));

        for (int i = 0; i < copy.size(); i++) {
            copy.get(i).setRank(i + 1);
            Log.d("Ranking", copy.get(i).toString());
        }
    }
}

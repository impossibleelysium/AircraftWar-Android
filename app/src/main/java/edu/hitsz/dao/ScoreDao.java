package edu.hitsz.dao;

import java.util.List;

public interface ScoreDao {

    void AddScore(int score, String playerName);

    List<PlayerScore> getAllScores();

    boolean deleteScore(PlayerScore score);

    void printRanking();
}
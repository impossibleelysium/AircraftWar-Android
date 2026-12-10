package edu.hitsz.dao;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class PlayerScore implements Comparable<PlayerScore> {

    private long id;
    private int rank;
    private String PlayerName;
    private String accountName = "";
    private int score;
    private LocalDateTime RecordTime;

    public PlayerScore(int rank, String PlayerName, int score, LocalDateTime RecordTime) {
        this.rank = rank;
        this.PlayerName = PlayerName;
        this.score = score;
        this.RecordTime = RecordTime;
    }

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public int getRank() {
        return rank;
    }

    public void setRank(int rank) {
        this.rank = rank;
    }

    public String getPlayerName() {
        return PlayerName;
    }

    public String getAccountName() {
        return accountName;
    }

    public void setAccountName(String accountName) {
        this.accountName = accountName;
    }

    public int getScore() {
        return score;
    }

    public LocalDateTime getRecordTime() {
        return RecordTime;
    }

    @Override
    public String toString() {
        DateTimeFormatter formatter =
                DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

        return String.format(
                "%-4d %-10s %-6d %s",
                rank,
                PlayerName,
                score,
                RecordTime == null ? "" : RecordTime.format(formatter)
        );
    }

    @Override
    public int compareTo(PlayerScore other) {
        return Integer.compare(this.score, other.score);
    }
}
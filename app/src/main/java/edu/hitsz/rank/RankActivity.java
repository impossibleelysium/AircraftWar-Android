package edu.hitsz.rank;

import android.os.Bundle;
import android.view.View;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import java.util.ArrayList;
import java.util.List;

import edu.hitsz.R;
import edu.hitsz.GameActivity;
import edu.hitsz.dao.SQLiteScoreDao;
import edu.hitsz.dao.PlayerScore;
import edu.hitsz.dao.ScoreDao;
import edu.hitsz.util.SoundEffectUtils;

public class RankActivity extends AppCompatActivity {

    public static final String EXTRA_DIFFICULTY = "difficulty";

    private ScoreDao scoreDao;
    private RankAdapter adapter;
    private TextView emptyView;
    private boolean soundEffectsEnabled;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_rank);

        String difficulty = getIntent().getStringExtra(EXTRA_DIFFICULTY);
        if (difficulty == null) {
            difficulty = "普通";
        }

        soundEffectsEnabled = getSharedPreferences(
                "game_menu", MODE_PRIVATE)
                .getBoolean(
                        GameActivity.EXTRA_SOUND_EFFECTS_ENABLED,
                        true);

        // 队友完成 SQLite 后改成：
        // scoreDao = new ScoreDaoImpl(this, difficulty);
        scoreDao = new SQLiteScoreDao(this, difficulty);

        ListView listView = findViewById(R.id.lv_rank);
        emptyView = findViewById(R.id.tv_empty);

        adapter = new RankAdapter(
                this, soundEffectsEnabled, this::confirmDelete);
        listView.setAdapter(adapter);

        SoundEffectUtils.apply(
                findViewById(android.R.id.content),
                soundEffectsEnabled);

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());

        loadScores();
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadScores();
    }

    private void loadScores() {
        List<PlayerScore> scores = scoreDao.getAllScores();

        if (scores == null) {
            scores = new ArrayList<>();
        }

        scores.sort((a, b) ->
                Integer.compare(b.getScore(), a.getScore()));

        for (int i = 0; i < scores.size(); i++) {
            scores.get(i).setRank(i + 1);
        }

        adapter.setData(scores);

        emptyView.setVisibility(
                scores.isEmpty() ? View.VISIBLE : View.GONE
        );
    }

    private void confirmDelete(PlayerScore score) {
        AlertDialog alertDialog = new AlertDialog.Builder(this)
                .setTitle("删除记录")
                .setMessage(
                        "确定删除 " + score.getPlayerName()
                                + " 的成绩吗？"
                )
                .setNegativeButton("取消", null)
                .setPositiveButton("删除", (dialog, which) -> {
                    boolean success = scoreDao.deleteScore(score);

                    if (success) {
                        loadScores();
                        Toast.makeText(
                                this,
                                "删除成功",
                                Toast.LENGTH_SHORT
                        ).show();
                    } else {
                        Toast.makeText(
                                this,
                                "删除失败",
                                Toast.LENGTH_SHORT
                        ).show();
                    }
                })
                .show();

        SoundEffectUtils.apply(
                alertDialog.getWindow().getDecorView(),
                soundEffectsEnabled);
    }
}

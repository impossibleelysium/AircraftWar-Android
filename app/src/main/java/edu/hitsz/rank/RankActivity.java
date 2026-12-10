package edu.hitsz.rank;

import android.os.Bundle;
import android.graphics.Typeface;
import android.view.View;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.content.res.AppCompatResources;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.List;

import edu.hitsz.R;
import edu.hitsz.GameActivity;
import edu.hitsz.dao.SQLiteScoreDao;
import edu.hitsz.dao.PlayerScore;
import edu.hitsz.dao.ScoreDao;
import edu.hitsz.util.CloudRankClient;
import edu.hitsz.account.AccountClient;
import edu.hitsz.account.AccountDialog;
import edu.hitsz.util.SoundEffectUtils;

public class RankActivity extends AppCompatActivity {

    public static final String EXTRA_DIFFICULTY = "difficulty";

    private ScoreDao scoreDao;
    private RankAdapter adapter;
    private TextView emptyView;
    private boolean soundEffectsEnabled;
    private String difficulty;
    private TextView tabEasy;
    private TextView tabNormal;
    private TextView tabHard;
    private TextView tabLocal;
    private TextView tabCloud;
    private boolean cloudMode = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        AccountClient.initialize(this);
        setContentView(R.layout.activity_rank);

        difficulty = getIntent().getStringExtra(EXTRA_DIFFICULTY);
        if (difficulty == null) {
            difficulty = "普通";
        }

        soundEffectsEnabled = getSharedPreferences(
                "game_menu", MODE_PRIVATE)
                .getBoolean(
                        GameActivity.EXTRA_SOUND_EFFECTS_ENABLED,
                        true);



        ListView listView = findViewById(R.id.lv_rank);
        emptyView = findViewById(R.id.tv_empty);

        adapter = new RankAdapter(
                this, soundEffectsEnabled, this::confirmDelete);
        listView.setAdapter(adapter);

        SoundEffectUtils.apply(
                findViewById(android.R.id.content),
                soundEffectsEnabled);

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());

        bindSourceTabs();
        bindDifficultyTabs();
        loadScores();
    }

    private void bindSourceTabs() {
        tabLocal = findViewById(R.id.tab_local);
        tabCloud = findViewById(R.id.tab_cloud);
        tabLocal.setOnClickListener(v -> switchSource(false));
        tabCloud.setOnClickListener(v -> switchSource(true));
        updateSourceTabs();
    }

    private void switchSource(boolean cloud) {
        if (cloudMode == cloud) {
            return;
        }
        if (!cloud) {
            selectSource(false);
            return;
        }
        if (AccountClient.currentOwner().isEmpty()) {
            AccountDialog.show(this, false, () -> selectSource(true));
            return;
        }
        AccountClient.checkSession(error -> {
            if (isFinishing() || isDestroyed()) return;
            if (error == null) {
                selectSource(true);
            } else if (AccountClient.currentOwner().isEmpty()) {
                AccountDialog.show(this, false, () -> selectSource(true));
            } else {
                Toast.makeText(this, error, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void selectSource(boolean cloud) {
        cloudMode = cloud;
        updateSourceTabs();
        loadScores();
    }

    private void updateSourceTabs() {
        styleTab(tabLocal, !cloudMode);
        styleTab(tabCloud, cloudMode);
    }

    private void bindDifficultyTabs() {
        tabEasy = findViewById(R.id.tab_easy);
        tabNormal = findViewById(R.id.tab_normal);
        tabHard = findViewById(R.id.tab_hard);

        tabEasy.setOnClickListener(v -> switchDifficulty("简单"));
        tabNormal.setOnClickListener(v -> switchDifficulty("普通"));
        tabHard.setOnClickListener(v -> switchDifficulty("困难"));

        updateTabs();
    }

    private void switchDifficulty(String value) {
        if (value.equals(difficulty)) {
            return;
        }
        difficulty = value;
        updateTabs();
        loadScores();
    }

    private void updateTabs() {
        styleTab(tabEasy, "简单");
        styleTab(tabNormal, "普通");
        styleTab(tabHard, "困难");
    }

    private void styleTab(TextView tab, String value) {
        styleTab(tab, value.equals(difficulty));
    }

    private void styleTab(TextView tab, boolean selected) {
        tab.setBackgroundResource(selected
                ? R.drawable.menu_start : R.drawable.game_settings_secondary);
        tab.setTextColor(selected ? 0xFFECFDFF : 0xFF9AAFCA);
        tab.setTypeface(null,
                selected ? Typeface.BOLD : Typeface.NORMAL);
        tab.setSoundEffectsEnabled(soundEffectsEnabled);
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadScores();
    }

    @Override
    protected void onDestroy() {
        if (scoreDao instanceof SQLiteScoreDao) {
            ((SQLiteScoreDao) scoreDao).close();
        }
        super.onDestroy();
    }

    private void loadScores() {
        if (cloudMode && !AccountClient.currentOwner().isEmpty()) {
            loadCloudScores();
            return;
        }
        if (cloudMode) {
            cloudMode = false;
            updateSourceTabs();
        }

        emptyView.setText("暂无排行榜数据");
        if (scoreDao instanceof SQLiteScoreDao) {
            ((SQLiteScoreDao) scoreDao).close();
        }
        scoreDao = new SQLiteScoreDao(this, difficulty);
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

    private void loadCloudScores() {
        emptyView.setText("正在加载云端榜单…");
        emptyView.setVisibility(View.VISIBLE);
        final String requested = difficulty;
        final String requestedOwner = AccountClient.currentOwner();

        CloudRankClient.fetch(this, requested, (scores, error) -> {
            if (isFinishing() || isDestroyed() || !cloudMode || !requested.equals(difficulty)
                    || !requestedOwner.equals(AccountClient.currentOwner())) {
                return;
            }
            if (error != null) {
                adapter.setData(new ArrayList<>());
                emptyView.setText("无法连接云端榜单");
                emptyView.setVisibility(View.VISIBLE);
                return;
            }
            for (int i = 0; i < scores.size(); i++) {
                scores.get(i).setRank(i + 1);
            }
            adapter.setData(scores);
            emptyView.setText("暂无云端记录");
            emptyView.setVisibility(scores.isEmpty()
                    ? View.VISIBLE : View.GONE);
        });
    }

    private void confirmDelete(PlayerScore score) {
        if (cloudMode) {
            Toast.makeText(this, "云端榜单不能在本机删除",
                    Toast.LENGTH_SHORT).show();
            return;
        }

        View panel = getLayoutInflater().inflate(R.layout.rank_delete_dialog, null);
        TextView message = panel.findViewById(R.id.rank_delete_message);
        message.setText(getString(R.string.rank_delete_message, score.getPlayerName()));

        AlertDialog alertDialog = new MaterialAlertDialogBuilder(this, R.style.MenuDialog)
                .setBackground(AppCompatResources.getDrawable(this, R.drawable.rank_delete_panel))
                .setView(panel)
                .create();
        panel.findViewById(R.id.rank_delete_cancel).setOnClickListener(view -> alertDialog.dismiss());
        panel.findViewById(R.id.rank_delete_apply).setOnClickListener(view -> {
            boolean success = scoreDao.deleteScore(score);
            if (success) {
                loadScores();
            }
            Toast.makeText(this, success ? "删除成功" : "删除失败", Toast.LENGTH_SHORT).show();
            alertDialog.dismiss();
        });
        alertDialog.show();

        SoundEffectUtils.apply(
                alertDialog.getWindow().getDecorView(),
                soundEffectsEnabled);
    }
}

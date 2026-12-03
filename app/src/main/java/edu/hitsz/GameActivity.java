package edu.hitsz;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.os.Bundle;
import android.text.InputType;
import android.widget.EditText;
import android.widget.LinearLayout;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AlertDialog;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import edu.hitsz.dao.SQLiteScoreDao;
import edu.hitsz.dao.ScoreDao;
import edu.hitsz.game.BaseGame;
import edu.hitsz.music.MyMediaPlayer;
import edu.hitsz.music.MySoundPool;
import edu.hitsz.rank.RankActivity;
import edu.hitsz.util.SoundEffectUtils;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

public class GameActivity extends AppCompatActivity {

    public static final String EXTRA_DIFFICULTY = "difficulty";
    public static final String EXTRA_MUSIC_ENABLED = "music_enabled";
    public static final String EXTRA_SOUND_EFFECTS_ENABLED = "sound_effects_enabled";

    private boolean soundEffectsEnabled;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        hideSystemBars();

        String difficulty =
                getIntent().getStringExtra(EXTRA_DIFFICULTY);

        boolean musicEnabled = getIntent().getBooleanExtra(
                EXTRA_MUSIC_ENABLED, true);
        boolean soundEnabled = getIntent().getBooleanExtra(
                EXTRA_SOUND_EFFECTS_ENABLED, true);
        soundEffectsEnabled = soundEnabled;

        MyMediaPlayer.setMuted(!musicEnabled);
        MySoundPool.setMuted(!soundEnabled);

        BaseGame baseGame =
                new BaseGame(this, difficulty);

        baseGame.setOnGameOverListener(this::showGameOverDialog);

        setContentView(baseGame);
    }

    private void showGameOverDialog(int score, String difficulty) {
        EditText input = new EditText(this);
        input.setHint("请输入玩家名字");
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        input.setTextSize(16);
        input.setTextColor(Color.WHITE);
        input.setHintTextColor(0xFF9AAFCA);
        input.setBackgroundTintList(
                ColorStateList.valueOf(0xFF64E6FA));

        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(48, 16, 48, 0);
        container.addView(input, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        AlertDialog alertDialog = new MaterialAlertDialogBuilder(this, R.style.MenuDialog)
                .setTitle("游戏结束")
                .setMessage("本局得分：" + score)
                .setView(container)
                .setCancelable(false)
                .setPositiveButton("保存并查看排行榜", (dialog, which) -> {
                    String playerName = input.getText().toString().trim();
                    if (playerName.isEmpty()) {
                        playerName = "Player";
                    }

                    // 数据库完成后改成：
                    // ScoreDao scoreDao = new ScoreDaoImpl(this, difficulty);
                    ScoreDao scoreDao = new SQLiteScoreDao(this, difficulty);
                    scoreDao.AddScore(score, playerName);

                    Intent intent = new Intent(this, RankActivity.class);
                    intent.putExtra(RankActivity.EXTRA_DIFFICULTY, difficulty);
                    startActivity(intent);
                    finish();
                })
                .show();

        SoundEffectUtils.apply(
                alertDialog.getWindow().getDecorView(),
                soundEffectsEnabled);
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            hideSystemBars();
        }
    }

    private void hideSystemBars() {
        WindowInsetsControllerCompat controller =
                WindowCompat.getInsetsController(
                        getWindow(),
                        getWindow().getDecorView()
                );
        controller.hide(WindowInsetsCompat.Type.systemBars());
        controller.setSystemBarsBehavior(
                WindowInsetsControllerCompat
                        .BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        );
    }
}

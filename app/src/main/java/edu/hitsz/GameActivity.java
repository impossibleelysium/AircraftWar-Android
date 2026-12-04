package edu.hitsz;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.LinearLayout;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.widget.SwitchCompat;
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
import com.google.android.material.button.MaterialButton;

public class GameActivity extends AppCompatActivity {

    public static final String EXTRA_DIFFICULTY = "difficulty";
    public static final String EXTRA_MUSIC_ENABLED = "music_enabled";
    public static final String EXTRA_SOUND_EFFECTS_ENABLED = "sound_effects_enabled";

    private boolean soundEffectsEnabled;
    private BaseGame baseGame;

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

        baseGame = new BaseGame(this, difficulty);
        baseGame.setOnGameOverListener(this::showGameOverDialog);

        FrameLayout root = new FrameLayout(this);
        root.addView(baseGame, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));

        ImageButton settingsButton = new ImageButton(this);
        settingsButton.setImageResource(R.drawable.menu_settings_icon);
        settingsButton.setBackgroundColor(Color.TRANSPARENT);
        settingsButton.setAlpha(0.85f);
        settingsButton.setContentDescription("设置");
        settingsButton.setPadding(dp(8), dp(8), dp(8), dp(8));
        settingsButton.setOnClickListener(view -> showSettingsDialog());

        FrameLayout.LayoutParams buttonParams = new FrameLayout.LayoutParams(
                dp(40), dp(40), Gravity.BOTTOM | Gravity.START);
        buttonParams.setMargins(dp(10), 0, 0, dp(10));
        root.addView(settingsButton, buttonParams);

        setContentView(root);
    }

    private int dp(int value) {
        return Math.round(value * getResources()
                .getDisplayMetrics().density);
    }

    /** 局内设置：音乐、音效开关，以及返回主页 / 重新开始。 */
    private void showSettingsDialog() {
        baseGame.setPaused(true);

        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(24), dp(8), dp(24), 0);

        SwitchCompat musicSwitch = new SwitchCompat(this);
        musicSwitch.setText("音乐");
        musicSwitch.setTextColor(Color.WHITE);
        musicSwitch.setChecked(pref(EXTRA_MUSIC_ENABLED));
        musicSwitch.setOnCheckedChangeListener((button, checked) -> {
            prefs().edit().putBoolean(EXTRA_MUSIC_ENABLED, checked).apply();
            MyMediaPlayer.setMuted(!checked);
        });
        panel.addView(musicSwitch);

        SwitchCompat soundSwitch = new SwitchCompat(this);
        soundSwitch.setText("音效");
        soundSwitch.setTextColor(Color.WHITE);
        soundSwitch.setChecked(pref(EXTRA_SOUND_EFFECTS_ENABLED));
        soundSwitch.setOnCheckedChangeListener((button, checked) -> {
            prefs().edit().putBoolean(
                    EXTRA_SOUND_EFFECTS_ENABLED, checked).apply();
            MySoundPool.setMuted(!checked);
            SoundEffectUtils.apply(panel, checked);
        });
        panel.addView(soundSwitch);

        for (SwitchCompat toggle : new SwitchCompat[]{
                musicSwitch, soundSwitch}) {
            toggle.setThumbTintList(
                    ColorStateList.valueOf(0xFF64E6FA));
            toggle.setTrackTintList(
                    ColorStateList.valueOf(0x8064E6FA));
        }

        MaterialButton continueButton = new MaterialButton(this);
        continueButton.setText("继续游戏");
        MaterialButton restartButton = new MaterialButton(this);
        restartButton.setText("重新开始");
        MaterialButton homeButton = new MaterialButton(this);
        homeButton.setText("返回主页");
        for (MaterialButton button : new MaterialButton[]{
                continueButton, restartButton, homeButton}) {
            button.setBackgroundTintList(
                    ColorStateList.valueOf(0xFF1F5E86));
            button.setTextColor(Color.WHITE);
        }

        LinearLayout.LayoutParams firstButtonParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT);
        firstButtonParams.topMargin = dp(16);
        panel.addView(continueButton, firstButtonParams);

        LinearLayout.LayoutParams buttonParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT);
        buttonParams.topMargin = dp(8);
        panel.addView(restartButton, buttonParams);

        LinearLayout.LayoutParams lastButtonParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT);
        lastButtonParams.topMargin = dp(8);
        panel.addView(homeButton, lastButtonParams);

        AlertDialog dialog = new MaterialAlertDialogBuilder(
                this, R.style.MenuDialog)
                .setTitle("设置")
                .setView(panel)
                .create();
        dialog.setOnDismissListener(
                ignored -> baseGame.setPaused(false));

        continueButton.setOnClickListener(view -> dialog.dismiss());

        restartButton.setOnClickListener(view -> {
            dialog.dismiss();
            baseGame.restartGame();
        });

        homeButton.setOnClickListener(view -> {
            dialog.dismiss();
            goHome();
        });

        dialog.show();
        SoundEffectUtils.apply(dialog.getWindow().getDecorView(),
                pref(EXTRA_SOUND_EFFECTS_ENABLED));
    }

    private android.content.SharedPreferences prefs() {
        return getSharedPreferences("game_menu", MODE_PRIVATE);
    }

    private boolean pref(String key) {
        return prefs().getBoolean(key, true);
    }

    private void goHome() {
        MyMediaPlayer.stopBgm();
        Intent intent = new Intent(this, MainActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP
                | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        startActivity(intent);
        finish();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        MyMediaPlayer.release();
        MySoundPool.release();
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

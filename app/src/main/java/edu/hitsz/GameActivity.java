package edu.hitsz;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.AbsoluteSizeSpan;
import android.text.style.ForegroundColorSpan;
import android.util.TypedValue;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.Toast;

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
import edu.hitsz.onlineBattle.OnlineBattleView;
import edu.hitsz.onlineBattle.OnlineMatchCoordinator;
import edu.hitsz.rank.RankActivity;
import edu.hitsz.util.SoundEffectUtils;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.button.MaterialButton;

public class GameActivity extends AppCompatActivity
        implements OnlineMatchCoordinator.MatchEventListener {

    public static final String EXTRA_DIFFICULTY = "difficulty";
    public static final String EXTRA_MUSIC_ENABLED = "music_enabled";
    public static final String EXTRA_SOUND_EFFECTS_ENABLED = "sound_effects_enabled";
    public static final String EXTRA_ONLINE = "online";
    public static final String EXTRA_MATCH_SERVER_HOST = "match_server_host";

    private boolean soundEffectsEnabled;
    private OnlineMatchCoordinator matchCoordinator;
    private OnlineBattleView onlineMatchScreen;
    private BaseGame baseGame;

    // ==================== 页面生命周期与全屏显示 ====================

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

        if (getIntent().getBooleanExtra(EXTRA_ONLINE, false)) {
            openOnlineMatch(difficulty, getIntent().getStringExtra(EXTRA_MATCH_SERVER_HOST));
        } else {
            startSinglePlayerGame(difficulty);
        }
    }

    /** 离开页面时释放联机会话和音频资源。 */
    @Override
    protected void onDestroy() {
        if (matchCoordinator != null) {
            matchCoordinator.close();
        }
        super.onDestroy();
        MyMediaPlayer.release();
        MySoundPool.release();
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

    // ==================== 单机游戏与局内暂停设置 ====================

    /** 单机直接加载游戏画布，并在本机结束时显示结算。 */
    private void startSinglePlayerGame(String difficulty) {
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
            soundEffectsEnabled = checked;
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
                ignored -> {
                    if (!isFinishing() && !isDestroyed()) {
                        baseGame.setPaused(false);
                    }
                });

        continueButton.setOnClickListener(view -> dialog.dismiss());

        restartButton.setOnClickListener(view -> {
            baseGame.restartGame();
            dialog.dismiss();
        });

        homeButton.setOnClickListener(view -> {
            goHome();
            dialog.dismiss();
        });

        dialog.show();
        SoundEffectUtils.apply(dialog.getWindow().getDecorView(),
                pref(EXTRA_SOUND_EFFECTS_ENABLED));
    }

    private void goHome() {
        MyMediaPlayer.stopBgm();
        Intent intent = new Intent(this, MainActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP
                | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        startActivity(intent);
        finish();
    }

    // ==================== 联机匹配与对局回调 ====================

    /** 打开联机等待页，并让会话开始寻找对手。 */
    private void openOnlineMatch(String difficulty, String serverHost) {
        onlineMatchScreen = new OnlineBattleView(this,
                () -> matchCoordinator.startSearch(), this::cancelOnlineMatch);
        matchCoordinator = new OnlineMatchCoordinator(difficulty, serverHost, onlineMatchScreen, this);
        setContentView(onlineMatchScreen);
        matchCoordinator.startSearch();
    }

    /** 玩家取消匹配时关闭会话、停止重试，并退出当前页面。 */
    private void cancelOnlineMatch() {
        matchCoordinator.close();
        finish();
    }

    /** 会话确认同难度匹配成功后，创建游戏画布并绑定本机比分和结束上报。 */
    @Override
    public void onMatchStarted(String difficulty) {
        BaseGame baseGame = new BaseGame(this, difficulty);
        baseGame.setOnlineScoreListener(matchCoordinator::sendScore);
        baseGame.setOnGameOverListener((score, mode) -> matchCoordinator.finishGame(score));
        onlineMatchScreen.showBattleSurface(baseGame);
    }

    /** 服务端确认双方都结束后，显示最终比分和本机成绩的保存弹窗。 */
    @Override
    public void onMatchResult(int score, int finalOpponentScore, String difficulty) {
        int outcome = Integer.compare(score, finalOpponentScore);
        int titleRes;
        int titleColor;
        if (outcome > 0) {
            titleRes = R.string.match_result_win;
            titleColor = 0xFFFFD54F;
        } else if (outcome < 0) {
            titleRes = R.string.match_result_loss;
            titleColor = 0xFFACB9C9;
        } else {
            titleRes = R.string.match_result_draw;
            titleColor = 0xFFECFDFF;
        }
        SpannableString title = new SpannableString(getString(titleRes));
        title.setSpan(new ForegroundColorSpan(titleColor),
                0, title.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);

        CharSequence message = TextUtils.concat(
                formatMatchScore(R.string.game_result_score, score, outcome > 0),
                "\n",
                formatMatchScore(R.string.match_result_opponent_score, finalOpponentScore, outcome < 0));
        showGameOverDialog(score, difficulty, R.style.OnlineMatchResultDialog, title, message);
    }

    /** 对局开场后连接意外断开时，提示玩家并退出当前页面。 */
    @Override
    public void onMatchDisconnected() {
        Toast.makeText(this, R.string.match_disconnected, Toast.LENGTH_LONG).show();
        finish();
    }

    // ==================== 结算弹窗、比分样式与排行榜 ====================

    /** 单机结束时使用普通标题，并复用成绩保存弹窗。 */
    private void showGameOverDialog(int score, String difficulty) {
        showGameOverDialog(score, difficulty, R.style.MenuDialog, "游戏结束",
                getString(R.string.game_result_score, score));
    }

    /** 展示本局结果，按当前难度把本机成绩保存到 SQLite 排行榜。 */
    private void showGameOverDialog(int score, String difficulty, int dialogTheme, CharSequence title,
                                    CharSequence message) {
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

        AlertDialog alertDialog = new MaterialAlertDialogBuilder(this, dialogTheme)
                .setTitle(title)
                .setMessage(message)
                .setView(container)
                .setCancelable(false)
                .setPositiveButton("保存并查看排行榜", (dialog, which) ->
                        saveScoreAndOpenRanking(score, difficulty, input.getText().toString().trim()))
                .show();

        SoundEffectUtils.apply(
                alertDialog.getWindow().getDecorView(),
                soundEffectsEnabled);
    }

    /** 保存本机成绩并进入对应难度的排行榜。 */
    private void saveScoreAndOpenRanking(int score, String difficulty, String playerName) {
        ScoreDao scoreDao = new SQLiteScoreDao(this, difficulty);
        scoreDao.AddScore(score, playerName.isEmpty() ? "Player" : playerName);

        Intent intent = new Intent(this, RankActivity.class);
        intent.putExtra(RankActivity.EXTRA_DIFFICULTY, difficulty);
        startActivity(intent);
        finish();
    }

    /** 高分行使用浅金色，比普通比分行大 2sp。 */
    private CharSequence formatMatchScore(int labelRes, int score, boolean higherScore) {
        SpannableString row = new SpannableString(getString(labelRes, score));
        int color = higherScore ? 0xFFFFE19A : 0xFFC1D3E4;
        float sizeSp = higherScore ? 18f : 16f;
        int sizePx = Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_SP, sizeSp, getResources().getDisplayMetrics()));
        row.setSpan(new ForegroundColorSpan(color), 0, row.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        row.setSpan(new AbsoluteSizeSpan(sizePx), 0, row.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return row;
    }

    // ==================== 游戏设置读取与布局尺寸换算 ====================

    private android.content.SharedPreferences prefs() {
        return getSharedPreferences("game_menu", MODE_PRIVATE);
    }

    private boolean pref(String key) {
        return prefs().getBoolean(key, true);
    }

    private int dp(int value) {
        return Math.round(value * getResources()
                .getDisplayMetrics().density);
    }
}

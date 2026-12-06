package edu.hitsz;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.os.Bundle;
import android.text.InputType;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.AbsoluteSizeSpan;
import android.text.style.ForegroundColorSpan;
import android.util.TypedValue;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;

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
import edu.hitsz.onlineBattle.OnlineBattleView;
import edu.hitsz.onlineBattle.OnlineMatchCoordinator;
import edu.hitsz.rank.RankActivity;
import edu.hitsz.util.SoundEffectUtils;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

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

    /** 单机直接加载游戏画布，并在本机结束时显示结算。 */
    private void startSinglePlayerGame(String difficulty) {
        BaseGame baseGame = new BaseGame(this, difficulty);
        baseGame.setOnGameOverListener((score, mode) ->
                showGameOverDialog(score, mode, R.style.MenuDialog, getString(R.string.game_over_title),
                        getString(R.string.game_result_score, score)));
        setContentView(baseGame);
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

    /** 对局开场后连接意外断开时，提示玩家并退出当前页面。 */
    @Override
    public void onMatchDisconnected() {
        Toast.makeText(this, R.string.match_disconnected, Toast.LENGTH_LONG).show();
        finish();
    }

    /** 离开页面时释放联机会话。 */
    @Override
    protected void onDestroy() {
        if (matchCoordinator != null) {
            matchCoordinator.close();
        }
        super.onDestroy();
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

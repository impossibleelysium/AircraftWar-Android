package edu.hitsz;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.AbsoluteSizeSpan;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.widget.SwitchCompat;
import androidx.appcompat.content.res.AppCompatResources;
import androidx.appcompat.widget.AppCompatButton;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import edu.hitsz.dao.SQLiteScoreDao;
import edu.hitsz.game.BaseGame;
import edu.hitsz.music.MyMediaPlayer;
import edu.hitsz.music.MySoundPool;
import edu.hitsz.account.AccountClient;
import edu.hitsz.util.CloudRankClient;
import edu.hitsz.onlineBattle.OnlineBattleView;
import edu.hitsz.onlineBattle.OnlineMatchCoordinator;
import edu.hitsz.rank.RankActivity;
import edu.hitsz.util.SoundEffectUtils;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.button.MaterialButton;

public class GameActivity extends AppCompatActivity
        implements OnlineMatchCoordinator.MatchEventListener {

    public static final String EXTRA_SCORE_OWNER = "score_owner";
    public static final String EXTRA_DIFFICULTY = "difficulty";
    public static final String EXTRA_MUSIC_ENABLED = "music_enabled";
    public static final String EXTRA_SOUND_EFFECTS_ENABLED = "sound_effects_enabled";
    public static final String EXTRA_ONLINE = "online";
    public static final String EXTRA_MATCH_SERVER_HOST = "match_server_host";

    private boolean soundEffectsEnabled;
    private OnlineMatchCoordinator matchCoordinator;
    private OnlineBattleView onlineMatchScreen;
    private BaseGame baseGame;
    private ImageButton settingsButton;
    private AlertDialog settingsDialog;

    // ==================== 页面生命周期与全屏显示 ====================

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        AccountClient.initialize(this);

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

    // ==================== 单机开局与共用局内设置 ====================

    /** 单机直接加载游戏画布，并在本机结束时显示结算。 */
    private void startSinglePlayerGame(String difficulty) {
        baseGame = new BaseGame(this, difficulty);
        baseGame.setOnGameOverListener(this::showGameOverDialog);

        FrameLayout root = new FrameLayout(this);
        root.addView(baseGame, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));

        addSettingsButton(root);
        setContentView(root);
    }

    /** 在单机和联机的画布上放置同一个设置入口。 */
    private void addSettingsButton(FrameLayout root) {
        settingsButton = new ImageButton(this);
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

        ImageButton shopButton = new ImageButton(this);
        shopButton.setImageResource(R.drawable.shop_entry_icon);
        shopButton.setBackgroundColor(Color.TRANSPARENT);
        shopButton.setAlpha(0.85f);
        shopButton.setContentDescription("本地商城");
        shopButton.setPadding(0, 0, 0, 0);
        shopButton.setScaleType(ImageView.ScaleType.FIT_CENTER);
        shopButton.setOnClickListener(view -> {
            if (AccountClient.currentOwner().isEmpty()) {
                Toast.makeText(this, "请登录账号后使用商城", Toast.LENGTH_SHORT).show();
                return;
            }
            BaseGame round = baseGame;
            view.setEnabled(false);
            AccountClient.checkSession(error -> {
                view.setEnabled(true);
                if (isFinishing() || isDestroyed() || baseGame != round || settingsDialog != null) return;
                if (error == null) {
                    showShopDialog();
                } else if (!AccountClient.currentOwner().isEmpty()) {
                    Toast.makeText(this, error, Toast.LENGTH_SHORT).show();
                }
            });
        });

        // PNG 的图案只占画布约三分之二，放大画布后与下方设置图标等宽。
        FrameLayout.LayoutParams shopParams = new FrameLayout.LayoutParams(
                dp(60), dp(60), Gravity.BOTTOM | Gravity.START);
        shopParams.bottomMargin = dp(50);
        root.addView(shopButton, shopParams);
    }

    /** 本地商城：金币购买三类道具。 */
    private void showShopDialog() {
        if (baseGame == null) {
            return;
        }
        baseGame.setPaused(true);

        ScrollView scroll = new ScrollView(this);
        scroll.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);

        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setGravity(Gravity.CENTER_HORIZONTAL);
        panel.setPadding(dp(14), dp(16), dp(14), dp(20));
        scroll.addView(panel, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT));

        TextView title = new TextView(this);
        title.setText("本地商城");
        title.setTextColor(0xFFEDF8FF);
        title.setTextSize(28f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setGravity(Gravity.CENTER);
        title.setAccessibilityHeading(true);
        panel.addView(title, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(48)));

        LinearLayout balanceRow = new LinearLayout(this);
        balanceRow.setGravity(Gravity.CENTER);
        balanceRow.setPadding(dp(10), dp(4), dp(10), dp(4));
        LinearLayout.LayoutParams balanceParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        balanceParams.topMargin = dp(6);
        panel.addView(balanceRow, balanceParams);

        ImageView coinIcon = new ImageView(this);
        coinIcon.setImageResource(R.drawable.shop_coin);
        balanceRow.addView(coinIcon, new LinearLayout.LayoutParams(dp(46), dp(46)));
        TextView coins = new TextView(this);
        coins.setText("金币：正在加载…");
        coins.setTextColor(0xFFFFE19A);
        coins.setTextSize(17f);
        coins.setTypeface(Typeface.DEFAULT_BOLD);
        coins.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams coinTextParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        coinTextParams.setMarginStart(dp(6));
        balanceRow.addView(coins, coinTextParams);

        View divider = new View(this);
        divider.setBackgroundResource(R.drawable.rank_delete_divider);
        LinearLayout.LayoutParams dividerParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(8));
        dividerParams.topMargin = dp(8);
        panel.addView(divider, dividerParams);

        MaterialButton drawButton = addShopItem(panel, R.drawable.shop_lucky_draw, "幸运抽奖",
                "从现有道具池随机抽取一个道具，立即生效", "1 金币");
        MaterialButton shieldButton = addShopItem(panel, R.drawable.shop_hit_shield, "HIT 的庇护",
                "3 个无敌“护盾”环绕 10 秒，可抵挡敌机子弹", "3 金币");
        MaterialButton reviveButton = addShopItem(panel, R.drawable.shop_revive_ticket, "复活券",
                "死亡后复活一次：扣 15% 分数，恢复 50% 血量", "5 金币");

        MaterialButton closeButton = createShopButton("返回游戏", 20f, R.drawable.menu_start);
        LinearLayout.LayoutParams closeParams = new LinearLayout.LayoutParams(
                dp(194), LinearLayout.LayoutParams.WRAP_CONTENT);
        closeParams.topMargin = dp(14);
        panel.addView(closeButton, closeParams);

        AlertDialog dialog = new MaterialAlertDialogBuilder(this, R.style.MenuDialog)
                .setBackground(androidx.appcompat.content.res.AppCompatResources.getDrawable(
                        this, R.drawable.game_settings_panel))
                .setView(scroll)
                .create();
        dialog.setOnDismissListener(ignored -> baseGame.setPaused(false));

        final int[] balance = {-1};
        final boolean[] busy = {false};

        Runnable refresh = () -> {
            boolean ready = balance[0] >= 0 && !busy[0];
            drawButton.setEnabled(ready);
            shieldButton.setEnabled(ready);
            reviveButton.setEnabled(ready && !baseGame.hasReviveCharge() && !baseGame.reviveUsed());
            closeButton.setEnabled(!busy[0]);
            dialog.setCancelable(!busy[0]);
            if (baseGame.reviveUsed()) {
                reviveButton.setText("复活券（本局已用）");
            } else if (baseGame.hasReviveCharge()) {
                reviveButton.setText("复活券（已持有）");
            } else {
                reviveButton.setText(formatShopPrice("复活券", "5 金币"));
            }
        };

        AccountClient.fetchCoins((value, error) -> {
            if (error != null) {
                coins.setText("金币：" + error);
                refresh.run();
                return;
            }
            balance[0] = value;
            coins.setText("金币：" + value);
            refresh.run();
        });

        bindShopPurchase(dialog, drawButton, "幸运抽奖", 1, balance, busy, coins, refresh, () -> {
            String drawn = baseGame.applyLuckyDraw();
            return drawn != null ? "抽到了：" + drawn : "抽取失败";
        });
        bindShopPurchase(dialog, shieldButton, "HIT 的庇护", 3, balance, busy, coins, refresh, () -> {
            baseGame.applyShield();
            return "庇护已开启 10 秒";
        });
        bindShopPurchase(dialog, reviveButton, "复活券", 5, balance, busy, coins, refresh,
                () -> baseGame.applyRevive() ? "复活券已购买" : "本局已持有或已使用");
        closeButton.setOnClickListener(view -> dialog.dismiss());

        dialog.show();
        refresh.run();
        SoundEffectUtils.apply(dialog.getWindow().getDecorView(),
                pref(EXTRA_SOUND_EFFECTS_ENABLED));
    }

    /** 先根据余额提示或确认，再请求服务端扣款。 */
    private void bindShopPurchase(AlertDialog shop, MaterialButton button, String item, int cost,
                                  int[] balance, boolean[] busy, TextView coins, Runnable refresh,
                                  java.util.function.Supplier<String> applyItem) {
        button.setOnClickListener(view -> {
            if (balance[0] < cost) {
                showShopPurchasePrompt(item, cost, null);
                return;
            }
            showShopPurchasePrompt(item, cost, () -> {
                busy[0] = true;
                refresh.run();
                AccountClient.spendCoins(cost, (value, error) -> {
                    if (isFinishing() || isDestroyed() || !shop.isShowing()) return;
                    busy[0] = false;
                    if (value >= 0) {
                        balance[0] = value;
                        coins.setText("金币：" + value);
                    }
                    refresh.run();
                    if (error == null) {
                        Toast.makeText(this, applyItem.get(), Toast.LENGTH_SHORT).show();
                    } else if (value >= 0 && value < cost) {
                        showShopPurchasePrompt(item, cost, null);
                    } else {
                        Toast.makeText(this, error, Toast.LENGTH_SHORT).show();
                    }
                    refresh.run();
                });
            });
        });
    }

    private void showShopPurchasePrompt(String item, int cost, Runnable purchase) {
        View content = getLayoutInflater().inflate(R.layout.rank_delete_dialog, null);
        TextView title = content.findViewById(R.id.confirmation_title);
        TextView message = content.findViewById(R.id.rank_delete_message);
        AppCompatButton back = content.findViewById(R.id.rank_delete_cancel);
        AppCompatButton confirm = content.findViewById(R.id.rank_delete_apply);
        boolean affordable = purchase != null;
        title.setText(affordable ? R.string.shop_confirm_title : R.string.shop_insufficient_title);
        if (affordable) {
            message.setText(getString(R.string.shop_confirm_message, cost, item));
            message.setTextSize(15f);
            confirm.setText(R.string.shop_confirm);
            confirm.setBackgroundResource(R.drawable.menu_start);
        } else {
            String notice = getString(R.string.shop_insufficient_message);
            SpannableString styledNotice = new SpannableString(notice);
            int explanationStart = notice.indexOf('\n') + 1;
            if (explanationStart > 0 && explanationStart < notice.length()) {
                int hintSize = Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP,
                        13f, getResources().getDisplayMetrics()));
                styledNotice.setSpan(new AbsoluteSizeSpan(hintSize), explanationStart, notice.length(),
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                styledNotice.setSpan((android.text.style.LineHeightSpan)
                        (text, start, end, spanStartY, lineTop, metrics) -> {
                            int extraGap = dp(3);
                            metrics.descent += extraGap;
                            metrics.bottom += extraGap;
                        }, 0, explanationStart, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            message.setText(styledNotice);
            back.setText(R.string.shop_return);
            confirm.setVisibility(View.GONE);
        }

        AlertDialog prompt = new MaterialAlertDialogBuilder(this, R.style.MenuDialog)
                .setBackground(AppCompatResources.getDrawable(this, R.drawable.rank_delete_panel))
                .setView(content)
                .create();
        back.setOnClickListener(view -> prompt.dismiss());
        if (affordable) {
            confirm.setOnClickListener(view -> {
                prompt.dismiss();
                purchase.run();
            });
        }
        prompt.show();
        SoundEffectUtils.apply(prompt.getWindow().getDecorView(), pref(EXTRA_SOUND_EFFECTS_ENABLED));
    }

    /** 添加带道具图标、说明和购买按钮的商城卡片。 */
    private MaterialButton addShopItem(LinearLayout panel, int iconRes, String title,
                                       String description, String price) {
        LinearLayout card = new LinearLayout(this);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(10), dp(9), dp(10), dp(9));
        card.setBackgroundResource(R.drawable.game_settings_secondary);
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        cardParams.topMargin = dp(8);
        panel.addView(card, cardParams);

        ImageView icon = new ImageView(this);
        icon.setImageResource(iconRes);
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        if (iconRes == R.drawable.shop_hit_shield) {
            GradientDrawable clip = new GradientDrawable();
            clip.setColor(0xFF132345);
            clip.setCornerRadius(dp(20));
            icon.setBackground(clip);
            icon.setClipToOutline(true);
        }
        card.addView(icon, new LinearLayout.LayoutParams(dp(64), dp(64)));

        LinearLayout details = new LinearLayout(this);
        details.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams detailsParams = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        detailsParams.setMarginStart(dp(10));
        card.addView(details, detailsParams);

        TextView titleView = new TextView(this);
        titleView.setText(title);
        titleView.setTextColor(0xFFEDF8FF);
        titleView.setTextSize(17f);
        titleView.setTypeface(Typeface.DEFAULT_BOLD);
        details.addView(titleView);

        TextView descView = new TextView(this);
        descView.setText(description);
        descView.setTextColor(0xFFC5DAF4);
        descView.setTextSize(15f);
        LinearLayout.LayoutParams descriptionParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        descriptionParams.topMargin = dp(4);
        details.addView(descView, descriptionParams);

        MaterialButton button = createShopButton(formatShopPrice(title, price), 17f,
                R.drawable.game_settings_secondary);
        LinearLayout.LayoutParams buttonParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        buttonParams.topMargin = dp(5);
        details.addView(button, buttonParams);
        return button;
    }

    private CharSequence formatShopPrice(String title, String price) {
        String prefix = title + " · ";
        SpannableString text = new SpannableString(prefix + price);
        text.setSpan(new ForegroundColorSpan(0xFFFFE19A), prefix.length(), text.length(),
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return text;
    }

    private MaterialButton createShopButton(CharSequence text, float size, int background) {
        MaterialButton button = new MaterialButton(this);
        button.setText(text);
        button.setTextColor(0xFFEDF8FF);
        button.setTextSize(size);
        button.setTypeface(Typeface.DEFAULT_BOLD);
        button.setInsetTop(0);
        button.setInsetBottom(0);
        button.setBackgroundTintList(null);
        button.setBackgroundResource(background);
        button.setPadding(dp(8), 0, dp(8), 0);
        button.setMinHeight(dp(48));
        return button;
    }

    /** 打开局内设置时暂停本机，联机连接继续接收消息。 */
    private void showSettingsDialog() {
        if (baseGame == null || settingsDialog != null) {
            return;
        }
        BaseGame pausedGame = baseGame;
        pausedGame.setPaused(true);

        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setGravity(Gravity.CENTER_HORIZONTAL);
        int buttonGap = dp(12);
        panel.setPadding(dp(24), dp(16), dp(24), 3 * buttonGap);

        TextView title = new TextView(this);
        title.setText("设置");
        title.setTextSize(24f);
        title.setTextColor(0xFFEDF8FF);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        title.setGravity(Gravity.CENTER);
        title.setBackgroundResource(R.drawable.game_settings_secondary);
        title.setAccessibilityHeading(true);
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(dp(112), dp(48));
        titleParams.gravity = Gravity.START;
        titleParams.bottomMargin = dp(10);
        panel.addView(title, titleParams);

        SwitchCompat musicSwitch = new SwitchCompat(this);
        musicSwitch.setText("音乐");
        musicSwitch.setChecked(pref(EXTRA_MUSIC_ENABLED));
        musicSwitch.setOnCheckedChangeListener((button, checked) -> {
            prefs().edit().putBoolean(EXTRA_MUSIC_ENABLED, checked).apply();
            MyMediaPlayer.setMuted(!checked);
        });

        SwitchCompat soundSwitch = new SwitchCompat(this);
        soundSwitch.setText("音效");
        soundSwitch.setChecked(pref(EXTRA_SOUND_EFFECTS_ENABLED));
        soundSwitch.setOnCheckedChangeListener((button, checked) -> {
            soundEffectsEnabled = checked;
            prefs().edit().putBoolean(
                    EXTRA_SOUND_EFFECTS_ENABLED, checked).apply();
            MySoundPool.setMuted(!checked);
            SoundEffectUtils.apply(panel, checked);
        });

        for (SwitchCompat toggle : new SwitchCompat[]{
                musicSwitch, soundSwitch}) {
            toggle.setTextColor(0xFFEDF8FF);
            toggle.setTextSize(19f);
            toggle.setMinHeight(dp(48));
            toggle.setMinWidth(dp(124));
            toggle.setSwitchPadding(dp(28));
            toggle.setThumbTintList(
                    new ColorStateList(
                            new int[][]{new int[]{android.R.attr.state_checked}, new int[0]},
                            new int[]{0xFFD5F9FF, 0xFFB3C6E2}));
            toggle.setTrackTintList(new ColorStateList(
                    new int[][]{new int[]{android.R.attr.state_checked}, new int[0]},
                    new int[]{0xFF338CB3, 0xFF354C72}));
            panel.addView(toggle, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT));
        }

        android.view.View divider = new android.view.View(this);
        divider.setBackgroundColor(0xFF345B86);
        LinearLayout.LayoutParams dividerParams = new LinearLayout.LayoutParams(dp(208), dp(1));
        dividerParams.topMargin = dp(12);
        panel.addView(divider, dividerParams);

        MaterialButton continueButton = new MaterialButton(this);
        continueButton.setText("继续游戏");
        MaterialButton restartButton = new MaterialButton(this);
        restartButton.setText(matchCoordinator == null ? "重新开始" : "再来一局");
        MaterialButton homeButton = new MaterialButton(this);
        homeButton.setText("返回主页");
        for (MaterialButton button : new MaterialButton[]{
                continueButton, restartButton, homeButton}) {
            boolean primary = button == continueButton;
            button.setBackgroundTintList(null);
            button.setTextColor(0xFFEDF8FF);
            button.setTextSize(19f);
            button.setTypeface(null, android.graphics.Typeface.BOLD);
            button.setInsetTop(0);
            button.setInsetBottom(0);
            button.setBackgroundResource(primary ? R.drawable.menu_start : R.drawable.game_settings_secondary);
            button.setMinHeight(dp(primary ? 56 : 52));
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    dp(208), LinearLayout.LayoutParams.WRAP_CONTENT);
            params.topMargin = primary ? dp(16) : buttonGap;
            panel.addView(button, params);
        }

        AlertDialog dialog = new MaterialAlertDialogBuilder(this, R.style.MenuDialog)
                .setBackground(androidx.appcompat.content.res.AppCompatResources.getDrawable(
                        this, R.drawable.game_settings_panel))
                .setView(panel)
                .create();
        settingsDialog = dialog;
        dialog.setOnDismissListener(ignored -> {
            if (settingsDialog == dialog) {
                settingsDialog = null;
                if (baseGame == pausedGame && !isFinishing() && !isDestroyed()) {
                    pausedGame.setPaused(false);
                }
            }
        });

        continueButton.setOnClickListener(view -> dialog.dismiss());

        restartButton.setOnClickListener(view -> {
            if (matchCoordinator == null) {
                pausedGame.restartGame();
                dialog.dismiss();
            } else {
                replayOnlineMatch();
            }
        });

        homeButton.setOnClickListener(view -> {
            if (matchCoordinator != null) {
                matchCoordinator.quitMatch();
            }
            closeSettingsWithoutResuming();
            goHome();
        });

        dialog.show();
        SoundEffectUtils.apply(dialog.getWindow().getDecorView(),
                pref(EXTRA_SOUND_EFFECTS_ENABLED));
    }

    /** 切换画面或进入结算时，关闭设置且保留当前暂停状态。 */
    private void closeSettingsWithoutResuming() {
        if (settingsDialog != null) {
            AlertDialog dialog = settingsDialog;
            settingsDialog = null;
            dialog.dismiss();
        }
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

    /** 主动退出旧对局并用原来的难度和服务器重新匹配。 */
    private void replayOnlineMatch() {
        matchCoordinator.quitMatch();
        closeSettingsWithoutResuming();
        baseGame = null;
        settingsButton = null;
        MyMediaPlayer.stopBgm();
        openOnlineMatch(getIntent().getStringExtra(EXTRA_DIFFICULTY),
                getIntent().getStringExtra(EXTRA_MATCH_SERVER_HOST));
    }

    /** 玩家取消匹配时关闭会话、停止重试，并退出当前页面。 */
    private void cancelOnlineMatch() {
        matchCoordinator.close();
        finish();
    }

    /** 会话确认同难度匹配成功后，创建游戏画布并绑定本机比分和结束上报。 */
    @Override
    public void onMatchStarted(String difficulty) {
        BaseGame round = new BaseGame(this, difficulty);
        OnlineMatchCoordinator coordinator = matchCoordinator;
        baseGame = round;
        round.setOnlineScoreListener(coordinator::sendScore);
        round.setOnGameOverListener((score, mode) -> {
            if (baseGame == round && !isFinishing() && !isDestroyed()) {
                coordinator.finishGame(score);
            }
        });
        onlineMatchScreen.showBattleSurface(round);
        addSettingsButton(onlineMatchScreen);
    }

    /** 服务端确认双方都结束后，显示最终比分和本机成绩的保存弹窗。 */
    @Override
    public void onMatchResult(int score, int finalOpponentScore, String difficulty) {
        settingsButton.setVisibility(ImageButton.GONE);
        closeSettingsWithoutResuming();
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
        showGameOverDialog(score, difficulty, finalOpponentScore, titleRes, titleColor, false);
    }

    /** 对手退出后保存本机成绩，弹窗关闭后仍可重开或返回。 */
    @Override
    public void onMatchFinishedAfterOpponentLeft(int score, String difficulty) {
        closeSettingsWithoutResuming();
        showGameOverDialog(score, difficulty, null, R.string.game_result_title, 0xFFECFDFF, true);
    }

    /** 对局开场后连接意外断开时，提示玩家并退出当前页面。 */
    @Override
    public void onMatchDisconnected() {
        closeSettingsWithoutResuming();
        Toast.makeText(this, R.string.match_disconnected, Toast.LENGTH_LONG).show();
        finish();
    }

    // ==================== 结算弹窗、比分样式与排行榜 ====================

    /** 单机结束时显示本局成绩。 */
    private void showGameOverDialog(int score, String difficulty) {
        showGameOverDialog(score, difficulty, null, R.string.game_result_title, 0xFFECFDFF, false);
    }

    /** 统一展示单机、正常联机和对手退出后的结算。 */
    private void showGameOverDialog(int score, String difficulty, Integer opponentScore,
                                    int titleRes, int titleColor, boolean opponentLeft) {
        View panel = getLayoutInflater().inflate(R.layout.game_result_dialog, null);
        TextView title = panel.findViewById(R.id.result_title);
        title.setText(titleRes);
        title.setTextColor(titleColor);

        TextView localScore = panel.findViewById(R.id.result_local_score);
        localScore.setText(formatMatchScore(R.string.game_result_score, score,
                opponentScore == null || score > opponentScore));
        if (opponentScore != null) {
            TextView rivalScore = panel.findViewById(R.id.result_opponent_score);
            rivalScore.setText(formatMatchScore(R.string.match_result_opponent_score,
                    opponentScore, opponentScore > score));
            rivalScore.setVisibility(View.VISIBLE);
        }
        if (opponentLeft) {
            panel.findViewById(R.id.result_opponent_left).setVisibility(View.VISIBLE);
        }

        EditText input = panel.findViewById(R.id.result_player_name);
        AlertDialog dialog = new MaterialAlertDialogBuilder(this, R.style.MenuDialog)
                .setBackground(AppCompatResources.getDrawable(this, R.drawable.game_settings_panel))
                .setView(panel)
                .setCancelable(opponentLeft)
                .create();
        panel.findViewById(R.id.result_save).setOnClickListener(view -> {
            saveScoreAndOpenRanking(score, difficulty, input.getText().toString().trim());
            dialog.dismiss();
        });
        dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                | WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
        dialog.show();
        SoundEffectUtils.apply(dialog.getWindow().getDecorView(), soundEffectsEnabled);
    }

    /** 保存本机成绩并进入对应难度的排行榜。 */
    private void saveScoreAndOpenRanking(int score, String difficulty, String playerName) {
        String name = playerName.isEmpty() ? "Player" : playerName;
        try (SQLiteScoreDao scoreDao = new SQLiteScoreDao(this, difficulty,
                getIntent().getStringExtra(EXTRA_SCORE_OWNER))) {
            scoreDao.AddScore(score, name);
        }
        AccountClient.retryScores();
        int coinsEarned = score / 1000;
        if (coinsEarned > 0 && AccountClient.signedIn()) {
            AccountClient.earnCoins(coinsEarned, (value, error) -> {
                // 金币奖励失败不影响本地成绩和排行榜
            });
        }

        Intent intent = new Intent(this, RankActivity.class);
        intent.putExtra(RankActivity.EXTRA_DIFFICULTY, difficulty);
        startActivity(intent);
        finish();
    }

    /** 比分数字比标签更大，高分使用金色。 */
    private CharSequence formatMatchScore(int labelRes, int score, boolean higherScore) {
        SpannableString row = new SpannableString(getString(labelRes, score));
        // 两条比分资源都以 %1$d 结尾，数字部分单独应用字号和颜色。
        int numberStart = row.length() - Integer.toString(score).length();
        int numberColor = higherScore ? 0xFFFFE19A : 0xFFD8E8FA;
        row.setSpan(new ForegroundColorSpan(numberColor), numberStart, row.length(),
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        int numberSize = Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP,
                higherScore ? 27f : 23f, getResources().getDisplayMetrics()));
        row.setSpan(new AbsoluteSizeSpan(numberSize), numberStart, row.length(),
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        row.setSpan(new StyleSpan(Typeface.BOLD), numberStart, row.length(),
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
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

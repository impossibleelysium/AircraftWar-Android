package edu.hitsz;

import android.Manifest;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.InetAddresses;
import android.os.Build;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.RadioGroup;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.content.res.AppCompatResources;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SwitchCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import edu.hitsz.account.AccountClient;
import edu.hitsz.account.AccountDialog;
import edu.hitsz.onlineBattle.OnlineMatchCoordinator;
import edu.hitsz.util.SoundEffectUtils;
import edu.hitsz.rank.RankActivity;

public class MainActivity extends AppCompatActivity {
    private static final int ANDROID_17_API_LEVEL = 37;
    private SharedPreferences preferences;
    private final ActivityResultLauncher<String> localNetworkPermission = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) {
                    startOnlineGame();
                } else {
                    Toast.makeText(this, R.string.match_local_network_denied, Toast.LENGTH_LONG).show();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_main);
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView())
                .setAppearanceLightStatusBars(false);
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView())
                .setAppearanceLightNavigationBars(false);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
        AccountClient.initialize(this);
        preferences = getSharedPreferences("game_menu", MODE_PRIVATE);
        // The old music setting controlled both kinds of audio.
        if (!preferences.contains(GameActivity.EXTRA_SOUND_EFFECTS_ENABLED)) {
            preferences.edit().putBoolean(GameActivity.EXTRA_SOUND_EFFECTS_ENABLED,
                    audioEnabled(GameActivity.EXTRA_MUSIC_ENABLED)).apply();
        }
        SoundEffectUtils.apply(
                findViewById(android.R.id.content),
                audioEnabled(GameActivity.EXTRA_SOUND_EFFECTS_ENABLED));
        findViewById(R.id.menu_difficulty).setOnClickListener(view -> showDifficultyDialog());
        findViewById(R.id.menu_settings).setOnClickListener(view -> showMenuSettingsDialog());
        findViewById(R.id.start_game_button).setOnClickListener(view -> {
            Intent intent = new Intent(this, GameActivity.class);
            intent.putExtra(GameActivity.EXTRA_SCORE_OWNER, AccountClient.currentOwner());
            intent.putExtra(GameActivity.EXTRA_DIFFICULTY, difficulty());
            intent.putExtra(GameActivity.EXTRA_MUSIC_ENABLED, audioEnabled(GameActivity.EXTRA_MUSIC_ENABLED));
            intent.putExtra(GameActivity.EXTRA_SOUND_EFFECTS_ENABLED,
                    audioEnabled(GameActivity.EXTRA_SOUND_EFFECTS_ENABLED));
            startActivity(intent);
        });
        findViewById(R.id.start_online_button).setOnClickListener(view -> requestOnlineGame());
        findViewById(R.id.menu_rank)
                .setOnClickListener(view -> {
                    Intent intent =
                            new Intent(this, RankActivity.class);

                    intent.putExtra(
                            RankActivity.EXTRA_DIFFICULTY,
                            difficulty()
                    );

                    startActivity(intent);
                });
        if (savedInstanceState == null && AccountClient.currentOwner().isEmpty()) {
            AccountDialog.show(this, true, () -> {});
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!AccountClient.currentOwner().isEmpty()) {
            AccountClient.checkSession(error -> {
                if (error == null) AccountClient.retryScores();
            });
        }
    }

    /** 连接局域网地址时，在进入匹配页前处理 Android 17 的权限。 */
    private void requestOnlineGame() {
        if (AccountClient.currentOwner().isEmpty()) {
            AccountDialog.show(this, false, this::openOnlineGame);
            return;
        }
        AccountClient.checkSession(error -> {
            if (isFinishing() || isDestroyed()) return;
            if (error == null) {
                openOnlineGame();
            } else if (AccountClient.currentOwner().isEmpty()) {
                AccountDialog.show(this, false, this::openOnlineGame);
            } else {
                Toast.makeText(this, error, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void openOnlineGame() {
        if (Build.VERSION.SDK_INT >= ANDROID_17_API_LEVEL
                && !matchServerHost().startsWith("127.")
                && checkSelfPermission(Manifest.permission.ACCESS_LOCAL_NETWORK)
                != PackageManager.PERMISSION_GRANTED) {
            localNetworkPermission.launch(Manifest.permission.ACCESS_LOCAL_NETWORK);
            return;
        }
        startOnlineGame();
    }

    private void startOnlineGame() {
        Intent intent = new Intent(this, GameActivity.class);
        if (AccountClient.currentOwner().isEmpty()) return;
        intent.putExtra(GameActivity.EXTRA_ONLINE, true);
        intent.putExtra(GameActivity.EXTRA_SCORE_OWNER, AccountClient.currentOwner());
        intent.putExtra(GameActivity.EXTRA_MATCH_SERVER_HOST, matchServerHost());
        intent.putExtra(GameActivity.EXTRA_DIFFICULTY, difficulty());
        intent.putExtra(GameActivity.EXTRA_MUSIC_ENABLED, audioEnabled(GameActivity.EXTRA_MUSIC_ENABLED));
        intent.putExtra(GameActivity.EXTRA_SOUND_EFFECTS_ENABLED,
                audioEnabled(GameActivity.EXTRA_SOUND_EFFECTS_ENABLED));
        startActivity(intent);
    }

    private String matchServerHost() {
        return preferences.getString(GameActivity.EXTRA_MATCH_SERVER_HOST,
                OnlineMatchCoordinator.DEFAULT_SERVER_HOST);
    }

    private String difficulty() {
        return preferences.getString(GameActivity.EXTRA_DIFFICULTY, "普通");
    }

    private boolean audioEnabled(String key) {
        return preferences.getBoolean(key, true);
    }

    private void bindAudioSwitch(View panel, int switchId, String key) {
        SwitchCompat audioSwitch = panel.findViewById(switchId);
        audioSwitch.setChecked(audioEnabled(key));
        audioSwitch.setOnCheckedChangeListener((button, checked) -> {
            preferences.edit().putBoolean(key, checked).apply();
            if (GameActivity.EXTRA_SOUND_EFFECTS_ENABLED.equals(key)) {
                SoundEffectUtils.apply(
                        findViewById(android.R.id.content), checked);
                SoundEffectUtils.apply(panel.getRootView(), checked);
            }
        });
    }

    private void showDifficultyDialog() {
        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(this, R.style.MenuDialog);
        View panel = LayoutInflater.from(builder.getContext()).inflate(R.layout.menu_difficulty_dialog, null);
        AlertDialog dialog = builder
                .setBackground(AppCompatResources.getDrawable(this, R.drawable.game_settings_panel))
                .setView(panel)
                .create();
        panel.findViewById(R.id.difficulty_back).setOnClickListener(view -> dialog.dismiss());
        dialog.setCanceledOnTouchOutside(false);

        RadioGroup difficulties = panel.findViewById(R.id.difficulty_group);
        String selected = difficulty();
        difficulties.check("简单".equals(selected) ? R.id.difficulty_easy
                : "困难".equals(selected) ? R.id.difficulty_hard : R.id.difficulty_normal);
        updateDifficultyOptionHeights(difficulties);
        difficulties.setOnCheckedChangeListener((group, id) -> {
            String value = id == R.id.difficulty_easy ? "简单"
                    : id == R.id.difficulty_hard ? "困难" : "普通";
            preferences.edit().putString(GameActivity.EXTRA_DIFFICULTY, value).apply();
            updateDifficultyOptionHeights(group);
        });
        dialog.show();
        SoundEffectUtils.apply(dialog.getWindow().getDecorView(),
                audioEnabled(GameActivity.EXTRA_SOUND_EFFECTS_ENABLED));
    }

    /** 让选中框的高度跟随当前选项，避免沿用初次布局时的背景高度。 */
    private void updateDifficultyOptionHeights(RadioGroup group) {
        float density = getResources().getDisplayMetrics().density;
        int selectedId = group.getCheckedRadioButtonId();
        for (int i = 0; i < group.getChildCount(); i++) {
            View option = group.getChildAt(i);
            android.view.ViewGroup.LayoutParams params = option.getLayoutParams();
            int height = Math.round((option.getId() == selectedId ? 64 : 52) * density);
            if (params.height != height) {
                params.height = height;
                option.setLayoutParams(params);
            }
        }
    }

    private void showMenuSettingsDialog() {
        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(this, R.style.MenuDialog);
        View panel = LayoutInflater.from(builder.getContext()).inflate(R.layout.menu_dialog, null);
        AlertDialog dialog = builder
                .setBackground(AppCompatResources.getDrawable(this, R.drawable.game_settings_panel))
                .setView(panel)
                .create();
        panel.findViewById(R.id.dialog_back).setOnClickListener(view -> dialog.dismiss());
        bindAudioSwitch(panel, R.id.music_switch, GameActivity.EXTRA_MUSIC_ENABLED);
        bindAudioSwitch(panel, R.id.sound_effects_switch, GameActivity.EXTRA_SOUND_EFFECTS_ENABLED);
        EditText addressInput = panel.findViewById(R.id.match_server_address);
        addressInput.setText(matchServerHost());
        android.widget.TextView accountButton = panel.findViewById(R.id.switch_account_button);
        accountButton.setText(AccountClient.currentOwner().isEmpty() ? "登录账号" : "账号管理");
        accountButton.setOnClickListener(view -> {
            dialog.dismiss();
            AccountDialog.showManagement(this, this::showMenuSettingsDialog);
        });
        panel.findViewById(R.id.match_server_save_button)
                .setOnClickListener(view -> saveMatchServerHost(addressInput, dialog));
        dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                | WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
        dialog.show();
        SoundEffectUtils.apply(dialog.getWindow().getDecorView(),
                audioEnabled(GameActivity.EXTRA_SOUND_EFFECTS_ENABLED));
    }

    /** 保存时校验 IPv4，留空时恢复模拟器的默认地址。 */
    private void saveMatchServerHost(EditText addressInput, AlertDialog dialog) {
        String host = addressInput.getText().toString().trim();
        if (host.isEmpty()) {
            host = OnlineMatchCoordinator.DEFAULT_SERVER_HOST;
        }
        if (!InetAddresses.isNumericAddress(host) || host.contains(":") || "0.0.0.0".equals(host)) {
            addressInput.setError(getString(R.string.match_server_invalid));
            return;
        }
        preferences.edit().putString(GameActivity.EXTRA_MATCH_SERVER_HOST, host).apply();
        dialog.dismiss();
    }
}

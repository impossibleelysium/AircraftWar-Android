package edu.hitsz.account;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;
import java.net.URI;
import java.util.UUID;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import android.text.InputType;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.content.res.AppCompatResources;
import androidx.appcompat.widget.AppCompatButton;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import edu.hitsz.R;
import edu.hitsz.util.SoundEffectUtils;

/** Shared registration and sign-in panel for menu and leaderboard entry points. */
public final class AccountDialog {
    public static void show(AppCompatActivity activity, boolean registerFirst, Runnable onSuccess) {
        AccountClient.initialize(activity);
        ScrollView scroll = new ScrollView(activity);
        LinearLayout panel = new LinearLayout(activity);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setFocusableInTouchMode(true);
        panel.setGravity(Gravity.CENTER_HORIZONTAL);
        panel.setPadding(dp(activity, 24), dp(activity, 20), dp(activity, 24), dp(activity, 24));
        scroll.addView(panel);

        TextView title = new TextView(activity);
        title.setGravity(Gravity.CENTER);
        title.setTextColor(0xFFEDF8FF);
        title.setTextSize(25f);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        title.setAccessibilityHeading(true);
        panel.addView(title);

        EditText endpoint = input(activity, panel, "账号服务地址（局域网 IP 或 HTTPS）", InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_VARIATION_URI);
        endpoint.setText(AccountClient.origin());
        EditText username = input(activity, panel, "账号（字母、数字或下划线）", InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        EditText password = input(activity, panel, "密码（至少 8 位）", InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        password.setSaveEnabled(false);
        if (!registerFirst) username.setText(AccountClient.username());

        AppCompatButton mode = new AppCompatButton(activity);
        android.util.TypedValue ripple = new android.util.TypedValue();
        if (activity.getTheme().resolveAttribute(android.R.attr.selectableItemBackground, ripple, true)) {
            mode.setBackgroundResource(ripple.resourceId);
        }
        mode.setTextColor(0xFF8FE6FF);
        mode.setTextSize(16f);
        mode.setMinHeight(dp(activity, 48));
        AppCompatButton confirm = button(activity, "确认", R.drawable.menu_start);
        AppCompatButton cancel = button(activity, "取消", R.drawable.game_settings_secondary);
        panel.addView(mode, row(activity, 8));
        LinearLayout actions = new LinearLayout(activity);
        LinearLayout.LayoutParams action = new LinearLayout.LayoutParams(0, dp(activity, 52), 1);
        actions.addView(cancel, action);
        LinearLayout.LayoutParams confirmParams = new LinearLayout.LayoutParams(0, dp(activity, 52), 1);
        confirmParams.setMarginStart(dp(activity, 12));
        actions.addView(confirm, confirmParams);
        panel.addView(actions, row(activity, 10));

        AlertDialog dialog = new MaterialAlertDialogBuilder(activity, R.style.MenuDialog)
                .setBackground(AppCompatResources.getDrawable(activity, R.drawable.game_settings_panel))
                .setView(scroll)
                .create();
        boolean[] register = {registerFirst};
        Runnable updateLabels = () -> {
            title.setText(register[0] ? "注册账号" : "登录账号");
            mode.setText(register[0] ? "已有账号？登录" : "没有账号？注册");
        };
        updateLabels.run();
        mode.setOnClickListener(view -> {
            register[0] = !register[0];
            password.setError(null);
            updateLabels.run();
        });
        cancel.setOnClickListener(view -> dialog.dismiss());
        Runnable[] pendingSignIn = {null};
        ActivityResultLauncher<String> localPermission = activity.getActivityResultRegistry().register(
                "account-lan-" + UUID.randomUUID(), new ActivityResultContracts.RequestPermission(), granted -> {
                    Runnable signIn = pendingSignIn[0];
                    pendingSignIn[0] = null;
                    if (!dialog.isShowing() || signIn == null) return;
                    if (granted) {
                        signIn.run();
                    } else {
                        confirm.setEnabled(true);
                        endpoint.setError("需允许局域网访问才能连接账号服务");
                    }
                });
        confirm.setOnClickListener(view -> {
            String address;
            try {
                address = AccountClient.normalizeOrigin(endpoint.getText().toString());
            } catch (IllegalArgumentException e) {
                endpoint.setError("请输入本机或局域网 IP，例如 192.168.1.23，或 HTTPS 地址");
                return;
            }
            String name = username.getText().toString().trim();
            String secret = password.getText().toString();
            if (!name.matches("[A-Za-z0-9_]{3,32}")) {
                username.setError("请输入 3–32 位字母、数字或下划线");
                return;
            }
            if (secret.length() < 8 || secret.length() > 128) {
                password.setError("请输入 8–128 位密码");
                return;
            }
            boolean registering = register[0];
            Runnable signIn = () -> {
                cancel.setEnabled(false);
                mode.setEnabled(false);
                dialog.setCancelable(false);
                AccountClient.signIn(address, registering, name, secret, error -> {
                    if (!dialog.isShowing() || activity.isFinishing() || activity.isDestroyed()) return;
                    if (error == null) {
                        password.getText().clear();
                        dialog.dismiss();
                        onSuccess.run();
                    } else {
                        confirm.setEnabled(true);
                        cancel.setEnabled(true);
                        mode.setEnabled(true);
                        dialog.setCancelable(true);
                        password.setError(error);
                    }
                });
            };
            confirm.setEnabled(false);
            URI uri = URI.create(address);
            if (Build.VERSION.SDK_INT >= 37 && "http".equals(uri.getScheme())
                    && !uri.getHost().startsWith("127.")
                    && activity.checkSelfPermission(Manifest.permission.ACCESS_LOCAL_NETWORK)
                            != PackageManager.PERMISSION_GRANTED) {
                pendingSignIn[0] = signIn;
                localPermission.launch(Manifest.permission.ACCESS_LOCAL_NETWORK);
            } else {
                signIn.run();
            }
        });
        dialog.setCanceledOnTouchOutside(false);
        dialog.setOnDismissListener(ignored -> {
            pendingSignIn[0] = null;
            localPermission.unregister();
            password.getText().clear();
        });
        dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                | WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
        dialog.show();
        applyAudio(activity, dialog);
    }

    private static void applyAudio(AppCompatActivity activity, AlertDialog dialog) {
        SoundEffectUtils.apply(dialog.getWindow().getDecorView(), activity.getSharedPreferences(
                "game_menu", Context.MODE_PRIVATE).getBoolean("sound_effects_enabled", true));
    }

    /** Displays the signed-in account and its local session actions. */
    public static void showManagement(AppCompatActivity activity, Runnable returnToSettings) {
        String username = AccountClient.username();
        if (username.isEmpty()) {
            show(activity, false, returnToSettings);
            return;
        }

        LinearLayout panel = new LinearLayout(activity);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setGravity(Gravity.CENTER_HORIZONTAL);
        panel.setPadding(dp(activity, 24), dp(activity, 22), dp(activity, 24), dp(activity, 22));
        TextView title = new TextView(activity);
        title.setText("账号管理");
        title.setTextColor(0xFFEDF8FF);
        title.setTextSize(25f);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        title.setAccessibilityHeading(true);
        panel.addView(title);
        TextView account = new TextView(activity);
        account.setGravity(Gravity.CENTER);
        Runnable updateAccount = () -> {
            String suffix;
            switch (AccountClient.loginState()) {
                case VERIFYING:
                    suffix = "（正在验证）";
                    break;
                case OFFLINE:
                    suffix = "（离线）";
                    break;
                default:
                    suffix = "";
            }
            account.setText("当前账号：" + username + suffix);
        };
        updateAccount.run();
        account.setTextColor(0xFFC5DAF4);
        account.setTextSize(17f);
        panel.addView(account, row(activity, 12));

        AppCompatButton change = button(activity, "切换账号", R.drawable.menu_start);
        AppCompatButton signOut = button(activity, "退出登录", R.drawable.game_settings_secondary);
        AppCompatButton back = button(activity, "返回", R.drawable.game_settings_secondary);
        for (AppCompatButton action : new AppCompatButton[]{change, signOut, back}) {
            action.setTextSize(19f);
            LinearLayout.LayoutParams params = row(activity, action == change ? 14 : 8);
            params.width = dp(activity, 196);
            panel.addView(action, params);
        }

        AlertDialog management = new MaterialAlertDialogBuilder(activity, R.style.MenuDialog)
                .setBackground(AppCompatResources.getDrawable(activity, R.drawable.game_settings_panel))
                .setView(panel)
                .create();
        change.setOnClickListener(view -> show(activity, false, () -> {
            management.dismiss();
            returnToSettings.run();
        }));
        signOut.setOnClickListener(view -> {
            android.view.View content = activity.getLayoutInflater()
                    .inflate(R.layout.rank_delete_dialog, null);
            TextView confirmationTitle = content.findViewById(R.id.confirmation_title);
            confirmationTitle.setText("退出登录");
            TextView message = content.findViewById(R.id.rank_delete_message);
            message.setText("确认退出当前账号并返回游客模式？");
            AppCompatButton confirm = content.findViewById(R.id.rank_delete_apply);
            confirm.setText("确认退出");

            AlertDialog confirmation = new MaterialAlertDialogBuilder(activity, R.style.MenuDialog)
                    .setBackground(AppCompatResources.getDrawable(activity, R.drawable.rank_delete_panel))
                    .setView(content)
                    .create();
            content.findViewById(R.id.rank_delete_cancel)
                    .setOnClickListener(button -> confirmation.dismiss());
            confirm.setOnClickListener(button -> {
                if (AccountClient.signOut()) {
                    confirmation.dismiss();
                    management.dismiss();
                    returnToSettings.run();
                } else {
                    Toast.makeText(activity, "无法清除登录状态，请重试", Toast.LENGTH_LONG).show();
                }
            });
            confirmation.show();
            applyAudio(activity, confirmation);
        });
        back.setOnClickListener(view -> {
            management.dismiss();
            returnToSettings.run();
        });
        management.show();
        applyAudio(activity, management);
        AccountClient.checkSession(error -> {
            if (!management.isShowing() || activity.isFinishing() || activity.isDestroyed()) return;
            if (AccountClient.currentOwner().isEmpty()) {
                management.dismiss();
                returnToSettings.run();
            } else {
                updateAccount.run();
            }
        });
        updateAccount.run();
    }

    private static EditText input(Context context, LinearLayout panel, String hint, int type) {
        EditText field = new EditText(context);
        field.setSingleLine(true);
        field.setGravity(Gravity.CENTER);
        field.setInputType(type);
        field.setHint(hint);
        field.setTextColor(0xFFEDF8FF);
        field.setHintTextColor(0xFFA9BEDB);
        field.setTextSize(16f);
        field.setPadding(dp(context, 15), 0, dp(context, 15), 0);
        field.setMinHeight(dp(context, 48));
        field.setBackgroundResource(R.drawable.game_settings_secondary);
        panel.addView(field, row(context, 10));
        return field;
    }

    private static AppCompatButton button(Context context, String text, int background) {
        AppCompatButton button = new AppCompatButton(context);
        button.setSupportBackgroundTintList(null);
        button.setBackgroundResource(background);
        button.setText(text);
        button.setTextColor(0xFFEDF8FF);
        button.setTextSize(17f);
        button.setMinHeight(dp(context, 48));
        return button;
    }

    private static LinearLayout.LayoutParams row(Context context, int gap) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        params.topMargin = dp(context, gap);
        return params;
    }

    private static int dp(Context context, int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    private AccountDialog() {}
}

package edu.hitsz.onlineBattle;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ReplacementSpan;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup.MarginLayoutParams;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.TextView;

import edu.hitsz.R;
import edu.hitsz.game.BaseGame;

/** 显示联机等待页，并在对局中承载游戏画布和等待结算提示。 */
public final class OnlineBattleView extends FrameLayout
        implements OnlineMatchCoordinator.StatusListener {
    private static final String STATUS_DOTS = "...";
    private static final long DOT_STEP_MS = 400;

    private final TextView searchStatus;
    private final Button retryButton;
    private final TextView resultWaitingText;
    private final Runnable advanceStatusDots = this::advanceStatusDots;
    private TextView animatedStatus;
    private int visibleDots;
    private BaseGame battleSurface;

    public OnlineBattleView(Context context, Runnable onRetry, Runnable onCancel) {
        super(context);
        LayoutInflater inflater = LayoutInflater.from(context);
        addView(inflater.inflate(R.layout.view_menu_background, this, false));
        View searchPanel = inflater.inflate(R.layout.view_match_search_panel, this, false);
        searchStatus = searchPanel.findViewById(R.id.match_search_status);
        retryButton = searchPanel.findViewById(R.id.match_retry_button);
        resultWaitingText = new TextView(context);
        retryButton.setOnClickListener(view -> onRetry.run());

        Button cancelButton = searchPanel.findViewById(R.id.match_cancel_button);
        cancelButton.setOnClickListener(view -> onCancel.run());
        int cancelTopMargin = ((MarginLayoutParams) cancelButton.getLayoutParams()).topMargin;
        int buttonGap = getResources().getDimensionPixelSize(R.dimen.menu_game_button_gap);
        // 保留取消按钮的原有偏移，把重试按钮移到它上方，与主菜单间距一致。
        cancelButton.addOnLayoutChangeListener((view, left, top, right, bottom,
                                               oldLeft, oldTop, oldRight, oldBottom) -> {
            int cancelOffset = bottom - top;
            view.setTranslationY(cancelOffset);
            retryButton.setTranslationY(cancelOffset + cancelTopMargin - buttonGap);
        });
        addView(searchPanel);
    }

    /** 根据会话状态更新等待文字和重试按钮。 */
    @Override
    public void onSearchStateChanged(OnlineMatchCoordinator.SearchState state, String difficulty) {
        retryButton.setVisibility(state == OnlineMatchCoordinator.SearchState.FAILED ? VISIBLE : GONE);
        switch (state) {
            case CONNECTING:
                showAnimatedStatus(searchStatus, getContext().getString(R.string.match_connecting));
                break;
            case WAITING:
                showAnimatedStatus(searchStatus,
                        getContext().getString(R.string.match_waiting, difficulty));
                break;
            case RECONNECTING:
                showAnimatedStatus(searchStatus, getContext().getString(R.string.match_reconnecting));
                break;
            case FAILED:
                stopStatusAnimation();
                searchStatus.setText(R.string.match_connection_failed);
                break;
        }
    }

    /** 开始显示匹配或结算提示，末尾从零个点循环到三个点。 */
    private void showAnimatedStatus(TextView target, String message) {
        removeCallbacks(advanceStatusDots);
        animatedStatus = target;
        visibleDots = 0;
        setAnimatedStatusText(target, message);
        if (isAttachedToWindow()) {
            postDelayed(advanceStatusDots, DOT_STEP_MS);
        }
    }

    private void advanceStatusDots() {
        visibleDots = (visibleDots + 1) % (STATUS_DOTS.length() + 1);
        animatedStatus.invalidate();
        postDelayed(advanceStatusDots, DOT_STEP_MS);
    }

    /** 给三个点预留固定宽度，动画只重绘当前可见的点。 */
    private void setAnimatedStatusText(TextView target, String message) {
        SpannableString status = new SpannableString(message + STATUS_DOTS);
        status.setSpan(new ReplacementSpan() {
            @Override
            public int getSize(Paint paint, CharSequence text, int start, int end,
                               Paint.FontMetricsInt fontMetrics) {
                return (int) Math.ceil(paint.measureText(text, start, end));
            }

            @Override
            public void draw(Canvas canvas, CharSequence text, int start, int end,
                             float x, int top, int baseline, int bottom, Paint paint) {
                canvas.drawText(text, start, start + visibleDots, x, baseline, paint);
            }
        }, message.length(), status.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        target.setText(status);
    }

    private void stopStatusAnimation() {
        removeCallbacks(advanceStatusDots);
        animatedStatus = null;
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (animatedStatus != null) {
            postDelayed(advanceStatusDots, DOT_STEP_MS);
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        removeCallbacks(advanceStatusDots);
        super.onDetachedFromWindow();
    }

    /** 显示联机画布，在屏幕中央的 GAME OVER 下方放置等待提示。 */
    public void showBattleSurface(BaseGame baseGame) {
        stopStatusAnimation();
        battleSurface = baseGame;
        battleSurface.setOpponentScore(0);
        removeAllViews();
        addView(battleSurface,
                new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        resultWaitingText.setTextColor(Color.WHITE);
        resultWaitingText.setTextSize(16);
        resultWaitingText.setGravity(Gravity.CENTER);
        resultWaitingText.setShadowLayer(4f, 0f, 1f, Color.BLACK);
        resultWaitingText.setTranslationY(toPixels(28));
        resultWaitingText.setVisibility(GONE);

        LayoutParams waitingLayout = new LayoutParams(LayoutParams.WRAP_CONTENT,
                LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        addView(resultWaitingText, waitingLayout);
    }

    /** 更新对手比分，等待服务端结算时显示提示，收到最终结果后隐藏。 */
    @Override
    public void onBattleStatusChanged(int opponentScore, boolean waitingForResult, boolean opponentLeft) {
        if (battleSurface != null) {
            battleSurface.setOpponentScore(opponentScore);
            battleSurface.setOpponentLeft(opponentLeft);
        }
        int visibility = waitingForResult ? VISIBLE : GONE;
        if (resultWaitingText.getVisibility() == visibility) {
            return;
        }
        resultWaitingText.setVisibility(visibility);
        if (waitingForResult) {
            showAnimatedStatus(resultWaitingText, getContext().getString(R.string.match_final_waiting));
        } else {
            stopStatusAnimation();
        }
    }

    private int toPixels(int dp) {
        return Math.round(dp * getResources().getDisplayMetrics().density);
    }
}

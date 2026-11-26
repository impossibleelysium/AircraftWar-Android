package edu.hitsz.util;

import android.view.View;
import android.view.ViewGroup;

/** 递归控制整个界面的系统点击音效。 */
public final class SoundEffectUtils {

    private SoundEffectUtils() {
    }

    public static void apply(View view, boolean enabled) {
        if (view == null) {
            return;
        }

        view.setSoundEffectsEnabled(enabled);

        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                apply(group.getChildAt(i), enabled);
            }
        }
    }
}

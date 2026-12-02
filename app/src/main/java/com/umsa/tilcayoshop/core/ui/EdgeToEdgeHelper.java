package com.umsa.tilcayoshop.core.ui;

import android.app.Activity;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Color;
import android.os.Build;
import android.util.TypedValue;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.umsa.tilcayoshop.core.session.AppSettings;

/** Configuracion Edge-to-Edge real, WindowInsets y blur nativo de ventana (API 31+). */
public final class EdgeToEdgeHelper {

    private EdgeToEdgeHelper() {
    }

    public static void enable(Activity activity) {
        if (activity == null) return;
        new AppSettings(activity).aplicarTemaGuardado();

        Window window = activity.getWindow();
        if (window == null) return;
        WindowCompat.setDecorFitsSystemWindows(window, false);
        window.setStatusBarColor(Color.TRANSPARENT);
        window.setNavigationBarColor(Color.TRANSPARENT);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.setNavigationBarContrastEnforced(false);
        }

        boolean isNight = isNightMode(activity);
        WindowInsetsControllerCompat controller =
                WindowCompat.getInsetsController(window, window.getDecorView());
        controller.setAppearanceLightStatusBars(!isNight);
        controller.setAppearanceLightNavigationBars(!isNight);
    }

    public static boolean isNightMode(Context context) {
        int mask = context.getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK;
        return mask == Configuration.UI_MODE_NIGHT_YES;
    }

    /** Aplica blur de fondo acelerado por hardware en dialogos y bottom sheets (Android 12+). */
    public static void applyWindowBlur(Context context, Window window, int blurDp) {
        if (window == null || context == null) return;
        if (AccessibilityHelper.shouldReduceTransparency(context)) {
            window.setDimAmount(0.55f);
            return;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                WindowManager wm = window.getWindowManager();
                if (wm != null && wm.isCrossWindowBlurEnabled()) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND);
                    int radiusPx = dpToPx(context, blurDp);
                    window.getAttributes().setBlurBehindRadius(radiusPx);
                    window.setDimAmount(0.32f);
                }
            } catch (Exception ignored) {
                // Fallback seguro al dim estandar si el dispositivo no soporta window blur.
            }
        }
    }

    /**
     * Aplica padding dinamico superior e inferior a contenedores con scroll para que el contenido
     * fluya por detras del Header Liquid Glass y de la FloatingGlassNavBar sin quedar oculto.
     */
    public static void applyScrollableContentInsets(View scrollableView,
                                                    int extraTopDp,
                                                    int extraBottomDp) {
        if (scrollableView == null) return;
        final int startPad = scrollableView.getPaddingStart();
        final int endPad = scrollableView.getPaddingEnd();
        final int extraTopPx = dpToPx(scrollableView.getContext(), extraTopDp);
        final int extraBottomPx = dpToPx(scrollableView.getContext(), extraBottomDp);

        ViewCompat.setOnApplyWindowInsetsListener(scrollableView, (v, windowInsets) -> {
            Insets bars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
            Insets ime = windowInsets.getInsets(WindowInsetsCompat.Type.ime());
            int bottomInset = Math.max(bars.bottom + extraBottomPx, ime.bottom + dpToPx(v.getContext(), 16));
            v.setPaddingRelative(startPad, bars.top + extraTopPx, endPad, bottomInset);
            return windowInsets;
        });
        ViewCompat.requestApplyInsets(scrollableView);
    }

    public static int dpToPx(Context context, float dp) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, dp, context.getResources().getDisplayMetrics()));
    }
}

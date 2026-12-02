package com.umsa.tilcayoshop.core.ui;

import android.content.Context;
import android.provider.Settings;
import android.view.accessibility.AccessibilityManager;

import com.umsa.tilcayoshop.core.session.AppSettings;

/** Utilidades de accesibilidad WCAG 2.2 AA: reduccion de movimiento y transparencia. */
public final class AccessibilityHelper {

    private AccessibilityHelper() {
    }

    /** Devuelve true si el usuario desactivo las animaciones en el sistema. */
    public static boolean shouldReduceMotion(Context context) {
        if (context == null) return false;
        try {
            float scale = Settings.Global.getFloat(
                    context.getContentResolver(),
                    Settings.Global.ANIMATOR_DURATION_SCALE,
                    1f
            );
            return scale == 0f;
        } catch (Exception ignored) {
            return false;
        }
    }

    /**
     * Devuelve true si el usuario activo alto contraste / exploracion tactil del sistema
     * o la opcion de superficies opacas en ajustes.
     */
    public static boolean shouldReduceTransparency(Context context) {
        if (context == null) return false;
        if (new AppSettings(context).reducirTransparencia()) {
            return true;
        }
        AccessibilityManager am = (AccessibilityManager)
                context.getSystemService(Context.ACCESSIBILITY_SERVICE);
        return am != null && am.isEnabled() && am.isTouchExplorationEnabled();
    }
}

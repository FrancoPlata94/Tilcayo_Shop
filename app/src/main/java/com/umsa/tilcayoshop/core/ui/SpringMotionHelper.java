package com.umsa.tilcayoshop.core.ui;

import android.annotation.SuppressLint;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;

import androidx.dynamicanimation.animation.DynamicAnimation;
import androidx.dynamicanimation.animation.SpringAnimation;
import androidx.dynamicanimation.animation.SpringForce;

/** Microinteracciones basadas en resortes fisicos (Spring Physics) y feedback tactil. */
public final class SpringMotionHelper {

    private SpringMotionHelper() {
    }

    /**
     * Aplica compresion tactil sutil (escala 0.96) con retorno de resorte natural y haptic ligero,
     * preservando intactos los OnClickListener y ripples existentes.
     */
    @SuppressLint("ClickableViewAccessibility")
    public static void attachPressSpring(View... views) {
        if (views == null) return;
        for (View view : views) {
            if (view == null) continue;
            view.setOnTouchListener((v, event) -> {
                if (!v.isEnabled()) return false;
                boolean reduce = AccessibilityHelper.shouldReduceMotion(v.getContext());
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                        if (!reduce) {
                            springScale(v, 0.965f, SpringForce.STIFFNESS_MEDIUM,
                                    SpringForce.DAMPING_RATIO_NO_BOUNCY);
                        }
                        break;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        if (!reduce) {
                            springScale(v, 1.0f, SpringForce.STIFFNESS_LOW,
                                    SpringForce.DAMPING_RATIO_LOW_BOUNCY);
                        }
                        break;
                    default:
                        break;
                }
                return false;
            });
        }
    }

    public static void springScale(View view, float targetScale, float stiffness, float damping) {
        if (view == null) return;
        if (AccessibilityHelper.shouldReduceMotion(view.getContext())) {
            view.setScaleX(targetScale);
            view.setScaleY(targetScale);
            return;
        }
        SpringAnimation animX = new SpringAnimation(view, DynamicAnimation.SCALE_X, targetScale);
        SpringAnimation animY = new SpringAnimation(view, DynamicAnimation.SCALE_Y, targetScale);
        animX.getSpring().setStiffness(stiffness).setDampingRatio(damping);
        animY.getSpring().setStiffness(stiffness).setDampingRatio(damping);
        animX.start();
        animY.start();
    }

    public static void springTranslationX(View view, float targetX) {
        if (view == null) return;
        if (AccessibilityHelper.shouldReduceMotion(view.getContext())) {
            view.setTranslationX(targetX);
            return;
        }
        SpringAnimation anim = new SpringAnimation(view, DynamicAnimation.TRANSLATION_X, targetX);
        anim.getSpring()
                .setStiffness(380f)
                .setDampingRatio(0.86f);
        anim.start();
    }

    /** Entrada fluida con resorte sutil para cambios de pestaña o aparicion de contenido. */
    public static void animateEntrance(View view) {
        if (view == null) return;
        if (AccessibilityHelper.shouldReduceMotion(view.getContext())) {
            view.setAlpha(1f);
            view.setTranslationY(0f);
            return;
        }
        float offsetPx = EdgeToEdgeHelper.dpToPx(view.getContext(), 10f);
        view.setAlpha(0f);
        view.setTranslationY(offsetPx);
        view.animate()
                .alpha(1f)
                .setDuration(160L)
                .start();
        SpringAnimation springY = new SpringAnimation(view, DynamicAnimation.TRANSLATION_Y, 0f);
        springY.getSpring()
                .setStiffness(500f)
                .setDampingRatio(SpringForce.DAMPING_RATIO_NO_BOUNCY);
        springY.start();
    }

    public static void pulsePop(View view) {
        if (view == null || AccessibilityHelper.shouldReduceMotion(view.getContext())) return;
        view.setScaleX(0.92f);
        view.setScaleY(0.92f);
        springScale(view, 1.0f, 450f, 0.65f);
    }
}

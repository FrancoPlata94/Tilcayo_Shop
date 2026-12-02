package com.umsa.tilcayoshop.core.ui;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;
import android.content.res.ColorStateList;

import com.umsa.tilcayoshop.R;

/**
 * Barra de navegacion inferior tipo capsula flotante (iOS Liquid Glass).
 * Incluye indicador deslizante con fisica de resorte (Spring Physics), iconos monocromaticos
 * adaptativos con acento unico Ice Cyan para el item activo y areas tactiles >= 48dp.
 */
public class FloatingGlassNavBar extends GlassSurfaceView {

    public interface OnTabSelectedListener {
        void onTabSelected(int index);
    }

    private static final int TAB_COUNT = 4;
    private final View pillIndicator;
    private final LinearLayout tabsRow;
    private final LinearLayout[] tabContainers = new LinearLayout[TAB_COUNT];
    private final ImageView[] tabIcons = new ImageView[TAB_COUNT];
    private final TextView[] tabLabels = new TextView[TAB_COUNT];
    private int selectedIndex = 0;
    @Nullable
    private OnTabSelectedListener listener;

    public FloatingGlassNavBar(@NonNull Context context) {
        this(context, null);
    }

    public FloatingGlassNavBar(@NonNull Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public FloatingGlassNavBar(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        setGlassVariant(VARIANT_REGULAR);
        setGlassCornerRadiusDp(999f);
        setElevation(EdgeToEdgeHelper.dpToPx(context, 10f));

        int padH = EdgeToEdgeHelper.dpToPx(context, 6f);
        int padV = EdgeToEdgeHelper.dpToPx(context, 6f);
        setPadding(padH, padV, padH, padV);

        pillIndicator = new View(context);
        GradientDrawable pillBg = new GradientDrawable();
        pillBg.setShape(GradientDrawable.RECTANGLE);
        pillBg.setCornerRadius(EdgeToEdgeHelper.dpToPx(context, 999f));
        pillBg.setColor(ContextCompat.getColor(context, R.color.glass_pill_active));
        pillBg.setStroke(
                Math.max(1, EdgeToEdgeHelper.dpToPx(context, 1f)),
                ContextCompat.getColor(context, R.color.accent_cyan_border)
        );
        pillIndicator.setBackground(pillBg);
        LayoutParams indicatorLp = new LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT);
        addView(pillIndicator, indicatorLp);

        tabsRow = new LinearLayout(context);
        tabsRow.setOrientation(LinearLayout.HORIZONTAL);
        tabsRow.setGravity(Gravity.CENTER);
        addView(tabsRow, new LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));

        int[] icons = {
                R.drawable.ic_home,
                R.drawable.ic_cart,
                R.drawable.ic_package,
                R.drawable.ic_user
        };
        String[] titles = {"Inicio", "Catálogo", "Pedidos", "Perfil"};

        for (int i = 0; i < TAB_COUNT; i++) {
            final int tabIdx = i;
            LinearLayout tab = createTabItem(context, icons[i], titles[i], i);
            tab.setOnClickListener(v -> {
                v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                selectTab(tabIdx, true);
                if (listener != null) {
                    listener.onTabSelected(tabIdx);
                }
            });
            SpringMotionHelper.attachPressSpring(tab);
            tabContainers[i] = tab;
            tabsRow.addView(tab);
        }

        applyTabVisuals(false);
    }

    private LinearLayout createTabItem(Context context, @DrawableRes int iconRes,
                                       String labelText, int index) {
        LinearLayout item = new LinearLayout(context);
        item.setOrientation(LinearLayout.VERTICAL);
        item.setGravity(Gravity.CENTER);
        item.setMinimumHeight(EdgeToEdgeHelper.dpToPx(context, 48f));
        item.setMinimumWidth(EdgeToEdgeHelper.dpToPx(context, 48f));
        item.setContentDescription(labelText);
        item.setFocusable(true);
        item.setClickable(true);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        item.setLayoutParams(lp);

        ImageView icon = new ImageView(context);
        int iconSize = EdgeToEdgeHelper.dpToPx(context, 22f);
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(iconSize, iconSize);
        icon.setImageResource(iconRes);
        item.addView(icon, iconLp);

        TextView label = new TextView(context);
        label.setText(labelText);
        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
        label.setMaxLines(1);
        LinearLayout.LayoutParams labelLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        labelLp.topMargin = EdgeToEdgeHelper.dpToPx(context, 2f);
        item.addView(label, labelLp);

        tabIcons[index] = icon;
        tabLabels[index] = label;
        return item;
    }

    public void setOnTabSelectedListener(@Nullable OnTabSelectedListener listener) {
        this.listener = listener;
    }

    public void selectTab(int index, boolean animate) {
        if (index < 0 || index >= TAB_COUNT) return;
        selectedIndex = index;
        applyTabVisuals(animate);
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        super.onLayout(changed, left, top, right, bottom);
        int innerWidth = tabsRow.getWidth();
        if (innerWidth > 0) {
            int itemWidth = innerWidth / TAB_COUNT;
            ViewGroup.LayoutParams lp = pillIndicator.getLayoutParams();
            if (lp.width != itemWidth) {
                lp.width = itemWidth;
                pillIndicator.setLayoutParams(lp);
            }
            if (pillIndicator.getTranslationX() == 0f && selectedIndex > 0) {
                pillIndicator.setTranslationX(selectedIndex * itemWidth);
            } else if (changed) {
                pillIndicator.setTranslationX(selectedIndex * itemWidth);
            }
        }
    }

    private void applyTabVisuals(boolean animate) {
        int activeColor = ContextCompat.getColor(getContext(), R.color.accent_cyan);
        int inactiveColor = ContextCompat.getColor(getContext(), R.color.text_secondary);

        for (int i = 0; i < TAB_COUNT; i++) {
            boolean active = (i == selectedIndex);
            ImageViewCompat.setImageTintList(
                    tabIcons[i], ColorStateList.valueOf(active ? activeColor : inactiveColor));
            tabLabels[i].setTextColor(active ? activeColor : inactiveColor);
            tabLabels[i].setTypeface(null,
                    active ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
            tabContainers[i].setSelected(active);
            if (active && animate) {
                SpringMotionHelper.pulsePop(tabIcons[i]);
            }
        }

        int innerWidth = tabsRow.getWidth();
        if (innerWidth > 0) {
            float targetX = (innerWidth / (float) TAB_COUNT) * selectedIndex;
            if (animate) {
                SpringMotionHelper.springTranslationX(pillIndicator, targetX);
            } else {
                pillIndicator.setTranslationX(targetX);
            }
        }
    }
}

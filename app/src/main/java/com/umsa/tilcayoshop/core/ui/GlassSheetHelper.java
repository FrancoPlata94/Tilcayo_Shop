package com.umsa.tilcayoshop.core.ui;

import android.app.Dialog;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.view.View;
import android.view.Window;
import android.widget.FrameLayout;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;

/**
 * Estiliza cualquier BottomSheetDialogFragment con ventana transparente,
 * blur nativo del compositor (API 31+), apertura fluida y respeto de WindowInsets inferiores.
 */
public final class GlassSheetHelper {

    private GlassSheetHelper() {
    }

    public static void apply(BottomSheetDialogFragment fragment, View rootView) {
        if (fragment == null) return;
        Dialog dialog = fragment.getDialog();
        if (dialog != null) {
            Window window = dialog.getWindow();
            if (window != null) {
                window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
                EdgeToEdgeHelper.applyWindowBlur(fragment.requireContext(), window, 22);
            }
            if (dialog instanceof BottomSheetDialog) {
                BottomSheetDialog bsd = (BottomSheetDialog) dialog;
                bsd.setOnShowListener(d -> {
                    FrameLayout sheet = bsd.findViewById(
                            com.google.android.material.R.id.design_bottom_sheet);
                    if (sheet != null) {
                        sheet.setBackgroundColor(Color.TRANSPARENT);
                        BottomSheetBehavior<FrameLayout> behavior =
                                BottomSheetBehavior.from(sheet);
                        behavior.setSkipCollapsed(true);
                        behavior.setState(BottomSheetBehavior.STATE_EXPANDED);
                    }
                });
            }
        }

        if (rootView != null) {
            final int startPad = rootView.getPaddingStart();
            final int topPad = rootView.getPaddingTop();
            final int endPad = rootView.getPaddingEnd();
            final int bottomPad = rootView.getPaddingBottom();
            ViewCompat.setOnApplyWindowInsetsListener(rootView, (v, insets) -> {
                Insets nav = insets.getInsets(WindowInsetsCompat.Type.systemBars());
                Insets ime = insets.getInsets(WindowInsetsCompat.Type.ime());
                int extraBottom = Math.max(nav.bottom, ime.bottom);
                v.setPaddingRelative(startPad, topPad, endPad, bottomPad + extraBottom);
                return insets;
            });
        }
    }
}

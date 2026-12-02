package com.umsa.tilcayoshop.core.ui;

import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.Window;
import android.widget.Button;
import android.widget.TextView;

import com.umsa.tilcayoshop.R;
import com.umsa.tilcayoshop.core.session.SessionManager;
import com.umsa.tilcayoshop.ui.auth.LoginActivity;

/** Dialogos Liquid Glass con blur de ventana (API 31+), fisica spring y control de acceso. */
public final class GlassDialogHelper {

    private GlassDialogHelper() {
    }

    public static void stylizeDialogWindow(Context context, AlertDialog dialog, View rootView) {
        if (dialog == null) return;
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            EdgeToEdgeHelper.applyWindowBlur(context, window, 22);
        }
        if (rootView != null) {
            SpringMotionHelper.animateEntrance(rootView);
        }
    }

    public static void mostrarMensaje(Context context, String titulo, String mensaje) {
        View vista = LayoutInflater.from(context).inflate(R.layout.dialog_glass_mensaje, null);
        ((TextView) vista.findViewById(R.id.dialogTitulo)).setText(titulo);
        ((TextView) vista.findViewById(R.id.dialogMensaje)).setText(mensaje);
        Button aceptar = vista.findViewById(R.id.dialogAceptar);
        SpringMotionHelper.attachPressSpring(aceptar);
        AlertDialog dialog = new AlertDialog.Builder(context).setView(vista).create();
        aceptar.setOnClickListener(v -> dialog.dismiss());
        dialog.show();
        stylizeDialogWindow(context, dialog, vista);
    }

    public static void confirmar(Context context, String titulo, String mensaje,
                                 Runnable accion) {
        View vista = LayoutInflater.from(context).inflate(R.layout.dialog_glass_mensaje, null);
        ((TextView) vista.findViewById(R.id.dialogTitulo)).setText(titulo);
        ((TextView) vista.findViewById(R.id.dialogMensaje)).setText(mensaje);
        Button aceptar = vista.findViewById(R.id.dialogAceptar);
        Button cancelar = vista.findViewById(R.id.dialogCancelar);
        cancelar.setVisibility(View.VISIBLE);
        SpringMotionHelper.attachPressSpring(aceptar, cancelar);
        AlertDialog dialog = new AlertDialog.Builder(context).setView(vista).create();
        aceptar.setText("Confirmar");
        aceptar.setOnClickListener(v -> {
            dialog.dismiss();
            accion.run();
        });
        cancelar.setOnClickListener(v -> dialog.dismiss());
        dialog.show();
        stylizeDialogWindow(context, dialog, vista);
    }

    /** Bloquea a los invitados para comprar, pujar, agarrar en vivo o publicar. */
    public static void verificarAccesoRegistrado(Context context, SessionManager session,
                                                 Runnable accionPermitida) {
        if (session == null || !session.esInvitado()) {
            accionPermitida.run();
            return;
        }
        View vista = LayoutInflater.from(context).inflate(R.layout.dialog_glass_mensaje, null);
        ((TextView) vista.findViewById(R.id.dialogTitulo)).setText("Acceso requerido");
        ((TextView) vista.findViewById(R.id.dialogMensaje)).setText(
                "Para comprar, pujar, agarrar artículos en vivo o publicar necesitas una cuenta. "
                        + "Inicia sesión o crea una cuenta gratuita.");
        Button aceptar = vista.findViewById(R.id.dialogAceptar);
        Button cancelar = vista.findViewById(R.id.dialogCancelar);
        cancelar.setVisibility(View.VISIBLE);
        SpringMotionHelper.attachPressSpring(aceptar, cancelar);
        aceptar.setText("Iniciar sesión");
        AlertDialog dialog = new AlertDialog.Builder(context).setView(vista).create();
        aceptar.setOnClickListener(v -> {
            dialog.dismiss();
            context.startActivity(new Intent(context, LoginActivity.class));
        });
        cancelar.setOnClickListener(v -> dialog.dismiss());
        dialog.show();
        stylizeDialogWindow(context, dialog, vista);
    }
}

package com.umsa.tilcayoshop.core.session;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.appcompat.app.AppCompatDelegate;

/** Preferencias locales de la aplicacion (alertas, feedback, apariencia y accesibilidad). */
public class AppSettings {

    private static final String PREFS = "tilcayo_settings";
    private static final String K_ALERTAS_LIVE = "alertasSubastaLive";
    private static final String K_SONIDO_PUJA = "sonidoVibracionPuja";
    private static final String K_MODO_TEMA = "modoTema";
    private static final String K_REDUCIR_TRANSPARENCIA = "reducirTransparencia";

    public static final int TEMA_SISTEMA = AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM;
    public static final int TEMA_CLARO = AppCompatDelegate.MODE_NIGHT_NO;
    public static final int TEMA_OSCURO = AppCompatDelegate.MODE_NIGHT_YES;

    private final SharedPreferences prefs;

    public AppSettings(Context context) {
        prefs = context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public boolean alertasSubastaLive() {
        return prefs.getBoolean(K_ALERTAS_LIVE, true);
    }

    public void setAlertasSubastaLive(boolean valor) {
        prefs.edit().putBoolean(K_ALERTAS_LIVE, valor).apply();
    }

    public boolean sonidoVibracionPuja() {
        return prefs.getBoolean(K_SONIDO_PUJA, true);
    }

    public void setSonidoVibracionPuja(boolean valor) {
        prefs.edit().putBoolean(K_SONIDO_PUJA, valor).apply();
    }

    public int getModoTema() {
        return prefs.getInt(K_MODO_TEMA, TEMA_OSCURO);
    }

    public void setModoTema(int modo) {
        prefs.edit().putInt(K_MODO_TEMA, modo).apply();
        AppCompatDelegate.setDefaultNightMode(modo);
    }

    public void aplicarTemaGuardado() {
        int modo = getModoTema();
        if (AppCompatDelegate.getDefaultNightMode() != modo) {
            AppCompatDelegate.setDefaultNightMode(modo);
        }
    }

    public boolean reducirTransparencia() {
        return prefs.getBoolean(K_REDUCIR_TRANSPARENCIA, false);
    }

    public void setReducirTransparencia(boolean valor) {
        prefs.edit().putBoolean(K_REDUCIR_TRANSPARENCIA, valor).apply();
    }
}

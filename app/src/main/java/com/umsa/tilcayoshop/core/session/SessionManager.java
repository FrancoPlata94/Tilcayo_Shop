package com.umsa.tilcayoshop.core.session;

import android.content.Context;
import android.content.SharedPreferences;

import com.umsa.tilcayoshop.data.model.Usuario;

/** Sesion local persistida en SharedPreferences. */
public class SessionManager {

    private static final String PREFS = "tilcayo_session";
    private static final String K_ID = "idUsuario";
    private static final String K_NOMBRE = "nombre";
    private static final String K_CORREO = "correo";
    private static final String K_TIKTOK = "tiktokUsername";
    private static final String K_ROL = "rolActivo";
    private static final String K_QR = "qrCobroUrl";
    private static final String K_FOTO = "fotoUrl";
    private static final String K_TIENDA = "nombreTienda";
    private static final String K_WHATSAPP = "telefonoWhatsapp";
    private static final String K_CIUDAD = "ciudad";
    private static final String K_UBICACION = "ubicacionTienda";
    private static final String K_PUNTOS = "puntosEntrega";
    private static final String K_CALIFICACION = "calificacionPromedio";
    private static final String K_TOKEN = "accessToken";
    private static final String K_REFRESH = "refreshToken";
    private static final String K_INVITADO = "esInvitado";
    private static final String K_SESION = "sesionActiva";

    private final SharedPreferences prefs;

    public SessionManager(Context context) {
        prefs = context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public void guardarSesion(String id, String nombre, String correo, String tiktok,
                             String rol, String token) {
        prefs.edit()
                .putString(K_ID, id == null ? "" : id)
                .putString(K_NOMBRE, nombre == null ? "" : nombre)
                .putString(K_CORREO, correo == null ? "" : correo)
                .putString(K_TIKTOK, tiktok == null ? "" : tiktok)
                .putString(K_ROL, rol == null ? "COMPRADOR" : rol)
                .putString(K_TOKEN, token == null ? "" : token)
                .putBoolean(K_INVITADO, false)
                .putBoolean(K_SESION, true)
                .apply();
    }

    /** Guarda el perfil real leido de public.usuarios (UUID, rol, QR, calificacion). */
    public void guardarPerfil(Usuario usuario, String token) {
        if (usuario == null) return;
        prefs.edit()
                .putString(K_ID, usuario.id == null ? "" : usuario.id)
                .putString(K_NOMBRE, usuario.nombre == null ? "" : usuario.nombre)
                .putString(K_CORREO, usuario.correo == null ? "" : usuario.correo)
                .putString(K_TIKTOK, usuario.tiktokUsername == null ? "" : usuario.tiktokUsername)
                .putString(K_ROL, usuario.rolActivo == null ? "COMPRADOR" : usuario.rolActivo)
                .putString(K_QR, usuario.qrCobroUrl == null ? "" : usuario.qrCobroUrl)
                .putString(K_FOTO, usuario.fotoUrl == null ? "" : usuario.fotoUrl)
                .putString(K_TIENDA, usuario.nombreTienda == null ? "" : usuario.nombreTienda)
                .putString(K_WHATSAPP, usuario.telefonoWhatsapp == null ? "" : usuario.telefonoWhatsapp)
                .putString(K_CIUDAD, usuario.ciudad == null ? "" : usuario.ciudad)
                .putString(K_UBICACION, usuario.ubicacionTienda == null ? "" : usuario.ubicacionTienda)
                .putString(K_PUNTOS, usuario.puntosEntrega == null ? "" : usuario.puntosEntrega)
                .putFloat(K_CALIFICACION, (float) usuario.calificacionPromedio)
                .putString(K_TOKEN, token == null ? "" : token)
                .putBoolean(K_INVITADO, false)
                .putBoolean(K_SESION, true)
                .apply();
    }

    /** Persiste el JWT de acceso y el refresh_token devueltos por Supabase Auth. */
    public void guardarTokens(String access, String refresh) {
        prefs.edit()
                .putString(K_TOKEN, access == null ? "" : access)
                .putString(K_REFRESH, refresh == null ? "" : refresh)
                .apply();
    }

    public String getRefreshToken() {
        return prefs.getString(K_REFRESH, "");
    }

    public void guardarInvitado() {
        prefs.edit()
                .putString(K_ID, "")
                .putString(K_NOMBRE, "Invitado")
                .putString(K_CORREO, "")
                .putString(K_TIKTOK, "")
                .putString(K_ROL, "COMPRADOR")
                .putString(K_QR, "")
                .putString(K_FOTO, "")
                .putString(K_TIENDA, "")
                .putString(K_WHATSAPP, "")
                .putString(K_CIUDAD, "")
                .putString(K_UBICACION, "")
                .putString(K_PUNTOS, "")
                .putString(K_REFRESH, "")
                .putFloat(K_CALIFICACION, 0f)
                .putString(K_TOKEN, "")
                .putBoolean(K_INVITADO, true)
                .putBoolean(K_SESION, true)
                .apply();
    }

    public void actualizarPerfil(String nombre, String tiktok, String rol) {
        prefs.edit()
                .putString(K_NOMBRE, nombre == null ? getNombre() : nombre)
                .putString(K_TIKTOK, tiktok == null ? getTiktokUsername() : tiktok)
                .putString(K_ROL, rol == null ? getRolActivo() : rol)
                .apply();
    }

    public void actualizarQrCobro(String url) {
        prefs.edit().putString(K_QR, url == null ? "" : url).apply();
    }

    public void actualizarFoto(String url) {
        prefs.edit().putString(K_FOTO, url == null ? "" : url).apply();
    }

    public String getFotoUrl() {
        return prefs.getString(K_FOTO, "");
    }

    /** Actualiza la ficha comercial en la sesion local. */
    public void actualizarFichaComercial(String tienda, String whatsapp, String ciudad,
                                         String ubicacion, String puntos) {
        prefs.edit()
                .putString(K_TIENDA, tienda == null ? "" : tienda)
                .putString(K_WHATSAPP, whatsapp == null ? "" : whatsapp)
                .putString(K_CIUDAD, ciudad == null ? "" : ciudad)
                .putString(K_UBICACION, ubicacion == null ? "" : ubicacion)
                .putString(K_PUNTOS, puntos == null ? "" : puntos)
                .apply();
    }

    public String getNombreTienda() {
        return prefs.getString(K_TIENDA, "");
    }

    public String getTelefonoWhatsapp() {
        return prefs.getString(K_WHATSAPP, "");
    }

    public String getCiudad() {
        return prefs.getString(K_CIUDAD, "");
    }

    public String getUbicacionTienda() {
        return prefs.getString(K_UBICACION, "");
    }

    public String getPuntosEntrega() {
        return prefs.getString(K_PUNTOS, "");
    }

    public boolean fichaComercialCompleta() {
        return !getNombreTienda().trim().isEmpty()
                && !getTelefonoWhatsapp().trim().isEmpty()
                && !getCiudad().trim().isEmpty()
                && !getPuntosEntrega().trim().isEmpty();
    }

    public void cerrarSesion() {
        prefs.edit().clear().apply();
    }

    public String getIdUsuario() {
        return prefs.getString(K_ID, "");
    }

    public String getNombre() {
        return prefs.getString(K_NOMBRE, "Invitado");
    }

    public String getCorreo() {
        return prefs.getString(K_CORREO, "");
    }

    public String getTiktokUsername() {
        return prefs.getString(K_TIKTOK, "");
    }

    public String getRolActivo() {
        return prefs.getString(K_ROL, "COMPRADOR");
    }

    public String getQrCobroUrl() {
        return prefs.getString(K_QR, "");
    }

    public double getCalificacionPromedio() {
        return prefs.getFloat(K_CALIFICACION, 0f);
    }

    public String getAccessToken() {
        return prefs.getString(K_TOKEN, "");
    }

    public boolean esInvitado() {
        return prefs.getBoolean(K_INVITADO, false);
    }

    public boolean haySesion() {
        return prefs.getBoolean(K_SESION, false);
    }

    public boolean esVendedor() {
        return "VENDEDOR".equalsIgnoreCase(getRolActivo());
    }
}

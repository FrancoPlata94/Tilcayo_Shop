package com.umsa.tilcayoshop.data.model;

import com.google.gson.annotations.SerializedName;
import com.umsa.tilcayoshop.core.config.SupabaseConfig;

/** Modelo de la tabla usuarios, incluida la ficha comercial del vendedor. */
public class Usuario {

    @SerializedName("id")
    public String id = "";
    @SerializedName("nombre")
    public String nombre = "";
    @SerializedName("correo")
    public String correo = "";
    @SerializedName("tiktok_username")
    public String tiktokUsername = "";
    @SerializedName("rol_activo")
    public String rolActivo = "COMPRADOR";
    @SerializedName("qr_cobro_url")
    public String qrCobroUrl = "";
    @SerializedName("foto_url")
    public String fotoUrl = "";
    @SerializedName("nombre_tienda")
    public String nombreTienda = "";
    @SerializedName("telefono_whatsapp")
    public String telefonoWhatsapp = "";
    @SerializedName("ciudad")
    public String ciudad = "";
    @SerializedName("ubicacion_tienda")
    public String ubicacionTienda = "";
    @SerializedName("puntos_entrega")
    public String puntosEntrega = "";
    @SerializedName("calificacion_promedio")
    public double calificacionPromedio = 0;
    @SerializedName("estado")
    public String estado = "ACTIVO";
    @SerializedName("creado_en")
    public String creadoEn = "";

    /** Campos obligatorios para activar el modo vendedor. */
    public boolean fichaComercialCompleta() {
        return nombreTienda != null && !nombreTienda.trim().isEmpty()
                && telefonoWhatsapp != null && !telefonoWhatsapp.trim().isEmpty()
                && ciudad != null && !ciudad.trim().isEmpty()
                && puntosEntrega != null && !puntosEntrega.trim().isEmpty();
    }

    public String nombreTiendaOCorreo() {
        if (nombreTienda != null && !nombreTienda.trim().isEmpty()) return nombreTienda;
        if (nombre != null && !nombre.trim().isEmpty()) return nombre;
        if (correo != null && !correo.trim().isEmpty()) return correo;
        return "Vendedor";
    }

    /** Normaliza cualquier campo nulo que Supabase pueda devolver. */
    public void normalizar() {
        id = id == null ? "" : id;
        nombre = nombre == null ? "" : nombre;
        correo = correo == null ? "" : correo;
        tiktokUsername = tiktokUsername == null ? "" : tiktokUsername;
        rolActivo = rolActivo == null ? "COMPRADOR" : rolActivo;
        qrCobroUrl = qrCobroUrl == null ? "" : qrCobroUrl;
        fotoUrl = fotoUrl == null ? "" : fotoUrl;
        nombreTienda = nombreTienda == null ? "" : nombreTienda;
        telefonoWhatsapp = telefonoWhatsapp == null ? "" : telefonoWhatsapp;
        ciudad = ciudad == null ? "" : ciudad;
        ubicacionTienda = ubicacionTienda == null ? "" : ubicacionTienda;
        puntosEntrega = puntosEntrega == null ? "" : puntosEntrega;
        estado = estado == null ? "ACTIVO" : estado;
        creadoEn = creadoEn == null ? "" : creadoEn;
    }

    public static Usuario desdeJson(String json) {
        try {
            Usuario u = SupabaseConfig.gson().fromJson(json, Usuario.class);
            if (u != null) u.normalizar();
            return u;
        } catch (Exception e) {
            return null;
        }
    }
}

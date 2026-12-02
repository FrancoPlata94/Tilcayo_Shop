package com.umsa.tilcayoshop.data.model;

import com.google.gson.annotations.SerializedName;
import com.umsa.tilcayoshop.core.config.SupabaseConfig;

/** Mensaje de chat en vivo (mensajes_sala) o post-venta (mensajes_pedido). */
public class MensajeChat {

    @SerializedName("id")
    public String id = "";
    @SerializedName("id_sala")
    public String idSala = "";
    @SerializedName("id_pedido")
    public String idPedido = "";
    @SerializedName("id_usuario")
    public String idUsuario = "";
    @SerializedName("id_emisor")
    public String idEmisor = "";
    @SerializedName("nombre_emisor")
    public String nombreEmisor = "";
    @SerializedName("alias_emisor")
    public String aliasEmisor = "";
    @SerializedName("alias")
    public String alias = "";
    @SerializedName("nombre_usuario")
    public String nombreUsuario = "";
    @SerializedName("mensaje")
    public String mensaje = "";
    @SerializedName("rol")
    public String rol = "COMPRADOR";
    @SerializedName("rol_usuario")
    public String rolUsuario = "";
    @SerializedName("creado_en")
    public String creadoEn = "";

    public boolean esVendedor() {
        return "VENDEDOR".equalsIgnoreCase(rol)
                || "VENDEDOR".equalsIgnoreCase(rolUsuario);
    }

    /** Prioriza nombre_emisor/alias_emisor (pedido), luego alias/nombre_usuario (sala). */
    public String nombreMostrado() {
        if (nombreEmisor != null && !nombreEmisor.trim().isEmpty()) return nombreEmisor;
        if (aliasEmisor != null && !aliasEmisor.trim().isEmpty()) return aliasEmisor;
        if (alias != null && !alias.trim().isEmpty()) return alias;
        if (nombreUsuario != null && !nombreUsuario.trim().isEmpty()) return nombreUsuario;
        return "Usuario";
    }

    public String textoSeguro() {
        return mensaje == null ? "" : mensaje;
    }

    public static MensajeChat desdeJson(String json) {
        try {
            MensajeChat m = SupabaseConfig.gson().fromJson(json, MensajeChat.class);
            if (m == null) return null;
            if (m.alias == null) m.alias = "";
            if (m.nombreUsuario == null) m.nombreUsuario = "";
            if (m.idEmisor == null) m.idEmisor = "";
            if (m.nombreEmisor == null) m.nombreEmisor = "";
            if (m.aliasEmisor == null) m.aliasEmisor = "";
            if (m.mensaje == null) m.mensaje = "";
            if (m.rol == null) m.rol = "COMPRADOR";
            if (m.rolUsuario == null) m.rolUsuario = "";
            return m;
        } catch (Exception e) {
            return null;
        }
    }
}

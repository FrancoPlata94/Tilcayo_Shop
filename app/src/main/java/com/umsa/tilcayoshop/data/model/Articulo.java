package com.umsa.tilcayoshop.data.model;

import com.google.gson.JsonObject;
import com.google.gson.annotations.SerializedName;
import com.umsa.tilcayoshop.core.config.SupabaseConfig;

/** Modelo de la tabla articulos. */
public class Articulo {

    @SerializedName("id")
    public String id = "";
    @SerializedName("id_vendedor")
    public String idVendedor = "";
    @SerializedName("titulo")
    public String titulo = "";
    @SerializedName("categoria")
    public String categoria = "ROPA";
    @SerializedName("descripcion")
    public String descripcion = "";
    @SerializedName("atributos_extra")
    public JsonObject atributosExtra = new JsonObject();
    @SerializedName("precio_base")
    public double precioBase = 0;
    @SerializedName("monto_reserva")
    public double montoReserva = 0;
    @SerializedName("stock")
    public int stock = 0;
    @SerializedName("imagen_url")
    public String imagenUrl = "";
    @SerializedName("estado_vitrina")
    public String estadoVitrina = "DISPONIBLE";
    @SerializedName("creado_en")
    public String creadoEn = "";

    /** Normaliza campos opcionales que Supabase puede devolver como null. */
    public void normalizar() {
        id = id == null ? "" : id;
        idVendedor = idVendedor == null ? "" : idVendedor;
        titulo = titulo == null ? "" : titulo;
        categoria = categoria == null ? "OTROS" : categoria;
        descripcion = descripcion == null ? "" : descripcion;
        imagenUrl = imagenUrl == null ? "" : imagenUrl;
        estadoVitrina = estadoVitrina == null ? "DISPONIBLE" : estadoVitrina;
        creadoEn = creadoEn == null ? "" : creadoEn;
        if (atributosExtra == null) atributosExtra = new JsonObject();
    }

    public boolean esDisponible() {
        return "DISPONIBLE".equalsIgnoreCase(estadoVitrina);
    }

    public boolean estaBloqueado() {
        return "BLOQUEADO_LIVE".equalsIgnoreCase(estadoVitrina);
    }

    public String atributo(String clave) {
        if (atributosExtra == null || !atributosExtra.has(clave) || atributosExtra.get(clave).isJsonNull()) {
            return "";
        }
        return atributosExtra.get(clave).getAsString();
    }

    public static Articulo desdeJson(String json) {
        try {
            Articulo a = SupabaseConfig.gson().fromJson(json, Articulo.class);
            if (a != null) a.normalizar();
            return a;
        } catch (Exception e) {
            return null;
        }
    }
}

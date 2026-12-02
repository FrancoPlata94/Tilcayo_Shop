package com.umsa.tilcayoshop.data.model;

import com.google.gson.annotations.SerializedName;
import com.umsa.tilcayoshop.core.config.SupabaseConfig;

/** Modelo de la tabla salas_transmision. */
public class SalaTransmision {

    @SerializedName("id")
    public String id = "";
    @SerializedName("id_vendedor")
    public String idVendedor = "";
    @SerializedName("tiktok_username")
    public String tiktokUsername = "";
    @SerializedName("titulo")
    public String titulo = "";
    @SerializedName("estado")
    public String estado = "PROGRAMADA";
    @SerializedName("creado_en")
    public String creadoEn = "";

    public boolean estaEnVivo() {
        return "EN_VIVO".equalsIgnoreCase(estado);
    }

    public void normalizar() {
        id = id == null ? "" : id;
        idVendedor = idVendedor == null ? "" : idVendedor;
        tiktokUsername = tiktokUsername == null ? "" : tiktokUsername;
        titulo = titulo == null ? "Sala Tilcayo" : titulo;
        estado = estado == null ? "PROGRAMADA" : estado;
        creadoEn = creadoEn == null ? "" : creadoEn;
    }

    public static SalaTransmision desdeJson(String json) {
        try {
            SalaTransmision s = SupabaseConfig.gson().fromJson(json, SalaTransmision.class);
            if (s != null) s.normalizar();
            return s;
        } catch (Exception e) {
            return null;
        }
    }
}

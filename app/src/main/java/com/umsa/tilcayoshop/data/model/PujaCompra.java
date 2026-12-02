package com.umsa.tilcayoshop.data.model;

import com.google.gson.annotations.SerializedName;
import com.umsa.tilcayoshop.core.config.SupabaseConfig;

/** Modelo de la tabla pujas_compras. */
public class PujaCompra {

    @SerializedName("id")
    public String id = "";
    @SerializedName("id_venta")
    public String idVenta = "";
    @SerializedName("id_comprador")
    public String idComprador = "";
    @SerializedName("alias_usuario")
    public String aliasUsuario = "";
    @SerializedName("monto")
    public double monto = 0;
    @SerializedName("origen")
    public String origen = "APP";
    @SerializedName("hora_servidor")
    public String horaServidor = "";

    public static PujaCompra desdeJson(String json) {
        try {
            return SupabaseConfig.gson().fromJson(json, PujaCompra.class);
        } catch (Exception e) {
            return null;
        }
    }
}

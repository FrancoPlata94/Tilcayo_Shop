package com.umsa.tilcayoshop.data.model;

import com.google.gson.annotations.SerializedName;
import com.umsa.tilcayoshop.core.config.SupabaseConfig;

/** Modelo de la tabla ventas_articulo (subasta o precio fijo). */
public class VentaArticulo {

    @SerializedName("id")
    public String id = "";
    @SerializedName("id_sala")
    public String idSala = "";
    @SerializedName("id_articulo")
    public String idArticulo = "";
    @SerializedName("modalidad")
    public String modalidad = "SUBASTA";
    @SerializedName("precio_actual")
    public double precioActual = 0;
    @SerializedName("incremento_minimo")
    public double incrementoMinimo = 5;
    @SerializedName("id_ganador_actual")
    public String idGanadorActual = "";
    @SerializedName("nombre_ganador_actual")
    public String nombreGanadorActual = "";
    @SerializedName("cierre_en")
    public String cierreEn = "";
    @SerializedName("estado")
    public String estado = "PENDIENTE";

    public void normalizar() {
        id = id == null ? "" : id;
        idSala = idSala == null ? "" : idSala;
        idArticulo = idArticulo == null ? "" : idArticulo;
        modalidad = modalidad == null ? "SUBASTA" : modalidad;
        idGanadorActual = idGanadorActual == null ? "" : idGanadorActual;
        nombreGanadorActual = nombreGanadorActual == null ? "" : nombreGanadorActual;
        cierreEn = cierreEn == null ? "" : cierreEn;
        estado = estado == null ? "PENDIENTE" : estado;
    }

    public boolean esSubasta() {
        return "SUBASTA".equalsIgnoreCase(modalidad);
    }

    public boolean estaActiva() {
        return "ACTIVA".equalsIgnoreCase(estado);
    }

    public static VentaArticulo desdeJson(String json) {
        try {
            VentaArticulo v = SupabaseConfig.gson().fromJson(json, VentaArticulo.class);
            if (v != null) v.normalizar();
            return v;
        } catch (Exception e) {
            return null;
        }
    }
}

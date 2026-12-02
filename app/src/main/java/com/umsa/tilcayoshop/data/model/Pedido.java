package com.umsa.tilcayoshop.data.model;

import com.google.gson.annotations.SerializedName;
import com.umsa.tilcayoshop.core.config.SupabaseConfig;

/** Modelo de la tabla pedidos. */
public class Pedido {

    @SerializedName("id")
    public String id = "";
    @SerializedName("id_venta")
    public String idVenta = "";
    @SerializedName("id_articulo")
    public String idArticulo = "";
    @SerializedName("id_comprador")
    public String idComprador = "";
    @SerializedName("id_vendedor")
    public String idVendedor = "";
    @SerializedName("monto_final")
    public double montoFinal = 0;
    @SerializedName("monto_reserva")
    public double montoReserva = 0;
    @SerializedName("tipo_pago")
    public String tipoPago = "";
    @SerializedName("origen_compra")
    public String origenCompra = "";
    @SerializedName("estado_pedido")
    public String estadoPedido = "PENDIENTE_PAGO";
    @SerializedName("codigo_qr_data")
    public String codigoQrData = "";
    @SerializedName("comprobante_url")
    public String comprobanteUrl = "";
    @SerializedName("reserva_expira_en")
    public String reservaExpiraEn = "";
    @SerializedName("creado_en")
    public String creadoEn = "";

    public void normalizar() {
        id = id == null ? "" : id;
        idVenta = idVenta == null ? "" : idVenta;
        idArticulo = idArticulo == null ? "" : idArticulo;
        idComprador = idComprador == null ? "" : idComprador;
        idVendedor = idVendedor == null ? "" : idVendedor;
        tipoPago = tipoPago == null ? "" : tipoPago;
        origenCompra = origenCompra == null ? "" : origenCompra;
        estadoPedido = estadoPedido == null ? "PENDIENTE_PAGO" : estadoPedido;
        codigoQrData = codigoQrData == null ? "" : codigoQrData;
        comprobanteUrl = comprobanteUrl == null ? "" : comprobanteUrl;
        reservaExpiraEn = reservaExpiraEn == null ? "" : reservaExpiraEn;
        creadoEn = creadoEn == null ? "" : creadoEn;
    }

    public static Pedido desdeJson(String json) {
        try {
            Pedido p = SupabaseConfig.gson().fromJson(json, Pedido.class);
            if (p != null) p.normalizar();
            return p;
        } catch (Exception e) {
            return null;
        }
    }
}

package com.umsa.tilcayoshop.data.repository;

import android.content.Context;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.annotations.SerializedName;
import com.umsa.tilcayoshop.core.config.SupabaseConfig;
import com.umsa.tilcayoshop.core.util.ApiCallback;
import com.umsa.tilcayoshop.core.util.FechaUtil;
import com.umsa.tilcayoshop.data.model.Articulo;
import com.umsa.tilcayoshop.data.model.PujaCompra;
import com.umsa.tilcayoshop.data.model.SalaTransmision;
import com.umsa.tilcayoshop.data.model.VentaArticulo;

import java.util.ArrayList;
import java.util.List;

/** Salas TikTok Live, ventas, subastas y llamadas a las RPC atomicas. */
public class SalaSubastaRepository extends BaseRepository {

    public static class ResultadoPuja {
        @SerializedName("ok") public boolean ok;
        @SerializedName("precio_actual") public double precioActual;
        @SerializedName("cierre_en") public String cierreEn = "";
        @SerializedName("mensaje") public String mensaje = "";
    }

    public static class ResultadoAdjudicacion {
        @SerializedName("ok") public boolean ok;
        @SerializedName("id_pedido") public String idPedido = "";
        @SerializedName("qr_data") public String qrData = "";
        @SerializedName("monto") public double monto;
        @SerializedName("id_ganador") public String idGanador = "";
        @SerializedName("nombre_ganador") public String nombreGanador = "";
        @SerializedName("mensaje") public String mensaje = "";
    }

    /** Resultado del RPC finalizar_subasta (idempotente). */
    public static class ResultadoCierre {
        @SerializedName("ok") public boolean ok;
        @SerializedName("estado") public String estado = "";
        @SerializedName("id_ganador") public String idGanador = "";
        @SerializedName("nombre_ganador") public String nombreGanador = "";
        @SerializedName("monto") public double monto;
        @SerializedName("id_pedido") public String idPedido = "";
        @SerializedName("qr_data") public String qrData = "";
        @SerializedName("mensaje") public String mensaje = "";
    }

    public SalaSubastaRepository(Context context) {
        super(context);
    }

    public void listarSalas(ApiCallback<List<SalaTransmision>> callback) {
        get(SupabaseConfig.REST_URL + "salas_transmision?select=*&order=creado_en.desc",
                SupabaseConfig.headers(context), new ApiCallback<String>() {
                    @Override
                    public void onSuccess(String result) {
                        List<SalaTransmision> lista = new ArrayList<>();
                        JsonArray arr = arreglo(result);
                        for (int i = 0; i < arr.size(); i++) {
                            SalaTransmision s = SalaTransmision.desdeJson(arr.get(i).toString());
                            if (s != null) lista.add(s);
                        }
                        callback.onSuccess(lista);
                    }

                    @Override
                    public void onError(String error) {
                        callback.onError(error);
                    }
                });
    }

    /** Solo salas EN_VIVO (las finalizadas desaparecen del principal). */
    public void listarSalasActivas(ApiCallback<List<SalaTransmision>> callback) {
        get(SupabaseConfig.REST_URL + "salas_transmision?estado=eq.EN_VIVO&select=*"
                        + "&order=creado_en.desc",
                SupabaseConfig.headers(context), new ApiCallback<String>() {
                    @Override
                    public void onSuccess(String result) {
                        List<SalaTransmision> lista = new ArrayList<>();
                        JsonArray arr = arreglo(result);
                        for (int i = 0; i < arr.size(); i++) {
                            SalaTransmision s = SalaTransmision.desdeJson(arr.get(i).toString());
                            if (s != null) lista.add(s);
                        }
                        callback.onSuccess(lista);
                    }

                    @Override
                    public void onError(String error) {
                        callback.onError(error);
                    }
                });
    }

    public void listarMisSalas(String idVendedor, ApiCallback<List<SalaTransmision>> callback) {
        get(SupabaseConfig.REST_URL + "salas_transmision?id_vendedor=eq." + idVendedor
                        + "&estado=eq.EN_VIVO&select=*&order=creado_en.desc",
                SupabaseConfig.headers(context), new ApiCallback<String>() {
                    @Override
                    public void onSuccess(String result) {
                        List<SalaTransmision> lista = new ArrayList<>();
                        JsonArray arr = arreglo(result);
                        for (int i = 0; i < arr.size(); i++) {
                            SalaTransmision s = SalaTransmision.desdeJson(arr.get(i).toString());
                            if (s != null) lista.add(s);
                        }
                        callback.onSuccess(lista);
                    }

                    @Override
                    public void onError(String error) {
                        callback.onError(error);
                    }
                });
    }

    /** Finaliza la sala y cierra sus ventas activas. */
    public void finalizarSala(String idSala, ApiCallback<String> callback) {
        JsonObject estado = new JsonObject();
        estado.addProperty("estado", "FINALIZADA");
        patch(SupabaseConfig.REST_URL + "salas_transmision?id=eq." + idSala,
                SupabaseConfig.headers(context, true), estado.toString(),
                new ApiCallback<String>() {
                    @Override
                    public void onSuccess(String result) {
                        JsonObject cierre = new JsonObject();
                        cierre.addProperty("estado", "FINALIZADA");
                        patch(SupabaseConfig.REST_URL + "ventas_articulo?id_sala=eq." + idSala
                                        + "&estado=eq.ACTIVA",
                                SupabaseConfig.headers(context, true), cierre.toString(),
                                new ApiCallback<String>() {
                                    @Override
                                    public void onSuccess(String ignored) {
                                        callback.onSuccess("Sala finalizada");
                                    }

                                    @Override
                                    public void onError(String error) {
                                        callback.onSuccess("Sala finalizada");
                                    }
                                });
                    }

                    @Override
                    public void onError(String error) {
                        callback.onError(error);
                    }
                });
    }

    public void crearSala(String idVendedor, String tiktok, String titulo,
                          ApiCallback<SalaTransmision> callback) {
        JsonObject json = new JsonObject();
        json.addProperty("id_vendedor", idVendedor);
        json.addProperty("tiktok_username", tiktok);
        json.addProperty("titulo", titulo);
        json.addProperty("estado", "EN_VIVO");
        post(SupabaseConfig.REST_URL + "salas_transmision", SupabaseConfig.headers(context, true),
                json.toString(), new ApiCallback<String>() {
                    @Override
                    public void onSuccess(String result) {
                        String fila = primero(result);
                        callback.onSuccess(fila == null ? null : SalaTransmision.desdeJson(fila));
                    }

                    @Override
                    public void onError(String error) {
                        callback.onError(error);
                    }
                });
    }

    public void obtenerSala(String idSala, ApiCallback<SalaTransmision> callback) {
        get(SupabaseConfig.REST_URL + "salas_transmision?id=eq." + idSala + "&select=*",
                SupabaseConfig.headers(context), new ApiCallback<String>() {
                    @Override
                    public void onSuccess(String result) {
                        String fila = primero(result);
                        callback.onSuccess(fila == null ? null : SalaTransmision.desdeJson(fila));
                    }

                    @Override
                    public void onError(String error) {
                        callback.onError(error);
                    }
                });
    }

    /** Obtiene un articulo por id (para mostrar foto/categoria en la sala). */
    public void obtenerArticulo(String idArticulo, ApiCallback<Articulo> callback) {
        if (idArticulo == null || idArticulo.isEmpty()) {
            callback.onSuccess(null);
            return;
        }
        get(SupabaseConfig.REST_URL + "articulos?id=eq." + idArticulo + "&select=*",
                SupabaseConfig.headers(context), new ApiCallback<String>() {
                    @Override
                    public void onSuccess(String result) {
                        String fila = primero(result);
                        callback.onSuccess(fila == null ? null : Articulo.desdeJson(fila));
                    }

                    @Override
                    public void onError(String error) {
                        callback.onError(error);
                    }
                });
    }

    public void listarBloqueados(String idVendedor, ApiCallback<List<Articulo>> callback) {
        String url = SupabaseConfig.REST_URL + "articulos?id_vendedor=eq." + idVendedor
                + "&estado_vitrina=eq.BLOQUEADO_LIVE&select=*&order=creado_en.desc";
        get(url, SupabaseConfig.headers(context), new ApiCallback<String>() {
            @Override
            public void onSuccess(String result) {
                List<Articulo> lista = new ArrayList<>();
                JsonArray arr = arreglo(result);
                for (int i = 0; i < arr.size(); i++) {
                    Articulo a = Articulo.desdeJson(arr.get(i).toString());
                    if (a != null) lista.add(a);
                }
                callback.onSuccess(lista);
            }

            @Override
            public void onError(String error) {
                callback.onError(error);
            }
        });
    }

    /** Crea la venta activa y marca el articulo como EN_VIVO. */
    public void liberarArticulo(String idSala, Articulo articulo, boolean subasta,
                                double precio, double incremento, double montoReserva,
                                long duracionSeg, ApiCallback<VentaArticulo> callback) {
        JsonObject json = new JsonObject();
        if (idSala != null && !idSala.isEmpty()) json.addProperty("id_sala", idSala);
        json.addProperty("id_articulo", articulo.id);
        json.addProperty("modalidad", subasta ? "SUBASTA" : "PRECIO_FIJO");
        json.addProperty("precio_actual", precio);
        json.addProperty("monto_reserva", montoReserva);
        json.addProperty("incremento_minimo", subasta ? incremento : 0);
        json.addProperty("estado", "ACTIVA");
        json.addProperty("cierre_en", FechaUtil.isoDeAhoraMasMilis(
                (subasta ? duracionSeg : 15 * 60L) * 1000L));
        post(SupabaseConfig.REST_URL + "ventas_articulo", SupabaseConfig.headers(context, true),
                json.toString(), new ApiCallback<String>() {
                    @Override
                    public void onSuccess(String result) {
                        String fila = primero(result);
                        VentaArticulo venta = fila == null ? null : VentaArticulo.desdeJson(fila);
                        new ArticuloRepository(context).actualizarEstado(articulo.id, "EN_VIVO",
                                new ApiCallback<String>() {
                                    @Override
                                    public void onSuccess(String ignored) {
                                        callback.onSuccess(venta);
                                    }

                                    @Override
                                    public void onError(String error) {
                                        callback.onError(error);
                                    }
                                });
                    }

                    @Override
                    public void onError(String error) {
                        callback.onError(error);
                    }
                });
    }

    public void listarVentasDeSala(String idSala, ApiCallback<List<VentaArticulo>> callback) {
        get(SupabaseConfig.REST_URL + "ventas_articulo?id_sala=eq." + idSala
                        + "&select=*&order=cierre_en.desc",
                SupabaseConfig.headers(context), new ApiCallback<String>() {
                    @Override
                    public void onSuccess(String result) {
                        List<VentaArticulo> lista = new ArrayList<>();
                        JsonArray arr = arreglo(result);
                        for (int i = 0; i < arr.size(); i++) {
                            VentaArticulo v = VentaArticulo.desdeJson(arr.get(i).toString());
                            if (v != null) lista.add(v);
                        }
                        callback.onSuccess(lista);
                    }

                    @Override
                    public void onError(String error) {
                        callback.onError(error);
                    }
                });
    }

    public void obtenerVenta(String idVenta, ApiCallback<VentaArticulo> callback) {
        get(SupabaseConfig.REST_URL + "ventas_articulo?id=eq." + idVenta + "&select=*",
                SupabaseConfig.headers(context), new ApiCallback<String>() {
                    @Override
                    public void onSuccess(String result) {
                        String fila = primero(result);
                        callback.onSuccess(fila == null ? null : VentaArticulo.desdeJson(fila));
                    }

                    @Override
                    public void onError(String error) {
                        callback.onError(error);
                    }
                });
    }

    public void listarPujas(String idVenta, ApiCallback<List<PujaCompra>> callback) {
        get(SupabaseConfig.REST_URL + "pujas_compras?id_venta=eq." + idVenta
                        + "&select=*&order=hora_servidor.asc",
                SupabaseConfig.headers(context), new ApiCallback<String>() {
                    @Override
                    public void onSuccess(String result) {
                        List<PujaCompra> lista = new ArrayList<>();
                        JsonArray arr = arreglo(result);
                        for (int i = 0; i < arr.size(); i++) {
                            PujaCompra p = SupabaseConfig.gson().fromJson(arr.get(i), PujaCompra.class);
                            if (p != null) lista.add(p);
                        }
                        callback.onSuccess(lista);
                    }

                    @Override
                    public void onError(String error) {
                        callback.onError(error);
                    }
                });
    }

    private static final String ERROR_PROPIO = "No puedes comprar ni pujar por tu propio artículo";

    /** Bloquea la autocompra/autopuja consultando el vendedor del articulo. */
    private void validarNoPropio(String idVenta, String idComprador, ApiCallback<?> callback,
                                 Runnable accion) {
        get(SupabaseConfig.REST_URL + "ventas_articulo?id=eq." + idVenta
                        + "&select=id_articulo", SupabaseConfig.headers(context),
                new ApiCallback<String>() {
                    @Override
                    public void onSuccess(String result) {
                        String fila = primero(result);
                        if (fila == null) {
                            callback.onError("No se pudo validar la venta");
                            return;
                        }
                        JsonObject venta = SupabaseConfig.gson().fromJson(fila, JsonObject.class);
                        String idArticulo = venta.has("id_articulo") && !venta.get("id_articulo").isJsonNull()
                                ? venta.get("id_articulo").getAsString() : "";
                        get(SupabaseConfig.REST_URL + "articulos?id=eq." + idArticulo
                                        + "&select=id_vendedor", SupabaseConfig.headers(context),
                                new ApiCallback<String>() {
                                    @Override
                                    public void onSuccess(String r) {
                                        String f = primero(r);
                                        if (f == null) {
                                            callback.onError("No se pudo validar el articulo");
                                            return;
                                        }
                                        JsonObject a = SupabaseConfig.gson().fromJson(f, JsonObject.class);
                                        String idVendedor = a.has("id_vendedor")
                                                && !a.get("id_vendedor").isJsonNull()
                                                ? a.get("id_vendedor").getAsString() : "";
                                        if (!idVendedor.isEmpty() && idVendedor.equals(idComprador)) {
                                            callback.onError(ERROR_PROPIO);
                                        } else {
                                            accion.run();
                                        }
                                    }

                                    @Override
                                    public void onError(String error) {
                                        callback.onError(error);
                                    }
                                });
                    }

                    @Override
                    public void onError(String error) {
                        callback.onError(error);
                    }
                });
    }

    public void registrarPuja(String idVenta, String idComprador, String alias,
                              double monto, String origen, ApiCallback<ResultadoPuja> callback) {
        validarNoPropio(idVenta, idComprador, callback, () -> registrarPujaInterno(
                idVenta, idComprador, alias, monto, origen, callback));
    }

    private void registrarPujaInterno(String idVenta, String idComprador, String alias,
                                      double monto, String origen, ApiCallback<ResultadoPuja> callback) {
        JsonObject json = new JsonObject();
        json.addProperty("p_id_venta", idVenta);
        json.addProperty("p_id_comprador", idComprador);
        json.addProperty("p_alias", alias);
        json.addProperty("p_monto", monto);
        json.addProperty("p_origen", origen);
        post(SupabaseConfig.REST_URL + "rpc/registrar_puja", SupabaseConfig.headers(context, true),
                json.toString(), new ApiCallback<String>() {
                    @Override
                    public void onSuccess(String result) {
                        try {
                            callback.onSuccess(SupabaseConfig.gson().fromJson(result, ResultadoPuja.class));
                        } catch (Exception e) {
                            callback.onError("Respuesta invalida de registrar_puja");
                        }
                    }

                    @Override
                    public void onError(String error) {
                        callback.onError(error);
                    }
                });
    }

    public void adjudicarPrecioFijo(String idVenta, String idComprador, String alias,
                                    String origen, ApiCallback<ResultadoAdjudicacion> callback) {
        validarNoPropio(idVenta, idComprador, callback, () -> adjudicarInterno(
                idVenta, idComprador, alias, origen, callback));
    }

    /** Cierra la subasta inmediatamente y adjudica al lider (RPC idempotente). */
    public void finalizarSubasta(String idVenta, ApiCallback<ResultadoCierre> callback) {
        JsonObject json = new JsonObject();
        json.addProperty("p_id_venta", idVenta);
        post(SupabaseConfig.REST_URL + "rpc/finalizar_subasta",
                SupabaseConfig.headers(context, true), json.toString(), new ApiCallback<String>() {
                    @Override
                    public void onSuccess(String result) {
                        try {
                            ResultadoCierre cierre = SupabaseConfig.gson()
                                    .fromJson(result, ResultadoCierre.class);
                            callback.onSuccess(cierre == null ? new ResultadoCierre() : cierre);
                        } catch (Exception e) {
                            callback.onError("Respuesta invalida de finalizar_subasta");
                        }
                    }

                    @Override
                    public void onError(String error) {
                        callback.onError(error);
                    }
                });
    }

    private void adjudicarInterno(String idVenta, String idComprador, String alias,
                                  String origen, ApiCallback<ResultadoAdjudicacion> callback) {
        JsonObject json = new JsonObject();
        json.addProperty("p_id_venta", idVenta);
        json.addProperty("p_id_comprador", idComprador);
        json.addProperty("p_alias", alias);
        json.addProperty("p_origen", origen);
        post(SupabaseConfig.REST_URL + "rpc/adjudicar_precio_fijo",
                SupabaseConfig.headers(context, true), json.toString(), new ApiCallback<String>() {
                    @Override
                    public void onSuccess(String result) {
                        try {
                            ResultadoAdjudicacion r = SupabaseConfig.gson()
                                    .fromJson(result, ResultadoAdjudicacion.class);
                            if (r != null && r.ok) callback.onSuccess(r);
                            else callback.onError(r == null ? "Respuesta vacia" : r.mensaje);
                        } catch (Exception e) {
                            callback.onError("Respuesta invalida de adjudicar_precio_fijo");
                        }
                    }

                    @Override
                    public void onError(String error) {
                        callback.onError(error);
                    }
                });
    }
}

package com.umsa.tilcayoshop.data.repository;

import android.content.Context;
import android.net.Uri;
import android.text.TextUtils;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.umsa.tilcayoshop.core.config.SupabaseConfig;
import com.umsa.tilcayoshop.core.util.ApiCallback;
import com.umsa.tilcayoshop.core.util.FechaUtil;
import com.umsa.tilcayoshop.data.model.Articulo;
import com.umsa.tilcayoshop.data.model.Pedido;
import com.umsa.tilcayoshop.data.model.Usuario;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import okhttp3.MediaType;

/** Pedidos, pago QR, comprobantes y calificaciones. */
public class PedidoRepository extends BaseRepository {

    /** Catálogo plano para enriquecer las tarjetas sin consultas anidadas ambiguas. */
    public static class CatalogoDatos {
        public final Map<String, Usuario> mapaUsuarios = new HashMap<>();
        public final Map<String, Articulo> mapaArticulos = new HashMap<>();
    }

    public PedidoRepository(Context context) {
        super(context);
    }

    public void comprarDirecto(Articulo articulo, String idComprador, String alias,
                               ApiCallback<Pedido> callback) {
        JsonObject venta = new JsonObject();
        venta.addProperty("id_articulo", articulo.id);
        venta.addProperty("modalidad", "PRECIO_FIJO");
        venta.addProperty("precio_actual", articulo.precioBase);
        venta.addProperty("incremento_minimo", 0);
        venta.addProperty("estado", "ACTIVA");
        venta.addProperty("cierre_en", FechaUtil.isoDeAhoraMasMilis(15L * 60L * 1000L));

        post(SupabaseConfig.REST_URL + "ventas_articulo", SupabaseConfig.headers(context, true),
                venta.toString(), new ApiCallback<String>() {
                    @Override
                    public void onSuccess(String result) {
                        String fila = primero(result);
                        if (fila == null) {
                            callback.onError("No se pudo crear la venta");
                            return;
                        }
                        JsonObject v = SupabaseConfig.gson().fromJson(fila, JsonObject.class);
                        String idVenta = v.has("id") ? v.get("id").getAsString() : "";
                        JsonObject rpc = new JsonObject();
                        rpc.addProperty("p_id_venta", idVenta);
                        rpc.addProperty("p_id_comprador", idComprador);
                        rpc.addProperty("p_alias", alias);
                        rpc.addProperty("p_origen", "APP");
                        post(SupabaseConfig.REST_URL + "rpc/adjudicar_precio_fijo",
                                SupabaseConfig.headers(context, true), rpc.toString(),
                                new ApiCallback<String>() {
                                    @Override
                                    public void onSuccess(String r) {
                                        try {
                                            JsonObject o = SupabaseConfig.gson()
                                                    .fromJson(r, JsonObject.class);
                                            if (o.has("ok") && o.get("ok").getAsBoolean()) {
                                                String idPedido = o.has("id_pedido")
                                                        ? o.get("id_pedido").getAsString() : "";
                                                obtenerPedido(idPedido, callback);
                                            } else {
                                                String mensaje = o.has("mensaje")
                                                        ? o.get("mensaje").getAsString() : "No se pudo adjudicar";
                                                callback.onError(mensaje);
                                            }
                                        } catch (Exception e) {
                                            callback.onError("Respuesta invalida del servidor");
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

    public void obtenerPedido(String idPedido, ApiCallback<Pedido> callback) {
        get(SupabaseConfig.REST_URL + "pedidos?id=eq." + idPedido + "&select=*",
                SupabaseConfig.headers(context), new ApiCallback<String>() {
                    @Override
                    public void onSuccess(String result) {
                        String fila = primero(result);
                        callback.onSuccess(fila == null ? null : Pedido.desdeJson(fila));
                    }

                    @Override
                    public void onError(String error) {
                        callback.onError(error);
                    }
                });
    }

    public void listarPorComprador(String idComprador, ApiCallback<List<Pedido>> callback) {
        listar("id_comprador", idComprador, callback);
    }

    public void listarPorVendedor(String idVendedor, ApiCallback<List<Pedido>> callback) {
        listar("id_vendedor", idVendedor, callback);
    }

    private void listar(String columna, String id, ApiCallback<List<Pedido>> callback) {
        if (id == null || id.isEmpty()) {
            callback.onSuccess(new ArrayList<>());
            return;
        }
        get(SupabaseConfig.REST_URL + "pedidos?" + columna + "=eq." + id
                        + "&select=*&order=creado_en.desc",
                SupabaseConfig.headers(context), new ApiCallback<String>() {
                    @Override
                    public void onSuccess(String result) {
                        List<Pedido> lista = new ArrayList<>();
                        JsonArray arr = arreglo(result);
                        for (int i = 0; i < arr.size(); i++) {
                            Pedido p = Pedido.desdeJson(arr.get(i).toString());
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

    /** Usuarios y artículos en dos consultas planas, sin JOINs ambiguos. */
    public void cargarCatalogo(ApiCallback<CatalogoDatos> callback) {
        CatalogoDatos datos = new CatalogoDatos();
        final java.util.concurrent.atomic.AtomicInteger pendientes =
                new java.util.concurrent.atomic.AtomicInteger(2);
        Runnable listo = () -> {
            if (pendientes.decrementAndGet() == 0) callback.onSuccess(datos);
        };

        get(SupabaseConfig.REST_URL + "usuarios?select=id,nombre,nombre_tienda,tiktok_username,"
                        + "foto_url,telefono_whatsapp,ciudad,ubicacion_tienda,puntos_entrega,"
                        + "calificacion_promedio",
                SupabaseConfig.headers(context), new ApiCallback<String>() {
                    @Override
                    public void onSuccess(String result) {
                        JsonArray arr = arreglo(result);
                        for (int i = 0; i < arr.size(); i++) {
                            Usuario u = Usuario.desdeJson(arr.get(i).toString());
                            if (u != null && !u.id.isEmpty()) datos.mapaUsuarios.put(u.id, u);
                        }
                        listo.run();
                    }

                    @Override
                    public void onError(String error) {
                        listo.run();
                    }
                });

        get(SupabaseConfig.REST_URL + "articulos?select=id,titulo,imagen_url,categoria",
                SupabaseConfig.headers(context), new ApiCallback<String>() {
                    @Override
                    public void onSuccess(String result) {
                        JsonArray arr = arreglo(result);
                        for (int i = 0; i < arr.size(); i++) {
                            Articulo a = Articulo.desdeJson(arr.get(i).toString());
                            if (a != null && !a.id.isEmpty()) datos.mapaArticulos.put(a.id, a);
                        }
                        listo.run();
                    }

                    @Override
                    public void onError(String error) {
                        listo.run();
                    }
                });
    }

    public void actualizarEstado(String idPedido, String estado, ApiCallback<String> callback) {
        JsonObject json = new JsonObject();
        json.addProperty("estado_pedido", estado);
        patch(SupabaseConfig.REST_URL + "pedidos?id=eq." + idPedido,
                SupabaseConfig.headers(context, true), json.toString(), callback);
    }

    public void subirComprobante(Uri uri, Pedido pedido, ApiCallback<Pedido> callback) {
        try {
            InputStream in = context.getContentResolver().openInputStream(uri);
            if (in == null) {
                callback.onError("No se pudo leer la imagen");
                return;
            }
            byte[] bytes;
            try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                byte[] buffer = new byte[16 * 1024];
                int leido;
                while ((leido = in.read(buffer)) != -1) out.write(buffer, 0, leido);
                bytes = out.toByteArray();
            } finally {
                in.close();
            }
            String nombre = "pago_" + pedido.id + "_" + System.currentTimeMillis() + ".jpg";
            String url = SupabaseConfig.STORAGE_URL + "object/comprobantes/" + nombre;
            postBytes(url, SupabaseConfig.storageHeaders(context, "image/jpeg"), bytes,
                    MediaType.parse("image/jpeg"), new ApiCallback<String>() {
                        @Override
                        public void onSuccess(String ignored) {
                            String publica = SupabaseConfig.SUPABASE_URL
                                    + "/storage/v1/object/public/comprobantes/" + nombre;
                            JsonObject json = new JsonObject();
                            json.addProperty("comprobante_url", publica);
                            json.addProperty("estado_pedido", "VERIFICANDO_PAGO");
                            patch(SupabaseConfig.REST_URL + "pedidos?id=eq." + pedido.id,
                                    SupabaseConfig.headers(context, true), json.toString(),
                                    new ApiCallback<String>() {
                                        @Override
                                        public void onSuccess(String result) {
                                            pedido.comprobanteUrl = publica;
                                            pedido.estadoPedido = "VERIFICANDO_PAGO";
                                            callback.onSuccess(pedido);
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
        } catch (Exception e) {
            callback.onError("Error al subir el comprobante: " + e.getMessage());
        }
    }

    /** Confirma el pago; si el stock llego a 0 marca el articulo como VENDIDO. */
    public void confirmarPago(String idPedido, String idArticulo, ApiCallback<String> callback) {
        if (!TextUtils.isEmpty(idArticulo)) {
            get(SupabaseConfig.REST_URL + "articulos?id=eq." + idArticulo + "&select=stock",
                    SupabaseConfig.headers(context), new ApiCallback<String>() {
                        @Override
                        public void onSuccess(String result) {
                            String fila = primero(result);
                            boolean agotado = false;
                            if (fila != null) {
                                try {
                                    JsonObject a = SupabaseConfig.gson().fromJson(fila, JsonObject.class);
                                    agotado = a.has("stock") && a.get("stock").getAsInt() <= 0;
                                } catch (Exception ignored) {
                                }
                            }
                            if (agotado) {
                                JsonObject vendido = new JsonObject();
                                vendido.addProperty("estado_vitrina", "VENDIDO");
                                patch(SupabaseConfig.REST_URL + "articulos?id=eq." + idArticulo,
                                        SupabaseConfig.headers(context, true), vendido.toString(),
                                        new ApiCallback<String>() {
                                            @Override
                                            public void onSuccess(String ignored) {
                                                marcarPagado(idPedido, callback);
                                            }

                                            @Override
                                            public void onError(String error) {
                                                marcarPagado(idPedido, callback);
                                            }
                                        });
                            } else {
                                marcarPagado(idPedido, callback);
                            }
                        }

                        @Override
                        public void onError(String error) {
                            marcarPagado(idPedido, callback);
                        }
                    });
        } else {
            marcarPagado(idPedido, callback);
        }
    }

    private void marcarPagado(String idPedido, ApiCallback<String> callback) {
        actualizarEstado(idPedido, "PAGADO", callback);
    }

    public void rechazarPago(String idPedido, ApiCallback<String> callback) {
        JsonObject json = new JsonObject();
        json.addProperty("estado_pedido", "PENDIENTE_PAGO");
        json.add("comprobante_url", com.google.gson.JsonNull.INSTANCE);
        patch(SupabaseConfig.REST_URL + "pedidos?id=eq." + idPedido,
                SupabaseConfig.headers(context, true), json.toString(), callback);
    }

    public void calificar(String idPedido, String idVendedor, String idComprador,
                          int puntaje, String comentario, ApiCallback<String> callback) {
        JsonObject json = new JsonObject();
        json.addProperty("id_pedido", idPedido);
        json.addProperty("id_vendedor", idVendedor);
        json.addProperty("id_comprador", idComprador);
        json.addProperty("puntaje", puntaje);
        json.addProperty("comentario", comentario == null ? "" : comentario);
        post(SupabaseConfig.REST_URL + "calificaciones", SupabaseConfig.headers(context, true),
                json.toString(), callback);
    }
}

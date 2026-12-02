package com.umsa.tilcayoshop.data.repository;

import android.content.Context;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.umsa.tilcayoshop.core.config.SupabaseConfig;
import com.umsa.tilcayoshop.core.util.ApiCallback;

/** Métricas reales Supabase para el dashboard según el rol activo. */
public class DashboardRepository extends BaseRepository {

    public static class Metricas {
        // Vendedor
        public double ingresos = 0;
        public int porVerificar = 0;
        public int articulos = 0;
        public int salasActivas = 0;
        // Comprador
        public int comprasTotales = 0;
        public int comprasPorPagar = 0;
        public int ganadosLive = 0;
        public double totalInvertido = 0;
        // Compatibilidad con vistas anteriores
        public int compras = 0;
    }

    public DashboardRepository(Context context) {
        super(context);
    }

    public void cargar(String idUsuario, ApiCallback<Metricas> callback) {
        Metricas m = new Metricas();
        if (idUsuario == null || idUsuario.isEmpty()) {
            callback.onSuccess(m);
            return;
        }
        get(SupabaseConfig.REST_URL + "pedidos?id_vendedor=eq." + idUsuario
                        + "&estado_pedido=in.(PAGADO,ENTREGADO)&select=monto_final",
                SupabaseConfig.headers(context), new ApiCallback<String>() {
                    @Override
                    public void onSuccess(String result) {
                        m.ingresos = sumarMontos(result);
                        contar("pedidos?id_vendedor=eq." + idUsuario
                                        + "&estado_pedido=eq.VERIFICANDO_PAGO&select=id",
                                valor -> m.porVerificar = valor,
                                m, idUsuario, callback);
                    }

                    @Override
                    public void onError(String error) {
                        callback.onError(error);
                    }
                });
    }

    private void contar(String consulta, java.util.function.IntConsumer asignar,
                        Metricas m, String id, ApiCallback<Metricas> callback) {
        get(SupabaseConfig.REST_URL + consulta, SupabaseConfig.headers(context),
                new ApiCallback<String>() {
                    @Override
                    public void onSuccess(String result) {
                        asignar.accept(arreglo(result).size());
                        contarArticulos("articulos?id_vendedor=eq." + id + "&select=id",
                                valor -> m.articulos = valor, m, id, callback);
                    }

                    @Override
                    public void onError(String error) {
                        callback.onError(error);
                    }
                });
    }

    private void contarArticulos(String consulta, java.util.function.IntConsumer asignar,
                                 Metricas m, String id, ApiCallback<Metricas> callback) {
        get(SupabaseConfig.REST_URL + consulta, SupabaseConfig.headers(context),
                new ApiCallback<String>() {
                    @Override
                    public void onSuccess(String result) {
                        asignar.accept(arreglo(result).size());
                        contarSalas(m, id, callback);
                    }

                    @Override
                    public void onError(String error) {
                        callback.onError(error);
                    }
                });
    }

    private void contarSalas(Metricas m, String id, ApiCallback<Metricas> callback) {
        get(SupabaseConfig.REST_URL + "pedidos?id_comprador=eq." + id
                        + "&select=id,monto_final,estado_pedido,origen_compra",
                SupabaseConfig.headers(context), new ApiCallback<String>() {
                    @Override
                    public void onSuccess(String result) {
                        JsonArray arr = arreglo(result);
                        m.comprasTotales = arr.size();
                        m.compras = arr.size();
                        for (int i = 0; i < arr.size(); i++) {
                            try {
                                JsonObject o = arr.get(i).getAsJsonObject();
                                String estado = o.has("estado_pedido")
                                        && !o.get("estado_pedido").isJsonNull()
                                        ? o.get("estado_pedido").getAsString() : "";
                                if ("PENDIENTE_PAGO".equals(estado)
                                        || "VERIFICANDO_PAGO".equals(estado)) {
                                    m.comprasPorPagar++;
                                }
                                String origen = o.has("origen_compra")
                                        && !o.get("origen_compra").isJsonNull()
                                        ? o.get("origen_compra").getAsString() : "";
                                if ("LIVE".equalsIgnoreCase(origen)) m.ganadosLive++;
                                if (o.has("monto_final") && !o.get("monto_final").isJsonNull()) {
                                    m.totalInvertido += o.get("monto_final").getAsDouble();
                                }
                            } catch (Exception ignored) {
                            }
                        }
                        callback.onSuccess(m);
                    }

                    @Override
                    public void onError(String error) {
                        callback.onError(error);
                    }
                });
    }

    private double sumarMontos(String json) {
        double total = 0;
        JsonArray arr = arreglo(json);
        for (int i = 0; i < arr.size(); i++) {
            try {
                JsonObject o = arr.get(i).getAsJsonObject();
                if (o.has("monto_final") && !o.get("monto_final").isJsonNull()) {
                    total += o.get("monto_final").getAsDouble();
                }
            } catch (Exception ignored) {
            }
        }
        return total;
    }
}

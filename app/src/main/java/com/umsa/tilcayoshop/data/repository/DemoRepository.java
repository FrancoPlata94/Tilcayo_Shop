package com.umsa.tilcayoshop.data.repository;

import android.content.Context;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.umsa.tilcayoshop.core.config.SupabaseConfig;
import com.umsa.tilcayoshop.core.util.ApiCallback;
import com.umsa.tilcayoshop.core.util.FechaUtil;

/** Inserta datos de demostracion (articulos + sala EN_VIVO) para pruebas. */
public class DemoRepository extends BaseRepository {

    public DemoRepository(Context context) {
        super(context);
    }

    public void cargarDatosPrueba(String idVendedor, String tiktok,
                                  ApiCallback<String> callback) {
        if (idVendedor == null || idVendedor.isEmpty()) {
            callback.onError("Inicia sesion para cargar datos de prueba");
            return;
        }
        String user = tiktok == null || tiktok.isEmpty() ? "tilcayo_demo" : tiktok;

        JsonArray articulos = new JsonArray();
        articulos.add(articulo(idVendedor, "Polera Tilcayo Edition", "ROPA", 45, 12,
                "DISPONIBLE", "https://images.unsplash.com/photo-1521572163474-6864f9cf17ab?w=600",
                "talla", "M", "color", "Negro"));
        articulos.add(articulo(idVendedor, "Peluche Gato Neon", "PELUCHES", 60, 8,
                "DISPONIBLE", "https://images.unsplash.com/photo-1559454403-b8fb88581ecf?w=600",
                "estado", "Nuevo", "medidas", "30 cm"));
        articulos.add(articulo(idVendedor, "Licuadora 500W", "ELECTRODOMESTICOS", 180, 5,
                "DISPONIBLE", "https://images.unsplash.com/photo-1570222094114-d054a817e56b?w=600",
                "estado", "Seminuevo", "medidas", "40x20 cm"));
        articulos.add(articulo(idVendedor, "Bolsa Tilcayo Glow", "ACCESORIOS", 75, 6,
                "BLOQUEADO_LIVE", "https://images.unsplash.com/photo-1547949003-9792a18a2601?w=600",
                "estado", "Nuevo", "medidas", "35x30 cm"));
        articulos.add(articulo(idVendedor, "Audifonos Bluetooth Pro", "ELECTRONICA", 220, 4,
                "BLOQUEADO_LIVE", "https://images.unsplash.com/photo-1505740420928-5e560c06d30e?w=600",
                "estado", "Nuevo", "medidas", "Estuche incluido"));
        articulos.add(articulo(idVendedor, "Celular Tilcayo X", "CELULARES", 350, 3,
                "DISPONIBLE", "https://images.unsplash.com/photo-1511707171634-5f897ff02aa9?w=600",
                "marca_modelo", "Tilcayo X", "especificacion", "128GB · Nuevo"));
        articulos.add(articulo(idVendedor, "Collar de plata lunar", "COLLARES_JOYERIA", 95, 7,
                "DISPONIBLE", "https://images.unsplash.com/photo-1515562141207-7a88fb7ce338?w=600",
                "material", "Plata", "tipo_medida", "45 cm"));
        articulos.add(articulo(idVendedor, "Sorpresa Tilcayo", "OTROS", 25, 10,
                "DISPONIBLE", "https://images.unsplash.com/photo-1543158266-0066955047b1?w=600",
                "medidas", "20 cm", "estado", "Nuevo"));

        post(SupabaseConfig.REST_URL + "articulos", SupabaseConfig.headers(context, true),
                articulos.toString(), new ApiCallback<String>() {
                    @Override
                    public void onSuccess(String resultado) {
                        JsonObject sala = new JsonObject();
                        sala.addProperty("id_vendedor", idVendedor);
                        sala.addProperty("tiktok_username", user);
                        sala.addProperty("titulo", "🔥 Subasta Tilcayo · Demo en vivo");
                        sala.addProperty("estado", "EN_VIVO");
                        sala.addProperty("creado_en", FechaUtil.ahoraIso());
                        post(SupabaseConfig.REST_URL + "salas_transmision",
                                SupabaseConfig.headers(context, true), sala.toString(),
                                new ApiCallback<String>() {
                                    @Override
                                    public void onSuccess(String ignored) {
                                        callback.onSuccess("Datos de prueba cargados: 5 articulos y 1 sala EN_VIVO");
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

    private JsonObject articulo(String idVendedor, String titulo, String categoria,
                                double precio, int stock, String estado, String imagen,
                                String claveUno, String valorUno,
                                String claveDos, String valorDos) {
        JsonObject a = new JsonObject();
        a.addProperty("id_vendedor", idVendedor);
        a.addProperty("titulo", titulo);
        a.addProperty("categoria", categoria);
        a.addProperty("descripcion", titulo + " · seleccionado para la demo de TILCAYO SHOP.");
        JsonObject extra = new JsonObject();
        extra.addProperty(claveUno, valorUno);
        extra.addProperty(claveDos, valorDos);
        a.add("atributos_extra", extra);
        a.addProperty("precio_base", precio);
        a.addProperty("stock", stock);
        a.addProperty("imagen_url", imagen);
        a.addProperty("estado_vitrina", estado);
        a.addProperty("creado_en", FechaUtil.ahoraIso());
        return a;
    }
}

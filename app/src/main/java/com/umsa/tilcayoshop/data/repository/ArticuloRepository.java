package com.umsa.tilcayoshop.data.repository;

import android.content.Context;
import android.net.Uri;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.umsa.tilcayoshop.core.config.SupabaseConfig;
import com.umsa.tilcayoshop.core.util.ApiCallback;
import com.umsa.tilcayoshop.data.model.Articulo;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import okhttp3.MediaType;
import okhttp3.Request;

/** Acceso al catalogo y al bucket publico productos de Supabase Storage. */
public class ArticuloRepository extends BaseRepository {

    public ArticuloRepository(Context context) {
        super(context);
    }

    public void listar(String categoria, ApiCallback<List<Articulo>> callback) {
        StringBuilder url = new StringBuilder(SupabaseConfig.REST_URL)
                .append("articulos?select=*&order=creado_en.desc");
        if (categoria != null && !categoria.isEmpty() && !"Todo".equalsIgnoreCase(categoria)) {
            url.append("&categoria=eq.").append(categoria.toUpperCase());
        }
        get(url.toString(), SupabaseConfig.headers(context), new ApiCallback<String>() {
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

    public void listarPorVendedor(String idVendedor, ApiCallback<List<Articulo>> callback) {
        String url = SupabaseConfig.REST_URL + "articulos?id_vendedor=eq." + idVendedor
                + "&select=*&order=creado_en.desc";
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

    public void publicar(String idVendedor, String titulo, String categoria, String descripcion,
                         JsonObject atributos, double precio, double montoReserva, int stock,
                         String imagenUrl, String estadoVitrina, ApiCallback<Articulo> callback) {
        JsonObject json = new JsonObject();
        json.addProperty("id_vendedor", idVendedor);
        json.addProperty("titulo", titulo);
        json.addProperty("categoria", categoria);
        json.addProperty("descripcion", descripcion);
        json.add("atributos_extra", atributos == null ? new JsonObject() : atributos);
        json.addProperty("precio_base", precio);
        json.addProperty("monto_reserva", montoReserva);
        json.addProperty("stock", stock);
        json.addProperty("imagen_url", imagenUrl == null ? "" : imagenUrl);
        json.addProperty("estado_vitrina", estadoVitrina);
        post(SupabaseConfig.REST_URL + "articulos", SupabaseConfig.headers(context, true),
                json.toString(), new ApiCallback<String>() {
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

    /** Actualiza todos los campos editables de un articulo (modo edicion). */
    public void actualizar(Articulo articulo, ApiCallback<Articulo> callback) {
        JsonObject json = new JsonObject();
        json.addProperty("titulo", articulo.titulo);
        json.addProperty("categoria", articulo.categoria);
        json.addProperty("descripcion", articulo.descripcion);
        json.add("atributos_extra", articulo.atributosExtra == null
                ? new JsonObject() : articulo.atributosExtra);
        json.addProperty("precio_base", articulo.precioBase);
        json.addProperty("monto_reserva", articulo.montoReserva);
        json.addProperty("stock", articulo.stock);
        json.addProperty("imagen_url", articulo.imagenUrl == null ? "" : articulo.imagenUrl);
        json.addProperty("estado_vitrina", articulo.estadoVitrina);
        patch(SupabaseConfig.REST_URL + "articulos?id=eq." + articulo.id,
                SupabaseConfig.headers(context, true), json.toString(),
                new ApiCallback<String>() {
                    @Override
                    public void onSuccess(String result) {
                        String fila = primero(result);
                        callback.onSuccess(fila == null ? articulo : Articulo.desdeJson(fila));
                    }

                    @Override
                    public void onError(String error) {
                        callback.onError(error);
                    }
                });
    }

    public void eliminar(String idArticulo, ApiCallback<String> callback) {
        delete(SupabaseConfig.REST_URL + "articulos?id=eq." + idArticulo,
                SupabaseConfig.headers(context, true), callback);
    }

    public void actualizarEstado(String idArticulo, String estado, ApiCallback<String> callback) {
        JsonObject json = new JsonObject();
        json.addProperty("estado_vitrina", estado);
        patch(SupabaseConfig.REST_URL + "articulos?id=eq." + idArticulo,
                SupabaseConfig.headers(context, true), json.toString(), callback);
    }

    /** Sube la foto seleccionada al bucket publico productos. */
    public void subirImagen(Uri uri, ApiCallback<String> callback) {
        try {
            byte[] bytes = leerBytes(uri);
            if (bytes == null || bytes.length == 0) {
                callback.onError("No se pudo leer la imagen seleccionada");
                return;
            }
            String nombre = UUID.randomUUID().toString().replace("-", "") + ".jpg";
            String url = SupabaseConfig.STORAGE_URL + "object/productos/" + nombre;
            postBytes(url, SupabaseConfig.storageHeaders(context, "image/jpeg"), bytes,
                    MediaType.parse("image/jpeg"), new ApiCallback<String>() {
                        @Override
                        public void onSuccess(String result) {
                            callback.onSuccess(SupabaseConfig.SUPABASE_URL
                                    + "/storage/v1/object/public/productos/" + nombre);
                        }

                        @Override
                        public void onError(String error) {
                            callback.onError(error);
                        }
                    });
        } catch (Exception e) {
            callback.onError("Error al subir la imagen: " + e.getMessage());
        }
    }

    private byte[] leerBytes(Uri uri) throws Exception {
        InputStream in = context.getContentResolver().openInputStream(uri);
        if (in == null) return null;
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[16 * 1024];
            int leido;
            while ((leido = in.read(buffer)) != -1) out.write(buffer, 0, leido);
            return out.toByteArray();
        } finally {
            in.close();
        }
    }
}

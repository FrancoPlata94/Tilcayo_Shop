package com.umsa.tilcayoshop.data.repository;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import com.umsa.tilcayoshop.core.config.SupabaseConfig;
import com.umsa.tilcayoshop.core.util.ApiCallback;

import java.io.IOException;

import okhttp3.Headers;
import okhttp3.MediaType;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.ResponseBody;
import okhttp3.Call;
import okhttp3.Callback;

/** Operaciones HTTP compartidas por todos los repositorios. */
abstract class BaseRepository {

    private static final String TAG = "SupabaseAPI";
    protected final Context context;
    protected final Handler main = new Handler(Looper.getMainLooper());

    BaseRepository(Context context) {
        this.context = context.getApplicationContext();
    }

    private boolean urlInvalida(String url, ApiCallback<String> callback) {
        if (url == null || (!url.startsWith("http://") && !url.startsWith("https://"))) {
            fallo(callback, "Configura SUPABASE_URL y SUPABASE_ANON_KEY en local.properties.");
            return true;
        }
        return false;
    }

    protected void get(String url, Headers headers, ApiCallback<String> callback) {
        if (urlInvalida(url, callback)) return;
        Request request = new Request.Builder().url(url).headers(headers).get().build();
        ejecutar(request, callback);
    }

    protected void post(String url, Headers headers, String json, ApiCallback<String> callback) {
        if (urlInvalida(url, callback)) return;
        RequestBody body = RequestBody.create(json == null ? "" : json, SupabaseConfig.JSON);
        Request request = new Request.Builder().url(url).headers(headers).post(body).build();
        ejecutar(request, callback);
    }

    protected void patch(String url, Headers headers, String json, ApiCallback<String> callback) {
        if (urlInvalida(url, callback)) return;
        RequestBody body = RequestBody.create(json == null ? "{}" : json, SupabaseConfig.JSON);
        Request request = new Request.Builder().url(url).headers(headers).patch(body).build();
        ejecutar(request, callback);
    }

    protected void delete(String url, Headers headers, ApiCallback<String> callback) {
        if (urlInvalida(url, callback)) return;
        Request request = new Request.Builder().url(url).headers(headers).delete().build();
        ejecutar(request, callback);
    }

    protected void postBytes(String url, Headers headers, byte[] bytes, MediaType mediaType,
                             ApiCallback<String> callback) {
        if (urlInvalida(url, callback)) return;
        RequestBody body = RequestBody.create(bytes, mediaType);
        Request request = new Request.Builder().url(url).headers(headers).post(body).build();
        ejecutar(request, callback);
    }

    protected void ejecutar(Request request, ApiCallback<String> callback) {
        SupabaseConfig.client().newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                fallo(callback, "Sin conexion con Supabase: " + (e.getMessage() == null ? "error desconocido" : e.getMessage()));
            }

            @Override
            public void onResponse(Call call, Response response) {
                String texto;
                try {
                    ResponseBody rb = response.body();
                    texto = rb == null ? "" : rb.string();
                } catch (IOException e) {
                    fallo(callback, "No se pudo leer la respuesta: " + e.getMessage());
                    return;
                } finally {
                    response.close();
                }
                if (response.isSuccessful()) {
                    final String resultado = texto;
                    main.post(() -> callback.onSuccess(resultado));
                } else {
                    Log.w(TAG, "HTTP " + response.code() + " -> " + texto);
                    fallo(callback, resumenError(texto, response.code()));
                }
            }
        });
    }

    protected void fallo(ApiCallback<?> callback, String mensaje) {
        final String m = mensaje;
        main.post(() -> callback.onError(m));
    }

    private String resumenError(String texto, int codigo) {
        try {
            com.google.gson.JsonElement el = com.google.gson.JsonParser.parseString(texto);
            if (el.isJsonObject()) {
                com.google.gson.JsonObject o = el.getAsJsonObject();
                if (o.has("msg")) return o.get("msg").getAsString();
                if (o.has("message")) return o.get("message").getAsString();
                if (o.has("error_description")) return o.get("error_description").getAsString();
                if (o.has("error")) return o.get("error").getAsString();
            }
        } catch (Exception ignored) {
        }
        if (texto != null && texto.length() > 180) texto = texto.substring(0, 180);
        return "Error " + codigo + (texto == null || texto.isEmpty() ? "" : ": " + texto);
    }

    protected static String valor(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"")
                .replace("\n", "\\n").replace("\r", "");
    }

    protected static String num(double n) {
        if (n == Math.rint(n) && Math.abs(n) < 1e12) return String.valueOf((long) n);
        return String.valueOf(n);
    }

    protected static String primero(String json) {
        if (json == null || json.trim().isEmpty() || "[]".equals(json.trim())) return null;
        try {
            com.google.gson.JsonElement el = com.google.gson.JsonParser.parseString(json);
            if (el.isJsonArray() && el.getAsJsonArray().size() > 0) {
                return el.getAsJsonArray().get(0).toString();
            }
            if (el.isJsonObject()) return el.toString();
        } catch (Exception ignored) {
        }
        return null;
    }

    protected static com.google.gson.JsonArray arreglo(String json) {
        try {
            com.google.gson.JsonElement el = com.google.gson.JsonParser.parseString(json);
            if (el.isJsonArray()) return el.getAsJsonArray();
        } catch (Exception ignored) {
        }
        return new com.google.gson.JsonArray();
    }
}

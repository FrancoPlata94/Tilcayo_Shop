package com.umsa.tilcayoshop.core.config;

import android.content.Context;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.umsa.tilcayoshop.core.session.SessionManager;

import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

/** Renueva el JWT de Supabase usando el refresh_token sin interrumpir al usuario. */
public final class TokenRefresher {

    private static final OkHttpClient CLIENT = new OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build();
    private static boolean enCurso;

    private TokenRefresher() {
    }

    public static synchronized String refrescar(Context context) {
        if (context == null || enCurso) return null;
        SessionManager session = new SessionManager(context);
        String refresh = session.getRefreshToken();
        if (refresh.isEmpty()) return null;
        enCurso = true;
        try {
            JsonObject json = new JsonObject();
            json.addProperty("refresh_token", refresh);
            Request request = new Request.Builder()
                    .url(SupabaseConfig.AUTH_URL + "token?grant_type=refresh_token")
                    .header("apikey", SupabaseConfig.ANON_KEY)
                    .header("Content-Type", "application/json")
                    .post(RequestBody.create(json.toString(), SupabaseConfig.JSON))
                    .build();
            Response response = CLIENT.newCall(request).execute();
            String cuerpo = "";
            try {
                if (response.body() != null) cuerpo = response.body().string();
            } finally {
                response.close();
            }
            if (!response.isSuccessful()) return null;
            JsonObject o = JsonParser.parseString(cuerpo).getAsJsonObject();
            String access = o.has("access_token") && !o.get("access_token").isJsonNull()
                    ? o.get("access_token").getAsString() : "";
            if (!SupabaseConfig.esJwt(access)) return null;
            String nuevoRefresh = o.has("refresh_token") && !o.get("refresh_token").isJsonNull()
                    ? o.get("refresh_token").getAsString() : refresh;
            session.guardarTokens(access, nuevoRefresh);
            return access;
        } catch (Exception e) {
            return null;
        } finally {
            enCurso = false;
        }
    }
}

package com.umsa.tilcayoshop.core.config;

import android.content.Context;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.umsa.tilcayoshop.BuildConfig;
import com.umsa.tilcayoshop.core.session.SessionManager;

import java.util.concurrent.TimeUnit;

import okhttp3.Headers;
import okhttp3.Interceptor;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.logging.HttpLoggingInterceptor;

/**
 * Configuracion central del cliente Supabase (REST, Auth, Storage y Realtime).
 * La clave publishable va siempre en "apikey". El Bearer solo se envia con JWT
 * real. Si una peticion autorizada responde 401, se renueva el token con el
 * refresh_token y se reintenta una sola vez.
 */
public final class SupabaseConfig {

    public static final String SUPABASE_URL = BuildConfig.SUPABASE_URL;
    public static final String ANON_KEY = BuildConfig.SUPABASE_ANON_KEY;
    public static final String GOOGLE_WEB_CLIENT_ID = BuildConfig.GOOGLE_WEB_CLIENT_ID;

    public static final String REST_URL = SUPABASE_URL + "/rest/v1/";
    public static final String AUTH_URL = SUPABASE_URL + "/auth/v1/";
    public static final String STORAGE_URL = SUPABASE_URL + "/storage/v1/";
    public static final String REALTIME_URL =
            "wss://uiohzseuptkftgfhylyc.supabase.co/realtime/v1/websocket?apikey="
                    + ANON_KEY + "&vsn=1.0.0";

    public static final MediaType JSON = MediaType.parse("application/json; charset=utf-8");
    public static final MediaType OCTET_STREAM = MediaType.parse("application/octet-stream");
    private static final String RETRY_HEADER = "X-Tilcayo-Auth-Retry";

    private static final OkHttpClient CLIENT;
    private static final Gson GSON;
    private static Context appContext;

    static {
        HttpLoggingInterceptor logging = new HttpLoggingInterceptor();
        logging.setLevel(HttpLoggingInterceptor.Level.BODY);
        CLIENT = new OkHttpClient.Builder()
                .connectTimeout(20, TimeUnit.SECONDS)
                .readTimeout(25, TimeUnit.SECONDS)
                .writeTimeout(25, TimeUnit.SECONDS)
                .addInterceptor(logging)
                .addInterceptor(SupabaseConfig::renovarSiExpira)
                .build();
        GSON = new GsonBuilder().setLenient().create();
    }

    private SupabaseConfig() {
    }

    public static void init(Context context) {
        if (context != null) appContext = context.getApplicationContext();
    }

    public static OkHttpClient client() {
        return CLIENT;
    }

    public static Gson gson() {
        return GSON;
    }

    public static boolean esJwt(String token) {
        return token != null && token.startsWith("eyJ");
    }

    private static Response renovarSiExpira(Interceptor.Chain chain) throws java.io.IOException {
        Request original = chain.request();
        Response response = chain.proceed(original);
        String auth = original.header("Authorization");
        boolean elegible = response.code() == 401
                && auth != null && auth.startsWith("Bearer eyJ")
                && !original.url().encodedPath().contains("/auth/v1/")
                && original.header(RETRY_HEADER) == null
                && appContext != null;
        if (!elegible) return response;

        String nuevo = TokenRefresher.refrescar(appContext);
        response.close();
        if (nuevo == null) {
            return chain.proceed(original.newBuilder().header(RETRY_HEADER, "1").build());
        }
        Request reintento = original.newBuilder()
                .header("Authorization", "Bearer " + nuevo)
                .header("apikey", ANON_KEY)
                .header(RETRY_HEADER, "1")
                .build();
        return chain.proceed(reintento);
    }

    public static Headers headers(Context context) {
        return headers(context, false);
    }

    public static Headers headers(Context context, boolean escribir) {
        init(context);
        SessionManager session = new SessionManager(context);
        return headersConToken(session.getAccessToken(), session.esInvitado(), escribir);
    }

    public static Headers headersConToken(String token, boolean invitado, boolean escribir) {
        Headers.Builder b = new Headers.Builder()
                .add("apikey", ANON_KEY)
                .add("Accept", "application/json");
        if (!invitado && esJwt(token)) b.add("Authorization", "Bearer " + token);
        if (escribir) b.add("Prefer", "return=representation");
        return b.build();
    }

    public static Headers storageHeaders(Context context, String contentType) {
        init(context);
        SessionManager session = new SessionManager(context);
        String token = session.getAccessToken();
        Headers.Builder b = new Headers.Builder()
                .add("apikey", ANON_KEY)
                .add("Content-Type", contentType)
                .add("x-upsert", "true")
                .add("cache-control", "max-age=3600");
        if (!session.esInvitado() && esJwt(token)) {
            b.add("Authorization", "Bearer " + token);
        }
        return b.build();
    }
}

package com.umsa.tilcayoshop.core.config;

import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.WebSocket;
import okhttp3.WebSocketListener;
import okio.ByteString;

/**
 * Cliente WebSocket de Supabase Realtime. Se suscribe a los canales publicos de
 * las tablas del marketplace y notifica cada cambio a los listeners registrados.
 * Si la conexion falla, reintenta de forma exponencial simple sin bloquear la UI.
 */
public final class RealtimeManager {

    /** Notificacion de un cambio ocurrido en una tabla. */
    public interface ChangeListener {
        void onCambio(String tabla, String evento, JsonObject registro);
    }

    private static final String TAG = "RealtimeManager";
    private static final String[] TABLAS = {
            "ventas_articulo", "pujas_compras", "pedidos", "articulos", "salas_transmision"
    };

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final List<ChangeListener> listeners = new ArrayList<>();
    private final Map<String, Integer> refs = new LinkedHashMap<>();
    private final Runnable reconectar = new Runnable() {
        @Override
        public void run() {
            if (activo) conectar();
        }
    };

    private volatile boolean activo;
    private WebSocket webSocket;
    private int refContador = 1;
    private long delayReconexion = 1500;

    private static final RealtimeManager INSTANCE = new RealtimeManager();

    public static RealtimeManager get() {
        return INSTANCE;
    }

    private RealtimeManager() {
    }

    public void addListener(ChangeListener listener) {
        if (!listeners.contains(listener)) listeners.add(listener);
    }

    public void removeListener(ChangeListener listener) {
        listeners.remove(listener);
    }

    public void conectar() {
        if (webSocket != null) return;
        activo = true;
        try {
            OkHttpClient client = SupabaseConfig.client().newBuilder()
                    .pingInterval(25, TimeUnit.SECONDS)
                    .build();
            Request request = new Request.Builder().url(SupabaseConfig.REALTIME_URL).build();
            webSocket = client.newWebSocket(request, new SocketListener());
        } catch (Exception e) {
            Log.e(TAG, "Error al conectar realtime: " + e.getMessage());
            programarReconexion();
        }
    }

    public void desconectar() {
        activo = false;
        mainHandler.removeCallbacks(reconectar);
        if (webSocket != null) {
            try {
                webSocket.close(1000, "cerrado por la app");
            } catch (Exception ignored) {
            }
            webSocket = null;
        }
        refs.clear();
    }

    private void programarReconexion() {
        webSocket = null;
        if (!activo) return;
        mainHandler.removeCallbacks(reconectar);
        mainHandler.postDelayed(reconectar, delayReconexion);
        delayReconexion = Math.min(delayReconexion * 2, 15000);
    }

    private void unirseATodosLosCanales(WebSocket ws) {
        for (String tabla : TABLAS) {
            String topic = "realtime:public:" + tabla;
            String ref = String.valueOf(refContador++);
            refs.put(topic, refContador - 1);
            JsonObject mensaje = new JsonObject();
            mensaje.addProperty("topic", topic);
            mensaje.addProperty("event", "phx_join");
            JsonObject payload = new JsonObject();
            JsonObject config = new JsonObject();
            JsonObject broadcast = new JsonObject();
            broadcast.addProperty("self", false);
            config.add("broadcast", broadcast);
            payload.add("config", config);
            mensaje.add("payload", payload);
            mensaje.addProperty("ref", ref);
            mensaje.addProperty("join_ref", ref);
            ws.send(mensaje.toString());
        }
    }

    private void procesarMensaje(String texto) {
        try {
            JsonObject root = JsonParser.parseString(texto).getAsJsonObject();
            String event = root.has("event") && !root.get("event").isJsonNull()
                    ? root.get("event").getAsString() : "";
            if (!"INSERT".equals(event) && !"UPDATE".equals(event) && !"DELETE".equals(event)) return;
            String topic = root.has("topic") && !root.get("topic").isJsonNull()
                    ? root.get("topic").getAsString() : "";
            if (!topic.startsWith("realtime:public:")) return;
            String tabla = topic.substring("realtime:public:".length());
            JsonObject registro = new JsonObject();
            if (root.has("payload") && root.get("payload").isJsonObject()) {
                JsonObject payload = root.getAsJsonObject("payload");
                if (payload.has("record") && payload.get("record").isJsonObject()) {
                    registro = payload.getAsJsonObject("record").deepCopy();
                } else if (payload.has("old_record") && payload.get("old_record").isJsonObject()) {
                    registro = payload.getAsJsonObject("old_record").deepCopy();
                }
            }
            final String t = tabla;
            final String e = event;
            final JsonObject r = registro;
            mainHandler.post(() -> {
                for (ChangeListener listener : new ArrayList<>(listeners)) {
                    try {
                        listener.onCambio(t, e, r);
                    } catch (Exception ex) {
                        Log.e(TAG, "Error en listener realtime: " + ex.getMessage());
                    }
                }
            });
        } catch (Exception ignored) {
            // Mensajes de control del protocolo Phoenix se ignoran.
        }
    }

    private final class SocketListener extends WebSocketListener {
        @Override
        public void onOpen(WebSocket ws, Response response) {
            delayReconexion = 1500;
            unirseATodosLosCanales(ws);
        }

        @Override
        public void onMessage(WebSocket ws, String text) {
            procesarMensaje(text);
        }

        @Override
        public void onMessage(WebSocket ws, ByteString bytes) {
            // Supabase Realtime envia texto JSON.
        }

        @Override
        public void onFailure(WebSocket ws, Throwable t, Response response) {
            Log.w(TAG, "Realtime desconectado: " + (t == null ? "" : t.getMessage()));
            programarReconexion();
        }

        @Override
        public void onClosed(WebSocket ws, int code, String reason) {
            programarReconexion();
        }
    }
}

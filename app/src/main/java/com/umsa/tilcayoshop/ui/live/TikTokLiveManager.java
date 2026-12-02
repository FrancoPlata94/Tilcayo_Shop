package com.umsa.tilcayoshop.ui.live;

import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import java.io.IOException;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

/**
 * Detector de senal TikTok Live usando OkHttp nativo (sin librerias de
 * terceros ni reflexion). Consulta la pagina /live del usuario y distingue
 * entre transmision activa y sala lista/esperando, sin mostrar errores de
 * compatibilidad al usuario.
 */
public class TikTokLiveManager {

    public interface ChatListener {
        void onComentario(String usuario, String mensaje);

        void onEstado(String estado);
    }

    public static final String USER_AGENT =
            "Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 "
                    + "(KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36";

    private static final String TAG = "TikTokLiveManager";

    private final Handler main = new Handler(Looper.getMainLooper());
    private final OkHttpClient client = new OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .followRedirects(true)
            .build();

    private ChatListener listener;
    private Call llamada;
    private volatile boolean activo;
    private String username = "";

    public void setListener(ChatListener listener) {
        this.listener = listener;
    }

    public boolean estaConectado() {
        return activo;
    }

    public String getUsername() {
        return username;
    }

    /** Acepta @usuario, usuario o una URL https://www.tiktok.com/@usuario/live. */
    public static String normalizarUsuario(String texto) {
        if (texto == null) return "";
        String s = texto.trim();
        Matcher url = Pattern.compile("tiktok\\.com/@([A-Za-z0-9._-]+)", Pattern.CASE_INSENSITIVE)
                .matcher(s);
        if (url.find()) return url.group(1);
        return s.replace("@", "").replaceAll("[^A-Za-z0-9._-]", "");
    }

    public void conectar(String usuarioTikTok) {
        String user = normalizarUsuario(usuarioTikTok);
        this.username = user;
        if (llamada != null) llamada.cancel();
        if (user.isEmpty()) {
            notificarEstado("🟡 Sala lista · Esperando señal de TikTok / Simulador");
            return;
        }
        notificarEstado("Consultando señal de @" + user + "...");
        Request request = new Request.Builder()
                .url("https://www.tiktok.com/@" + user + "/live")
                .header("User-Agent", USER_AGENT)
                .header("Accept-Language", "es-BO,es;q=0.9,en;q=0.8")
                .header("Accept", "text/html,application/xhtml+xml")
                .build();
        llamada = client.newCall(request);
        llamada.enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                if (call.isCanceled()) return;
                activo = false;
                notificarEstado("🟡 Sala lista · Esperando señal de TikTok / Simulador");
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                if (call.isCanceled()) {
                    response.close();
                    return;
                }
                String html = "";
                try {
                    if (response.body() != null) {
                        String cuerpo = response.body().string();
                        html = cuerpo.length() > 400000 ? cuerpo.substring(0, 400000) : cuerpo;
                    }
                } finally {
                    response.close();
                }
                boolean enVivo = response.isSuccessful()
                        && (html.contains("\"status_str\":\"LIVE\"")
                        || html.contains("\"status\":2")
                        || html.contains("\"roomId\":")
                        || html.contains("live-room")) && !html.contains("\"status_str\":\"OFFLINE\"");
                activo = enVivo;
                if (enVivo) {
                    notificarEstado("🟢 Conectado a @" + user + " (TikTok Live)");
                } else {
                    notificarEstado("🟡 Sala lista · Esperando señal de TikTok / Simulador");
                }
                Log.i(TAG, "Estado TikTok @" + user + ": " + (enVivo ? "EN_VIVO" : "ESPERANDO"));
            }
        });
    }

    /** Inyecta un comentario de prueba para demostrar el parseo sin transmision externa. */
    public void simular(String usuario, String mensaje) {
        final String u = usuario == null || usuario.isEmpty() ? "yo" : usuario;
        final String m = mensaje == null ? "" : mensaje;
        main.post(() -> {
            if (listener != null) listener.onComentario(u, m);
        });
    }

    public void desconectar() {
        activo = false;
        if (llamada != null) {
            llamada.cancel();
            llamada = null;
        }
    }

    private void notificarEstado(String estado) {
        main.post(() -> {
            if (listener != null) listener.onEstado(estado);
        });
    }
}

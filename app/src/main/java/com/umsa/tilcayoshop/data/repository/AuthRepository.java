package com.umsa.tilcayoshop.data.repository;

import android.content.Context;
import android.net.Uri;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.umsa.tilcayoshop.core.config.SupabaseConfig;
import com.umsa.tilcayoshop.core.util.ApiCallback;
import com.umsa.tilcayoshop.data.model.Usuario;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.URLEncoder;
import java.util.UUID;

import okhttp3.Headers;
import okhttp3.MediaType;

/** Autenticacion Supabase y sincronizacion del perfil en la tabla usuarios. */
public class AuthRepository extends BaseRepository {

    public static class AuthResult {
        public String token = "";
        public String refreshToken = "";
        public Usuario usuario;
        public String email = "";
    }

    private String tiktokPendiente = "";

    public AuthRepository(Context context) {
        super(context);
    }

    /** TikTok escrito en Login antes de autenticarse se aplica al crear el perfil. */
    public void setTiktokPendiente(String tiktok) {
        this.tiktokPendiente = normalizarTikTok(tiktok);
    }

    private Headers authHeaders() {
        return new Headers.Builder()
                .add("apikey", SupabaseConfig.ANON_KEY)
                .add("Content-Type", "application/json")
                .build();
    }

    /** Google Sign-In: intercambia el idToken por un JWT de Supabase. */
    public void continuarConGoogle(String idToken, ApiCallback<AuthResult> callback) {
        JsonObject json = new JsonObject();
        json.addProperty("provider", "google");
        json.addProperty("id_token", idToken);
        post(SupabaseConfig.AUTH_URL + "token?grant_type=id_token", authHeaders(), json.toString(),
                new ApiCallback<String>() {
                    @Override
                    public void onSuccess(String result) {
                        AuthResult auth = parsearAuth(result);
                        if (auth == null || !SupabaseConfig.esJwt(auth.token)) {
                            callback.onError("No se pudo iniciar sesion con Google");
                            return;
                        }
                        sincronizarPerfil(auth, googleNombre(result), tiktokPendiente, callback);
                    }

                    @Override
                    public void onError(String error) {
                        callback.onError(error);
                    }
                });
    }

    public void iniciarSesion(String correo, String password, ApiCallback<AuthResult> callback) {
        JsonObject json = new JsonObject();
        json.addProperty("email", correo);
        json.addProperty("password", password);
        post(SupabaseConfig.AUTH_URL + "token?grant_type=password", authHeaders(), json.toString(),
                new ApiCallback<String>() {
                    @Override
                    public void onSuccess(String result) {
                        AuthResult auth = parsearAuth(result);
                        if (auth == null || !SupabaseConfig.esJwt(auth.token)) {
                            callback.onError("Credenciales incorrectas");
                            return;
                        }
                        if (auth.email.isEmpty()) auth.email = correo;
                        sincronizarPerfil(auth, correo.split("@")[0], tiktokPendiente, callback);
                    }

                    @Override
                    public void onError(String error) {
                        callback.onError("Correo o contrasena incorrectos");
                    }
                });
    }

    public void crearCuenta(String correo, String password, String nombre,
                            ApiCallback<AuthResult> callback) {
        JsonObject json = new JsonObject();
        json.addProperty("email", correo);
        json.addProperty("password", password);
        JsonObject data = new JsonObject();
        data.addProperty("nombre", nombre);
        data.addProperty("rol_activo", "COMPRADOR");
        json.add("data", data);
        post(SupabaseConfig.AUTH_URL + "signup", authHeaders(), json.toString(),
                new ApiCallback<String>() {
                    @Override
                    public void onSuccess(String result) {
                        AuthResult auth = parsearAuth(result);
                        if (auth == null || !SupabaseConfig.esJwt(auth.token)) {
                            callback.onError("Cuenta creada. Inicia sesion para continuar.");
                            return;
                        }
                        if (auth.email.isEmpty()) auth.email = correo;
                        sincronizarPerfil(auth, nombre, tiktokPendiente, callback);
                    }

                    @Override
                    public void onError(String error) {
                        callback.onError(error);
                    }
                });
    }

    /**
     * Busca el perfil por correo. Si existe carga sus datos reales (UUID, nombre,
     * TikTok, rol, QR y calificacion); si no existe lo crea con el UUID de Auth.
     */
    public void sincronizarPerfil(final AuthResult auth, String nombre, String tiktok,
                                  final ApiCallback<AuthResult> callback) {
        if (auth == null || auth.usuario == null) {
            callback.onError("No se obtuvo el usuario de Supabase Auth");
            return;
        }
        final String correo = auth.email.isEmpty() ? auth.usuario.correo : auth.email;
        auth.email = correo;
        if (correo.isEmpty()) {
            callback.onError("No se obtuvo el correo del usuario");
            return;
        }

        String url = SupabaseConfig.REST_URL + "usuarios?correo=eq." + encode(correo)
                + "&select=*";
        get(url, SupabaseConfig.headersConToken(auth.token, false, false),
                new ApiCallback<String>() {
                    @Override
                    public void onSuccess(String existente) {
                        String fila = primero(existente);
                        if (fila != null) {
                            Usuario real = Usuario.desdeJson(fila);
                            if (real != null && !real.id.isEmpty()) {
                                auth.usuario = real;
                                auth.email = real.correo.isEmpty() ? correo : real.correo;
                                callback.onSuccess(auth);
                                return;
                            }
                        }
                        crearPerfil(auth, nombre, tiktok, correo, callback);
                    }

                    @Override
                    public void onError(String error) {
                        callback.onError(error);
                    }
                });
    }

    private void crearPerfil(final AuthResult auth, String nombre, String tiktok,
                             String correo, final ApiCallback<AuthResult> callback) {
        JsonObject payload = new JsonObject();
        String idGenerado = auth.usuario.id;
        if (idGenerado == null || idGenerado.isEmpty()) idGenerado = UUID.randomUUID().toString();
        final String id = idGenerado;
        payload.addProperty("id", id);
        payload.addProperty("nombre", nombre == null || nombre.isEmpty()
                ? (correo.contains("@") ? correo.split("@")[0] : "Usuario") : nombre);
        payload.addProperty("correo", correo);
        payload.addProperty("tiktok_username", tiktok == null ? "" : tiktok);
        payload.addProperty("rol_activo", "COMPRADOR");
        payload.addProperty("estado", "ACTIVO");

        Headers h = SupabaseConfig.headersConToken(auth.token, false, true)
                .newBuilder().add("Content-Type", "application/json").build();
        post(SupabaseConfig.REST_URL + "usuarios", h, payload.toString(),
                new ApiCallback<String>() {
                    @Override
                    public void onSuccess(String result) {
                        String fila = primero(result);
                        Usuario creado = fila == null ? null : Usuario.desdeJson(fila);
                        if (creado != null && !creado.id.isEmpty()) {
                            auth.usuario = creado;
                        } else {
                            auth.usuario.id = id;
                            auth.usuario.nombre = payload.get("nombre").getAsString();
                            auth.usuario.correo = correo;
                        }
                        callback.onSuccess(auth);
                    }

                    @Override
                    public void onError(String error) {
                        callback.onError(error);
                    }
                });
    }

    /** PATCH de nombre / TikTok / rol. Devuelve la fila actualizada. */
    public void actualizarPerfil(String idUsuario, String nombre, String tiktok, String rol,
                                 ApiCallback<Usuario> callback) {
        JsonObject json = new JsonObject();
        if (nombre != null) json.addProperty("nombre", nombre);
        if (tiktok != null) json.addProperty("tiktok_username", tiktok);
        if (rol != null) json.addProperty("rol_activo", rol);
        patch(SupabaseConfig.REST_URL + "usuarios?id=eq." + encode(idUsuario),
                SupabaseConfig.headers(context, true), json.toString(), new ApiCallback<String>() {
                    @Override
                    public void onSuccess(String result) {
                        String fila = primero(result);
                        callback.onSuccess(fila == null ? null : Usuario.desdeJson(fila));
                    }

                    @Override
                    public void onError(String error) {
                        callback.onError(error);
                    }
                });
    }

    /** Guarda la ficha comercial obligatoria del vendedor en public.usuarios. */
    public void actualizarFichaComercial(String idUsuario, String nombreTienda,
                                         String telefonoWhatsapp, String ciudad,
                                         String ubicacionTienda, String puntosEntrega,
                                         ApiCallback<Usuario> callback) {
        JsonObject json = new JsonObject();
        json.addProperty("nombre_tienda", nombreTienda == null ? "" : nombreTienda.trim());
        json.addProperty("telefono_whatsapp", telefonoWhatsapp == null ? "" : telefonoWhatsapp.trim());
        json.addProperty("ciudad", ciudad == null ? "" : ciudad.trim());
        json.addProperty("ubicacion_tienda", ubicacionTienda == null ? "" : ubicacionTienda.trim());
        json.addProperty("puntos_entrega", puntosEntrega == null ? "" : puntosEntrega.trim());
        patch(SupabaseConfig.REST_URL + "usuarios?id=eq." + encode(idUsuario),
                SupabaseConfig.headers(context, true), json.toString(),
                new ApiCallback<String>() {
                    @Override
                    public void onSuccess(String result) {
                        String fila = primero(result);
                        callback.onSuccess(fila == null ? null : Usuario.desdeJson(fila));
                    }

                    @Override
                    public void onError(String error) {
                        callback.onError(error);
                    }
                });
    }

    public void vincularTikTok(String idUsuario, String username, ApiCallback<Usuario> callback) {
        actualizarPerfil(idUsuario, null, normalizarTikTok(username), null, callback);
    }

    /** Sube el QR bancario al bucket comprobantes y guarda la URL publica. */
    public void subirQrCobro(Uri uri, String idUsuario, ApiCallback<String> callback) {
        try {
            InputStream in = context.getContentResolver().openInputStream(uri);
            if (in == null) {
                callback.onError("No se pudo leer la imagen del QR");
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
            String nombre = "qr_" + idUsuario + "_" + System.currentTimeMillis() + ".jpg";
            String url = SupabaseConfig.STORAGE_URL + "object/comprobantes/" + nombre;
            postBytes(url, SupabaseConfig.storageHeaders(context, "image/jpeg"), bytes,
                    MediaType.parse("image/jpeg"), new ApiCallback<String>() {
                        @Override
                        public void onSuccess(String ignored) {
                            String publica = SupabaseConfig.SUPABASE_URL
                                    + "/storage/v1/object/public/comprobantes/" + nombre;
                            JsonObject json = new JsonObject();
                            json.addProperty("qr_cobro_url", publica);
                            patch(SupabaseConfig.REST_URL + "usuarios?id=eq." + encode(idUsuario),
                                    SupabaseConfig.headers(context, true), json.toString(),
                                    new ApiCallback<String>() {
                                        @Override
                                        public void onSuccess(String result) {
                                            callback.onSuccess(publica);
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
            callback.onError("Error al subir el QR: " + e.getMessage());
        }
    }

    /** Sube el avatar al bucket productos y guarda la URL en usuarios.foto_url. */
    public void subirFotoPerfil(Uri uri, String idUsuario, ApiCallback<String> callback) {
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
            String nombre = "avatar_" + idUsuario + "_" + System.currentTimeMillis() + ".jpg";
            String url = SupabaseConfig.STORAGE_URL + "object/productos/" + nombre;
            postBytes(url, SupabaseConfig.storageHeaders(context, "image/jpeg"), bytes,
                    MediaType.parse("image/jpeg"), new ApiCallback<String>() {
                        @Override
                        public void onSuccess(String ignored) {
                            String publica = SupabaseConfig.SUPABASE_URL
                                    + "/storage/v1/object/public/productos/" + nombre;
                            JsonObject json = new JsonObject();
                            json.addProperty("foto_url", publica);
                            patch(SupabaseConfig.REST_URL + "usuarios?id=eq." + encode(idUsuario),
                                    SupabaseConfig.headers(context, true), json.toString(),
                                    new ApiCallback<String>() {
                                        @Override
                                        public void onSuccess(String result) {
                                            callback.onSuccess(publica);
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
            callback.onError("Error al subir la foto: " + e.getMessage());
        }
    }

    /** Inserta una calificación y recalcula el promedio del vendedor. */
    public void calificarVendedor(String idVendedor, String idComprador, int puntaje,
                                  String comentario, ApiCallback<Boolean> callback) {
        JsonObject json = new JsonObject();
        json.addProperty("id_vendedor", idVendedor);
        json.addProperty("id_comprador", idComprador);
        json.addProperty("puntaje", puntaje);
        json.addProperty("comentario", comentario == null ? "" : comentario);
        post(SupabaseConfig.REST_URL + "calificaciones", SupabaseConfig.headers(context, true),
                json.toString(), new ApiCallback<String>() {
                    @Override
                    public void onSuccess(String result) {
                        get(SupabaseConfig.REST_URL + "calificaciones?id_vendedor=eq."
                                        + encode(idVendedor) + "&select=puntaje",
                                SupabaseConfig.headers(context), new ApiCallback<String>() {
                                    @Override
                                    public void onSuccess(String ratings) {
                                        double total = 0;
                                        JsonArray arr = arreglo(ratings);
                                        for (int i = 0; i < arr.size(); i++) {
                                            try {
                                                JsonObject o = arr.get(i).getAsJsonObject();
                                                if (o.has("puntaje") && !o.get("puntaje").isJsonNull()) {
                                                    total += o.get("puntaje").getAsDouble();
                                                }
                                            } catch (Exception ignored) {
                                            }
                                        }
                                        double promedio = arr.size() == 0 ? 0 : total / arr.size();
                                        JsonObject patch = new JsonObject();
                                        patch.addProperty("calificacion_promedio", promedio);
                                        patch(SupabaseConfig.REST_URL + "usuarios?id=eq."
                                                        + encode(idVendedor),
                                                SupabaseConfig.headers(context, true),
                                                patch.toString(), new ApiCallback<String>() {
                                                    @Override
                                                    public void onSuccess(String ignored) {
                                                        callback.onSuccess(true);
                                                    }

                                                    @Override
                                                    public void onError(String error) {
                                                        callback.onSuccess(true);
                                                    }
                                                });
                                    }

                                    @Override
                                    public void onError(String error) {
                                        callback.onSuccess(true);
                                    }
                                });
                    }

                    @Override
                    public void onError(String error) {
                        callback.onError(error);
                    }
                });
    }

    public void obtenerPerfil(String idUsuario, ApiCallback<Usuario> callback) {
        get(SupabaseConfig.REST_URL + "usuarios?id=eq." + encode(idUsuario) + "&select=*",
                SupabaseConfig.headers(context), new ApiCallback<String>() {
                    @Override
                    public void onSuccess(String result) {
                        String fila = primero(result);
                        callback.onSuccess(fila == null ? null : Usuario.desdeJson(fila));
                    }

                    @Override
                    public void onError(String error) {
                        callback.onError(error);
                    }
                });
    }

    public static String normalizarTikTok(String texto) {
        if (texto == null) return "";
        String s = texto.trim().replace("@", "");
        return s.replaceAll("[^A-Za-z0-9._]", "");
    }

    private AuthResult parsearAuth(String json) {
        try {
            JsonObject o = SupabaseConfig.gson().fromJson(json, JsonObject.class);
            AuthResult r = new AuthResult();
            if (o.has("access_token") && !o.get("access_token").isJsonNull()) {
                r.token = o.get("access_token").getAsString();
            }
            if (o.has("refresh_token") && !o.get("refresh_token").isJsonNull()) {
                r.refreshToken = o.get("refresh_token").getAsString();
            }
            if (o.has("email") && !o.get("email").isJsonNull()) r.email = o.get("email").getAsString();
            JsonObject user = null;
            if (o.has("user") && o.get("user").isJsonObject()) user = o.getAsJsonObject("user");
            if (user == null && o.has("id") && o.get("id").isJsonPrimitive()) user = o;
            if (user != null) {
                Usuario u = new Usuario();
                if (user.has("id") && !user.get("id").isJsonNull()) u.id = user.get("id").getAsString();
                if (user.has("email") && !user.get("email").isJsonNull()) {
                    u.correo = user.get("email").getAsString();
                    if (r.email.isEmpty()) r.email = u.correo;
                }
                if (user.has("user_metadata") && user.get("user_metadata").isJsonObject()) {
                    JsonObject meta = user.getAsJsonObject("user_metadata");
                    if (meta.has("nombre") && !meta.get("nombre").isJsonNull()) {
                        u.nombre = meta.get("nombre").getAsString();
                    }
                    if (meta.has("full_name") && !meta.get("full_name").isJsonNull()) {
                        u.nombre = meta.get("full_name").getAsString();
                    }
                }
                r.usuario = u;
            } else {
                r.usuario = new Usuario();
                r.usuario.correo = r.email;
            }
            return r;
        } catch (Exception e) {
            return null;
        }
    }

    private String googleNombre(String json) {
        try {
            JsonObject o = SupabaseConfig.gson().fromJson(json, JsonObject.class);
            if (o.has("user") && o.get("user").isJsonObject()) {
                JsonObject u = o.getAsJsonObject("user");
                if (u.has("user_metadata") && u.get("user_metadata").isJsonObject()) {
                    JsonObject m = u.getAsJsonObject("user_metadata");
                    if (m.has("name")) return m.get("name").getAsString();
                    if (m.has("full_name")) return m.get("full_name").getAsString();
                }
            }
        } catch (Exception ignored) {
        }
        return "";
    }

    private static String encode(String s) {
        try {
            return URLEncoder.encode(s == null ? "" : s, "UTF-8");
        } catch (Exception e) {
            return s == null ? "" : s;
        }
    }
}

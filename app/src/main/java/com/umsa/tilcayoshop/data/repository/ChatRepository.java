package com.umsa.tilcayoshop.data.repository;

import android.content.Context;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.umsa.tilcayoshop.core.config.SupabaseConfig;
import com.umsa.tilcayoshop.core.util.ApiCallback;
import com.umsa.tilcayoshop.core.util.FechaUtil;
import com.umsa.tilcayoshop.data.model.MensajeChat;

import java.util.ArrayList;
import java.util.List;

/** Chat nativo de la app: mensajes_sala (Live) y mensajes_pedido (post-venta). */
public class ChatRepository extends BaseRepository {

    public ChatRepository(Context context) {
        super(context);
    }

    public void listarSala(String idSala, ApiCallback<List<MensajeChat>> callback) {
        listar("mensajes_sala?id_sala=eq." + idSala + "&order=creado_en.asc", callback);
    }

    public void listarPedido(String idPedido, ApiCallback<List<MensajeChat>> callback) {
        listar("mensajes_pedido?id_pedido=eq." + idPedido + "&order=creado_en.asc", callback);
    }

    private void listar(String consulta, ApiCallback<List<MensajeChat>> callback) {
        get(SupabaseConfig.REST_URL + consulta + "&select=*&limit=80",
                SupabaseConfig.headers(context), new ApiCallback<String>() {
                    @Override
                    public void onSuccess(String result) {
                        List<MensajeChat> lista = new ArrayList<>();
                        JsonArray arr = arreglo(result);
                        for (int i = 0; i < arr.size(); i++) {
                            MensajeChat m = MensajeChat.desdeJson(arr.get(i).toString());
                            if (m != null) lista.add(m);
                        }
                        callback.onSuccess(lista);
                    }

                    @Override
                    public void onError(String error) {
                        callback.onError(error);
                    }
                });
    }

    public void enviarSala(String idSala, String idUsuario, String alias, String rol,
                           String mensaje, ApiCallback<MensajeChat> callback) {
        enviar("mensajes_sala", "id_sala", idSala, idUsuario, alias, rol, mensaje, callback);
    }

    public void enviarPedido(String idPedido, String idUsuario, String alias, String rol,
                             String mensaje, ApiCallback<MensajeChat> callback) {
        enviar("mensajes_pedido", "id_pedido", idPedido, idUsuario, alias, rol, mensaje, callback);
    }

    private void enviar(String tabla, String columnaId, String id, String idUsuario,
                        String alias, String rol, String mensaje,
                        ApiCallback<MensajeChat> callback) {
        String nombre = alias == null || alias.trim().isEmpty() ? "Usuario" : alias;
        String rolSeguro = rol == null || rol.trim().isEmpty() ? "COMPRADOR" : rol;
        JsonObject json = new JsonObject();
        json.addProperty(columnaId, id);
        json.addProperty("mensaje", mensaje);
        if ("mensajes_pedido".equals(tabla)) {
            json.addProperty("id_emisor", idUsuario);
            json.addProperty("nombre_emisor", nombre);
            json.addProperty("alias_emisor", nombre);
        } else {
            json.addProperty("id_usuario", idUsuario);
            json.addProperty("nombre_usuario", nombre);
            json.addProperty("alias", nombre);
            json.addProperty("rol_usuario", rolSeguro);
        }
        json.addProperty("creado_en", FechaUtil.ahoraIso());
        post(SupabaseConfig.REST_URL + tabla, SupabaseConfig.headers(context, true),
                json.toString(), new ApiCallback<String>() {
                    @Override
                    public void onSuccess(String result) {
                        String fila = primero(result);
                        callback.onSuccess(fila == null ? null : MensajeChat.desdeJson(fila));
                    }

                    @Override
                    public void onError(String error) {
                        callback.onError(error);
                    }
                });
    }
}

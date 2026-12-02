package com.umsa.tilcayoshop.data.repository;

import android.content.Context;

import com.google.gson.JsonArray;
import com.umsa.tilcayoshop.core.config.SupabaseConfig;
import com.umsa.tilcayoshop.core.util.ApiCallback;
import com.umsa.tilcayoshop.data.model.Articulo;
import com.umsa.tilcayoshop.data.model.MensajeAsistente;
import com.umsa.tilcayoshop.data.model.SalaTransmision;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Asistente Gato Tilcayo. No depende de APIs de IA externas: interpreta la
 * intencion del texto y consulta Supabase en tiempo real. preparado para
 * sustituir el motor de intenciones por un LLM en el futuro.
 */
public class AsistenteRepository extends BaseRepository {

    public static final String[] CHIPS = {
            "🔥 ¿Qué Lives hay ahora?",
            "🔒 Próximos a desbloquear",
            "👕 Ropa disponible",
            "🧸 Peluches y Regalos",
            "⚡ Electrodomésticos"
    };

    public AsistenteRepository(Context context) {
        super(context);
    }

    /** Consulta libre: filtra salas y articulos por intencion, categoria y presupuesto. */
    public void responder(String pregunta, ApiCallback<List<MensajeAsistente>> callback) {
        String texto = pregunta == null ? "" : pregunta.toLowerCase(Locale.ROOT);
        final List<MensajeAsistente> respuesta = new ArrayList<>();

        if (contiene(texto, "live", "vivo", "subasta", "transmision", "transmisión", "en vivo")) {
            consultarSalas(respuesta, callback);
            return;
        }
        if (contiene(texto, "desbloque", "proximo", "próximo", "bloqueado", "esperando")) {
            consultarArticulos(respuesta, "BLOQUEADO_LIVE", null, 0, "", callback,
                    "Estos articulos estan listos para desbloquear en vivo:");
            return;
        }

        String categoria = null;
        if (contiene(texto, "ropa", "camisa", "pantalon", "pantalón", "vestido", "polera")) {
            categoria = "ROPA";
        } else if (contiene(texto, "peluche", "regalo", "muñeco", "muneco")) {
            categoria = "PELUCHES";
        } else if (contiene(texto, "electro", "licuadora", "refrigerador", "cocina", "horno")) {
            categoria = "ELECTRODOMESTICOS";
        } else if (contiene(texto, "tecnolog", "celular", "laptop", "audifono", "audífono")) {
            categoria = "TECNOLOGIA";
        } else if (contiene(texto, "accesorio", "bolsa", "cartera", "cinturon", "cinturón")) {
            categoria = "ACCESORIOS";
        }

        double presupuesto = detectarPresupuesto(texto);
        String palabraClave = limpiarPalabraClave(texto, categoria, presupuesto);
        String encabezado = categoria == null
                ? "Encontre estos articulos para ti:"
                : "Esto es lo que tengo en " + nombreCategoria(categoria) + ":";
        if (presupuesto > 0) encabezado += " Hasta Bs " + (long) presupuesto + ".";
        consultarArticulos(respuesta, "DISPONIBLE", categoria, presupuesto, palabraClave,
                callback, encabezado);
    }

    private void consultarSalas(List<MensajeAsistente> respuesta,
                                ApiCallback<List<MensajeAsistente>> callback) {
        get(SupabaseConfig.REST_URL + "salas_transmision?estado=eq.EN_VIVO&select=*&order=creado_en.desc",
                SupabaseConfig.headers(context), new ApiCallback<String>() {
                    @Override
                    public void onSuccess(String result) {
                        JsonArray arr = arreglo(result);
                        if (arr.size() == 0) {
                            respuesta.add(MensajeAsistente.texto(
                                    "No hay lives activos ahora, pero pronto habra subastas. 🐾", false));
                        } else {
                            respuesta.add(MensajeAsistente.texto(
                                    "¡Hay " + arr.size() + " live" + (arr.size() == 1 ? "" : "s")
                                            + " en este momento!", false));
                            for (int i = 0; i < arr.size(); i++) {
                                SalaTransmision s = SupabaseConfig.gson()
                                        .fromJson(arr.get(i), SalaTransmision.class);
                                if (s != null) {
                                    respuesta.add(MensajeAsistente.tarjeta(
                                            s.titulo == null || s.titulo.isEmpty()
                                                    ? "Live de @" + s.tiktokUsername : s.titulo,
                                            "@" + s.tiktokUsername + " · EN VIVO",
                                            "LIVE", s.id));
                                }
                            }
                        }
                        callback.onSuccess(respuesta);
                    }

                    @Override
                    public void onError(String error) {
                        callback.onError(error);
                    }
                });
    }

    private void consultarArticulos(List<MensajeAsistente> respuesta, String estado,
                                    String categoria, double presupuesto, String palabra,
                                    ApiCallback<List<MensajeAsistente>> callback,
                                    String encabezado) {
        StringBuilder url = new StringBuilder(SupabaseConfig.REST_URL)
                .append("articulos?estado_vitrina=eq.").append(estado).append("&select=*");
        if (categoria != null) url.append("&categoria=eq.").append(categoria);
        url.append("&order=creado_en.desc&limit=40");
        get(url.toString(), SupabaseConfig.headers(context), new ApiCallback<String>() {
            @Override
            public void onSuccess(String result) {
                JsonArray arr = arreglo(result);
                int contador = 0;
                for (int i = 0; i < arr.size(); i++) {
                    Articulo a = SupabaseConfig.gson().fromJson(arr.get(i), Articulo.class);
                    if (a == null) continue;
                    if (presupuesto > 0 && a.precioBase > presupuesto) continue;
                    if (!palabra.isEmpty()) {
                        String buscable = (a.titulo + " " + a.descripcion).toLowerCase(Locale.ROOT);
                        if (!buscable.contains(palabra)) continue;
                    }
                    respuesta.add(MensajeAsistente.tarjeta(a.titulo,
                            nombreCategoria(a.categoria) + " · Bs " + (long) a.precioBase
                                    + ("BLOQUEADO_LIVE".equals(a.estadoVitrina)
                                    ? " · Solo Live" : " · Disponible"),
                            "CATALOGO", a.id));
                    contador++;
                    if (contador >= 8) break;
                }
                respuesta.add(0, MensajeAsistente.texto(contador == 0
                        ? "No encontre articulos con esos filtros. Prueba con otra categoria. 🐾"
                        : encabezado, false));
                callback.onSuccess(respuesta);
            }

            @Override
            public void onError(String error) {
                callback.onError(error);
            }
        });
    }

    private static boolean contiene(String texto, String... claves) {
        for (String c : claves) if (texto.contains(c)) return true;
        return false;
    }

    private static double detectarPresupuesto(String texto) {
        Matcher m = Pattern.compile("(?:bs|bolivianos|por|hasta|menos de)?\\s*(\\d+(?:\\.\\d+)?)")
                .matcher(texto);
        double mejor = 0;
        while (m.find()) {
            try {
                double v = Double.parseDouble(m.group(1));
                if (v >= 5 && v < 1000000 && (mejor == 0 || v > mejor)) mejor = v;
            } catch (NumberFormatException ignored) {
            }
        }
        return mejor;
    }

    private static String limpiarPalabraClave(String texto, String categoria, double presupuesto) {
        String s = texto.replaceAll("[^a-záéíóúñü0-9\\s]", " ");
        s = s.replaceAll("\\b(los|las|un|una|de|del|la|el|que|hay|como|por|hasta|menos|mas|más|"
                + "bs|bolivianos|articulo|articulos|producto|productos|quiero|busco|muestra|ver|"
                + "ropa|peluches|regalos|electrodomesticos|tecnologia|accesorios|disponible|"
                + "vivo|live|subasta|desbloque|proximos)\\b", " ");
        s = s.replaceAll("\\s+\\d+(\\.\\d+)?\\s*", " ");
        s = s.replaceAll("\\s+", " ").trim();
        if (s.length() < 3) return "";
        String[] partes = s.split(" ");
        return partes[0].length() > 3 ? partes[0] : s;
    }

    public static String nombreCategoria(String categoria) {
        if (categoria == null) return "Otros";
        switch (categoria.toUpperCase(Locale.ROOT)) {
            case "ROPA": return "Ropa";
            case "CELULARES": return "Celulares";
            case "ELECTRONICA": return "Electrónica";
            case "ELECTRODOMESTICOS": return "Electrodomésticos";
            case "COLLARES_JOYERIA": return "Collares y Joyería";
            case "ACCESORIOS": return "Accesorios";
            case "PELUCHES": return "Peluches";
            case "TECNOLOGIA": return "Tecnología";
            case "OTROS": return "Otros";
            default: return categoria;
        }
    }
}

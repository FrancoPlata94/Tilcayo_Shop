package com.umsa.tilcayoshop.data.model;

/** Mensaje o respuesta del asistente virtual Gato Tilcayo. */
public class MensajeAsistente {

    public static final int TIPO_TEXTO = 0;
    public static final int TIPO_TARJETA = 1;

    public int tipo = TIPO_TEXTO;
    public String texto = "";
    public boolean esUsuario = false;
    public String titulo = "";
    public String subtitulo = "";
    public String accion = "";      // "LIVE" o "CATALOGO"
    public String idReferencia = "";

    public static MensajeAsistente texto(String contenido, boolean usuario) {
        MensajeAsistente m = new MensajeAsistente();
        m.tipo = TIPO_TEXTO;
        m.texto = contenido;
        m.esUsuario = usuario;
        return m;
    }

    public static MensajeAsistente tarjeta(String titulo, String subtitulo,
                                           String accion, String id) {
        MensajeAsistente m = new MensajeAsistente();
        m.tipo = TIPO_TARJETA;
        m.titulo = titulo;
        m.subtitulo = subtitulo;
        m.accion = accion;
        m.idReferencia = id;
        return m;
    }
}

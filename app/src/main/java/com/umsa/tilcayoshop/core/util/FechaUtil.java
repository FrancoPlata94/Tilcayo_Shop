package com.umsa.tilcayoshop.core.util;

import android.text.format.DateFormat;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Utilidades de fecha para los timestamps TIMESTAMPTZ de PostgreSQL. */
public final class FechaUtil {

    private static final String[] FORMATOS = {
            "yyyy-MM-dd'T'HH:mm:ss.SSSSSSXXX",
            "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd HH:mm:ss"
    };

    private FechaUtil() {
    }

    public static long aMilis(String valor) {
        if (valor == null || valor.isEmpty()) return 0L;
        for (String formato : FORMATOS) {
            try {
                SimpleDateFormat sdf = new SimpleDateFormat(formato, Locale.US);
                sdf.setLenient(true);
                Date d = sdf.parse(valor);
                if (d != null) return d.getTime();
            } catch (ParseException ignored) {
            }
        }
        try {
            return Long.parseLong(valor);
        } catch (NumberFormatException ignored) {
            return 0L;
        }
    }

    public static String aTextoHora(String valor) {
        long milis = aMilis(valor);
        if (milis <= 0) return "--:--";
        return DateFormat.format("HH:mm", new Date(milis)).toString();
    }

    public static String aTextoFechaHora(String valor) {
        long milis = aMilis(valor);
        if (milis <= 0) return "-";
        return DateFormat.format("dd/MM HH:mm", new Date(milis)).toString();
    }

    /** Devuelve mm:ss o hh:mm:ss para una diferencia en milisegundos. */
    public static String contador(long milis) {
        if (milis < 0) milis = 0;
        long totalSeg = milis / 1000;
        long horas = totalSeg / 3600;
        long minutos = (totalSeg % 3600) / 60;
        long segundos = totalSeg % 60;
        if (horas > 0) {
            return String.format(Locale.US, "%02d:%02d:%02d", horas, minutos, segundos);
        }
        return String.format(Locale.US, "%02d:%02d", minutos, segundos);
    }

    public static String ahoraIso() {
        return new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.US).format(new Date());
    }

    public static String isoDeAhoraMasMilis(long milis) {
        return new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.US)
                .format(new Date(System.currentTimeMillis() + milis));
    }
}

package com.axel.alexia;

import java.net.URLEncoder;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Arma los enlaces para llegar a un lugar con Waze o con Google Maps. */
final class Mapas {
    static final String MAPS = "com.google.android.apps.maps";
    private static final String GOOGLE = "https://www.google.com/maps/dir/?api=1&destination=";

    /** punto: {latitud, longitud} o null si no se encontro; entonces Waze solo puede buscar el nombre. */
    static String enlace(boolean google, String lugar, double[] punto) {
        String p = punto == null ? null : String.format(java.util.Locale.US, "%.6f,%.6f", punto[0], punto[1]);
        if (google) return GOOGLE + cod(lugar.isEmpty() && p != null ? p : lugar) + "&travelmode=driving&dir_action=navigate";
        if (Comandos.limpiar(lugar).matches("((a )?mi )?casa")) return "https://waze.com/ul?favorite=home&navigate=yes";
        if (Comandos.limpiar(lugar).matches("((a )?mi )?(trabajo|oficina|chamba)")) return "https://waze.com/ul?favorite=work&navigate=yes";
        return "https://waze.com/ul?" + (p == null ? "q=" + cod(lugar) : "ll=" + p) + "&navigate=yes";
    }

    /** Un enlace de Waze recibido de otra app, pasado a Google Maps si es la preferida. */
    static String preferido(String waze, boolean google) {
        if (!google) return waze;
        Matcher m = Pattern.compile("[?&](?:ll|q)=([^&#]+)").matcher(waze);
        return m.find() ? GOOGLE + m.group(1).replace(",", "%2C") + "&travelmode=driving&dir_action=navigate" : waze;
    }

    static boolean esGoogle(String enlace) { return enlace.startsWith(GOOGLE); }
    /** En Android este es el que empieza a navegar solo. */
    static String paraAbrir(String enlace) { return esGoogle(enlace) ? "google.navigation:q=" + enlace.substring(GOOGLE.length()).replaceAll("&.*", "") : enlace; }

    private static String cod(String s) { try { return URLEncoder.encode(s, "UTF-8").replace("+", "%20"); } catch (java.io.UnsupportedEncodingException e) { return ""; } }
    private Mapas() { }
}

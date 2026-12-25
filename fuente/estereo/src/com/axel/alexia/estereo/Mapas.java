package com.axel.alexia.estereo;

/** Convierte lo que manda el telefono en algo que Waze o Google Maps abren ya navegando. Solo acepta esas dos. */
final class Mapas {
    static final String WAZE = "com.waze", MAPS = "com.google.android.apps.maps", SPOTIFY = "com.spotify.music";
    private static final String GOOGLE = "https://www.google.com/maps/dir/?api=1&destination=";

    static String enlace(String lugar, boolean google) {
        String q;
        try { q = java.net.URLEncoder.encode(lugar, "UTF-8").replace("+", "%20"); } catch (java.io.UnsupportedEncodingException e) { q = ""; }
        return google ? GOOGLE + q : "https://waze.com/ul?q=" + q + "&navigate=yes";
    }

    /** {paquete, enlace} o null si no es de fiar. */
    static String[] leer(String d) {
        if (d.matches("https://(www\\.|ul\\.)?waze\\.com/.*")) return new String[]{WAZE, d};
        if (d.startsWith(GOOGLE)) {
            String q = d.substring(GOOGLE.length()).replaceAll("&.*", "");
            return q.matches("[A-Za-z0-9%._*+,-]{1,900}") ? new String[]{MAPS, "google.navigation:q=" + q} : null;
        }
        return null;
    }

    /** El mismo destino en la otra app, por si la primera no esta instalada. */
    static String[] otra(String[] a) {
        if (a[0].equals(MAPS)) {
            String q = a[1].substring(a[1].indexOf("q=") + 2);
            boolean punto = q.matches("-?\\d+\\.\\d+(%2C|,)-?\\d+\\.\\d+");
            return new String[]{WAZE, "https://waze.com/ul?" + (punto ? "ll=" : "q=") + q.replace("+", "%20") + "&navigate=yes"};
        }
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("[?&](?:ll|q)=([^&#]+)").matcher(a[1]);
        return m.find() ? new String[]{MAPS, "google.navigation:q=" + m.group(1)} : null;
    }
    private Mapas() { }
}

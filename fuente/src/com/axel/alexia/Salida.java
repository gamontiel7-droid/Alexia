package com.axel.alexia;

/** Decide por donde sale el sonido en el auto: por la salida del telefono (Bluetooth o cable) o por WiFi en el estereo. */
final class Salida {
    static final int AUTO = 0, ESTEREO = 1, TELEFONO = 2;
    boolean porWifi, huboPropia;
    /** En esta vuelta regreso la salida del telefono: la musica se pasa otra vez para aca. */
    boolean regreso;
    private long sin = 0, con = 0;
    private final long[] caidas = new long[3];
    /**
     * app: el estereo esta conectado por WiFi y ya sabe sonar. propia: hay Bluetooth o cable. Regresa verdadero si acaba de cambiar a WiFi.
     * El telefono siempre va primero: en cuanto el Bluetooth regresa y se sostiene, se deja el WiFi. Si se ha caido tres veces en cinco minutos, se le pide mas tiempo firme para que el sonido no brinque.
     */
    boolean vuelta(int gusto, boolean app, boolean propia, long ahora) {
        boolean antes = porWifi;
        regreso = false;
        if (!app) { porWifi = false; huboPropia = false; sin = con = 0; return false; }
        if (gusto == ESTEREO) porWifi = true;
        else if (gusto == TELEFONO) { regreso = porWifi && propia; porWifi = false; sin = con = 0; }
        else if (!porWifi) {
            if (propia) { huboPropia = true; sin = 0; }
            else if (sin == 0) sin = Math.max(1, ahora);
            else if (ahora - sin >= (huboPropia ? 4000 : 15000)) { // al subirse al auto se le da tiempo al Bluetooth
                porWifi = true; con = 0;
                if (huboPropia) { caidas[0] = caidas[1]; caidas[1] = caidas[2]; caidas[2] = Math.max(1, ahora); }
            }
        }
        else if (!propia) con = 0;
        else if (con == 0) con = Math.max(1, ahora);
        else if (ahora - con >= (caidas[0] > 0 && ahora - caidas[0] < 300000 ? 30000 : 3000)) { porWifi = false; regreso = huboPropia = true; sin = con = 0; }
        return porWifi && !antes;
    }
    /** "No se oye el estereo" o "pasa el sonido al estereo": 1. "Regresa el sonido al Bluetooth": 0. No es eso: -1. */
    static int pide(String dicho) {
        String t = Comandos.limpiar(dicho);
        if (t.matches("(?:oye |es que |ya )?no (?:se (?:oye|escucha)|suena|hay|tengo|tiene)(?: nada| ningun)?(?: de)?(?: el| la| tu)? ?(?:audio|sonido|musica|estereo|cancion|spotify)?(?: (?:en|del|por) (?:el |la )?(?:estereo|auto|coche|carro|bocinas?))?")
            && t.matches(".*\\b(audio|sonido|musica|estereo|suena|oye|escucha|cancion)\\b.*") && !t.equals("no suena mal")) return ESTEREO;
        if (t.matches("(?:pasa|pasame|manda|cambia|pon)(?:lo|la)?(?: (?:el|la))? (?:sonido|audio)(?: de la musica)? (?:al|en el|por el) (?:estereo|auto|coche|carro|wifi)")) return ESTEREO;
        if (t.matches("(?:pasa|pasame|manda|cambia|regresa|pon)(?:lo|la)?(?: (?:el|la))? (?:sonido|audio)(?: de la musica)? (?:al|en el|por el|en|a) ?(?:telefono|bluetooth|automatico)")) return AUTO;
        return -1;
    }
    /** Tipos de salida de Android por los que se oye musica fuera del telefono. El 7 es el Bluetooth de puras llamadas: por ahi no sale musica. */
    static boolean esPropia(int tipo) { return tipo == 3 || tipo == 4 || tipo == 5 || tipo == 8 || tipo == 11 || tipo == 12 || tipo == 19 || tipo == 22 || tipo == 23 || tipo == 26 || tipo == 27 || tipo == 30; }
    /** Los mismos colores que en el estereo: verde todo, amarillo sin internet, morado sin el estereo, rojo nada. */
    // Azul: conectado al estéreo y todo ok. Verde: con internet y en línea (sin estéreo). Rojo: sin internet (algo falla).
    static int foco(boolean enlace, boolean internet) { return !internet ? 0xFFFF3B3B : enlace ? 0xFF2D7FF9 : 0xFF2ED573; }
    static String dice(boolean enlace, boolean internet) { return !internet ? "sin internet" : enlace ? "conectado al estéreo" : "con internet, en línea"; }
    /** Enlace que se copia de Spotify a la forma que entiende su app; vacio si no es una lista, un disco o un artista. */
    static String uri(String liga) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(?:open\\.spotify\\.com/(?:intl-[a-z]{2,5}/)?|spotify:)(playlist|album|artist)[/:]([A-Za-z0-9]{22})").matcher(liga == null ? "" : liga);
        return m.find() ? "spotify:" + m.group(1) + ":" + m.group(2) : "";
    }
    /** El aparato de Spotify que es el estereo: por nombre, por el que ya se conocia, o el unico que aparecio al abrirlo. */
    static String cual(java.util.Map<String, String> antes, java.util.Map<String, String> ahora, String[] nombres, String conocido, String mio) {
        for (String n : nombres) { String y = Comandos.limpiar(n); if (y.length() > 2) for (java.util.Map.Entry<String, String> x : ahora.entrySet()) if (Comandos.limpiar(x.getValue()).equals(y)) return x.getKey(); }
        if (!conocido.isEmpty() && ahora.containsKey(conocido)) return conocido;
        if (antes == null) return null;
        String r = null;
        for (String x : ahora.keySet()) if (!antes.containsKey(x) && !x.equals(mio)) { if (r != null) return null; r = x; }
        return r;
    }
    /** Un pedazo del audio, para no mandar todo de golpe. */
    static final int PEDAZO = 240000;
    static int pedazos(int largo) { return Math.max(1, (largo + PEDAZO - 1) / PEDAZO); }
    static byte[] pedazo(byte[] b, int k) { int a = k * PEDAZO; return k < 0 || a >= b.length ? new byte[0] : java.util.Arrays.copyOfRange(b, a, Math.min(b.length, a + PEDAZO)); }
}

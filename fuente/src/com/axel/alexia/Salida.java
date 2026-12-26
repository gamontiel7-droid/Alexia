package com.axel.alexia;

/** Decide por donde sale el sonido en el auto: por la salida del telefono (Bluetooth o cable) o por WiFi en el estereo. */
final class Salida {
    static final int AUTO = 0, ESTEREO = 1, TELEFONO = 2;
    boolean porWifi, huboPropia;
    private long sin = 0;
    /**
     * app: el estereo esta conectado por WiFi y ya sabe sonar. propia: hay Bluetooth o cable. Regresa verdadero si acaba de cambiar a WiFi.
     * Ya en WiFi se queda ahi hasta que se vaya el estereo: si el Bluetooth va y viene, el sonido no brinca de un lado a otro.
     */
    boolean vuelta(int gusto, boolean app, boolean propia, long ahora) {
        boolean antes = porWifi;
        if (!app) { porWifi = false; huboPropia = false; sin = 0; return false; }
        if (gusto == ESTEREO) porWifi = true;
        else if (gusto == TELEFONO) { porWifi = false; sin = 0; }
        else if (!porWifi) {
            if (propia) { huboPropia = true; sin = 0; }
            else if (sin == 0) sin = Math.max(1, ahora);
            else if (ahora - sin >= (huboPropia ? 4000 : 15000)) porWifi = true; // al subirse al auto se le da tiempo al Bluetooth
        }
        return porWifi && !antes;
    }
    /** Tipos de salida de Android que se oyen fuera del telefono. */
    static boolean esPropia(int tipo) { return tipo == 3 || tipo == 4 || tipo == 5 || tipo == 7 || tipo == 8 || tipo == 11 || tipo == 12 || tipo == 19 || tipo == 22 || tipo == 23 || tipo == 26 || tipo == 27 || tipo == 30; }
    /** Un pedazo del audio, para no mandar todo de golpe. */
    static final int PEDAZO = 240000;
    static int pedazos(int largo) { return Math.max(1, (largo + PEDAZO - 1) / PEDAZO); }
    static byte[] pedazo(byte[] b, int k) { int a = k * PEDAZO; return k < 0 || a >= b.length ? new byte[0] : java.util.Arrays.copyOfRange(b, a, Math.min(b.length, a + PEDAZO)); }
}

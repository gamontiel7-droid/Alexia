package com.axel.alexia.estereo;

import java.net.HttpURLConnection;
import java.net.URL;

/** Mide si de verdad hay internet y que tan rapido contesta. Solo mientras se ve el menu, cada 20 segundos y sin gastar datos. */
final class Senal {
    static final int NO_SE = 0, SIN = 1, LENTA = 2, BUENA = 3;
    static volatile int estado = NO_SE;
    private static volatile boolean midiendo;
    private static volatile long otra = 0;

    static int color(int e) { return e == BUENA ? 0xFF2ED573 : e == LENTA ? 0xFFFFB703 : e == SIN ? 0xFFFF4D4D : 0xFF7C8AA5; }
    static String nombre(int e) { return e == BUENA ? "Con internet" : e == LENTA ? "Internet lento" : e == SIN ? "Sin internet" : "Revisando internet"; }
    // El foco: verde todo bien, amarillo sin internet pero conectados entre ellos, morado internet pero sin el telefono, rojo nada.
    static final int VERDE = 0xFF2ED573, AMARILLO = 0xFFFFD21F, MORADO = 0xFFA24BFF, ROJO = 0xFFFF3B3B, GRIS = 0xFF7C8AA5;
    static int foco(boolean enlace, int red) { return red == NO_SE ? enlace ? VERDE : GRIS : red == SIN ? enlace ? AMARILLO : ROJO : enlace ? VERDE : MORADO; }
    static String dice(boolean enlace, int red) { int c = foco(enlace, red); return c == VERDE ? "Todo conectado" : c == AMARILLO ? "Sin internet, conectado con tu teléfono" : c == MORADO ? "Con internet, buscando tu teléfono" : c == ROJO ? "Sin conexión, sigo buscando" : "Revisando"; }
    static int calificar(int codigo, long ms) { return codigo != 204 ? SIN : ms > 1200 ? LENTA : BUENA; }

    static void medir(final boolean conectado, long ahora) {
        if (!conectado) { estado = SIN; otra = 0; return; }
        if (midiendo || ahora < otra) return;
        midiendo = true;
        otra = ahora + 10000;
        new Thread(new Runnable() { @Override public void run() {
            HttpURLConnection c = null;
            try {
                long t = System.nanoTime();
                c = (HttpURLConnection) new URL("http://connectivitycheck.gstatic.com/generate_204").openConnection();
                c.setConnectTimeout(5000); c.setReadTimeout(5000); c.setUseCaches(false); c.setInstanceFollowRedirects(false);
                int k = c.getResponseCode();
                estado = calificar(k, (System.nanoTime() - t) / 1000000);
            } catch (Exception e) { estado = SIN; }
            finally { if (c != null) c.disconnect(); midiendo = false; }
        } }, "senal").start();
    }
    private Senal() { }
}

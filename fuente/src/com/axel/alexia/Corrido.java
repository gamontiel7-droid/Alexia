package com.axel.alexia;

/** Lo que se dice pegado al nombre: "Alexa pon Querida", sin esperar el tono. Se va guardando desde que oye su nombre, en memoria y solo mientras se entiende. */
final class Corrido {
    static final int HZ = 16000, TOPE = 10 * HZ;
    private static final double SILENCIO = 1.25, TONO = .24;
    private final short[] b = new short[TOPE];
    private int n = 0, ciegos, voz = 0, callado = 0, previo;
    private final double piso;
    volatile int turno = -1;
    volatile boolean habla, fin, soltado;
    private volatile boolean alto;
    private double fondo;

    /** piso: que tan fuerte se oia el lugar antes del nombre. antes: el ultimo pedacito, donde pudo empezar la frase. */
    Corrido(double piso, short[]... antes) {
        this.piso = piso; fondo = piso;
        for (short[] x : antes) if (x != null) { System.arraycopy(x, 0, b, n, x.length); n += x.length; }
        previo = n;
        ciegos = (int) (TONO * HZ); // mientras suena el tono no se juzga, pero si se guarda
    }
    static double fuerza(short[] x) { double s = 0; for (short v : x) s += (double) v * v; return Math.sqrt(s / Math.max(1, x.length)); }
    private double limite() { return Math.max(260, Math.min(fondo * 2.2, 3200)); }

    /** Llega otro pedacito del microfono. Falso: ya no hace falta mas. */
    synchronized boolean mete(short[] x) {
        if (fin) return false;
        int k = Math.min(x.length, TOPE - n);
        System.arraycopy(x, 0, b, n, k);
        n += k;
        double f = fuerza(x);
        if (ciegos > 0) ciegos -= x.length;
        else if (f > limite()) { voz += x.length; callado = 0; if (voz >= HZ * .16) habla = true; }
        else { callado += x.length; if (!habla) { if (callado > HZ * .3) voz = 0; fondo = Math.max(60, fondo * .8 + f * .2); } }
        if (n >= TOPE || alto || habla && callado >= SILENCIO * HZ) fin = true;
        notifyAll();
        return !fin;
    }
    /** Ya no se necesita. */
    synchronized void parar() { alto = true; fin = true; notifyAll(); }
    synchronized int ms() { return (n - previo) * 1000 / HZ; }
    /** Lo que haya despues de esa parte, en bytes para el reconocedor; espera si va al corriente. null: se acabo. */
    synchronized byte[] desde(int k) throws InterruptedException {
        while (k >= n && !fin) wait(500);
        if (k >= n) return null;
        int m = Math.min(n - k, 3200);
        byte[] r = new byte[m * 2];
        for (int i = 0; i < m; i++) { r[i * 2] = (byte) b[k + i]; r[i * 2 + 1] = (byte) (b[k + i] >> 8); }
        return r;
    }
    synchronized short[] todo() { return java.util.Arrays.copyOf(b, n); }
}

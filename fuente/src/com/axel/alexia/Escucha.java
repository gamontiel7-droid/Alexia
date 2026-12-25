package com.axel.alexia;

/** Junta el sonido de una palabra: empieza cuando sube la voz y termina con un silencio corto. Bloques de 320 (20 ms). */
public final class Escucha {
    private static final int ANTES = 15;
    private final int TOPE, SILENCIO;
    public Escucha() { this(130, 18); }
    /** Para una frase: aguanta mas tiempo y pausas entre palabras. */
    public static Escucha frase() { return new Escucha(225, 32); }
    private Escucha(int tope, int silencio) { TOPE = tope; SILENCIO = silencio; }
    private final java.util.ArrayDeque<short[]> cola = new java.util.ArrayDeque<short[]>();
    private float fondo = -1;
    private int fuertes = 0, callados = 0, vistos = 0;
    private boolean hablando;

    /** Devuelve el pedazo con la palabra al terminar, o null si todavia no. */
    public short[] oir(short[] b) {
        long s = 0;
        for (short v : b) s += Math.abs(v);
        float e = s / (float) b.length;
        cola.add(b.clone());
        vistos++;
        if (!hablando) {
            boolean alto = fondo >= 0 && vistos > 15 && e > Math.max(fondo * 3f, 150);
            if (!alto) fondo = fondo < 0 ? e : fondo + (e - fondo) * (e < fondo ? 0.3f : 0.05f);
            fuertes = alto ? fuertes + 1 : 0;
            while (cola.size() > ANTES + fuertes) cola.poll();
            if (fuertes >= 3) { hablando = true; callados = 0; }
            return null;
        }
        callados = e < Math.max(fondo * 2f, 110) ? callados + 1 : 0;
        if (callados < SILENCIO && cola.size() < TOPE) return null;
        short[] r = new short[cola.size() * 320];
        int o = 0;
        for (short[] x : cola) { System.arraycopy(x, 0, r, o, 320); o += 320; }
        boolean largo = cola.size() >= TOPE;
        cola.clear();
        hablando = false;
        fuertes = 0;
        if (largo) fondo = -1;
        vistos = 0;
        return r;
    }
}

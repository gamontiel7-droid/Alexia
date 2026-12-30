package com.axel.alexia;

/** Corta lo que se oye en frases: empieza cuando alguien habla y termina con una pausa. Se acostumbra al ruido del lugar. */
final class Tramos {
    static final int HZ = 16000, PASO = 320; // 20 milisegundos
    private final short[] junta = new short[HZ * 14];
    private int n = 0, callado = 0, voz = 0;
    private double piso = 150, menor = 1e9;
    private int van = 0;
    private boolean habla;
    volatile int nivel = 0;

    static double fuerza(short[] b) { double s = 0; for (short x : b) s += (double) x * x; return Math.sqrt(s / b.length); }
    void vaciar() { n = 0; callado = 0; voz = 0; habla = false; }
    boolean hablando() { return habla; }
    /** Una frase completa, o null. */
    short[] oir(short[] b) {
        double f = fuerza(b);
        nivel = (int) Math.min(100, f / 60);
        // El primer tercio de segundo sirve para conocer el ruido del lugar.
        if (van < 16) { van++; menor = Math.min(menor, f); piso = Math.max(60, menor); if (van < 16) return null; }
        boolean si = f > Math.max(260, piso * 2.6);
        if (!si) piso = piso * .97 + f * .03; else piso = Math.min(piso * 1.0006, 3000);
        if (!habla && n + b.length > HZ * 3 / 10) { System.arraycopy(junta, b.length, junta, 0, n - b.length); n -= b.length; } // guarda el arranque
        System.arraycopy(b, 0, junta, n, b.length); n += b.length;
        if (si) { voz++; callado = 0; } else { callado++; if (!habla && callado > 5) voz = 0; }
        if (!habla && voz >= 4) habla = true;
        if (!habla) return null;
        if (callado < 30 && n + b.length <= junta.length) return null; // ~0.6s de pausa: corta pronto para que conteste casi enseguida
        short[] r = voz >= 15 ? java.util.Arrays.copyOf(junta, n) : null; // menos de 0.3 segundos es un ruido
        vaciar();
        return r;
    }
    static byte[] wav(short[] s) {
        java.nio.ByteBuffer b = java.nio.ByteBuffer.allocate(44 + s.length * 2).order(java.nio.ByteOrder.LITTLE_ENDIAN);
        b.put(new byte[]{'R', 'I', 'F', 'F'}).putInt(36 + s.length * 2).put(new byte[]{'W', 'A', 'V', 'E', 'f', 'm', 't', ' '}).putInt(16).putShort((short) 1).putShort((short) 1).putInt(HZ).putInt(HZ * 2).putShort((short) 2).putShort((short) 16).put(new byte[]{'d', 'a', 't', 'a'}).putInt(s.length * 2);
        for (short x : s) b.putShort(x);
        return b.array();
    }
}

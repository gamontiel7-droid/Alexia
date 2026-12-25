package com.axel.alexia;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.List;

/** La frase de emergencia, dicha sola. Tienen que oirse la mitad y luego el final, a tiempo, para que cuente. */
public final class Frase {
    /** Poco, normal y muy sensible. */
    static final float[] LIMITES = {.9985f, .995f, .98f};
    interface Banco { java.io.InputStream abrir() throws IOException; }
    final float[] mitad, fin;
    final int bloques; // lo que dura, en pedazos de 80 ms
    private int desdeMitad = 9999;

    Frase(float[] m, float[] f, int b) { mitad = m; fin = f; bloques = b; }

    static Frase aprender(Banco b, Oido o, List<short[]> l) throws IOException {
        long n = 0;
        for (short[] x : l) n += x.length;
        return new Frase(Nombre.aprender(b.abrir(), o, l, .5f), Nombre.aprender(b.abrir(), o, l, 1f), (int) (n / l.size() / Oido.BLOQUE));
    }
    void reiniciar() { desdeMitad = 9999; }
    /** Despues de que Oido ya saco los rasgos de este pedazo. */
    boolean oye(Oido o, float limite) {
        if (o.propio(mitad) >= limite * .97f) desdeMitad = 0; else desdeMitad++;
        // Del centro al final va media frase; se acepta dicha mas rapido o mas lento.
        if (desdeMitad < Math.max(2, bloques / 6) || desdeMitad > bloques + 4 || o.propio(fin) < limite) return false;
        desdeMitad = 9999;
        return true;
    }
    /** Cuantas de las grabaciones reconoce. */
    int prueba(Oido o, List<short[]> l, float limite) {
        int bien = 0;
        java.util.Random r = new java.util.Random(5);
        short[] b = new short[Oido.BLOQUE];
        for (short[] p : l) {
            o.reiniciar(); reiniciar();
            boolean si = false;
            for (int i = 0; (i + 1) * Oido.BLOQUE <= 24000 + p.length; i++) {
                for (int j = 0; j < b.length; j++) { int k = i * Oido.BLOQUE + j - 18000; b[j] = (short) Math.max(-32768, Math.min(32767, (k >= 0 && k < p.length ? p[k] : 0) + r.nextGaussian() * 3)); }
                o.mirar(b);
                si |= oye(o, limite);
            }
            if (si) bien++;
        }
        reiniciar();
        return bien;
    }
    void guardar(DataOutputStream d) throws IOException { d.writeInt(bloques); for (float x : mitad) d.writeFloat(x); for (float x : fin) d.writeFloat(x); }
    static Frase leer(DataInputStream d) throws IOException { int b = d.readInt(); float[] m = new float[1537], f = new float[1537]; for (int i = 0; i < m.length; i++) m[i] = d.readFloat(); for (int i = 0; i < f.length; i++) f[i] = d.readFloat(); return new Frase(m, f, b); }
}

package com.axel.alexia;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Aprende un nombre nuevo con la voz del usuario, dentro del telefono y sin internet.
 * Compara 5 grabaciones con un banco de sonidos que no son el nombre. No guarda el audio.
 */
public final class Nombre {
    private static final int N = 1536;

    /** Deja solo la palabra. null si no parece una palabra corta. */
    public static short[] recortar(short[] x) { return recortar(x, 4000, 30000); }
    /** Una frase: entre 1 y 4 segundos. */
    public static short[] recortarFrase(short[] x) { return recortar(x, 16000, 62000); }
    private static short[] recortar(short[] x, int min, int tope) {
        int n = x.length;
        if (n < 3200) return null;
        float[] e = new float[n];
        long s = 0;
        float max = 0;
        for (int i = 0; i < n; i++) {
            s += Math.abs(x[i]);
            if (i >= 160) s -= Math.abs(x[i - 160]);
            e[i] = s / 160f;
            if (e[i] > max) max = e[i];
        }
        if (max < 120) return null;
        float[] o = e.clone();
        java.util.Arrays.sort(o);
        float corte = Math.min(max * 0.3f, Math.max(max * 0.06f, o[n / 10] * 2.5f));
        int a = 0, b = n - 1;
        while (a < n && e[a] < corte) a++;
        while (b > a && e[b] < corte) b--;
        a = Math.max(0, a - 240);
        b = Math.min(n, b + 80);
        if (b - a < min || b - a > tope) return null;
        return java.util.Arrays.copyOfRange(x, a, b);
    }

    private static float azar(Random r, double a, double b) { return (float) (a + r.nextDouble() * (b - a)); }

    /** La misma palabra con otro tono, eco, ruido y volumen. fin[0] dice donde termina. */
    static short[] variar(short[] c, Random r, int[] fin) { return variar(c, r, fin, null); }
    /** sigue: voz que va pegada despues, como cuando se dice el nombre y la orden de corrido. */
    static short[] variar(short[] c, Random r, int[] fin, short[] sigue) {
        float q = r.nextFloat() < 0.35f ? 1f : azar(r, 0.86, 1.16);
        int m = (int) ((c.length - 1) / q), n = 18000 + m + 4800;
        float[] x = new float[n];
        for (int i = 0; i < m; i++) { float p = i * q; int k = (int) p; x[18000 + i] = c[k] + (c[Math.min(k + 1, c.length - 1)] - c[k]) * (p - k); }
        fin[0] = 18000 + m - 160;
        if (sigue != null) {
            int hueco = (int) azar(r, -300, 1400), de = r.nextInt(Math.max(1, sigue.length / 2));
            float k = azar(r, 0.5, 1.1);
            for (int i = 0; i + de < sigue.length && 18000 + m + hueco + i < n; i++) x[18000 + m + hueco + i] += sigue[i + de] * k * Math.min(1f, i / 160f);
        }
        if (r.nextFloat() < 0.6f) {
            float[] y = x.clone();
            for (int j = 0; j < 12; j++) {
                int t = (int) azar(r, 80, 3200);
                float g = azar(r, -0.35, 0.35) * (float) Math.exp(-t / 1300.0);
                for (int i = 18000 + t; i < n; i++) y[i] += g * x[i - t];
            }
            x = y;
        }
        if (r.nextFloat() < 0.5f) { float g = azar(r, -0.5, 0.7); for (int i = n - 1; i > 0; i--) x[i] -= g * x[i - 1]; }
        float max = 1e-6f;
        for (float v : x) max = Math.max(max, Math.abs(v));
        double s = 0;
        int cuantos = 0;
        for (float v : x) if (Math.abs(v) > 0.05f * max) { s += v * (double) v; cuantos++; }
        float fuerza = (float) Math.sqrt(s / Math.max(1, cuantos));
        if (r.nextFloat() < 0.75f) {
            float a = r.nextFloat() < 0.7f ? azar(r, 0.5, 0.98) : 0f, u = 0, g = fuerza * (float) Math.pow(10, -azar(r, sigue == null ? 3 : 0, 34) / 20) * (float) Math.sqrt(1 - a * a);
            for (int i = 0; i < n; i++) { u = a * u + (float) r.nextGaussian(); x[i] += u * g; }
        }
        max = 1e-6f;
        for (float v : x) max = Math.max(max, Math.abs(v));
        float g = (float) Math.pow(10, azar(r, 3.1, 4.4)) / max;
        short[] y = new short[n];
        for (int i = 0; i < n; i++) y[i] = (short) (x[i] * g);
        return y;
    }

    /** Devuelve 1536 pesos y un sesgo para Oido.propio. */
    public static float[] aprender(InputStream banco, Oido oido, List<short[]> palabras) throws IOException { return calcular(banco, rasgos(oido, palabras, 1f, true)); }
    /** parte: en que punto de la frase debe responder. 1 es al final. */
    static float[] aprender(InputStream banco, Oido oido, List<short[]> palabras, float parte) throws IOException { return calcular(banco, rasgos(oido, palabras, parte, false)); }
    /** Numeros que describen como suena el nombre. No se puede volver a oir la voz con ellos. */
    static List<float[]> rasgos(Oido oido, List<short[]> palabras, float parte, boolean corrido) {
        Random r = new Random(7);
        List<float[]> v = new ArrayList<float[]>();
        short[] b = new short[Oido.BLOQUE];
        int[] fin = new int[1];
        for (short[] p : palabras) for (int k = 0; k < 8; k++) {
            short[] x = variar(p, r, fin, corrido && k % 2 == 1 ? palabras.get(r.nextInt(palabras.size())) : null);
            fin[0] = 18000 + Math.round((fin[0] - 18000) * parte);
            oido.reiniciar();
            for (int i = 0; (i + 1) * Oido.BLOQUE <= x.length; i++) {
                System.arraycopy(x, i * Oido.BLOQUE, b, 0, Oido.BLOQUE);
                oido.mirar(b);
                int d = (i + 1) * Oido.BLOQUE - fin[0];
                if (d >= 0 && d <= 2600) v.add(oido.memoria());
            }
        }
        return v;
    }
    static float[] calcular(InputStream banco, List<float[]> v) throws IOException {
        DataInputStream d = new DataInputStream(new BufferedInputStream(banco, 1 << 16));
        int D, nq;
        float[] mu = new float[N], esc;
        short[][] m;
        byte[] q;
        try {
            D = d.readInt(); nq = d.readInt();
            for (int i = 0; i < N; i++) mu[i] = d.readFloat();
            esc = new float[D];
            for (int i = 0; i < D; i++) esc[i] = d.readFloat();
            m = new short[D][N];
            for (int i = 0; i < D; i++) for (int j = 0; j < N; j++) m[i][j] = d.readShort();
            q = new byte[D * nq];
            d.readFully(q);
        } finally { d.close(); }
        int np = v.size(), n = np + nq;
        float[][] a = new float[n][D];
        for (int i = 0; i < np; i++) {
            float[] f = v.get(i);
            for (int k = 0; k < D; k++) {
                float s = 0;
                short[] w = m[k];
                for (int j = 0; j < N; j++) s += (f[j] - mu[j]) * w[j];
                a[i][k] = s * esc[k];
            }
        }
        for (int i = 0; i < nq; i++) for (int k = 0; k < D; k++) a[np + i][k] = q[i * D + k] / 24f;
        float[] w = new float[D], g = new float[D + 1], m1 = new float[D + 1], m2 = new float[D + 1];
        float sesgo = 0;
        for (int t = 1; t <= 300; t++) {
            java.util.Arrays.fill(g, 0);
            for (int i = 0; i < n; i++) {
                float s = sesgo;
                float[] f = a[i];
                for (int k = 0; k < D; k++) s += f[k] * w[k];
                float e = (float) (1 / (1 + Math.exp(-s)));
                e = i < np ? (e - 1) / np : e / nq;
                for (int k = 0; k < D; k++) g[k] += e * f[k];
                g[D] += e;
            }
            double c1 = 1 - Math.pow(0.9, t), c2 = 1 - Math.pow(0.99, t);
            for (int k = 0; k <= D; k++) {
                if (k < D) g[k] += 0.002f * w[k];
                m1[k] = 0.9f * m1[k] + 0.1f * g[k];
                m2[k] = 0.99f * m2[k] + 0.01f * g[k] * g[k];
                float p = (float) (0.05 * (m1[k] / c1) / (Math.sqrt(m2[k] / c2) + 1e-8));
                if (k < D) w[k] -= p; else sesgo -= p;
            }
        }
        float[] r1 = new float[N + 1];
        r1[N] = sesgo;
        for (int j = 0; j < N; j++) {
            float s = 0;
            for (int k = 0; k < D; k++) s += m[k][j] * esc[k] * w[k];
            r1[j] = s;
            r1[N] -= s * mu[j];
        }
        return r1;
    }

    /** Responde si suena muy seguro una vez, o bastante seguro dos veces casi seguidas. */
    static final class Juez {
        private int hace = 99;
        void reiniciar() { hace = 99; }
        boolean oye(float v, float limite, float doble) {
            hace++;
            if (v >= limite) { hace = 99; return true; }
            if (v < doble) return false;
            boolean si = hace <= 2;
            hace = 0;
            return si;
        }
    }

    /** Cuantas de estas palabras reconoce. */
    public static int prueba(Oido oido, float[] modelo, List<short[]> palabras, float limite) {
        int bien = 0;
        Random r = new Random(3);
        short[] b = new short[Oido.BLOQUE];
        for (short[] p : palabras) {
            oido.reiniciar();
            boolean si = false;
            int n = 18000 + p.length + 6000;
            for (int i = 0; (i + 1) * Oido.BLOQUE <= n; i++) {
                for (int j = 0; j < b.length; j++) { int k = i * Oido.BLOQUE + j - 18000; b[j] = (short) Math.max(-32768, Math.min(32767, (k >= 0 && k < p.length ? p[k] : 0) + r.nextGaussian() * 3)); }
                oido.mirar(b);
                si |= oido.propio(modelo) >= limite;
            }
            if (si) bien++;
        }
        return bien;
    }
}

package com.axel.alexia;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;

/**
 * Detector de "Alexa" y "Alexia", con un segundo filtro entrenado contra platicas y canciones. Trabaja dentro del telefono, sin internet y sin guardar audio.
 * Usa los modelos de openWakeWord (CC BY-NC-SA 4.0, uso personal) calculados paso a paso.
 * Recibe bloques de 1280 muestras (80 ms a 16 kHz).
 */
public final class Oido {
    public static final int BLOQUE = 1280;
    private final float[] ventana = new float[512];
    private final float[][] mel = new float[257][32];
    private final Capa[] capas;
    private final float[][] cabezas = new float[12][]; // 6 del detector y 6 del filtro
    private final float[] vistos = new float[8]; // ultimos 4 valores de cada uno
    private int vuelta = 0;
    private final float[] audio = new float[BLOQUE + 480];
    private final float[] re = new float[512], im = new float[512];
    private final float[] cosT = new float[256], sinT = new float[256];
    private final float[] memoria = new float[16 * 96];
    private int listos = 0;

    /** Una capa recuerda las filas anteriores para no repetir calculos. */
    private static final class Capa {
        boolean conv, activa;
        int sal, ent, kh, kw, sh, sw, pad;
        float minimo;
        float[] pesos; // [kh][kw][ent][sal]
        float[] sesgo;
        float[][] filas; // cada fila: [ancho][canal]
        int n = 0;

        float[] paso(float[] fila) {
            if (n < kh) filas[n++] = fila;
            else {
                for (int i = 1; i < kh; i++) filas[i - 1] = filas[i];
                filas[kh - 1] = fila;
            }
            if (n < kh) return null;
            float[] r = conv ? convolucion() : maximo();
            if (sh >= kh) n = 0;
            return r;
        }

        private float[] convolucion() {
            int ancho = filas[0].length / ent;
            int anchoSal = ancho + 2 * pad - kw + 1;
            float[] r = new float[anchoSal * sal];
            float[] tmp = new float[sal];
            for (int x = 0; x < anchoSal; x++) {
                System.arraycopy(sesgo, 0, tmp, 0, sal);
                for (int h = 0; h < kh; h++) {
                    float[] f = filas[h];
                    for (int k = 0; k < kw; k++) {
                        int px = x + k - pad;
                        if (px < 0 || px >= ancho) continue;
                        int base = (h * kw + k) * ent * sal;
                        for (int c = 0; c < ent; c++) sumar(tmp, pesos, base + c * sal, f[px * ent + c], sal);
                    }
                }
                int o = x * sal;
                if (activa) {
                    for (int c = 0; c < sal; c++) {
                        float v = tmp[c];
                        if (v < 0) v *= 0.2f;
                        r[o + c] = v < minimo ? minimo : v;
                    }
                } else System.arraycopy(tmp, 0, r, o, sal);
            }
            return r;
        }

        private float[] maximo() {
            int ancho = filas[0].length / ent;
            int anchoSal = (ancho - kw) / sw + 1;
            float[] r = new float[anchoSal * ent];
            for (int x = 0; x < anchoSal; x++)
                for (int c = 0; c < ent; c++) {
                    float m = -Float.MAX_VALUE;
                    for (int h = 0; h < kh; h++)
                        for (int k = 0; k < kw; k++) {
                            float v = filas[h][(x * sw + k) * ent + c];
                            if (v > m) m = v;
                        }
                    r[x * ent + c] = m;
                }
            return r;
        }
    }

    private static void sumar(float[] d, float[] w, int o, float a, int n) {
        for (int i = 0; i < n; i++) d[i] += a * w[o + i];
    }

    public Oido(InputStream entrada) throws IOException {
        DataInputStream d = new DataInputStream(new BufferedInputStream(entrada, 1 << 16));
        try {
            leer(d, ventana);
            for (int i = 0; i < 257; i++) leer(d, mel[i]);
            capas = new Capa[d.readInt()];
            int canales = 1;
            for (int i = 0; i < capas.length; i++) {
                Capa c = new Capa();
                capas[i] = c;
                c.conv = d.readInt() == 0;
                if (c.conv) {
                    c.sal = d.readInt(); c.ent = d.readInt(); c.kh = d.readInt(); c.kw = d.readInt();
                    c.pad = d.readInt(); c.activa = d.readInt() == 1; c.minimo = d.readFloat();
                    c.sh = 1; c.sw = 1;
                    if (c.kh == 1) c.sh = 1;
                    float[] w = new float[c.sal * c.ent * c.kh * c.kw];
                    leer(d, w);
                    c.pesos = new float[w.length];
                    int p = 0;
                    for (int s = 0; s < c.sal; s++) for (int e = 0; e < c.ent; e++)
                        for (int h = 0; h < c.kh; h++) for (int k = 0; k < c.kw; k++)
                            c.pesos[((h * c.kw + k) * c.ent + e) * c.sal + s] = w[p++];
                    c.sesgo = new float[c.sal];
                    leer(d, c.sesgo);
                    canales = c.sal;
                } else {
                    c.kh = d.readInt(); c.kw = d.readInt(); c.sh = d.readInt(); c.sw = d.readInt();
                    c.ent = canales;
                }
                c.filas = new float[c.kh][];
            }
            int[] t = {128 * 1536, 128, 128 * 128, 128, 128, 1};
            for (int i = 0; i < 12; i++) { cabezas[i] = new float[t[i % 6]]; leer(d, cabezas[i]); }
        } finally { d.close(); }
        for (int i = 0; i < 256; i++) {
            cosT[i] = (float) Math.cos(-2 * Math.PI * i / 512);
            sinT[i] = (float) Math.sin(-2 * Math.PI * i / 512);
        }
        reiniciar();
    }

    private static void leer(DataInputStream d, float[] a) throws IOException {
        for (int i = 0; i < a.length; i++) a[i] = d.readFloat();
    }

    /** Olvida lo escuchado (se usa despues de contestar para no activarse dos veces). */
    public void reiniciar() {
        for (Capa c : capas) c.n = 0;
        java.util.Arrays.fill(audio, 0);
        listos = 0;
        float[] uno = new float[32];
        java.util.Arrays.fill(uno, 1f);
        for (int i = 0; i < 76; i++) empujar(uno.clone());
        listos = 0;
        java.util.Arrays.fill(vistos, 0f);
    }

    private void empujar(float[] fila) {
        float[] f = fila;
        for (Capa c : capas) {
            f = c.paso(f);
            if (f == null) return;
        }
        System.arraycopy(memoria, 96, memoria, 0, 15 * 96);
        System.arraycopy(f, 0, memoria, 15 * 96, 96);
        listos++;
    }

    /** Verdadero si se oyo el nombre: los dos tienen que estar de acuerdo en menos de un tercio de segundo. */
    public boolean oye(short[] bloque, float minimo, float filtro) {
        escuchar(bloque);
        return valor(0) >= minimo && valor(4) >= filtro;
    }

    /** El detector casi nunca falla; el filtro a veces rechaza el nombre de verdad. Mientras mas seguro esta uno, menos se le pide al otro. */
    static boolean acepta(float detector, float filtro, float exige) {
        return detector >= .9f && filtro >= exige || detector >= .5f && filtro >= Math.min(.7f, exige * 3) || detector >= .1f && filtro >= Math.min(.85f, exige * 5);
    }
    /** 1 si dijo el nombre, -1 si casi, 0 si no. */
    int juzga(short[] bloque, float exige) { escuchar(bloque); return acepta(valor(0), valor(4), exige) ? 1 : valor(0) >= .5f ? -1 : 0; }
    /** Cuanto se le exige al filtro: sensible 0, 1 o 2; ajuste aprende solo de -3 a 4; con musica cerca, mas. */
    static float exige(int sensible, int ajuste, boolean musica) { return (float) Math.min(.6, (sensible == 0 ? .3 : sensible == 2 ? .03 : .08) * Math.pow(.65, ajuste) * (musica ? 2.5 : 1)); }
    /** Igual que oye, con un nombre que grabo el usuario. */
    public boolean oyePropio(short[] bloque, float[] modelo, float limite) {
        mirar(bloque);
        return propio(modelo) >= limite;
    }

    float propio(float[] modelo) {
        if (listos < 16) return 0f;
        float s = modelo[1536];
        for (int i = 0; i < 1536; i++) s += memoria[i] * modelo[i];
        return (float) (1.0 / (1.0 + Math.exp(-s)));
    }

    float[] memoria() { return memoria.clone(); }

    float valor(int o) { return Math.max(Math.max(vistos[o], vistos[o + 1]), Math.max(vistos[o + 2], vistos[o + 3])); }

    /** Solo saca los rasgos del sonido. */
    void mirar(short[] bloque) {
        System.arraycopy(audio, BLOQUE, audio, 0, 480);
        for (int i = 0; i < BLOQUE; i++) audio[480 + i] = bloque[i];
        float[][] m = new float[8][32];
        float max = -Float.MAX_VALUE;
        for (int t = 0; t < 8; t++) {
            for (int i = 0; i < 512; i++) { re[i] = audio[t * 160 + i] * ventana[i]; im[i] = 0; }
            fft();
            for (int k = 0; k < 257; k++) {
                float p = re[k] * re[k] + im[k] * im[k];
                sumar(m[t], mel[k], 0, p, 32);
            }
            for (int b = 0; b < 32; b++) {
                float v = m[t][b] < 1e-10f ? 1e-10f : m[t][b];
                v = (float) (10.0 * Math.log10(v));
                m[t][b] = v;
                if (v > max) max = v;
            }
        }
        float piso = max - 80f;
        for (int t = 0; t < 8; t++) {
            for (int b = 0; b < 32; b++) m[t][b] = (m[t][b] < piso ? piso : m[t][b]) / 10f + 2f;
            empujar(m[t]);
        }
    }

    private void escuchar(short[] bloque) {
        mirar(bloque);
        if (listos < 16) return;
        vuelta = (vuelta + 1) % 4;
        for (int k = 0; k < 2; k++) {
            int q = k * 6;
            float[] a = densa(memoria, cabezas[q], cabezas[q + 1], 1536), c = densa(a, cabezas[q + 2], cabezas[q + 3], 128);
            float s = cabezas[q + 5][0];
            for (int i = 0; i < 128; i++) s += c[i] * cabezas[q + 4][i];
            vistos[k * 4 + vuelta] = (float) (1.0 / (1.0 + Math.exp(-s)));
        }
    }

    private static float[] densa(float[] x, float[] w, float[] b, int n) {
        float[] r = new float[b.length];
        for (int i = 0; i < r.length; i++) {
            float s = b[i];
            int o = i * n;
            for (int j = 0; j < n; j++) s += x[j] * w[o + j];
            r[i] = s > 0 ? s : 0;
        }
        return r;
    }

    private void fft() {
        int n = 512;
        for (int i = 1, j = 0; i < n; i++) {
            int bit = n >> 1;
            for (; (j & bit) != 0; bit >>= 1) j ^= bit;
            j ^= bit;
            if (i < j) { float t = re[i]; re[i] = re[j]; re[j] = t; t = im[i]; im[i] = im[j]; im[j] = t; }
        }
        for (int len = 2; len <= n; len <<= 1) {
            int half = len >> 1, paso = n / len;
            for (int i = 0; i < n; i += len)
                for (int k = 0; k < half; k++) {
                    float c = cosT[k * paso], s = sinT[k * paso];
                    float a = re[i + k + half], b = im[i + k + half];
                    float xr = a * c - b * s, xi = a * s + b * c;
                    re[i + k + half] = re[i + k] - xr; im[i + k + half] = im[i + k] - xi;
                    re[i + k] += xr; im[i + k] += xi;
                }
        }
    }
}

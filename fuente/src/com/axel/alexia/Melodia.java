package com.axel.alexia;

import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;

/** Musica suave para despertar, hecha aqui mismo: suena aunque no haya internet ni Spotify. */
final class Melodia {
    static final int HZ = 22050;
    private volatile boolean viva = true;
    private volatile float meta = 1f;
    private final Thread hilo;

    /** 16 segundos que se repiten sin corte: acordes largos y campanitas. */
    static short[] tocar() {
        int n = HZ * 16;
        float[] x = new float[n];
        int[][] acordes = {{48, 55, 64, 67}, {43, 55, 59, 62}, {45, 52, 60, 64}, {41, 53, 57, 60}};
        int[][] notas = {{72, 76, 79, 76, 84, 79, 76, 79}, {71, 74, 79, 74, 83, 79, 74, 79}, {72, 76, 81, 76, 84, 81, 76, 81}, {69, 72, 77, 72, 81, 77, 84, 81}};
        for (int c = 0; c < 4; c++) {
            for (int k : acordes[c]) sumar(x, c * HZ * 4, HZ * 5, k, .10f, false);
            for (int i = 0; i < 8; i++) sumar(x, c * HZ * 4 + i * HZ / 2, HZ * 2, notas[c][i], i % 2 == 0 ? .17f : .11f, true);
        }
        float max = 0;
        for (float v : x) max = Math.max(max, Math.abs(v));
        short[] r = new short[n];
        for (int i = 0; i < n; i++) r[i] = (short) (x[i] / max * 29000);
        return r;
    }
    private static void sumar(float[] x, int de, int largo, int nota, float vol, boolean campana) {
        double w = 2 * Math.PI * 440 * Math.pow(2, (nota - 69) / 12.0) / HZ;
        for (int i = 0; i < largo; i++) {
            float t = i / (float) HZ, e = campana ? (float) Math.exp(-t * 2.6) * Math.min(1, t * 200) : Math.min(1, t * 1.6f) * Math.min(1, (largo - i) / (float) HZ);
            double v = campana ? Math.sin(w * i) + .35 * Math.sin(2.01 * w * i) * Math.exp(-t * 4) : Math.sin(w * i) + .3 * Math.sin(2 * w * i) + .12 * Math.sin(3 * w * i);
            x[(de + i) % x.length] += v * e * vol;
        }
    }

    Melodia() {
        hilo = new Thread(new Runnable() { @Override public void run() { sonar(); } }, "melodia");
        hilo.start();
    }
    /** 1 normal; menos, para que se oiga la voz encima. */
    void volumen(float v) { meta = v; }
    void callar() { viva = false; }

    private void sonar() {
        AudioTrack a = null;
        try {
            short[] m = tocar(), b = new short[HZ / 10];
            int min = AudioTrack.getMinBufferSize(HZ, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT);
            a = new AudioTrack(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build(),
                    new AudioFormat.Builder().setSampleRate(HZ).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build(), Math.max(min, HZ / 2), AudioTrack.MODE_STREAM, AudioManager.AUDIO_SESSION_ID_GENERATE);
            a.play();
            float v = 0;
            int p = 0;
            long t = 0;
            while (viva || v > .01f) {
                // Entra poco a poco: a los 25 segundos esta en su volumen completo.
                float q = viva ? meta * Math.min(1, .25f + t / (HZ * 25f) * .75f) : 0;
                for (int i = 0; i < b.length; i++) { v += (q - v) * .0003f; b[i] = (short) (m[p] * v); p = (p + 1) % m.length; }
                t += b.length;
                if (a.write(b, 0, b.length) <= 0) break;
            }
        } catch (RuntimeException e) { /* sin salida de sonido: queda la vibracion */ }
        finally { if (a != null) { try { a.stop(); } catch (RuntimeException e) { /* ya */ } a.release(); } }
    }
}

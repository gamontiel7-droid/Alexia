package com.axel.alexia.estereo;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;

/** Aurora boreal lenta con estrellas. Se calcula en chico (128x60) y se estira, para no cansar al estereo. */
final class Aurora {
    static final int A = 128, B = 60;
    private static final float[][] P = {{24, 190, 150}, {40, 130, 235}, {130, 80, 215}, {30, 175, 200}, {200, 90, 170}};
    private final int[] px = new int[A * B];
    private final float[][] c = new float[3][3];
    private final float[] base = new float[3], rayo = new float[3];
    private final Bitmap b = Bitmap.createBitmap(A, B, Bitmap.Config.ARGB_8888);
    private final Paint estira = new Paint(Paint.FILTER_BITMAP_FLAG), punto = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF todo = new RectF();
    private int vez = 0;

    void dibujar(Canvas g, float w, float h, float u, float t) {
        if (vez++ % 3 == 0) { calcular(t, px); b.setPixels(px, 0, A, 0, 0, A, B); }
        todo.set(0, 0, w, h);
        g.drawBitmap(b, null, todo, estira);
        for (int k = 0; k < 36; k++) {
            float e = .25f + .55f * Math.abs(s(t * (.25f + k % 5 * .07f) + k * 1.9f));
            punto.setColor((Math.round(e * 255) << 24) | 0xE1F0FF);
            g.drawCircle(k * .6180339f % 1 * w, (k * k * .137f + k * .31f) % 1 * h, u * (.8f + k % 3 * .5f), punto);
        }
    }

    void calcular(float t, int[] px) {
        float brillo = .82f + .18f * s(t * .7f);
        for (int k = 0; k < 3; k++) color(t * .045f + k * 1.35f, c[k]);
        for (int x = 0; x < A; x++) {
            float u = x / (A - 1f);
            for (int k = 0; k < 3; k++) {
                base[k] = .40f + .17f * k + .13f * s(u * 2.6f + t * .11f + k * 2.1f) + .05f * s(u * 6.1f - t * .16f + k);
                rayo[k] = (.56f + .18f * s(t * .23f + k * 2)) * (.62f + .38f * s(u * 15 + t * .21f + 2.6f * s(u * 4.2f + t * .13f + k * 1.7f)));
            }
            for (int y = 0; y < B; y++) {
                float v = y / (B - 1f), r = 7 + 5 * v, g = 14 + 9 * v, z = 36 + 20 * v;
                for (int k = 0; k < 3; k++) {
                    float d = v - base[k], f = rayo[k] * (float) Math.exp(d < 0 ? d * 4.2f : -d * 11);
                    r += c[k][0] * f; g += c[k][1] * f; z += c[k][2] * f;
                }
                px[y * A + x] = 0xFF000000 | ocho(r * brillo) << 16 | ocho(g * brillo) << 8 | ocho(z * brillo);
            }
        }
    }
    private static void color(float t, float[] r) {
        t %= 5;
        int i = (int) t;
        float f = t - i;
        f = f * f * (3 - 2 * f);
        for (int k = 0; k < 3; k++) r[k] = P[i][k] + (P[(i + 1) % 5][k] - P[i][k]) * f;
    }
    private static int ocho(float v) { return v < 0 ? 0 : v > 255 ? 255 : (int) v; }
    private static float s(double v) { return (float) Math.sin(v); }
}

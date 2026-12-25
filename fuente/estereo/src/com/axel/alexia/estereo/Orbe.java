package com.axel.alexia.estereo;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.View;

/** El circulo vivo de Alexia. Cambia de movimiento segun si espera, escucha, piensa o habla. Mismo dibujo que estereo.html. */
public final class Orbe extends View {
    static final int ESPERA = 0, OYENDO = 1, PENSANDO = 2, HABLANDO = 3, SIN_SENAL = 4;
    private static final float[] A = {.03f, .11f, .05f, .085f, .015f}, V = {1f, 2.2f, 3.6f, 2.6f, .35f}, L = {.75f, 1f, .85f, 1f, .3f};
    private static final int[] ORILLA = {0xE678E6FF, 0x993CAAFF, 0x735A6EFF};
    private final Paint relleno = new Paint(Paint.ANTI_ALIAS_FLAG), linea = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path camino = new Path();
    private final RectF caja = new RectF();
    private Shader halo, esfera;
    private float base = 0, fase = 0, amp = .03f, vel = 1, bri = .75f;
    private long antes = 0;
    private int modo = ESPERA;
    private final boolean vivo;

    /** vivo: se mueve siempre. Si no, es un dibujo quieto (el boton flotante) para no gastar. */
    Orbe(Context c, boolean vivo) {
        super(c);
        this.vivo = vivo;
        linea.setStyle(Paint.Style.STROKE);
        linea.setStrokeCap(Paint.Cap.ROUND);
    }

    void modo(int m) { if (m >= 0 && m < A.length && m != modo) { modo = m; if (!vivo) { bri = L[m]; amp = A[m]; } invalidate(); } }

    @Override protected void onDraw(Canvas g) {
        if (vivo) {
            long t = SystemClock.uptimeMillis();
            float d = antes == 0 ? 0 : Math.min(.1f, (t - antes) / 1000f), s = Math.min(1, d * 4);
            antes = t;
            amp += (A[modo] - amp) * s; vel += (V[modo] - vel) * s; bri += (L[modo] - bri) * s;
            fase += d * vel;
            postInvalidateDelayed(33);
        }
        dibujar(g, getWidth(), getHeight(), fase, amp, bri);
    }

    void dibujar(Canvas g, float w, float h, float f, float a, float b) {
        float x = w / 2, y = h / 2, r0 = Math.min(w, h) * .3f, R = r0 * (1 + a * .35f * sen(f * 1.6f));
        if (r0 <= 0) return;
        if (halo == null || base != r0) {
            base = r0;
            halo = new RadialGradient(0, 0, r0 * 1.65f, new int[]{0x8C148CFF, 0x381478FF, 0x000A3CC8}, new float[]{0, .55f, 1}, Shader.TileMode.CLAMP);
            esfera = new RadialGradient(-r0 * .28f, -r0 * .32f, r0 * 1.45f, new int[]{0xFFDFF8FF, 0xFF6FD6FF, 0xFF1A86FF, 0xFF0B35C9, 0xFF050F4A}, new float[]{0, .18f, .45f, .75f, 1}, Shader.TileMode.CLAMP);
        }
        int al = Math.round(255 * b);
        g.save();
        g.translate(x, y);
        g.scale(R / r0, R / r0);
        R = r0;
        relleno.setShader(halo);
        relleno.setAlpha(al);
        g.drawCircle(0, 0, R * 1.65f, relleno);
        relleno.setShader(null);
        for (int k = 0; k < 3; k++) {
            camino.rewind();
            for (int n = 0; n < 72; n++) {
                float o = n * 6.2831855f / 72, r = R * (1.12f + k * .1f) * (1 + a * (1.1f * sen(3 * o + f * 1.1f + k * 2) + .7f * sen(5 * o - f * 1.7f + k) + .5f * sen(2 * o + f * .7f)));
                if (n == 0) camino.moveTo(r * cos(o), r * sen(o)); else camino.lineTo(r * cos(o), r * sen(o));
            }
            camino.close();
            relleno.setColor(tenue(0x1A1E96FF, b));
            g.drawPath(camino, relleno);
            linea.setColor(tenue(ORILLA[k], b));
            linea.setStrokeWidth(R * .018f);
            g.drawPath(camino, linea);
        }
        relleno.setColor(0xFF000000);
        relleno.setShader(esfera);
        relleno.setAlpha(al);
        g.drawCircle(0, 0, R, relleno);
        relleno.setShader(null);
        linea.setColor(tenue(0x6BC8F5FF, b));
        linea.setStrokeWidth(R * .022f);
        for (int k = 0; k < 4; k++) {
            float e = .28f + .12f * sen(f * .6f + k);
            g.save();
            g.rotate((float) Math.toDegrees(f * (k % 2 == 1 ? -.35f : .3f) + k * .8f));
            caja.set(-R * .93f, -R * .93f * e, R * .93f, R * .93f * e);
            g.drawArc(caja, (float) Math.toDegrees(f * .8f + k) % 360, 225, false, linea);
            g.restore();
        }
        linea.setColor(tenue(0xBF78DCFF, b));
        linea.setStrokeWidth(R * .03f);
        caja.set(-R * 1.52f, -R * 1.52f, R * 1.52f, R * 1.52f);
        for (int k = 0; k < 3; k++) g.drawArc(caja, (float) Math.toDegrees(-f * .45f) % 360 + k * 120, 43, false, linea);
        relleno.setColor(tenue(0xE6BEF0FF, b));
        for (int k = 0; k < 16; k++) {
            float o = f * (.2f + .03f * (k % 5)) * (k % 2 == 1 ? 1 : -1) + k * 2.4f, r = R * (1.2f + .33f * ((k * 7 % 16) / 16f) + .05f * sen(f + k));
            g.drawCircle(r * cos(o), r * sen(o), R * (.012f + .006f * (k % 3)), relleno);
        }
        g.restore();
    }

    private static int tenue(int c, float b) { return (Math.round((c >>> 24) * b) << 24) | (c & 0xFFFFFF); }
    private static float sen(double v) { return (float) Math.sin(v); }
    private static float cos(double v) { return (float) Math.cos(v); }
}

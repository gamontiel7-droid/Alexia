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
    private static final float[] A = {.05f, .13f, .07f, .105f, .02f}, V = {1f, 2.2f, 3.6f, 2.6f, .35f}, L = {.88f, 1f, .92f, 1f, .35f};
    private static final int[] ORILLA = {0xF2A5F0FF, 0xBF6EC8FF, 0x99A0A0FF};
    private final Paint relleno = new Paint(Paint.ANTI_ALIAS_FLAG), linea = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path camino = new Path();
    private final RectF caja = new RectF();
    private Shader halo, esfera, pecho;
    private float base = 0, fase = 0, amp = .05f, vel = 1, bri = .88f;
    private long antes = 0;
    private int modo = ESPERA;
    private final boolean vivo;
    /** Milisegundos entre dibujos. Junto al mapa va mas despacio, para dejarle el estereo a Waze. */
    int paso = 33;
    private Aurora cielo;
    private float cx, cy, cr, u = 1;

    /** Donde va el circulo dentro de la pantalla completa. */
    void lugar(float x, float y, float r, float unidad) { cx = x; cy = y; cr = r; u = unidad; cielo = new Aurora(); }
    boolean toca(float x, float y) { return (x - cx) * (x - cx) + (y - cy) * (y - cy) < cr * cr * 1.4f; }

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
            postInvalidateDelayed(paso);
            if (cielo != null) cielo.dibujar(g, getWidth(), getHeight(), u, (t % 100000000L) / 1000f);
        }
        if (cr > 0) dibujar(g, cx, cy, cr, fase, amp, bri);
        else dibujar(g, getWidth() / 2f, getHeight() / 2f, Math.min(getWidth(), getHeight()) * .4f, fase, amp, bri);
    }

    void dibujar(Canvas g, float x, float y, float r0, float f, float a, float b) {
        float aire = sen(f * 1.35f - .35f * sen(f * 1.35f)); // respira: toma aire rapido y lo suelta despacio
        float R = r0 * (1 + .045f * aire + a * .12f * sen(f * 1.6f));
        if (r0 <= 0) return;
        if (halo == null || base != r0) {
            base = r0;
            pecho = new RadialGradient(0, 0, r0 * .8f, new int[]{0xE6D9FAFF, 0x5A78D2FF, 0x0028A0FF}, new float[]{0, .45f, 1}, Shader.TileMode.CLAMP);
            halo = new RadialGradient(0, 0, r0 * 1.65f, new int[]{0x9E3CAAFF, 0x47288CFF, 0x001450DC}, new float[]{0, .6f, 1}, Shader.TileMode.CLAMP);
            esfera = new RadialGradient(-r0 * .28f, -r0 * .32f, r0 * 1.45f, new int[]{0xFFEEFCFF, 0xFF8BE0FF, 0xFF2F97FF, 0xFF1547DC, 0xFF0A1A6A}, new float[]{0, .2f, .48f, .78f, 1}, Shader.TileMode.CLAMP);
        }
        int al = Math.round(255 * b);
        g.save();
        g.translate(x, y);
        g.scale(R / r0, R / r0);
        R = r0;
        relleno.setShader(halo);
        relleno.setAlpha(Math.round(al * (.72f + .28f * aire)));
        g.drawCircle(0, 0, R * 1.65f, relleno);
        relleno.setShader(null);
        for (int k = 2; k >= 0; k--) {
            camino.rewind();
            for (int n = 0; n < 72; n++) {
                float o = n * 6.2831855f / 72, r = R * (1.035f + k * .04f) * (1 + a * .42f * (1.1f * sen(3 * o + f * 1.1f + k * 2) + .7f * sen(5 * o - f * 1.7f + k) + .5f * sen(2 * o + f * .7f)));
                if (n == 0) camino.moveTo(r * cos(o), r * sen(o)); else camino.lineTo(r * cos(o), r * sen(o));
            }
            camino.close();
            relleno.setColor(tenue(0x2B46AAFF, b));
            g.drawPath(camino, relleno);
            linea.setColor(tenue(ORILLA[k], b));
            linea.setStrokeWidth(R * .02f);
            g.drawPath(camino, linea);
        }
        relleno.setColor(0xFF000000);
        relleno.setShader(esfera);
        relleno.setAlpha(al);
        // El cuerpo tambien se deforma tantito, como algo vivo.
        camino.rewind();
        for (int n = 0; n < 72; n++) {
            float o = n * 6.2831855f / 72, r = R * (1 + .006f * sen(2 * o + f * .8f) + a * .1f * sen(3 * o - f * 1.2f));
            if (n == 0) camino.moveTo(r * cos(o), r * sen(o)); else camino.lineTo(r * cos(o), r * sen(o));
        }
        camino.close();
        g.drawPath(camino, relleno);
        relleno.setShader(pecho);
        relleno.setAlpha(Math.round(al * (.42f + .4f * aire)));
        g.drawCircle(0, 0, R * .8f, relleno);
        relleno.setShader(null);
        linea.setColor(tenue(0x6BD7F8FF, b));
        linea.setStrokeWidth(R * .02f);
        for (int k = 0; k < 4; k++) {
            float e = .28f + .12f * sen(f * .6f + k);
            g.save();
            g.rotate((float) Math.toDegrees(f * (k % 2 == 1 ? -.35f : .3f) + k * .8f));
            caja.set(-R * .93f, -R * .93f * e, R * .93f, R * .93f * e);
            g.drawArc(caja, (float) Math.toDegrees(f * .8f + k) % 360, 225, false, linea);
            g.restore();
        }
        linea.setColor(tenue(0xCC96E6FF, b));
        linea.setStrokeWidth(R * .028f);
        caja.set(-R * 1.155f, -R * 1.155f, R * 1.155f, R * 1.155f);
        for (int k = 0; k < 3; k++) g.drawArc(caja, (float) Math.toDegrees(-f * .45f) % 360 + k * 120, 43, false, linea);
        relleno.setColor(tenue(0xF2CDF5FF, b));
        for (int k = 0; k < 16; k++) {
            float o = f * (.2f + .03f * (k % 5)) * (k % 2 == 1 ? 1 : -1) + k * 2.4f, r = R * (1.06f + .08f * ((k * 7 % 16) / 16f) + .02f * sen(f + k));
            g.drawCircle(r * cos(o), r * sen(o), R * (.012f + .006f * (k % 3)), relleno);
        }
        g.restore();
    }

    private static int tenue(int c, float b) { return (Math.round((c >>> 24) * b) << 24) | (c & 0xFFFFFF); }
    private static float sen(double v) { return (float) Math.sin(v); }
    private static float cos(double v) { return (float) Math.cos(v); }
}

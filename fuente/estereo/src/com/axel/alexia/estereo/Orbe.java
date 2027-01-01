package com.axel.alexia.estereo;

import android.content.Context;
import android.graphics.Bitmap;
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
    private final Paint relleno = new Paint(Paint.ANTI_ALIAS_FLAG), linea = new Paint(Paint.ANTI_ALIAS_FLAG), chispa = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path camino = new Path(), estrella = new Path();
    private long golpeMs = 0; // cuándo tocaron el círculo (para las estrellitas)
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

    // ---------- El personaje, si hay uno puesto en lugar del circulo ----------
    private static volatile String traje = "";
    /** Que baila ahorita: vacio si no hay musica; "laptop" si esta trabajando en algo. */
    static volatile String baile = "";
    /** El boton Animar: apagado, el personaje no baila ni hace escenas; solo toma nota y busca. */
    static volatile boolean animar = true;
    /** El diseñador siempre se mueve, para poder ver como baila. */
    boolean siempre = false;
    static String traje() { return traje; }
    static void ponerTraje(String t) { traje = t == null ? "" : t; }
    /** Solo para el diseñador: su propio personaje y su propio baile. */
    String muestra = null, bailaMuestra = "";
    private Muneco muneco;
    private String deTraje = "";
    private Pluma pluma;
    private boolean roto;
    private Muneco muneco() {
        String x = muestra != null ? muestra : traje;
        if (!x.equals(deTraje)) {
            deTraje = x; muneco = null; if (!x.isEmpty()) try { muneco = new Muneco(new org.json.JSONObject(x)); } catch (Exception e) { /* se queda el circulo */ }
            if (x.contains("\"forma\":\"retrato\"")) { try { Muneco.retratoImg = android.graphics.BitmapFactory.decodeFile(new java.io.File(getContext().getFilesDir(), "retrato.jpg").getPath()); } catch (Throwable e) { Muneco.retratoImg = null; } }
            else Muneco.retratoImg = null;
        }
        return muneco;
    }
    /** Lo tocaron: el personaje recibe el golpecito; el círculo suelta estrellitas. */
    void golpe() { Muneco m = muneco(); if (m != null && (animar || siempre)) { m.golpe((SystemClock.uptimeMillis() % 86400000L) / 1000f); invalidate(); } else { golpeMs = SystemClock.uptimeMillis(); invalidate(); } }
    private void estrellasCirculo(Canvas g, float x, float y, float r, float a) {
        float k = 1 - a / .8f; if (k <= 0) return; // de 1 a 0 en 0.8s
        float d = r * (.55f + 1.15f * a);
        for (int i = 0; i < 6; i++) { double z = i * Math.PI / 3 + a * 2.2; chispaEn(g, x + d * (float) Math.cos(z), y + d * (float) Math.sin(z), r * (.12f + .03f * (float) Math.sin(a * 12 + i)), i % 2 == 0 ? 0xFFFFE45C : 0xFFFFFFFF, k); }
    }
    private void chispaEn(Canvas g, float x, float y, float s, int color, float al) {
        estrella.rewind();
        estrella.moveTo(x, y - s); estrella.quadTo(x + s * .26f, y - s * .26f, x + s, y); estrella.quadTo(x + s * .26f, y + s * .26f, x, y + s); estrella.quadTo(x - s * .26f, y + s * .26f, x - s, y); estrella.quadTo(x - s * .26f, y - s * .26f, x, y - s); estrella.close();
        chispa.setShader(null); chispa.setStyle(Paint.Style.FILL); chispa.setColor((Math.round(Math.max(0, Math.min(1, al)) * 255) << 24) | (color & 0xFFFFFF)); g.drawPath(estrella, chispa);
    }
    private void personaje(Canvas g, Muneco m, float x, float y, float r) {
        float t = vivo ? (SystemClock.uptimeMillis() % 86400000L) / 1000f : 5;
        if (base != r || halo == null) { base = 0; halo = new RadialGradient(0, 0, r * 1.25f, new int[]{0x553CAAFF, 0x22288CFF, 0x001450DC}, new float[]{0, .6f, 1}, Shader.TileMode.CLAMP); base = r; esfera = null; }
        g.save();
        g.translate(x, y);
        relleno.setColor(0xFF000000); relleno.setShader(halo); relleno.setAlpha(modo == SIN_SENAL ? 90 : 255); g.drawCircle(0, 0, r * 1.25f, relleno); relleno.setShader(null);
        // Un aro que late cuando escucha, para que se note de lejos.
        if (modo == OYENDO) for (int k = 0; k < 2; k++) { float z = (t * .8f + k * .5f) % 1; linea.setColor((int) (200 * (1 - z)) << 24 | 0x6EE8FF); linea.setStrokeWidth(r * .025f); g.drawCircle(0, 0, r * (.95f + .28f * z), linea); }
        if (pluma == null) pluma = new Pluma();
        pluma.g = g;
        g.translate(0, r * .04f);
        String b = muestra != null ? bailaMuestra : baile;
        m.sereno = !animar && !siempre;
        if (m.sereno && !b.equals("laptop")) b = "";
        m.dibujar(pluma, t, modo, b, r * 1.02f / 100);
        g.restore();
    }
    /** El Lienzo de Android. */
    private static final class Pluma extends Lienzo {
        Canvas g; final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); final Path c = new Path(); final RectF o = new RectF();
        { p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND); }
        private Paint de(float k) { p.setStyle(k > 0 ? Paint.Style.STROKE : Paint.Style.FILL); p.setStrokeWidth(k); return p; }
        @Override void guarda() { g.save(); }
        @Override void regresa() { g.restore(); }
        @Override void mueve(float x, float y) { g.translate(x, y); }
        @Override void gira(float a) { g.rotate(a); }
        @Override void escala(float x, float y) { g.scale(Math.abs(x) < .02f ? .02f : x, y); }
        @Override void color(int a) { p.setShader(null); p.setColor(a); }
        @Override void tono(float x, float y, float r, int a, int b) { p.setColor(0xFF000000); p.setShader(new RadialGradient(x, y, r, a, b, Shader.TileMode.CLAMP)); }
        @Override void ovalo(float x, float y, float a, float b, float k) { if (a <= 0 || b <= 0) return; o.set(x - a, y - b, x + a, y + b); g.drawOval(o, de(k)); }
        @Override void caja(float x, float y, float a, float b, float r, float k) { o.set(x, y, a, b); g.drawRoundRect(o, r, r, de(k)); }
        @Override void linea(float[] q, float k) { c.rewind(); c.moveTo(q[0], q[1]); for (int i = 2; i < q.length; i += 2) c.lineTo(q[i], q[i + 1]); g.drawPath(c, de(k)); }
        @Override void figura(float[] q, boolean su, float k) {
            c.rewind(); int n = q.length / 2;
            if (!su) { c.moveTo(q[0], q[1]); for (int i = 1; i < n; i++) c.lineTo(q[i * 2], q[i * 2 + 1]); }
            else { c.moveTo((q[0] + q[n * 2 - 2]) / 2, (q[1] + q[n * 2 - 1]) / 2); for (int i = 0; i < n; i++) { int j = (i + 1) % n; c.quadTo(q[i * 2], q[i * 2 + 1], (q[i * 2] + q[j * 2]) / 2, (q[i * 2 + 1] + q[j * 2 + 1]) / 2); } }
            c.close(); g.drawPath(c, de(k));
        }
        @Override void arco(float x, float y, float a, float b, float d, float cu, float k) { if (a <= 0 || b <= 0) return; o.set(x - a, y - b, x + a, y + b); g.drawArc(o, d, cu, false, de(k)); }
        @Override void imagen(Object bmp, float x, float y, float r) {
            if (!(bmp instanceof Bitmap) || r <= 0) return;
            Bitmap b = (Bitmap) bmp; if (b.isRecycled()) return;
            int bw = b.getWidth(), bh = b.getHeight(), s = Math.min(bw, bh);
            android.graphics.Rect src = new android.graphics.Rect((bw - s) / 2, (bh - s) / 2, (bw + s) / 2, (bh + s) / 2);
            g.save(); c.rewind(); c.addCircle(x, y, r, Path.Direction.CW); g.clipPath(c);
            o.set(x - r, y - r, x + r, y + r); p.setShader(null); p.setStyle(Paint.Style.FILL); g.drawBitmap(b, src, o, p);
            g.restore();
            p.setShader(null); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3); p.setColor(0x33101428); g.drawCircle(x, y, r, p);
        }
    }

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
            postInvalidateDelayed(muneco == null ? paso : paso > 60 ? 60 : android.os.Build.VERSION.SDK_INT < 30 ? Math.max(paso, 42) : paso);
            if (cielo != null) cielo.dibujar(g, getWidth(), getHeight(), u, (t % 100000000L) / 1000f);
        }
        Muneco mu = null;
        try { mu = roto ? null : muneco(); } catch (RuntimeException e) { roto = true; }
        int capas = g.getSaveCount();
        // El personaje es solo la fachada: si fallara al dibujarse, regresa el circulo y todo sigue funcionando.
        if (mu != null) try { if (cr > 0) personaje(g, mu, cx, cy, cr * 1.12f); else personaje(g, mu, getWidth() / 2f, getHeight() / 2f, Math.min(getWidth(), getHeight()) * .43f); return; } catch (RuntimeException e) { roto = true; g.restoreToCount(capas); }
        if (esfera == null) base = 0;
        float ccx = cr > 0 ? cx : getWidth() / 2f, ccy = cr > 0 ? cy : getHeight() / 2f, ccr = cr > 0 ? cr : Math.min(getWidth(), getHeight()) * .4f;
        dibujar(g, ccx, ccy, ccr, fase, amp, bri);
        if (golpeMs > 0) { float dg = (SystemClock.uptimeMillis() - golpeMs) / 1000f; if (dg < .8f) { estrellasCirculo(g, ccx, ccy, ccr, dg); postInvalidateDelayed(40); } else golpeMs = 0; }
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

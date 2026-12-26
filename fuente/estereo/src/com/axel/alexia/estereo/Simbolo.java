package com.axel.alexia.estereo;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/** Boton que solo lleva un simbolo, dibujado en una cuadricula de 48. */
final class Simbolo extends View {
    static final float[][] PLAY = {{13, 8, 13, 40, 40, 24}}, ANTERIOR = {{10, 10, 15, 10, 15, 38, 10, 38}, {38, 10, 38, 38, 17, 24}}, PAUSA = {{12, 9, 20, 9, 20, 39, 12, 39}, {28, 9, 36, 9, 36, 39, 28, 39}},
            SIGUIENTE = {{33, 10, 38, 10, 38, 38, 33, 38}, {10, 10, 10, 38, 31, 24}}, CERRAR = {{12, 7, 24, 19, 36, 7, 41, 12, 29, 24, 41, 36, 36, 41, 24, 29, 12, 41, 7, 36, 19, 24, 7, 12}};
    static final float[][] SOL = sol(), LUNA = luna(), LADO = {{4, 17, 15, 6, 15, 13, 40, 13, 40, 21, 15, 21, 15, 28}, {44, 33, 33, 44, 33, 37, 8, 37, 8, 29, 33, 29, 33, 22}};
    private static float[][] sol() {
        float[][] r = new float[9][];
        r[0] = new float[48];
        for (int i = 0; i < 24; i++) { double a = Math.PI * i / 12; r[0][i * 2] = (float) (24 + 10 * Math.cos(a)); r[0][i * 2 + 1] = (float) (24 + 10 * Math.sin(a)); }
        for (int i = 0; i < 8; i++) {
            float c = (float) Math.cos(Math.PI * i / 4), s = (float) Math.sin(Math.PI * i / 4);
            r[i + 1] = new float[]{24 + 14 * c - 2 * s, 24 + 14 * s + 2 * c, 24 + 21 * c - 2 * s, 24 + 21 * s + 2 * c, 24 + 21 * c + 2 * s, 24 + 21 * s - 2 * c, 24 + 14 * c + 2 * s, 24 + 14 * s - 2 * c};
        }
        return r;
    }
    /** Un circulo menos otro corrido a la derecha; las puntas coinciden. */
    private static float[][] luna() {
        int n = 24; float[] r = new float[(n + 1) * 4];
        double R = 19, d = 10, q = 15.5, x = (R * R - q * q + d * d) / (2 * d), y = Math.sqrt(R * R - x * x), a = Math.atan2(y, x), b = Math.atan2(y, x - d);
        for (int i = 0; i <= n; i++) {
            double t = a + (2 * Math.PI - 2 * a) * i / n, z = 2 * Math.PI - b - (2 * Math.PI - 2 * b) * i / n;
            r[i * 2] = (float) (26 + R * Math.cos(t)); r[i * 2 + 1] = (float) (24 + R * Math.sin(t));
            r[(n + 1 + i) * 2] = (float) (26 + d + q * Math.cos(z)); r[(n + 1 + i) * 2 + 1] = (float) (24 + q * Math.sin(z));
        }
        return new float[][]{r};
    }
    /** Sol de dia, luna de noche. */
    void noche(boolean si) { forma = si ? LUNA : SOL; t.setColor(si ? 0xFFDBE9FF : 0xFFFFD166); setContentDescription(si ? "Modo noche. Tocar para modo día" : "Modo día. Tocar para modo noche"); invalidate(); }
    private float[][] forma;
    private final Path p = new Path();
    private final Paint t = new Paint(Paint.ANTI_ALIAS_FLAG);

    Simbolo(Context c, float[][] forma) { super(c); this.forma = forma; t.setColor(0xFFEEF4FF); setClickable(true); }

    /** Cambia el dibujo: play si esta en pausa, pausa si suena. */
    void musica(boolean suena) { float[][] f = suena ? PAUSA : PLAY; if (f == forma) return; forma = f; setContentDescription(suena ? "Pausa" : "Play"); invalidate(); }
    @Override protected void onDraw(Canvas g) { dibujar(g, getWidth(), getHeight()); }
    void dibujar(Canvas g, float w, float h) {
        float e = Math.min(w, h) * .62f / 48, x = w / 2 - 24 * e, y = h / 2 - 24 * e;
        p.rewind();
        for (float[] f : forma) {
            for (int i = 0; i < f.length; i += 2) if (i == 0) p.moveTo(x + f[0] * e, y + f[1] * e); else p.lineTo(x + f[i] * e, y + f[i + 1] * e);
            p.close();
        }
        g.drawPath(p, t);
    }
}

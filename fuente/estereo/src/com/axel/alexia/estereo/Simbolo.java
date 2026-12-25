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

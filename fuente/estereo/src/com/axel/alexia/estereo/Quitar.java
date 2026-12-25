package com.axel.alexia.estereo;

import android.content.Context;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;

/** La X que sale hasta abajo mientras se arrastra el circulo flotante. Soltarlo ahi lo quita; la app sigue activa. */
final class Quitar {
    private final Context c;
    private final WindowManager w;
    private final int lado;
    private Simbolo x;
    private boolean cerca;
    Quitar(Context c, WindowManager w) { this.c = c; this.w = w; lado = Math.round(76 * c.getResources().getDisplayMetrics().density); }

    void mostrar() {
        if (x != null) return;
        x = new Simbolo(c, Simbolo.CERRAR);
        pintar(false);
        WindowManager.LayoutParams l = new WindowManager.LayoutParams(lado, lado, Build.VERSION.SDK_INT >= 26 ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY : WindowManager.LayoutParams.TYPE_PHONE,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE, PixelFormat.TRANSLUCENT);
        l.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        l.y = lado / 3;
        try { w.addView(x, l); } catch (RuntimeException e) { x = null; }
    }
    private void pintar(boolean si) {
        cerca = si;
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL); g.setColor(si ? 0xF2B3261E : 0xCC16284E); g.setStroke(Math.max(1, lado / 38), 0x99FFFFFF);
        x.setBackground(g);
        x.setAlpha(si ? 1 : .8f);
    }
    /** El dedo esta sobre la X; se pone roja para avisar. */
    boolean encima(float rx, float ry) {
        if (x == null) return false;
        int[] p = new int[2];
        x.getLocationOnScreen(p);
        boolean si = dentro(rx, ry, p[0] + lado / 2f, p[1] + lado / 2f, lado);
        if (si != cerca) pintar(si);
        return si;
    }
    static boolean dentro(float a, float b, float x, float y, float lado) { return (a - x) * (a - x) + (b - y) * (b - y) < lado * lado * .8f; }
    void ocultar() { if (x != null) { try { w.removeView(x); } catch (RuntimeException e) { /* ya no estaba */ } x = null; } }
}

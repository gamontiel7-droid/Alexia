package com.axel.alexia;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.PixelFormat;
import android.os.Handler;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;

/** Circulo chico sobre las demas apps: un toque regresa a Alexia, dejarlo apretado es hablar. Se arrastra a donde sea. */
final class Flotante {
    private final Voz v;
    private final Handler h;
    private final WindowManager w;
    private Orbe orbe;
    private final Quitar equis;
    private boolean quitada; // hasta que se vuelva a abrir Alexia

    Flotante(Voz v, Handler h) { this.v = v; this.h = h; w = (WindowManager) v.getSystemService(Context.WINDOW_SERVICE); equis = new Quitar(v, w); h.postDelayed(vida, 1000); }

    private final Runnable vida = new Runnable() { @Override public void run() {
        if (Pantalla.visible) quitada = false;
        boolean si = !quitada && !Pantalla.visible && !Clave.visible && !v.fingida && Datos.p(v).getBoolean("flotante", true) && Settings.canDrawOverlays(v);
        if (si && orbe == null) poner(); else if (!si && orbe != null) quitar();
        if (orbe != null) {
            orbe.modo(v.pausada() ? Orbe.SIN_SENAL : v.modoOrbe());
            float a = Noche.ahora(Datos.p(v).getInt("luz", 0)) ? .55f : 1;
            if (orbe.getAlpha() != a) orbe.setAlpha(a);
        }
        h.postDelayed(this, 600);
    } };
    void quitar() { equis.ocultar(); if (orbe != null) { try { w.removeView(orbe); } catch (RuntimeException e) { /* ya no estaba */ } orbe = null; } }

    private void poner() {
        final SharedPreferences p = Datos.p(v);
        final DisplayMetrics m = v.getResources().getDisplayMetrics();
        final int lado = Math.round(68 * m.density);
        final WindowManager.LayoutParams l = new WindowManager.LayoutParams(lado, lado, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT);
        l.gravity = Gravity.TOP | Gravity.LEFT;
        l.x = Math.round(p.getFloat("bola_x", 1f) * (m.widthPixels - lado));
        l.y = Math.round(p.getFloat("bola_y", .4f) * (m.heightPixels - lado));
        final Orbe o = new Orbe(v, false);
        o.setContentDescription("Regresar a Alexia");
        o.setOnTouchListener(new View.OnTouchListener() {
            float ax, ay; int ox, oy; boolean movio, largo;
            final Runnable hablar = new Runnable() { @Override public void run() { largo = true; v.activar(); } };
            @Override public boolean onTouch(View x, MotionEvent e) {
                DisplayMetrics d = v.getResources().getDisplayMetrics();
                int a = e.getActionMasked();
                if (a == MotionEvent.ACTION_DOWN) { ax = e.getRawX(); ay = e.getRawY(); ox = l.x; oy = l.y; movio = largo = false; h.postDelayed(hablar, 600); }
                else if (a == MotionEvent.ACTION_MOVE) {
                    float dx = e.getRawX() - ax, dy = e.getRawY() - ay;
                    if (!movio && !largo && Math.abs(dx) + Math.abs(dy) > lado * .25f) { movio = true; h.removeCallbacks(hablar); equis.mostrar(); }
                    if (movio) {
                        l.x = Math.max(0, Math.min(d.widthPixels - lado, ox + Math.round(dx)));
                        l.y = Math.max(0, Math.min(d.heightPixels - lado, oy + Math.round(dy)));
                        equis.encima(e.getRawX(), e.getRawY());
                        try { w.updateViewLayout(o, l); } catch (RuntimeException z) { /* se quito */ }
                    }
                } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                    h.removeCallbacks(hablar);
                    boolean fuera = movio && a == MotionEvent.ACTION_UP && equis.encima(e.getRawX(), e.getRawY());
                    equis.ocultar();
                    if (fuera) { quitada = true; quitar(); android.widget.Toast.makeText(v, "Quité el círculo. Alexia sigue activa.", android.widget.Toast.LENGTH_SHORT).show(); }
                    else if (movio) p.edit().putFloat("bola_x", l.x / (float) Math.max(1, d.widthPixels - lado)).putFloat("bola_y", l.y / (float) Math.max(1, d.heightPixels - lado)).apply();
                    else if (!largo && a == MotionEvent.ACTION_UP) { if (v.ocupada()) v.cancelar(); else v.lanzar(new Intent(v, Pantalla.class).addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT), "Alexia"); } // si está escuchando, el toque la cancela (se activó sola); si no, abre la pantalla
                }
                return true;
            }
        });
        try { w.addView(o, l); orbe = o; } catch (RuntimeException e) { /* sin permiso */ }
    }
}

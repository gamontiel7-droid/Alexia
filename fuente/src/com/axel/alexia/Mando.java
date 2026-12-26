package com.axel.alexia;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Control chico sobre la pantalla para la musica o el audiolibro: anterior, play o pausa, siguiente y cerrar. Se arrastra. */
final class Mando {
    private static Mando unico;
    private final Context c;
    private final WindowManager w;
    private final Handler h = new Handler(Looper.getMainLooper());
    private LinearLayout caja;
    private WindowManager.LayoutParams l;
    private TextView nombre, velo;
    private Simbolo juega;
    private boolean anda, tocando;

    static void de(Context c) { if (unico == null) unico = new Mando(c.getApplicationContext()); if (!unico.anda) { unico.anda = true; unico.h.post(unico.vida); } }
    private Mando(Context c) { this.c = c; w = (WindowManager) c.getSystemService(Context.WINDOW_SERVICE); }

    private final Runnable vida = new Runnable() { @Override public void run() {
        Voz v = Voz.actual;
        Lector r = Lector.actual;
        if (v == null && r == null) { quitar(); anda = false; return; }
        boolean libro = r != null && r.libro() != null, musica = v != null && v.musicaViva();
        // Con el libro en pausa y musica sonando, manda la musica.
        if (libro && musica && !Lector.manda()) libro = false;
        boolean si = Datos.p(c).getBoolean("mando", true) && Settings.canDrawOverlays(c) && !Clave.visible && Despertar.actual == null && (libro || musica && !Pantalla.visible);
        if (si && caja == null) poner(); else if (!si && caja != null) quitar();
        if (caja != null) pintar(libro);
        h.postDelayed(this, 500);
    } };
    private void pintar(boolean libro) {
        String t;
        boolean suena;
        if (libro) { Lector r = Lector.actual; if (r == null) return; t = r.titulo(); if (!r.nota.isEmpty()) t = t.split("\n")[0] + "\n" + r.nota; suena = r.quiere(); String x = r.velocidad() == Math.round(r.velocidad()) ? Math.round(r.velocidad()) + "x" : r.velocidad() + "x"; if (!x.contentEquals(velo.getText())) velo.setText(x); }
        else { Voz v = Voz.actual; if (v == null) return; t = v.queSuena(); suena = v.musicaSuena(); }
        if (!t.contentEquals(nombre.getText())) nombre.setText(t);
        juega.musica(suena);
        velo.setVisibility(libro ? View.VISIBLE : View.GONE);
    }
    private int dp(float n) { return Math.round(n * c.getResources().getDisplayMetrics().density); }

    private void hacer(int k) {
        Lector r = Lector.actual;
        Voz v = Voz.actual;
        boolean libro = velo.getVisibility() == View.VISIBLE;
        if (libro && r != null) { if (k == 0) r.mover(-30); else if (k == 1) { if (r.quiere()) r.pausar(); else r.seguir(); } else if (k == 2) r.mover(30); else if (k == 3) r.otraVelocidad(); else { r.cerrar(); quitar(); } }
        else if (v != null) { if (k == 0) v.musicaBoton("anterior"); else if (k == 1) v.musicaBoton("pausa"); else if (k == 2) v.musicaBoton("siguiente"); else { v.cerrarMusica(); quitar(); } }
    }
    private View simbolo(float[][] f, String d, final int k) {
        Simbolo s = new Simbolo(c, f);
        s.setContentDescription(d);
        s.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { hacer(k); } });
        s.setLayoutParams(new LinearLayout.LayoutParams(0, dp(52), 1));
        return s;
    }
    private void poner() {
        final SharedPreferences p = Datos.p(c);
        final DisplayMetrics m = c.getResources().getDisplayMetrics();
        final int ancho = Math.min(dp(330), m.widthPixels - dp(12));
        caja = new LinearLayout(c);
        caja.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable g = new GradientDrawable(); g.setColor(0xF0121C30); g.setCornerRadius(dp(22)); g.setStroke(dp(1), 0x445FD4F4);
        caja.setBackground(g);
        caja.setPadding(dp(10), dp(8), dp(10), dp(6));
        nombre = new TextView(c);
        nombre.setTextColor(0xFFEEF4FF); nombre.setTextSize(15); nombre.setMaxLines(2); nombre.setEllipsize(TextUtils.TruncateAt.END); nombre.setPadding(dp(8), 0, dp(8), 0); nombre.setMinHeight(dp(40)); nombre.setGravity(Gravity.CENTER_VERTICAL);
        caja.addView(nombre);
        LinearLayout f = new LinearLayout(c);
        f.setGravity(Gravity.CENTER_VERTICAL);
        f.addView(simbolo(Simbolo.ANTERIOR, "Anterior o regresar", 0));
        juega = (Simbolo) simbolo(Simbolo.PAUSA, "Pausa", 1);
        f.addView(juega);
        f.addView(simbolo(Simbolo.SIGUIENTE, "Siguiente o adelantar", 2));
        velo = new TextView(c);
        velo.setTextColor(0xFF7FE0FF); velo.setTextSize(18); velo.setTypeface(Typeface.DEFAULT_BOLD); velo.setGravity(Gravity.CENTER); velo.setContentDescription("Velocidad");
        velo.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { hacer(3); } });
        f.addView(velo, new LinearLayout.LayoutParams(0, dp(52), 1));
        f.addView(simbolo(Simbolo.CERRAR, "Cerrar", 4));
        caja.addView(f);
        l = new WindowManager.LayoutParams(ancho, -2, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL, PixelFormat.TRANSLUCENT);
        l.gravity = Gravity.TOP | Gravity.LEFT;
        l.x = Math.round(p.getFloat("mando_x", .5f) * (m.widthPixels - ancho));
        l.y = Math.round(p.getFloat("mando_y", .82f) * (m.heightPixels - dp(110)));
        nombre.setOnTouchListener(new View.OnTouchListener() {
            float ax, ay; int ox, oy;
            @Override public boolean onTouch(View v, MotionEvent e) {
                DisplayMetrics d = c.getResources().getDisplayMetrics();
                int a = e.getActionMasked(), alto = Math.max(dp(100), caja == null ? 0 : caja.getHeight());
                if (a == MotionEvent.ACTION_DOWN) { ax = e.getRawX(); ay = e.getRawY(); ox = l.x; oy = l.y; }
                else if (a == MotionEvent.ACTION_MOVE && caja != null) { l.x = Math.max(0, Math.min(d.widthPixels - l.width, ox + Math.round(e.getRawX() - ax))); l.y = Math.max(0, Math.min(d.heightPixels - alto, oy + Math.round(e.getRawY() - ay))); try { w.updateViewLayout(caja, l); } catch (RuntimeException z) { /* se quito */ } }
                else if (a == MotionEvent.ACTION_UP) p.edit().putFloat("mando_x", l.x / (float) Math.max(1, d.widthPixels - l.width)).putFloat("mando_y", Math.min(1, l.y / (float) Math.max(1, d.heightPixels - dp(110)))).apply();
                return true;
            }
        });
        try { w.addView(caja, l); } catch (RuntimeException e) { caja = null; }
    }
    private void quitar() { if (caja != null) { try { w.removeView(caja); } catch (RuntimeException e) { /* ya */ } caja = null; } }
}

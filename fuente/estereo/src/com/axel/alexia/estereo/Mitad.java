package com.axel.alexia.estereo;

import android.app.ActivityManager;
import android.app.ActivityOptions;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.SystemClock;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;

/** La pregunta al tocar el circulo, y dividir: Alexia a la izquierda y el mapa a la derecha. Si el estereo no deja, Alexia va encima, a la derecha. */
final class Mitad {
    private static final int VIDRIO = 0xE016284E, TEXTO = 0xFFEEF4FF;
    private final Enlazado e;
    private final Handler h;
    private final WindowManager w;
    private final int W, H;
    private final float u;
    private FrameLayout panel, pregunta;
    private Corta corta;
    private View velo;
    private Button abrir;
    private long limite = 0;

    Mitad(Enlazado e, Handler h) {
        this.e = e; this.h = h;
        w = (WindowManager) e.getSystemService(android.content.Context.WINDOW_SERVICE);
        DisplayMetrics m = e.getResources().getDisplayMetrics();
        W = m.widthPixels; H = m.heightPixels;
        u = Math.min(W / 1024f, H / 456f);
    }
    /** Un poco menos de la mitad, para que el carro en el mapa no quede tapado. */
    static int ancho(int total) { return Math.round(total * .42f); }

    boolean abierta() { return panel != null; }
    private WindowManager.LayoutParams lugar(int x, int y, int a, int b) {
        WindowManager.LayoutParams l = new WindowManager.LayoutParams(a, b, Build.VERSION.SDK_INT >= 26 ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY : WindowManager.LayoutParams.TYPE_PHONE,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL, PixelFormat.TRANSLUCENT);
        l.gravity = Gravity.TOP | Gravity.LEFT; l.x = x; l.y = y;
        return l;
    }

    // ---------- Pregunta de 5 segundos ----------
    void preguntar() {
        if (pregunta != null || Principal.visible) return;
        FrameLayout f = new FrameLayout(e);
        GradientDrawable g = new GradientDrawable(); g.setColor(0xF20B1730); g.setCornerRadius(22 * u); g.setStroke(1, 0x66A0CDFF); f.setBackground(g);
        int a = Math.round(600 * u), b = Math.round(200 * u);
        en(f, boton("Dividir pantalla", 0xFF19B6D9, 28, new Runnable() { @Override public void run() { dividir(); } }), 16 * u, 16 * u, 568 * u, 88 * u);
        abrir = boton("", VIDRIO, 24, new Runnable() { @Override public void run() { completa(); } });
        en(f, abrir, 16 * u, 114 * u, 472 * u, 70 * u);
        en(f, cerrar(new Runnable() { @Override public void run() { cerrarPregunta(); } }), 498 * u, 114 * u, 86 * u, 70 * u);
        try { w.addView(f, lugar((W - a) / 2, (H - b) / 2, a, b)); } catch (RuntimeException x) { e.menu(); return; }
        pregunta = f;
        limite = SystemClock.elapsedRealtime() + 5000;
        h.post(cuenta);
    }
    private final Runnable cuenta = new Runnable() { @Override public void run() {
        if (pregunta == null) return;
        long q = limite - SystemClock.elapsedRealtime();
        if (Principal.visible) { cerrarPregunta(); return; }
        if (q <= 0) { completa(); return; }
        abrir.setText("Abrir Alexia (" + (q + 999) / 1000 + ")");
        h.postDelayed(this, 250);
    } };
    private void cerrarPregunta() { h.removeCallbacks(cuenta); if (pregunta != null) { quitarVista(pregunta); pregunta = null; } }
    private void completa() { cerrarPregunta(); quitar(); e.menu(); }

    // ---------- Division de verdad: cada app en su mitad ----------
    /** Es el modo de dos ventanas de Android. No todos los estereos lo traen; si este no pudo, se recuerda hasta la siguiente version. */
    private void dividir() {
        cerrarPregunta();
        if (Build.VERSION.SDK_INT < 28 || Enlazado.p(e).getInt("no_divide", 0) == version()) { poner(); return; }
        cerrarMenu();
        final int mio = ++intento;
        h.postDelayed(new Runnable() { @Override public void run() {
            try {
                Bundle b = ActivityOptions.makeBasic().toBundle();
                b.putInt("android.activity.windowingMode", 3); // mitad principal
                b.putInt("android:activity.splitScreenCreateMode", 0); // del lado izquierdo
                e.startActivity(new Intent(e, Principal.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), b);
            } catch (RuntimeException x) { noSePudo(); return; }
            h.postDelayed(new Runnable() { @Override public void run() {
                if (mio != intento) return;
                if (!dividida()) { noSePudo(); return; }
                e.alLado(e.ultima);
                // Una app que no acepta media pantalla deshace la division.
                h.postDelayed(new Runnable() { @Override public void run() { if (mio == intento && !dividida()) noSePudo(); } }, 3500);
            } }, 1800);
        } }, 500);
    }
    private int intento = 0; // si Axel la cierra o la agranda, ya no se revisa
    void cerrarTodo() { intento++; cerrarMenu(); }
    static boolean dividida() { Principal p = Principal.esta; return p != null && Build.VERSION.SDK_INT >= 24 && p.isInMultiWindowMode(); }
    private int version() { return Actualizador.actual(e); }
    private void noSePudo() {
        Enlazado.p(e).edit().putInt("no_divide", version()).apply();
        cerrarMenu();
        h.postDelayed(new Runnable() { @Override public void run() {
            poner();
            android.widget.Toast.makeText(e, "Este estéreo no dejó dividir solo. Pongo a Alexia encima.", android.widget.Toast.LENGTH_LONG).show();
        } }, 700);
    }
    /** Quita a Alexia de su mitad; la otra app regresa a pantalla completa. */
    void cerrarMenu() {
        if (Build.VERSION.SDK_INT < 21) return;
        try { for (ActivityManager.AppTask t : ((ActivityManager) e.getSystemService(android.content.Context.ACTIVITY_SERVICE)).getAppTasks()) t.finishAndRemoveTask(); } catch (RuntimeException x) { /* no estaba abierta */ }
    }
    /** De media pantalla a completa. */
    void agrandar() { cerrarTodo(); h.postDelayed(new Runnable() { @Override public void run() { e.menu(); } }, 700); }

    // ---------- Si no se pudo dividir: encima, a la derecha, para no tapar la vuelta que marca Waze ----------
    private void poner() {
        if (panel != null || Principal.visible) return;
        final FrameLayout f = new FrameLayout(e) {
            @Override protected void onSizeChanged(int a, int b, int c, int d) { super.onSizeChanged(a, b, c, d); if (a > 0 && b > 0) { final FrameLayout y = this; post(new Runnable() { @Override public void run() { llenar(y); } }); } }
        };
        WindowManager.LayoutParams l = lugar(0, 0, ancho(W), WindowManager.LayoutParams.MATCH_PARENT); // el alto lo da el estereo: asi no se cortan los botones
        l.gravity = Gravity.TOP | Gravity.RIGHT;
        try { w.addView(f, l); } catch (RuntimeException x) { e.menu(); return; }
        panel = f;
        h.post(vida);
    }
    private void llenar(FrameLayout f) {
        if (f != panel) return;
        f.removeAllViews();
        corta = new Corta(e, e, f, f.getWidth(), f.getHeight(), new Runnable() { @Override public void run() { completa(); } }, new Runnable() { @Override public void run() { quitar(); } });
        velo = new View(e); velo.setBackgroundColor(0xFF000000); velo.setAlpha(0);
        f.addView(velo, new FrameLayout.LayoutParams(-1, -1));
    }
    private final Runnable vida = new Runnable() { @Override public void run() {
        if (panel == null) return;
        if (Principal.visible) { quitar(); return; }
        if (corta != null) {
            corta.vuelta();
            float n = Noche.ahora(Enlazado.p(e).getInt("luz", 0)) ? .5f : 0;
            if (velo.getAlpha() != n) velo.setAlpha(n);
        }
        h.postDelayed(this, 300);
    } };
    void quitar() { h.removeCallbacks(vida); if (panel != null) { quitarVista(panel); panel = null; corta = null; } }
    void todo() { cerrarPregunta(); quitar(); }
    private void quitarVista(View v) { try { w.removeView(v); } catch (RuntimeException x) { /* ya no estaba */ } }

    private View cerrar(Runnable r) { Simbolo s = new Simbolo(e, Simbolo.CERRAR); s.setAlpha(.7f); s.setContentDescription("Quitar"); s.setOnClickListener(Corta.toque(r)); return s; }
    private Button boton(String t, int c, float s, Runnable r) { Button b = new Button(e); b.setText(t); b.setAllCaps(false); b.setTextColor(c == 0xFF19B6D9 ? 0xFF04202A : TEXTO); b.setTypeface(Typeface.DEFAULT_BOLD); b.setTextSize(TypedValue.COMPLEX_UNIT_PX, s * u); b.setBackground(Corta.fondo(c, u)); b.setPadding(0, 0, 0, 0); b.setMinHeight(0); b.setMinimumHeight(0); b.setOnClickListener(Corta.toque(r)); return b; }
    private static void en(FrameLayout f, View v, float x, float y, float a, float b) { Corta.en(f, v, x, y, a, b); }
}

package com.axel.alexia.estereo;

import android.content.res.ColorStateList;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.SystemClock;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.TextView;

/** Sobre Waze o Maps: la pregunta al tocar el circulo, y Alexia ocupando la derecha. El mapa sigue vivo a la izquierda. */
final class Mitad {
    private static final int VIDRIO = 0xE016284E, TEXTO = 0xFFEEF4FF;
    private final Enlazado e;
    private final Handler h;
    private final WindowManager w;
    private final int W, H;
    private final float u;
    private FrameLayout panel, pregunta;
    private Orbe orbe;
    private Simbolo pausa;
    private TextView letrero;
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
        en(f, boton("Dividir pantalla", 0xFF19B6D9, 28, new Runnable() { @Override public void run() { cerrarPregunta(); poner(); } }), 16 * u, 16 * u, 568 * u, 88 * u);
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

    // ---------- Alexia a la derecha ----------
    private void poner() {
        if (panel != null) return;
        final int a = ancho(W);
        final FrameLayout f = new FrameLayout(e);
        orbe = new Orbe(e, true);
        float r = Math.min(a / 2f - 8 * u, (H - 190 * u) / 2) / 1.24f;
        orbe.lugar(a / 2f, 64 * u + r * 1.24f, r, u);
        orbe.setContentDescription("Hablar con Alexia");
        orbe.setOnTouchListener(new View.OnTouchListener() { @Override public boolean onTouch(View v, MotionEvent m) {
            boolean si = orbe.toca(m.getX(), m.getY());
            if (m.getActionMasked() == MotionEvent.ACTION_UP && si) { e.aviso = ""; e.orden("hablar"); }
            return true;
        } });
        en(f, orbe, 0, 0, a, H);
        en(f, boton("Pantalla completa", VIDRIO, 18, new Runnable() { @Override public void run() { completa(); } }), 10 * u, 8 * u, a - 86 * u, 48 * u);
        en(f, cerrar(new Runnable() { @Override public void run() { quitar(); } }), a - 66 * u, 8 * u, 56 * u, 48 * u);
        letrero = new TextView(e); letrero.setTextColor(TEXTO); letrero.setTextSize(TypedValue.COMPLEX_UNIT_PX, 19 * u); letrero.setGravity(Gravity.CENTER); letrero.setMaxLines(2); letrero.setEllipsize(TextUtils.TruncateAt.END); letrero.setShadowLayer(6 * u, 0, u, 0xFF000000);
        en(f, letrero, 10 * u, H - 122 * u, a - 20 * u, 54 * u);
        float[][][] s = {Simbolo.ANTERIOR, Simbolo.PAUSA, Simbolo.SIGUIENTE};
        String[] o = {"anterior", "pausa", "siguiente"};
        float b = (a - 40 * u) / 3;
        for (int i = 0; i < 3; i++) { final String q = o[i]; Simbolo z = new Simbolo(e, s[i]); z.setBackground(fondo(VIDRIO)); z.setContentDescription(q); if (i == 1) pausa = z; z.setOnClickListener(toque(new Runnable() { @Override public void run() { e.aviso = ""; e.orden(q); } })); en(f, z, 10 * u + i * (b + 10 * u), H - 62 * u, b, 54 * u); }
        velo = new View(e); velo.setBackgroundColor(0xFF000000); velo.setAlpha(0); en(f, velo, 0, 0, a, H);
        try { w.addView(f, lugar(W - a, 0, a, H)); } catch (RuntimeException x) { e.menu(); return; }
        panel = f;
        h.post(vida);
    }
    private final Runnable vida = new Runnable() { @Override public void run() {
        if (panel == null) return;
        if (Principal.visible) { quitar(); return; }
        pausa.musica(e.sonando());
        orbe.modo(e.sinSenal ? Orbe.SIN_SENAL : e.modo);
        String t = !e.aviso.isEmpty() ? e.aviso : e.modo != 0 && !e.estado.isEmpty() ? e.estado : e.cancion.isEmpty() ? "" : e.cancion;
        if (!t.contentEquals(letrero.getText())) letrero.setText(t);
        float n = Noche.ahora(Enlazado.p(e).getInt("luz", 0)) ? .5f : 0;
        if (velo.getAlpha() != n) velo.setAlpha(n);
        h.postDelayed(this, 300);
    } };
    void quitar() { h.removeCallbacks(vida); if (panel != null) { quitarVista(panel); panel = null; orbe = null; } }
    void todo() { cerrarPregunta(); quitar(); }
    private void quitarVista(View v) { try { w.removeView(v); } catch (RuntimeException x) { /* ya no estaba */ } }

    private View.OnClickListener toque(final Runnable r) { return new View.OnClickListener() { @Override public void onClick(View v) { r.run(); } }; }
    private RippleDrawable fondo(int c) { GradientDrawable g = new GradientDrawable(); g.setColor(c); g.setCornerRadius(14 * u); g.setStroke(1, 0x33A0CDFF); return new RippleDrawable(ColorStateList.valueOf(0x55FFFFFF), g, null); }
    private View cerrar(Runnable r) { Simbolo s = new Simbolo(e, Simbolo.CERRAR); s.setAlpha(.7f); s.setContentDescription("Quitar"); s.setOnClickListener(toque(r)); return s; }
    private Button boton(String t, int c, float s, Runnable r) { Button b = new Button(e); b.setText(t); b.setAllCaps(false); b.setTextColor(c == 0xFF19B6D9 ? 0xFF04202A : TEXTO); b.setTypeface(Typeface.DEFAULT_BOLD); b.setTextSize(TypedValue.COMPLEX_UNIT_PX, s * u); b.setBackground(fondo(c)); b.setPadding(0, 0, 0, 0); b.setMinHeight(0); b.setMinimumHeight(0); b.setOnClickListener(toque(r)); return b; }
    private static void en(FrameLayout f, View v, float x, float y, float a, float b) { FrameLayout.LayoutParams l = new FrameLayout.LayoutParams(Math.round(a), Math.round(b), Gravity.TOP | Gravity.LEFT); l.leftMargin = Math.round(x); l.topMargin = Math.round(y); f.addView(v, l); }
}

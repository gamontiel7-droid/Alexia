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

/** La pregunta al tocar el circulo, y dividir: Alexia de un lado y el mapa del otro. Si el estereo no deja, Alexia va encima, del lado que se elija. */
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
        // Alexia va a la izquierda y Waze a la derecha, como la quiere Axel.
        if (!Enlazado.p(e).getBoolean("lado_fijo", false)) Enlazado.p(e).edit().putBoolean("lado_fijo", true).putBoolean("izquierda", true).apply();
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
        en(f, boton(seIntenta() ? "Dividir pantalla" : "Alexia junto al mapa", 0xFF19B6D9, 28, new Runnable() { @Override public void run() { dividir(); } }), 16 * u, 16 * u, 568 * u, 88 * u);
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
        cerrarPregunta(); quitar();
        if (!seIntenta()) { poner(); return; }
        partir(++intento, 1);
    }
    static final int VECES = 3;
    /** Este estereo a veces tarda: se le espera, y si no salio se intenta otra vez antes de rendirse. */
    private void partir(final int mio, final int vez) {
        cerrarMenu();
        acomodando = SystemClock.elapsedRealtime() + 25000; anchoAntes = -1;
        h.postDelayed(new Runnable() { @Override public void run() {
            if (mio != intento) return;
            try {
                Bundle b = ActivityOptions.makeBasic().toBundle();
                int l = 0; // del lado izquierdo
                if (Build.VERSION.SDK_INT >= 28) { b.putInt("android.activity.windowingMode", 3); b.putInt("android:activity.splitScreenCreateMode", l); }
                else { b.putInt("android.activity.launchStackId", 3); b.putInt("android:activity.dockCreateMode", l); } // asi se llamaba en Android 7 y 8
                e.startActivity(new Intent(e, Principal.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), b);
            } catch (RuntimeException x) { noSePudo(); return; }
            esperar(mio, vez, SystemClock.elapsedRealtime() + 6000);
        } }, 500 + 900 * (vez - 1));
    }
    private void esperar(final int mio, final int vez, final long hasta) {
        h.postDelayed(new Runnable() { @Override public void run() {
            if (mio != intento) return;
            if (!dividida()) { if (SystemClock.elapsedRealtime() < hasta) esperar(mio, vez, hasta); else otra(mio, vez); return; }
            h.postDelayed(new Runnable() { @Override public void run() {
                if (mio != intento) return;
                e.alLado(e.ultima);
                h.postDelayed(new Runnable() { @Override public void run() { acomodar(mio, 3); } }, 2600);
                // Una app que no acepta media pantalla deshace la division.
                h.postDelayed(new Runnable() { @Override public void run() { if (mio != intento) return; if (dividida()) Enlazado.p(e).edit().putBoolean("si_divide", true).apply(); else if (!siguePartida()) otra(mio, vez); } }, 6500);
            } }, 700);
        } }, 300);
    }
    private void otra(int mio, int vez) { if (sigue(vez)) partir(mio, vez + 1); else noSePudo(); }
    static boolean sigue(int vez) { return vez < VECES; }
    /** Si ya lo logro alguna vez, una falla no lo condena: la siguiente se vuelve a intentar. */
    static boolean conviene(boolean yaPudo, int falloEn, int version) { return yaPudo || falloEn != version; }
    private boolean izquierda() { return Enlazado.p(e).getBoolean("izquierda", true); }
    private boolean seIntenta() { return Build.VERSION.SDK_INT >= 24 && permitido() && conviene(Enlazado.p(e).getBoolean("si_divide", false) || Enlazado.p(e).getInt("linea", 0) > 0, Enlazado.p(e).getInt("no_divide", 0), version()); }
    /** Lo que trae puesto de fabrica el estereo: si las dos ventanas estan apagadas ahi, ninguna app puede prenderlas. */
    static boolean permitido() {
        String[] n = {"config_supportsMultiWindow", "config_supportsSplitScreenMultiWindow"};
        for (String x : n) try {
            android.content.res.Resources r = android.content.res.Resources.getSystem();
            int id = r.getIdentifier(x, "bool", "android");
            if (id != 0 && !r.getBoolean(id)) return false;
        } catch (RuntimeException z) { /* no se sabe: se intenta */ }
        Enlazado k = Enlazado.actual;
        return k == null || !((ActivityManager) k.getSystemService(android.content.Context.ACTIVITY_SERVICE)).isLowRamDevice();
    }
    static String diagnostico() {
        Enlazado k = Enlazado.actual;
        String s = Build.VERSION.SDK_INT < 24 || !permitido() ? "apagadas de fábrica" : k != null && Enlazado.p(k).getInt("no_divide", 0) == Actualizador.actual(k) ? "permitidas, pero no se logró" : "permitidas";
        String bt;
        try { android.bluetooth.BluetoothAdapter a = android.bluetooth.BluetoothAdapter.getDefaultAdapter(); bt = a == null ? "no lo deja usar" : a.isEnabled() ? "prendido" : "apagado"; } catch (RuntimeException x) { bt = "no lo deja usar"; }
        return "Dos ventanas: " + s + " · Red privada: " + (k == null || !Entrar.sirve(k) ? "no la trae" : !Entrar.permiso(k) ? "falta permiso" : "sí") + " · Spotify: " + (k == null || !Mando.permitido(k) ? "falta permiso" : "listo") + " · Bluetooth: " + bt + " · Android " + Build.VERSION.RELEASE + " (" + Build.VERSION.SDK_INT + ")";
    }
    void otroLado() {
        Enlazado.p(e).edit().putBoolean("izquierda", !izquierda()).apply();
        if (panel != null) { quitar(); poner(); }
    }
    private int intento = 0; // si Axel la cierra o la agranda, ya no se revisa
    void cerrarTodo() { intento++; cerrarMenu(); }
    private long partidaHasta = 0;
    /** Alexia puede estar tapada en su mitad: se recuerda que hace poco estaba dividida. */
    boolean siguePartida() { return SystemClock.elapsedRealtime() < partidaHasta; }
    void vista() { if (dividida()) partidaHasta = SystemClock.elapsedRealtime() + 8000; }

    // El tamaño que dejo Axel, para ponerlo igual la siguiente vez.
    private long acomodando = 0;
    private int anchoAntes = -1;
    private long anchoHora = 0;
    static boolean parecido(int a, int b, int total) { return Math.abs(a - b) <= total * .02f; }
    /** La llama la pantalla seguido. Solo guarda cuando el lleva 2 segundos sin mover la linea. */
    void tamano(int ancho) {
        long t = SystemClock.elapsedRealtime();
        if (!dividida() || ancho <= 0) { anchoAntes = -1; return; }
        if (ancho != anchoAntes) { if (anchoAntes < 0 && t > acomodando) { acomodando = t + 25000; final int mio = intento; h.postDelayed(new Runnable() { @Override public void run() { acomodar(mio, 3); } }, 3000); } anchoAntes = ancho; anchoHora = t; return; }
        if (t < acomodando || t - anchoHora < 2000) return;
        int g = Enlazado.p(e).getInt("linea", 0);
        if (!parecido(g, ancho, W)) Enlazado.p(e).edit().putInt("linea", ancho).apply();
    }
    private void acomodar(final int mio, final int veces) {
        final Principal p = Principal.esta;
        final int g = Enlazado.p(e).getInt("linea", 0);
        if (mio != intento || p == null || !dividida()) return;
        int a = p.ancho();
        if (g <= 0 || veces == 0 || parecido(g, a, W) || !e.lineaLista()) { acomodando = SystemClock.elapsedRealtime() + 1500; return; }
        int[] l = p.lugar();
        int m = Math.round(5 * e.getResources().getDisplayMetrics().density); // la mitad del grueso de la linea
        e.moverLinea(l[0] + a + m, l[0] + g + m, l[1] + p.alto() / 2);
        h.postDelayed(new Runnable() { @Override public void run() { acomodar(mio, veces - 1); } }, 1900 + Math.abs(g - a) * 8);
    }
    static boolean dividida() { Principal p = Principal.esta; return p != null && Build.VERSION.SDK_INT >= 24 && p.isInMultiWindowMode(); }
    private int version() { return Actualizador.actual(e); }
    private void noSePudo() {
        Enlazado.p(e).edit().putInt("no_divide", version()).apply();
        cerrarMenu();
        h.postDelayed(new Runnable() { @Override public void run() {
            poner();
            android.widget.Toast.makeText(e, seIntenta() ? "El estéreo tardó en dividir. Toca “Dividir pantalla” para intentar otra vez." : "Este estéreo no dejó dividir solo. Pongo a Alexia encima.", android.widget.Toast.LENGTH_LONG).show();
        } }, 700);
    }
    /** Quita a Alexia de su mitad; la otra app regresa a pantalla completa. */
    void cerrarMenu() {
        if (Build.VERSION.SDK_INT < 21) return;
        try { for (ActivityManager.AppTask t : ((ActivityManager) e.getSystemService(android.content.Context.ACTIVITY_SERVICE)).getAppTasks()) t.finishAndRemoveTask(); } catch (RuntimeException x) { /* no estaba abierta */ }
    }
    /** De media pantalla a completa. */
    void agrandar() { cerrarTodo(); h.postDelayed(new Runnable() { @Override public void run() { e.menu(); } }, 700); }

    // ---------- Si no se pudo dividir: encima. A la izquierda empieza mas abajo, para no tapar la vuelta que marca Waze ----------
    /** Waze escribe la vuelta en la quinta parte de arriba, del lado izquierdo. */
    static int alto(int total) { return Math.round(total * .77f); }
    private int libre = 0; // alto que de verdad deja usar el estereo

    private void poner() {
        if (panel != null || Principal.visible) return;
        final FrameLayout f = new FrameLayout(e) {
            @Override protected void onSizeChanged(int a, int b, int c, int d) { super.onSizeChanged(a, b, c, d); if (a > 0 && b > 0) { final FrameLayout y = this; post(new Runnable() { @Override public void run() { llenar(y); } }); } }
        };
        // El alto lo da el estereo: asi no se cortan los botones.
        WindowManager.LayoutParams l = lugar(0, 0, ancho(W), izquierda() && libre > 0 ? alto(libre) : WindowManager.LayoutParams.MATCH_PARENT);
        l.gravity = izquierda() ? Gravity.BOTTOM | Gravity.LEFT : Gravity.TOP | Gravity.RIGHT;
        try { w.addView(f, l); } catch (RuntimeException x) { e.menu(); return; }
        panel = f;
        h.post(vida);
    }
    private void llenar(FrameLayout f) {
        if (f != panel) return;
        WindowManager.LayoutParams l = (WindowManager.LayoutParams) f.getLayoutParams();
        if (l.height == WindowManager.LayoutParams.MATCH_PARENT) {
            libre = f.getHeight();
            if (izquierda()) { l.height = alto(libre); try { w.updateViewLayout(f, l); return; } catch (RuntimeException x) { /* se queda completa */ } }
        }
        f.removeAllViews();
        corta = new Corta(e, e, f, f.getWidth(), f.getHeight(), new Runnable() { @Override public void run() { if (seIntenta()) dividir(); else completa(); } }, new Runnable() { @Override public void run() { quitar(); } }, new Runnable() { @Override public void run() { otroLado(); } });
        if (seIntenta()) corta.dividir();
        velo = new View(e); velo.setBackgroundColor(0xFF000000); velo.setAlpha(0);
        f.addView(velo, new FrameLayout.LayoutParams(-1, -1));
    }
    private final Runnable vida = new Runnable() { @Override public void run() {
        if (panel == null) return;
        if (Principal.visible) { quitar(); return; }
        if (corta != null) {
            corta.vuelta();
            float n = Noche.ahora(Enlazado.p(e).getInt("luz", 0)) ? Noche.VELO : 0;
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

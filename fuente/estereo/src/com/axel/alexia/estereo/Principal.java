package com.axel.alexia.estereo;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/** Pantalla del estereo: conectar con un boton y controles grandes. */
public final class Principal extends Activity {
    static volatile boolean visible;
    static volatile Principal esta;
    static volatile String pendiente = "";
    private static final int NORMAL = 0xFF14233F, TEXTO = 0xFFEEF4FF, SUAVE = 0xFFB6C5DE, AZUL = 0xFF19B6D9, OSCURO = 0xFF04202A;
    private final Handler h = new Handler(Looper.getMainLooper());
    private LinearLayout raiz;
    private TextView arriba, abajo;
    private Button dj, remix;
    private Orbe orbe;
    private String vista = "";
    private Button actualizar;
    private int acAntes = -1, djAntes = -1, rxAntes = -1;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        raiz = new LinearLayout(this);
        raiz.setOrientation(LinearLayout.VERTICAL);
        raiz.setPadding(dp(10), dp(8), dp(10), dp(10));
        raiz.setBackgroundColor(0xFF0B1220);
        setContentView(raiz);
    }
    @Override protected void onResume() {
        super.onResume();
        visible = true;
        esta = this;
        vista = "";
        try { Enlazado.encender(this); } catch (RuntimeException e) { /* se intenta en la vuelta */ }
        h.post(refresco);
    }
    @Override protected void onPause() { super.onPause(); visible = false; esta = null; h.removeCallbacks(refresco); }

    private final Runnable refresco = new Runnable() { @Override public void run() {
        Enlazado e = Enlazado.actual;
        String v = e == null ? "buscando" : e.fase == Enlazado.LISTO || e.fase == Enlazado.SOLO ? "listo" : e.fase == Enlazado.ELEGIR ? "elegir" + e.telefonos : e.fase == Enlazado.PERMISO ? "permiso" + e.numero : "buscando";
        if (v.equals("listo") && raiz.getWidth() == 0) { h.postDelayed(this, 50); return; }
        if (v.equals("listo")) v += raiz.getWidth() + "x" + raiz.getHeight() + Enlazado.puede(Principal.this) + e.nombre;
        if (!v.equals(vista)) { vista = v; pintar(e, v.startsWith("listo") ? "listo" : v); }
        if (v.startsWith("listo")) {
            poner(arriba, e.sinSenal ? "Perdí el teléfono. Reconectando…" : !e.aviso.isEmpty() ? e.aviso : e.modo == 0 && e.estado.startsWith("Di ") ? "" : e.estado);
            poner(abajo, e.cancion.isEmpty() ? "" : "Suena: " + e.cancion);
            if (!Actualizador.aviso().isEmpty()) poner(arriba, Actualizador.aviso());
            orbe.modo(e.sinSenal ? Orbe.SIN_SENAL : e.modo);
            if (djAntes != (e.dj ? 1 : 0)) { djAntes = e.dj ? 1 : 0; dj.setBackground(fondo(e.dj ? 0xFF6C3BD1 : VIDRIO)); }
            if (rxAntes != (e.remix ? 1 : 0)) { rxAntes = e.remix ? 1 : 0; remix.setBackground(fondo(e.remix ? 0xFF6C3BD1 : VIDRIO)); }
            if (punto != null) {
                Senal.medir(Solo.hayRed(Principal.this), android.os.SystemClock.elapsedRealtime());
                if (Senal.estado != puntoAntes) { puntoAntes = Senal.estado; ((GradientDrawable) punto.getBackground()).setColor(Senal.color(puntoAntes)); punto.setContentDescription(Senal.nombre(puntoAntes)); }
            }
            if (!pendiente.isEmpty()) { String d = pendiente; pendiente = ""; e.aviso = ""; e.navegar(d); }
        }
        if (vista.startsWith("elegir") && subtitulo != null) poner(subtitulo, !Actualizador.aviso().isEmpty() ? Actualizador.aviso() : !e.aviso.isEmpty() ? e.aviso : e.buscando ? "Buscando teléfonos con Alexia…" : e.telefonos.isEmpty() ? "No encontré teléfonos. Deben estar en la misma red WiFi, con Alexia encendida." : "Toca el que quieras usar");
        if (actualizar != null) { poner(actualizar, Actualizador.textoBoton(Principal.this)); int c = Actualizador.hay(Principal.this) ? 1 : 0; if (c != acAntes) { acAntes = c; if (vista.startsWith("listo")) actualizar.setVisibility(c == 1 ? View.VISIBLE : View.GONE); actualizar.setBackground(fondo(c == 1 ? 0xFFFFB703 : NORMAL)); actualizar.setTextColor(c == 1 ? OSCURO : SUAVE); } }
        h.postDelayed(this, 300);
    } };

    private void poner(TextView t, String s) { if (!s.contentEquals(t.getText())) t.setText(s); }

    private Button nuevoActualizar() { acAntes = -1; actualizar = boton("", NORMAL, SUAVE, 18, new Runnable() { @Override public void run() { Actualizador.todo(Principal.this); } }); return actualizar; }

    private void pintar(final Enlazado e, String v) {
        raiz.removeAllViews();
        actualizar = null;
        punto = null;
        subtitulo = null;
        raiz.setPadding(dp(10), dp(8), dp(10), dp(10));
        if (v.equals("listo")) { djAntes = rxAntes = -1; controles(e); return; }
        if (v.startsWith("elegir")) { menu(e); return; }
        if (v.startsWith("permiso")) {
            raiz.addView(texto("En tu teléfono " + e.nombre + " toca Permitir", 28, TEXTO));
            TextView n = texto(e.numero, 72, 0xFFFFB703);
            n.setTypeface(Typeface.DEFAULT_BOLD);
            n.setGravity(Gravity.CENTER);
            raiz.addView(n, fila());
            raiz.addView(texto("Debe salir este mismo número. Solo se hace una vez.", 22, SUAVE));
            raiz.addView(boton("Cancelar", NORMAL, TEXTO, 22, new Runnable() { @Override public void run() { e.menuTelefonos(); } }), fila());
            return;
        }
        raiz.addView(texto("Buscando tu teléfono…", 32, TEXTO));
        raiz.addView(texto("Los dos deben estar en la misma red WiFi. Si no aparece, entro sola a este estéreo.", 22, SUAVE));
        if (e == null) return;
        raiz.addView(boton("Usar solo este estéreo", AZUL, OSCURO, 30, new Runnable() { @Override public void run() { e.usarSolo(true); } }), new LinearLayout.LayoutParams(-1, 0, 2));
        raiz.addView(boton("Ver opciones", NORMAL, TEXTO, 22, new Runnable() { @Override public void run() { e.menuTelefonos(); } }), fila());
    }

    /** Sale al tocar el nombre de arriba: telefonos a la izquierda y opciones a la derecha. */
    private void menu(final Enlazado e) {
        subtitulo = texto("", 20, SUAVE);
        raiz.addView(texto("¿Con qué quieres usar a Alexia?", 28, TEXTO));
        raiz.addView(subtitulo);
        LinearLayout f = new LinearLayout(this), a = new LinearLayout(this), b = new LinearLayout(this);
        a.setOrientation(LinearLayout.VERTICAL); b.setOrientation(LinearLayout.VERTICAL);
        String siempre = Enlazado.p(this).getString("siempre", "");
        boolean solo = Enlazado.p(this).getBoolean("solo", false);
        a.addView(boton((solo ? "✔ " : "") + "Solo este estéreo", solo ? AZUL : NORMAL, solo ? OSCURO : TEXTO, 24, new Runnable() { @Override public void run() { e.usarSolo(true); } }), fila());
        List<Red.Telefono> l = e.telefonos;
        for (int i = 0; i < l.size() && i < 4; i++) {
            final Red.Telefono t = l.get(i);
            boolean ya = !solo && t.id.equals(siempre);
            a.addView(boton((ya ? "✔ " : "") + t.nombre, ya ? AZUL : NORMAL, ya ? OSCURO : TEXTO, 24, new Runnable() { @Override public void run() { e.aviso = ""; e.elegir(t); } }), fila());
        }
        b.addView(boton("Buscar otra vez", NORMAL, TEXTO, 22, new Runnable() { @Override public void run() { e.menuTelefonos(); } }), fila());
        b.addView(nuevoActualizar(), fila());
        b.addView(boton("Abrir WiFi", NORMAL, TEXTO, 22, new Runnable() { @Override public void run() { try { startActivity(new Intent(Settings.ACTION_WIFI_SETTINGS)); } catch (RuntimeException x) { e.aviso = "Este estéreo no abrió el WiFi"; } } }), fila());
        b.addView(boton("Regresar", NORMAL, TEXTO, 22, new Runnable() { @Override public void run() { e.regresar(); } }), fila());
        f.addView(a, new LinearLayout.LayoutParams(0, -1, 3)); f.addView(b, new LinearLayout.LayoutParams(0, -1, 2));
        raiz.addView(f, new LinearLayout.LayoutParams(-1, 0, 1));
    }
    private TextView subtitulo;

    @Override public void onRequestPermissionsResult(int c, String[] p, int[] r) {
        super.onRequestPermissionsResult(c, p, r);
        Enlazado e = Enlazado.actual;
        if (c != 3 || e == null) return;
        if (r.length > 0 && r[0] == android.content.pm.PackageManager.PERMISSION_GRANTED) e.orden("hablar"); else e.aviso = "Sin el micrófono no puedo escucharte";
    }

    /** Aurora de fondo, circulo grande al centro, musica abajo y botones en la orilla derecha. Mismas medidas que estereo.html. */
    private void controles(final Enlazado e) {
        final int W = raiz.getWidth(), H = raiz.getHeight();
        raiz.setPadding(0, 0, 0, 0);
        android.widget.FrameLayout f = new android.widget.FrameLayout(this);
        raiz.addView(f, new LinearLayout.LayoutParams(-1, -1));
        float u = Math.min(W / 1024f, H / 456f);
        orbe = new Orbe(this, true);
        orbe.lugar(W / 2f, 198 * u, 128 * u, u);
        orbe.setContentDescription("Hablar con Alexia");
        orbe.setOnTouchListener(new View.OnTouchListener() { @Override public boolean onTouch(View v, android.view.MotionEvent m) {
            boolean si = orbe.toca(m.getX(), m.getY());
            if (m.getActionMasked() == android.view.MotionEvent.ACTION_DOWN) return si;
            if (m.getActionMasked() == android.view.MotionEvent.ACTION_UP && si) { e.aviso = ""; e.orden("hablar"); }
            return true;
        } });
        en(f, orbe, 0, 0, W, H);
        // Arriba a la izquierda: el telefono conectado. Tocarlo es cambiar de telefono.
        Button tel = boton(e.nombre.isEmpty() ? "Elegir teléfono" : e.nombre, VIDRIO, 0xFFDBE9FF, 0, new Runnable() { @Override public void run() { e.menuTelefonos(); } });
        px(tel, 20 * u); tel.setSingleLine(true); tel.setEllipsize(TextUtils.TruncateAt.END); tel.setPadding(Math.round(12 * u), 0, Math.round(12 * u), 0); en(f, tel, 10 * u, 8 * u, 220 * u, 48 * u);
        // Señal de internet: verde buena, amarillo lenta, rojo sin internet.
        punto = new View(this);
        GradientDrawable pg = new GradientDrawable();
        pg.setShape(GradientDrawable.OVAL); pg.setColor(Senal.color(Senal.estado)); pg.setStroke(Math.max(1, Math.round(2 * u)), 0x66FFFFFF);
        punto.setBackground(pg);
        puntoAntes = Senal.estado;
        en(f, punto, 242 * u, 21 * u, 22 * u, 22 * u);
        arriba = texto("", 0, TEXTO); arriba.setTypeface(Typeface.DEFAULT_BOLD); arriba.setMaxLines(4); arriba.setEllipsize(TextUtils.TruncateAt.END); arriba.setShadowLayer(6 * u, 0, u, 0xFF000000); px(arriba, 25 * u);
        en(f, arriba, 8 * u, 62 * u, 285 * u, 122 * u);
        abajo = texto("", 0, SUAVE); abajo.setMaxLines(3); abajo.setEllipsize(TextUtils.TruncateAt.END); abajo.setShadowLayer(6 * u, 0, u, 0xFF000000); px(abajo, 21 * u);
        en(f, abajo, 8 * u, 284 * u, 285 * u, 88 * u);
        // Solo aparece cuando hay version nueva.
        Button ac = nuevoActualizar(); px(ac, 18 * u); ac.setPadding(0, 0, 0, 0); ac.setVisibility(View.GONE); en(f, ac, 10 * u, H - 66 * u, 200 * u, 56 * u);
        if (!Enlazado.puede(this)) {
            Button per = boton("Dar permiso para abrir mapas solos", 0xFFFFB703, OSCURO, 0, new Runnable() { @Override public void run() {
                try { startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName()))); } catch (RuntimeException x) { e.aviso = "Este estéreo no tiene esa opción"; }
            } });
            px(per, 17 * u); per.setMaxLines(2); en(f, per, 10 * u, H - 130 * u, 270 * u, 58 * u);
        }
        remix = orden(e, "Remix", "remix", VIDRIO, TEXTO, 0);
        dj = orden(e, "DJ", "dj", VIDRIO, TEXTO, 0);
        Button prod = boton("Productividad", VIDRIO, TEXTO, 0, new Runnable() { @Override public void run() { e.aviso = ""; e.productividad(); } });
        Button[] c = {remix, dj, aqui(e, "Maps", "maps"), aqui(e, "Waze", "waze"), aqui(e, "Spotify", "spotify"), prod};
        float a = (H - 56 * u) / 6;
        for (int k = 0; k < 6; k++) { px(c[k], (k == 5 ? 18 : 23) * u); c[k].setPadding(0, 0, 0, 0); en(f, c[k], W - 136 * u, 8 * u + k * (a + 8 * u), 128 * u, a); }
        float[][][] s = {Simbolo.ANTERIOR, Simbolo.PAUSA, Simbolo.SIGUIENTE};
        String[] n = {"Anterior", "Pausa", "Siguiente"};
        for (int k = 0; k < 3; k++) en(f, simbolo(e, s[k], n[k], fondo(VIDRIO)), W / 2f - 160 * u + k * 112 * u, H - 68 * u, 96 * u, 60 * u);
        GradientDrawable r = new GradientDrawable();
        r.setShape(GradientDrawable.OVAL); r.setColor(0xE0B3261E);
        en(f, simbolo(e, Simbolo.CERRAR, "Cancelar", new RippleDrawable(ColorStateList.valueOf(0x55FFFFFF), r, null)), 10 * u, (H - 75 * u) / 2, 75 * u, 75 * u);
    }
    private View punto;
    private int puntoAntes = -1;
    private static final int VIDRIO = 0xBD16284E;
    private View simbolo(final Enlazado e, float[][] forma, final String nombre, android.graphics.drawable.Drawable fondo) {
        Simbolo v = new Simbolo(this, forma);
        v.setBackground(fondo);
        v.setContentDescription(nombre);
        v.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View x) { e.aviso = ""; e.orden(nombre.toLowerCase(java.util.Locale.ROOT)); } });
        return v;
    }

    private Button aqui(final Enlazado e, String t, final String z) { return boton(t, VIDRIO, TEXTO, 0, new Runnable() { @Override public void run() { e.aviso = ""; e.hacer(z); } }); }
    private void px(TextView t, float s) { t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, s); }
    private void en(android.widget.FrameLayout f, View v, float x, float y, float w, float h) {
        android.widget.FrameLayout.LayoutParams l = new android.widget.FrameLayout.LayoutParams(Math.round(w), Math.round(h), Gravity.TOP | Gravity.LEFT);
        l.leftMargin = Math.round(x); l.topMargin = Math.round(y);
        f.addView(v, l);
    }

    private Button orden(final Enlazado e, String t, final String o, int f, int c, int s) { return boton(t, f, c, s, new Runnable() { @Override public void run() { e.aviso = ""; e.orden(o); } }); }
    private LinearLayout.LayoutParams fila() { return fila(1); }
    private LinearLayout.LayoutParams fila(int peso) { LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, 0, peso); p.setMargins(dp(5), dp(5), dp(5), dp(5)); return p; }
    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
    private TextView texto(String s, int t, int c) { TextView v = new TextView(this); v.setText(s); v.setTextSize(t); v.setTextColor(c); v.setPadding(dp(6), dp(2), dp(6), dp(2)); return v; }
    private RippleDrawable fondo(int c) { GradientDrawable g = new GradientDrawable(); g.setColor(c); g.setCornerRadius(dp(14)); if (c == VIDRIO) g.setStroke(1, 0x33A0CDFF); return new RippleDrawable(ColorStateList.valueOf(0x55FFFFFF), g, null); }
    private Button boton(String t, int f, int c, int s, final Runnable r) {
        Button b = new Button(this);
        b.setText(t); b.setAllCaps(false); b.setTextSize(s); b.setTextColor(c); b.setTypeface(Typeface.DEFAULT_BOLD); b.setBackground(fondo(f));
        b.setMinHeight(0); b.setMinimumHeight(0); b.setPadding(dp(12), 0, dp(12), 0);
        b.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { r.run(); } });
        return b;
    }
}

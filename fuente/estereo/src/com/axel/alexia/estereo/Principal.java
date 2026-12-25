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
        String v = e == null ? "buscando" : e.fase == Enlazado.LISTO ? "listo" : e.fase == Enlazado.ELEGIR ? "elegir" + e.telefonos : e.fase == Enlazado.PERMISO ? "permiso" + e.numero : e.fase == Enlazado.NADA ? "nada" : "buscando";
        if (v.equals("listo") && raiz.getWidth() == 0) { h.postDelayed(this, 50); return; }
        if (v.equals("listo")) v += raiz.getWidth() + "x" + raiz.getHeight() + Enlazado.puede(Principal.this);
        if (!v.equals(vista)) { vista = v; pintar(e, v.startsWith("listo") ? "listo" : v); }
        if (v.startsWith("listo")) {
            poner(arriba, e.sinSenal ? "Perdí el teléfono. Reconectando…" : !e.aviso.isEmpty() ? e.aviso : e.estado);
            poner(abajo, e.cancion.isEmpty() ? "Conectado a " + e.nombre : "Suena: " + e.cancion);
            if (!Actualizador.aviso().isEmpty()) poner(arriba, Actualizador.aviso());
            orbe.modo(e.sinSenal ? Orbe.SIN_SENAL : e.modo);
            if (djAntes != (e.dj ? 1 : 0)) { djAntes = e.dj ? 1 : 0; dj.setBackground(fondo(e.dj ? 0xFF6C3BD1 : NORMAL)); }
            if (rxAntes != (e.remix ? 1 : 0)) { rxAntes = e.remix ? 1 : 0; remix.setBackground(fondo(e.remix ? 0xFF6C3BD1 : NORMAL)); }
            if (!pendiente.isEmpty()) { String d = pendiente; pendiente = ""; e.aviso = ""; e.navegar(d); }
        }
        if (actualizar != null) { poner(actualizar, Actualizador.textoBoton(Principal.this)); int c = Actualizador.hay(Principal.this) ? 1 : 0; if (c != acAntes) { acAntes = c; actualizar.setBackground(fondo(c == 1 ? 0xFFFFB703 : NORMAL)); actualizar.setTextColor(c == 1 ? OSCURO : SUAVE); } }
        h.postDelayed(this, 300);
    } };

    private void poner(TextView t, String s) { if (!s.contentEquals(t.getText())) t.setText(s); }

    private Button nuevoActualizar() { acAntes = -1; actualizar = boton("", NORMAL, SUAVE, 18, new Runnable() { @Override public void run() { Actualizador.todo(Principal.this); } }); return actualizar; }

    private void pintar(final Enlazado e, String v) {
        raiz.removeAllViews();
        actualizar = null;
        raiz.setPadding(dp(10), dp(8), dp(10), dp(10));
        if (v.equals("listo")) { djAntes = rxAntes = -1; controles(e); return; }
        if (v.startsWith("elegir")) {
            List<Red.Telefono> l = e.telefonos;
            raiz.addView(texto(l.isEmpty() ? "No hay teléfonos" : "Elige el teléfono que quieres conectar", 28, TEXTO));
            if (!e.aviso.isEmpty()) raiz.addView(texto(e.aviso, 20, SUAVE));
            for (final Red.Telefono t : l) raiz.addView(boton(t.nombre, AZUL, OSCURO, 28, new Runnable() { @Override public void run() { e.aviso = ""; e.elegir(t); } }), fila());
            raiz.addView(boton("Buscar otra vez", NORMAL, TEXTO, 22, new Runnable() { @Override public void run() { e.conectar("?"); } }), fila());
            return;
        }
        if (v.startsWith("permiso")) {
            raiz.addView(texto("En tu teléfono " + e.nombre + " toca Permitir", 28, TEXTO));
            TextView n = texto(e.numero, 72, 0xFFFFB703);
            n.setTypeface(Typeface.DEFAULT_BOLD);
            n.setGravity(Gravity.CENTER);
            raiz.addView(n, fila());
            raiz.addView(texto("Debe salir este mismo número. Solo se hace una vez.", 22, SUAVE));
            raiz.addView(boton("Cancelar", NORMAL, TEXTO, 22, new Runnable() { @Override public void run() { e.conectar("?"); } }), fila());
            return;
        }
        boolean nada = v.equals("nada");
        raiz.addView(texto(nada ? "No encuentro tu teléfono" : "Buscando tu teléfono…", 32, TEXTO));
        raiz.addView(texto(nada ? "Revisa que los dos estén en la misma red WiFi y que Alexia esté encendida." : "Los dos deben estar en la misma red WiFi.", 22, SUAVE));
        raiz.addView(boton("Conectar al teléfono", AZUL, OSCURO, 34, new Runnable() { @Override public void run() { if (e == null) Enlazado.encender(Principal.this); else e.conectar(Enlazado.p(Principal.this).getString("siempre", "")); } }), new LinearLayout.LayoutParams(-1, 0, 2));
        raiz.addView(boton("Abrir WiFi", NORMAL, TEXTO, 22, new Runnable() { @Override public void run() { try { startActivity(new Intent(Settings.ACTION_WIFI_SETTINGS)); } catch (RuntimeException x) { /* sin esa pantalla */ } } }), fila());
        raiz.addView(nuevoActualizar(), fila());
    }

    /** Circulo al centro, musica abajo, botones chicos a la derecha y volumen pegado a la orilla. Mismas medidas que estereo.html. */
    private void controles(final Enlazado e) {
        final int W = raiz.getWidth(), H = raiz.getHeight();
        raiz.setPadding(0, 0, 0, 0);
        android.widget.FrameLayout f = new android.widget.FrameLayout(this);
        raiz.addView(f, new LinearLayout.LayoutParams(-1, -1));
        float u = Math.min(W / 1024f, H / 456f), B = H - 92 * u;
        orbe = new Orbe(this, true);
        orbe.setContentDescription("Hablar con Alexia");
        orbe.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { e.aviso = ""; e.orden("hablar"); } });
        en(f, orbe, W / 2f - 168 * u, 2 * u, 336 * u, B - 6 * u);
        arriba = texto("", 0, TEXTO); arriba.setTypeface(Typeface.DEFAULT_BOLD); arriba.setMaxLines(3); arriba.setEllipsize(TextUtils.TruncateAt.END); px(arriba, 28 * u);
        en(f, arriba, 12 * u, 66 * u, 330 * u, 118 * u);
        abajo = texto("", 0, SUAVE); abajo.setMaxLines(3); abajo.setEllipsize(TextUtils.TruncateAt.END); px(abajo, 21 * u);
        en(f, abajo, 12 * u, 190 * u, 330 * u, 90 * u);
        Button tel = boton("Teléfono", NORMAL, SUAVE, 0, new Runnable() { @Override public void run() { Enlazado.p(Principal.this).edit().remove("siempre").apply(); e.conectar("?"); } });
        px(tel, 18 * u); en(f, tel, 8 * u, 8 * u, 130 * u, 48 * u);
        Button ac = nuevoActualizar(); px(ac, 18 * u); ac.setPadding(0, 0, 0, 0); en(f, ac, 146 * u, 8 * u, 180 * u, 48 * u);
        if (!Enlazado.puede(this)) {
            Button per = boton("Dar permiso para abrir mapas solos", 0xFFFFB703, OSCURO, 0, new Runnable() { @Override public void run() {
                try { startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName()))); } catch (RuntimeException x) { e.aviso = "Este estéreo no tiene esa opción"; }
            } });
            px(per, 18 * u); per.setMaxLines(2); en(f, per, 8 * u, 290 * u, 270 * u, 62 * u);
        }
        dj = orden(e, "DJ", "dj", NORMAL, TEXTO, 0);
        remix = orden(e, "Remix", "remix", NORMAL, TEXTO, 0);
        Button gastos = boton("Productividad", NORMAL, TEXTO, 0, new Runnable() { @Override public void run() {
            try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://productividad-axelrod.pages.dev"))); } catch (RuntimeException x) { e.aviso = "No pude abrir Productividad"; } } });
        Button[] c = {dj, remix, aqui(e, "Waze", "waze"), aqui(e, "Maps", "maps"), aqui(e, "Spotify", "spotify"), gastos};
        for (int k = 0; k < 6; k++) { px(c[k], (k == 5 ? 15 : 21) * u); c[k].setPadding(0, 0, 0, 0); en(f, c[k], W - 340 * u + (k % 2) * 120 * u, 8 * u + (k / 2) * 86 * u, 112 * u, 78 * u); }
        for (int k = 0; k < 2; k++) {
            final boolean sube = k == 0;
            Button b = boton(sube ? "Vol +" : "Vol −", NORMAL, TEXTO, 0, new Runnable() { @Override public void run() { e.aviso = ""; if (e.musicaAqui) e.volumen(sube); else e.orden(sube ? "sube" : "baja"); } });
            px(b, 27 * u); b.setPadding(0, 0, 0, 0); en(f, b, W - 100 * u, 8 * u + k * (H - 8 * u) / 2, 92 * u, (H - 8 * u) / 2 - 8 * u);
        }
        String[][] m = {{"Anterior", "anterior"}, {"Pausa", "pausa"}, {"Siguiente", "siguiente"}};
        for (int k = 0; k < 3; k++) { Button b = orden(e, m[k][0], m[k][1], NORMAL, TEXTO, 0); px(b, 23 * u); b.setPadding(0, 0, 0, 0); en(f, b, W / 2f - 235 * u + k * 160 * u, B, 150 * u, 84 * u); }
        Button x = orden(e, "Cancelar", "cancelar", 0xFFB3261E, TEXTO, 0); px(x, 22 * u); en(f, x, 8 * u, B, 150 * u, 84 * u);
    }

    private Button aqui(final Enlazado e, String t, final String z) { return boton(t, NORMAL, TEXTO, 0, new Runnable() { @Override public void run() { e.aviso = ""; e.hacer(z); } }); }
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
    private RippleDrawable fondo(int c) { GradientDrawable g = new GradientDrawable(); g.setColor(c); g.setCornerRadius(dp(14)); return new RippleDrawable(ColorStateList.valueOf(0x55FFFFFF), g, null); }
    private Button boton(String t, int f, int c, int s, final Runnable r) {
        Button b = new Button(this);
        b.setText(t); b.setAllCaps(false); b.setTextSize(s); b.setTextColor(c); b.setTypeface(Typeface.DEFAULT_BOLD); b.setBackground(fondo(f));
        b.setMinHeight(0); b.setMinimumHeight(0); b.setPadding(dp(12), 0, dp(12), 0);
        b.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { r.run(); } });
        return b;
    }
}

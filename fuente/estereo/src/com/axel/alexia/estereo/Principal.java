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
    static volatile String pendiente = "";
    private static final int NORMAL = 0xFF1D2A42, TEXTO = 0xFFEEF4FF, SUAVE = 0xFFB6C5DE, AZUL = 0xFF19B6D9, OSCURO = 0xFF04202A;
    private final Handler h = new Handler(Looper.getMainLooper());
    private LinearLayout raiz;
    private TextView arriba, abajo;
    private Button hablar, dj, remix;
    private String vista = "";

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
        vista = "";
        try { Enlazado.encender(this); } catch (RuntimeException e) { /* se intenta en la vuelta */ }
        h.post(refresco);
    }
    @Override protected void onPause() { super.onPause(); visible = false; h.removeCallbacks(refresco); }

    private final Runnable refresco = new Runnable() { @Override public void run() {
        Enlazado e = Enlazado.actual;
        String v = e == null ? "buscando" : e.fase == Enlazado.LISTO ? "listo" : e.fase == Enlazado.ELEGIR ? "elegir" + e.telefonos : e.fase == Enlazado.PERMISO ? "permiso" + e.numero : e.fase == Enlazado.NADA ? "nada" : "buscando";
        if (!v.equals(vista)) { vista = v; pintar(e, v); }
        if (v.equals("listo")) {
            poner(arriba, e.sinSenal ? "Perdí el teléfono. Reconectando…" : !e.aviso.isEmpty() ? e.aviso : e.estado);
            poner(abajo, e.cancion.isEmpty() ? "Conectado a " + e.nombre : "Suena: " + e.cancion);
            hablar.setText(e.oyendo ? "Te escucho" : "Hablar");
            hablar.setBackground(fondo(e.oyendo ? 0xFFFFB703 : AZUL));
            dj.setBackground(fondo(e.dj ? 0xFF6C3BD1 : NORMAL));
            remix.setBackground(fondo(e.remix ? 0xFF6C3BD1 : NORMAL));
            if (!pendiente.isEmpty()) { String d = pendiente; pendiente = ""; e.aviso = ""; e.waze(d); }
        }
        h.postDelayed(this, 500);
    } };

    private void poner(TextView t, String s) { if (!s.contentEquals(t.getText())) t.setText(s); }

    private void pintar(final Enlazado e, String v) {
        raiz.removeAllViews();
        if (v.equals("listo")) { controles(e); return; }
        if (v.startsWith("elegir")) {
            List<Red.Telefono> l = e.telefonos;
            raiz.addView(texto(l.isEmpty() ? "No hay teléfonos" : "¿Con cuál teléfono?", 28, TEXTO));
            if (!e.aviso.isEmpty()) raiz.addView(texto(e.aviso, 20, SUAVE));
            for (final Red.Telefono t : l) raiz.addView(boton(t.nombre, AZUL, OSCURO, 28, new Runnable() { @Override public void run() { e.aviso = ""; e.elegir(t); } }), fila());
            raiz.addView(boton("Buscar otra vez", NORMAL, TEXTO, 22, new Runnable() { @Override public void run() { e.conectar(""); } }), fila());
            return;
        }
        if (v.startsWith("permiso")) {
            raiz.addView(texto("En tu teléfono " + e.nombre + " toca Permitir", 28, TEXTO));
            TextView n = texto(e.numero, 72, 0xFFFFB703);
            n.setTypeface(Typeface.DEFAULT_BOLD);
            n.setGravity(Gravity.CENTER);
            raiz.addView(n, fila());
            raiz.addView(texto("Debe salir este mismo número. Solo se hace una vez.", 22, SUAVE));
            raiz.addView(boton("Cancelar", NORMAL, TEXTO, 22, new Runnable() { @Override public void run() { e.conectar(""); } }), fila());
            return;
        }
        boolean nada = v.equals("nada");
        raiz.addView(texto(nada ? "No encuentro tu teléfono" : "Buscando tu teléfono…", 32, TEXTO));
        raiz.addView(texto(nada ? "Revisa que los dos estén en la misma red WiFi y que Alexia esté encendida." : "Los dos deben estar en la misma red WiFi.", 22, SUAVE));
        raiz.addView(boton("Conectar al teléfono", AZUL, OSCURO, 34, new Runnable() { @Override public void run() { if (e == null) Enlazado.encender(Principal.this); else e.conectar(Enlazado.p(Principal.this).getString("siempre", "")); } }), new LinearLayout.LayoutParams(-1, 0, 2));
        raiz.addView(boton("Abrir WiFi", NORMAL, TEXTO, 22, new Runnable() { @Override public void run() { try { startActivity(new Intent(Settings.ACTION_WIFI_SETTINGS)); } catch (RuntimeException x) { /* sin esa pantalla */ } } }), fila());
    }

    private void controles(final Enlazado e) {
        LinearLayout cab = new LinearLayout(this);
        LinearLayout tx = new LinearLayout(this);
        tx.setOrientation(LinearLayout.VERTICAL);
        arriba = texto("", 24, TEXTO); arriba.setTypeface(Typeface.DEFAULT_BOLD); una(arriba);
        abajo = texto("", 19, SUAVE); una(abajo);
        tx.addView(arriba); tx.addView(abajo);
        cab.addView(tx, new LinearLayout.LayoutParams(0, -2, 1));
        if (Build.VERSION.SDK_INT >= 29 && !Settings.canDrawOverlays(this))
            cab.addView(boton("Permitir abrir Waze", 0xFFFFB703, OSCURO, 18, new Runnable() { @Override public void run() {
                try { startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName()))); } catch (RuntimeException x) { e.aviso = "Este estéreo no tiene esa opción"; }
            } }), chico());
        cab.addView(boton("Cambiar teléfono", NORMAL, TEXTO, 18, new Runnable() { @Override public void run() { Enlazado.p(Principal.this).edit().remove("siempre").apply(); e.conectar(""); } }), chico());
        raiz.addView(cab);

        LinearLayout cuerpo = new LinearLayout(this);
        LinearLayout izq = new LinearLayout(this);
        izq.setOrientation(LinearLayout.VERTICAL);
        hablar = orden(e, "Hablar", "hablar", AZUL, OSCURO, 36);
        izq.addView(hablar, fila(2));
        izq.addView(orden(e, "Cancelar", "cancelar", 0xFFB3261E, TEXTO, 25), fila(1));
        cuerpo.addView(izq, new LinearLayout.LayoutParams(0, -1, 1.5f));
        LinearLayout der = new LinearLayout(this);
        der.setOrientation(LinearLayout.VERTICAL);
        dj = orden(e, "DJ", "dj", NORMAL, TEXTO, 24);
        remix = orden(e, "Remix", "remix", NORMAL, TEXTO, 24);
        der.addView(trio(orden(e, "Anterior", "anterior", NORMAL, TEXTO, 24), orden(e, "Pausa", "pausa", NORMAL, TEXTO, 24), orden(e, "Siguiente", "siguiente", NORMAL, TEXTO, 24)), new LinearLayout.LayoutParams(-1, 0, 1));
        der.addView(trio(orden(e, "Volumen −", "baja", NORMAL, TEXTO, 24), orden(e, "Volumen +", "sube", NORMAL, TEXTO, 24), dj, remix), new LinearLayout.LayoutParams(-1, 0, 1));
        der.addView(trio(boton("Waze aquí", NORMAL, TEXTO, 24, new Runnable() { @Override public void run() { e.soloWaze(); } }),
                orden(e, "Spotify", "spotify", NORMAL, TEXTO, 24), boton("Productividad", NORMAL, TEXTO, 22, new Runnable() { @Override public void run() {
                    try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://productividad-axelrod.pages.dev"))); } catch (RuntimeException x) { e.aviso = "No pude abrir Productividad"; } } })), new LinearLayout.LayoutParams(-1, 0, 1));
        cuerpo.addView(der, new LinearLayout.LayoutParams(0, -1, 3));
        raiz.addView(cuerpo, new LinearLayout.LayoutParams(-1, 0, 1));
    }

    private Button orden(final Enlazado e, String t, final String o, int f, int c, int s) { return boton(t, f, c, s, new Runnable() { @Override public void run() { e.aviso = ""; e.orden(o); } }); }
    private LinearLayout trio(View... vs) {
        LinearLayout l = new LinearLayout(this);
        for (View v : vs) { LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -1, 1); p.setMargins(dp(5), dp(5), dp(5), dp(5)); l.addView(v, p); }
        return l;
    }
    private LinearLayout.LayoutParams fila() { return fila(1); }
    private LinearLayout.LayoutParams fila(int peso) { LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, 0, peso); p.setMargins(dp(5), dp(5), dp(5), dp(5)); return p; }
    private LinearLayout.LayoutParams chico() { LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, dp(56)); p.leftMargin = dp(8); return p; }
    private void una(TextView t) { t.setSingleLine(true); t.setEllipsize(TextUtils.TruncateAt.END); }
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

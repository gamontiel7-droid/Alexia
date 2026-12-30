package com.axel.alexia;

import android.Manifest;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;
import java.util.Locale;

/** Un toque: oye y traduce para los dos lados, español y otro idioma. Otro toque: se detiene. */
public final class Traductor extends Piezas {
    static volatile long empezar = 0;
    private final Handler h = new Handler(Looper.getMainLooper());
    private Interprete m;
    private Button grande, idioma, voz;
    private TextView estado;
    private LinearLayout hojas;
    private ScrollView rollo;
    private int ultima = -1;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        m = Interprete.de(this);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        final LinearLayout l = columna();
        l.setBackgroundColor(FONDO);
        l.setPadding(dp(16), dp(16), dp(16), dp(16));
        l.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() { @Override public WindowInsets onApplyWindowInsets(View v, WindowInsets i) { l.setPadding(dp(16), dp(12) + i.getSystemWindowInsetTop(), dp(16), dp(16) + i.getSystemWindowInsetBottom()); return i; } });
        setContentView(l);
        LinearLayout a = new LinearLayout(this);
        a.setGravity(Gravity.CENTER_VERTICAL);
        TextView t = texto("Traductor", 26, TEXTO); t.setTypeface(Typeface.DEFAULT_BOLD);
        a.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        Simbolo x = new Simbolo(this, Simbolo.CERRAR); x.setAlpha(.7f); x.setContentDescription("Cerrar"); x.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { finish(); } });
        a.addView(x, new LinearLayout.LayoutParams(dp(52), dp(52)));
        l.addView(a);
        idioma = boton("", new Runnable() { @Override public void run() {
            String[] n = new String[Interprete.IDIOMAS.length + 1];
            n[0] = "Detectar el idioma solo";
            for (int i = 1; i < n.length; i++) n[i] = "Siempre " + Interprete.IDIOMAS[i - 1][1].toLowerCase(Locale.ROOT);
            new android.app.AlertDialog.Builder(Traductor.this).setTitle("Español y…").setItems(n, new android.content.DialogInterface.OnClickListener() { @Override public void onClick(android.content.DialogInterface d, int k) { m.elegir(k == 0 ? "" : Interprete.IDIOMAS[k - 1][0]); pintar(); } }).show();
        } });
        l.addView(idioma, alto());
        LinearLayout bar = new LinearLayout(this);
        Button bg = boton("📁 Guardadas", new Runnable() { @Override public void run() { verGuardadas(); } }); bg.setTextSize(16);
        Button bn = boton("✎ Nueva plática", new Runnable() { @Override public void run() { nuevaPlatica(); } }); bn.setTextSize(16);
        LinearLayout.LayoutParams bgp = new LinearLayout.LayoutParams(0, -2, 1); bgp.rightMargin = dp(6);
        bar.addView(bg, bgp);
        bar.addView(bn, new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout.LayoutParams barp = alto(); barp.topMargin = dp(8);
        l.addView(bar, barp);
        orbe = new Orbe(this, true); orbe.muestra = Orbe.traje(); orbe.bailaMuestra = "traduce"; orbe.setContentDescription("Tu asistente, escuchando");
        l.addView(orbe, new LinearLayout.LayoutParams(-1, dp(150)));
        rollo = new ScrollView(this);
        hojas = columna();
        rollo.addView(hojas);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, 0, 1); p.topMargin = dp(10);
        l.addView(rollo, p);
        estado = texto("", 18, SUAVE); estado.setGravity(Gravity.CENTER);
        l.addView(estado);
        voz = boton("", new Runnable() { @Override public void run() { m.platica(!m.platica()); pintar(); } });
        l.addView(voz, alto());
        grande = boton("", new Runnable() { @Override public void run() { if (m.activo()) m.parar(); else iniciar(); pintar(); } });
        grande.setTextSize(24); grande.setMinHeight(dp(92));
        l.addView(grande, alto());
        m.preparar();
        pintar();
    }
    private final Runnable vuelta = new Runnable() { @Override public void run() { pintar(); h.postDelayed(this, 250); } };
    @Override protected void onResume() {
        super.onResume();
        h.removeCallbacks(vuelta); h.post(vuelta);
        if (empezar > 0 && SystemClock.elapsedRealtime() - empezar < 8000) { empezar = 0; iniciar(); }
    }
    @Override protected void onStop() { super.onStop(); h.removeCallbacks(vuelta); m.parar(); }
    @Override public void onRequestPermissionsResult(int c, String[] p, int[] r) { super.onRequestPermissionsResult(c, p, r); if (tiene(Manifest.permission.RECORD_AUDIO)) iniciar(); }
    private void iniciar() { if (tiene(Manifest.permission.RECORD_AUDIO)) m.iniciar(); else requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 5); }

    private String antes = "";
    private Orbe orbe;
    private void pintar() {
        orbe.modo(m.modo() == 2 ? 1 : m.modo());
        List<Interprete.Dicho> l = m.dichos();
        int u = l.isEmpty() ? 0 : l.get(l.size() - 1).id;
        if (u != ultima) {
            ultima = u;
            hojas.removeAllViews();
            for (Interprete.Dicho d : l) hoja(d);
            rollo.post(new Runnable() { @Override public void run() { rollo.fullScroll(View.FOCUS_DOWN); } });
        }
        String e = m.estado();
        if (e.isEmpty()) e = l.isEmpty() ? "Pon el teléfono entre los dos.\nDetecto el idioma y lo paso al español, y tu español a su idioma." : "Detenido";
        String k = m.titulo() + m.platica() + m.activo() + e;
        if (k.equals(antes)) return;
        antes = k;
        idioma.setText(m.titulo());
        voz.setText(m.platica() ? "Plática ida y vuelta: la digo en voz alta" : "Solo escrito: toca Hablar en cada frase");
        voz.setBackground(caja(m.platica() ? 0xFF6C3BD1 : 0xFF2A3B5C));
        grande.setText(m.activo() ? "Detener" : "Empezar a traducir");
        grande.setBackground(caja(m.activo() ? 0xFFB3261E : 0xFF1B8A4B));
        estado.setText(e);
    }
    // Termina la plática actual: pregunta si guardarla o borrarla, y deja limpio para una nueva.
    private void nuevaPlatica() {
        if (!m.hay()) { aviso("No hay plática que guardar todavía"); return; }
        new android.app.AlertDialog.Builder(this).setTitle("¿Guardar esta plática?")
            .setPositiveButton("Guardar", new android.content.DialogInterface.OnClickListener() { @Override public void onClick(android.content.DialogInterface d, int w) { if (m.guardar(Traductor.this)) { m.borrar(); ultima = -1; antes = ""; pintar(); aviso("Guardada. Ya puedes empezar otra."); } else aviso("No pude guardarla"); } })
            .setNegativeButton("Borrar", new android.content.DialogInterface.OnClickListener() { @Override public void onClick(android.content.DialogInterface d, int w) { m.borrar(); ultima = -1; antes = ""; pintar(); } })
            .setNeutralButton("Seguir aquí", null).show();
    }
    // Menú de pláticas guardadas (recuadros): tocar una para verla o borrarla.
    private void verGuardadas() {
        final List<String[]> g = m.guardadas(this);
        if (g.isEmpty()) { aviso("Aún no tienes pláticas guardadas"); return; }
        String[] n = new String[g.size()];
        for (int i = 0; i < g.size(); i++) n[i] = g.get(i)[1] + "\n" + g.get(i)[2];
        new android.app.AlertDialog.Builder(this).setTitle("Pláticas guardadas").setItems(n, new android.content.DialogInterface.OnClickListener() { @Override public void onClick(android.content.DialogInterface d, int k) { opcionGuardada(g.get(k)); } }).setNegativeButton("Cerrar", null).show();
    }
    private void opcionGuardada(final String[] g) {
        new android.app.AlertDialog.Builder(this).setTitle(g[1]).setMessage(g[2])
            .setPositiveButton("Ver", new android.content.DialogInterface.OnClickListener() { @Override public void onClick(android.content.DialogInterface d, int w) { if (m.activo()) m.parar(); if (m.abrir(Traductor.this, g[0])) { ultima = -1; antes = ""; pintar(); } } })
            .setNegativeButton("Borrar", new android.content.DialogInterface.OnClickListener() { @Override public void onClick(android.content.DialogInterface d, int w) { m.borrarGuardada(Traductor.this, g[0]); aviso("Borrada"); } })
            .setNeutralButton("Cancelar", null).show();
    }
    private android.graphics.drawable.GradientDrawable caja(int c) { android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable(); g.setColor(c); g.setCornerRadius(dp(16)); return g; }
    private void hoja(final Interprete.Dicho d) {
        final boolean mio = d.mio;
        LinearLayout c = columna();
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable(); g.setColor(mio ? 0xFF1F5FA8 : TARJETA); g.setCornerRadius(dp(16)); c.setBackground(g);
        c.setPadding(dp(14), dp(8), dp(14), dp(10));
        c.addView(texto(d.oido, 15, mio ? 0xFFDBE9FF : SUAVE));
        TextView v = texto(d.texto, 23, TEXTO); v.setTextIsSelectable(true); c.addView(v);
        Button b = boton("▶  Hablar", new Runnable() { @Override public void run() { m.hablar(d.id); pintar(); } });
        LinearLayout.LayoutParams q = new LinearLayout.LayoutParams(dp(150), -2); q.topMargin = dp(6);
        c.addView(b, q);
        LinearLayout.LayoutParams p = alto();
        if (mio) p.leftMargin = dp(28); else p.rightMargin = dp(28);
        hojas.addView(c, p);
    }
}

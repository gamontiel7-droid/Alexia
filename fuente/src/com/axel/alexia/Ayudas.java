package com.axel.alexia;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Recetas y ayudas: pide el paso a paso a Gemini, lo lee en voz alta y abre los mejores videos (YouTube, TikTok, Facebook). */
public final class Ayudas extends Piezas {
    private final Handler h = new Handler(Looper.getMainLooper());
    private EditText campo;
    private LinearLayout res;
    private TextView estado;
    private String pasos = "";

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        ScrollView s = new ScrollView(this); s.setBackgroundColor(FONDO);
        LinearLayout l = columna(); l.setPadding(dp(16), dp(16), dp(16), dp(30)); s.addView(l);
        setContentView(s);
        TextView t = texto("Recetas y ayudas", 27, TEXTO); t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD); l.addView(t);
        l.addView(texto("Dime qué quieres cocinar o resolver: te doy el paso a paso, te lo leo y te abro los mejores videos.", 16, SUAVE));
        campo = campo("Por ejemplo: receta de tinga, o quitar el sarro");
        l.addView(campo);
        l.addView(boton("Buscar pasos", new Runnable() { @Override public void run() { buscar(campo.getText().toString().trim()); } }), alto());
        estado = texto("", 17, AMBAR); l.addView(estado);
        res = columna(); l.addView(res);
        String q = getIntent() == null ? "" : getIntent().getStringExtra("q");
        if (q != null && !q.trim().isEmpty()) { campo.setText(q.trim()); h.post(new Runnable() { @Override public void run() { buscar(q.trim()); } }); }
    }

    /** Llamada por voz: abre esta pantalla ya con la búsqueda hecha. */
    static void abrir(android.content.Context c, String q) {
        c.startActivity(new Intent(c, Ayudas.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("q", q));
    }

    private void buscar(final String q) {
        if (q.isEmpty()) { aviso("Escribe qué quieres"); return; }
        res.removeAllViews();
        videos(q);
        final String llave = Datos.p(this).getString("gemini", "");
        if (llave.length() < 10) { estado.setText("Para el paso a paso guarda tu llave de Gemini en los ajustes. Por ahora te dejo los videos."); return; }
        estado.setText("Buscando los pasos…");
        new Thread(new Runnable() { @Override public void run() {
            final String pide = "Dame instrucciones para: \"" + q.replace('"', ' ') + "\". Si es comida, primero los ingredientes y luego pasos numerados cortos. Si es un consejo del hogar u otra cosa, pasos numerados cortos, claros y seguros. Español sencillo, sin introducción ni despedida, máximo 12 pasos.";
            String[] r;
            try { r = Gemini.suelto(llave, pide, "", null, false, 15000); } catch (RuntimeException e) { r = null; }
            final String txt = r == null || r.length == 0 || r[0] == null ? "" : r[0].trim();
            h.post(new Runnable() { @Override public void run() {
                res.removeAllViews();
                if (txt.isEmpty()) { estado.setText("No pude traer los pasos. Revisa tu internet e intenta otra vez."); videos(q); return; }
                pasos = txt; estado.setText("");
                LinearLayout tj = tarjeta(res, q);
                tj.addView(texto(txt, 17, TEXTO));
                tj.addView(boton("▶ Léemelo", new Runnable() { @Override public void run() { if (Voz.actual == null) aviso("Primero enciende a Alexia"); else { Voz.actual.leer(pasos); aviso("Te lo voy leyendo"); } } }), alto());
                videos(q);
            } });
        } }, "ayudas").start();
    }

    private void videos(final String q) {
        final String e = Uri.encode(q);
        LinearLayout v = tarjeta(res, "Mejores videos");
        v.addView(boton("Ver en YouTube", new Runnable() { @Override public void run() { ir(new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=" + e))); } }), alto());
        v.addView(boton("Buscar en TikTok", new Runnable() { @Override public void run() { ir(new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.tiktok.com/search?q=" + e))); } }), alto());
        v.addView(boton("Buscar en Facebook", new Runnable() { @Override public void run() { ir(new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.facebook.com/search/videos/?q=" + e))); } }), alto());
    }
}

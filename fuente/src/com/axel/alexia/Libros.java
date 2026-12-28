package com.axel.alexia;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.OpenableColumns;
import android.view.View;
import android.view.WindowInsets;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.util.List;

/** Mis audiolibros. No hace falta abrirla: todo se puede pedir por voz. */
public final class Libros extends Piezas {
    private final Handler h = new Handler(Looper.getMainLooper());
    private LinearLayout lista;
    private TextView estado;
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        ScrollView s = new ScrollView(this);
        s.setBackgroundColor(FONDO);
        final LinearLayout l = columna();
        l.setPadding(dp(16), dp(16), dp(16), dp(140));
        s.addView(l);
        s.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() { @Override public WindowInsets onApplyWindowInsets(View v, WindowInsets i) { v.setPadding(0, i.getSystemWindowInsetTop(), 0, i.getSystemWindowInsetBottom()); return i; } });
        setContentView(s);
        l.addView(texto("Audiolibros gratis", 26, TEXTO));
        l.addView(texto("Dime: “Alexa, dame un audiolibro de ventas y finanzas”. Lo investigo, lo escribo y te lo leo. Si es un clásico sin dueño, te pongo el original.", 16, SUAVE));
        final EditText e = campo("Tema o título");
        l.addView(e);
        l.addView(boton("Buscar o crear", new Runnable() { @Override public void run() {
            String t = e.getText().toString().trim();
            if (t.isEmpty()) return;
            if (Voz.actual == null) { aviso("Primero enciende a Alexia"); return; }
            Voz.actual.pedirLibro(t, false); e.setText(""); aviso("Va. Lo empiezo en cuanto esté listo.");
        } }), alto());
        l.addView(boton("Abrir uno que ya tengo", new Runnable() { @Override public void run() { startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*").putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"audio/*", "text/plain", "application/epub+zip"}).putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true), 3); } }), alto());
        l.addView(texto("Acepta audio (MP3, M4B), y libros de texto EPUB o TXT sin candado.", 14, SUAVE));
        l.addView(boton("🎙 Voz del audiolibro", new Runnable() { @Override public void run() { vozLibro(); } }), alto());
        estado = texto("", 17, AMBAR); l.addView(estado);
        lista = columna(); l.addView(lista);
    }

    /** Elegir con qué voz lee los audiolibros (aparte de la voz con la que Alexia habla). */
    private void vozLibro() {
        if (Voz.actual == null) { aviso("Primero enciende a Alexia"); return; }
        final java.util.List<android.speech.tts.Voice> l = Voz.actual.vocesLibro();
        if (l.isEmpty()) { bajarVoces(); return; }
        final String ahora = Datos.p(this).getString("voz_libro", "");
        String[] n = new String[l.size() + 1]; int ya = -1;
        for (int i = 0; i < l.size(); i++) { n[i] = "Voz " + (i + 1) + (i == 0 ? "   (la más natural)" : ""); if (l.get(i).getName().equals(ahora)) ya = i; }
        n[l.size()] = "＋ Bajar una voz más natural (gratis)";
        new AlertDialog.Builder(this).setTitle("Voz del audiolibro: toca para oírla").setSingleChoiceItems(n, ya, new DialogInterface.OnClickListener() { @Override public void onClick(DialogInterface d, int w) {
            if (w == l.size()) { bajarVoces(); return; }
            Datos.p(Libros.this).edit().putString("voz_libro", l.get(w).getName()).apply();
            if (Voz.actual != null) Voz.actual.probarLibro(l.get(w).getName());
        } }).setPositiveButton("Listo", null).show();
    }
    private void bajarVoces() {
        aviso("Entra a tu motor de voz (Google), instala una voz de español y regresa aquí.");
        try { startActivity(new Intent(android.speech.tts.TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA)); }
        catch (RuntimeException e) { try { startActivity(new Intent("com.android.settings.TTS_SETTINGS")); } catch (RuntimeException e2) { aviso("Abre Ajustes › Sistema › Idiomas › Texto a voz."); } }
    }
    private final Runnable vida = new Runnable() { @Override public void run() { Voz v = Voz.actual; String t = v == null || v.preparando.isEmpty() ? "" : "Preparando: " + v.preparando + "…"; if (!t.contentEquals(estado.getText())) { estado.setText(t); pintar(); } h.postDelayed(this, 1000); } };
    @Override protected void onResume() { super.onResume(); pintar(); h.post(vida); }
    @Override protected void onPause() { super.onPause(); h.removeCallbacks(vida); }
    private void pintar() {
        lista.removeAllViews();
        for (final Libro x : Libro.todos(Biblioteca.dir(this))) {
            LinearLayout t = tarjeta(lista, x.titulo);
            t.addView(texto((x.autor.isEmpty() ? "" : x.autor + "\n") + "Capítulo " + (x.cap + 1) + " de " + x.caps.size(), 16, SUAVE));
            LinearLayout f = new LinearLayout(this);
            f.addView(boton("▶ Oír", new Runnable() { @Override public void run() { Lector.abrir(Libros.this, x.id); } }), new LinearLayout.LayoutParams(0, -2, 1));
            f.addView(boton("Borrar", new Runnable() { @Override public void run() { new AlertDialog.Builder(Libros.this).setTitle("¿Borrar “" + x.titulo + "”?").setNegativeButton("No", null).setPositiveButton("Borrar", new DialogInterface.OnClickListener() { @Override public void onClick(DialogInterface d, int w) {
                Lector r = Lector.actual;
                if (r != null && r.libro() != null && r.libro().id.equals(x.id)) r.cerrar();
                h.postDelayed(new Runnable() { @Override public void run() { new File(Biblioteca.dir(Libros.this), x.id + ".json").delete(); for (int i = 0; i < x.caps.size(); i++) Lector.bajado(Libros.this, x, i).delete(); pintar(); } }, 400);
            } }).show(); } }), new LinearLayout.LayoutParams(0, -2, 1));
            t.addView(f);
        }
    }
    @Override protected void onActivityResult(int q, int r, Intent d) {
        if (q != 3 || r != RESULT_OK || d == null) return;
        final java.util.ArrayList<Uri> us = new java.util.ArrayList<Uri>();
        if (d.getClipData() != null) for (int i = 0; i < d.getClipData().getItemCount(); i++) us.add(d.getClipData().getItemAt(i).getUri()); else if (d.getData() != null) us.add(d.getData());
        new Thread(new Runnable() { @Override public void run() {
            String mal = null;
            Libro l = null;
            try {
                for (Uri u : us) {
                    String n = nombre(u), t = String.valueOf(getContentResolver().getType(u));
                    if (t.startsWith("audio/") || n.matches("(?i).*\\.(mp3|m4b|m4a|ogg|opus)$")) {
                        try { getContentResolver().takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION); } catch (RuntimeException e) { /* solo por ahora */ }
                        if (l == null) { l = new Libro(); l.tipo = Libro.ARCHIVO; l.titulo = n.replaceAll("\\.[A-Za-z0-9]+$", "").replace('_', ' '); }
                        Libro.Capitulo c = new Libro.Capitulo(); c.titulo = n.replaceAll("\\.[A-Za-z0-9]+$", "").replace('_', ' '); c.audio = u.toString(); l.caps.add(c);
                    } else { l = Libro.deTexto(n, Libro.todo(getContentResolver().openInputStream(u), 40 << 20)); break; }
                }
                if (l != null) {
                    java.util.Collections.sort(l.caps, new java.util.Comparator<Libro.Capitulo>() { @Override public int compare(Libro.Capitulo a, Libro.Capitulo b) { return a.audio.isEmpty() ? 0 : a.titulo.compareToIgnoreCase(b.titulo); } });
                    l.id = "a" + System.currentTimeMillis(); l.visto = System.currentTimeMillis(); l.guardar(Biblioteca.dir(Libros.this));
                }
            } catch (Exception e) { mal = "candado".equals(e.getMessage()) ? "Ese libro trae candado de la tienda; solo se abre en su propia app." : "No pude leer ese archivo."; }
            final String z = mal; final Libro x = l;
            h.post(new Runnable() { @Override public void run() { if (z != null) aviso(z); else if (x != null) { pintar(); Lector.abrir(Libros.this, x.id); } } });
        } }).start();
    }
    private String nombre(Uri u) { Cursor c = null; try { c = getContentResolver().query(u, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null); if (c != null && c.moveToFirst()) return String.valueOf(c.getString(0)); } catch (RuntimeException e) { /* sin nombre */ } finally { if (c != null) c.close(); } return "Mi libro"; }
}

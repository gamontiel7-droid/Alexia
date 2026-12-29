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
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.util.List;

/** Mis audiolibros. No hace falta abrirla: todo se puede pedir por voz. */
public final class Libros extends Piezas {
    private final Handler h = new Handler(Looper.getMainLooper());
    private LinearLayout lista;
    private LinearLayout hallados;
    private TextView estado;

    /** Busca los audiolibros gratis de un autor y los muestra para elegir. */
    private void buscarAutor(final String autor) {
        hallados.removeAllViews();
        hallados.addView(texto("Buscando los audiolibros de " + autor + "…", 16, AMBAR));
        final String llave = Datos.p(this).getString("gemini", "");
        new Thread(new Runnable() { @Override public void run() {
            List<Libro> r; String mal = "";
            try { r = new Biblioteca(Biblioteca.dir(Libros.this), llave).porAutor(autor); }
            catch (Exception e) { r = null; mal = e.getMessage() == null ? "No pude buscar ahorita." : e.getMessage(); }
            final List<Libro> res = r; final String m = mal;
            h.post(new Runnable() { @Override public void run() {
                hallados.removeAllViews();
                if (res == null) { hallados.addView(texto(m, 16, AMBAR)); return; }
                if (res.isEmpty()) { hallados.addView(texto("No encontré audiolibros gratis de ese autor. Puede estar con derechos; pruébalo en Spotify.", 16, SUAVE)); return; }
                hallados.addView(texto("Audiolibros gratis de " + autor + " (toca uno para oírlo):", 16, TEXTO));
                for (final Libro x : res) hallados.addView(boton(x.titulo, new Runnable() { @Override public void run() { leerHallado(x); } }), alto());
            } });
        } }).start();
    }
    /** Baja los capítulos del libro elegido y lo pone a leer. */
    private void leerHallado(final Libro l) {
        aviso("Va, preparo “" + l.titulo + "”…");
        final String llave = Datos.p(this).getString("gemini", "");
        new Thread(new Runnable() { @Override public void run() {
            String mal = "";
            try { new Biblioteca(Biblioteca.dir(Libros.this), llave).capitulos(l); }
            catch (Exception e) { mal = e.getMessage() == null ? "No pude preparar ese libro." : e.getMessage(); }
            final String m = mal;
            h.post(new Runnable() { @Override public void run() {
                if (!m.isEmpty()) { aviso(m); return; }
                if (Voz.actual != null) Voz.actual.oirLibroId(l.id); else Lector.abrir(Libros.this, l.id);
            } });
        } }).start();
    }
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
        l.addView(texto("Busco el audiolibro gratis (de dominio público) y te lo leo de verdad. También por voz: “Alexa, dame un audiolibro de ventas”.", 16, SUAVE));

        final EditText et = campo("Título del libro (o tema)");
        l.addView(et);
        final EditText ea = campo("Autor (opcional)");
        l.addView(ea);
        l.addView(boton("Buscar y leer", new Runnable() { @Override public void run() {
            String t = et.getText().toString().trim(), a = ea.getText().toString().trim();
            if (t.isEmpty() && a.isEmpty()) return;
            if (Voz.actual == null) { aviso("Primero enciende a Alexia"); return; }
            if (!t.isEmpty()) { Voz.actual.pedirLibro((t + " " + a).trim(), false); et.setText(""); ea.setText(""); hallados.removeAllViews(); aviso("Va. Lo busco y te lo pongo en cuanto esté."); }
            else buscarAutor(a); // solo autor: lista sus audiolibros para elegir
        } }), alto());
        l.addView(texto("Pon el título, o el autor, o los dos. Busca el audiolibro gratis (dominio público) y te lo lee.", 14, SUAVE));
        hallados = columna(); l.addView(hallados);

        l.addView(boton("🎧 Audiolibros en Spotify", new Runnable() { @Override public void run() {
            Intent i = getPackageManager().getLaunchIntentForPackage("com.spotify.music");
            if (i == null) aviso("No tienes Spotify instalado"); else startActivity(i);
        } }), alto());
        l.addView(boton("Abrir uno que ya tengo", new Runnable() { @Override public void run() { startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*").putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"audio/*", "text/plain", "application/epub+zip"}).putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true), 3); } }), alto());
        l.addView(texto("Acepta audio (MP3, M4B), y libros de texto EPUB o TXT sin candado.", 14, SUAVE));
        l.addView(boton("🎙 Voz del audiolibro", new Runnable() { @Override public void run() { vozLibro(); } }), alto());
        modoBtn = boton("", new Runnable() { @Override public void run() {
            boolean ya = !Datos.p(Libros.this).getBoolean("modo_libro", false);
            Datos.p(Libros.this).edit().putBoolean("modo_libro", ya).apply();
            aviso(ya ? "Modo audiolibro PRENDIDO: los botones ◀ ⏸ ▶ mandan en el libro" : "Modo audiolibro APAGADO: los botones vuelven a la música");
            pintar();
        } });
        l.addView(modoBtn, alto());
        l.addView(texto("Prendido: los controles ◀ ⏸ ▶ (pantalla principal, pantalla dividida y estéreo) manejan el audiolibro. Apagado: manejan la música de Spotify.", 14, SUAVE));
        tocando = columna(); l.addView(tocando);
        estado = texto("", 17, AMBAR); l.addView(estado);
        lista = columna(); l.addView(lista);
    }

    /** Elegir con qué voz lee los audiolibros (aparte de la voz con la que Alexia habla). Cada voz trae su botón Probar. */
    private void vozLibro() {
        if (Voz.actual == null) { aviso("Primero enciende a Alexia"); return; }
        final java.util.List<android.speech.tts.Voice> l = Voz.actual.vocesLibro();
        if (l.isEmpty()) { bajarVoces(); return; }
        android.widget.ScrollView s = new android.widget.ScrollView(this);
        final LinearLayout col = columna(); s.addView(col);
        final AlertDialog d = new AlertDialog.Builder(this).setTitle("Voz del audiolibro").setView(s).setPositiveButton("Listo", null).create();
        listaVoces(col, l);
        d.show();
    }
    private void listaVoces(final LinearLayout col, final java.util.List<android.speech.tts.Voice> l) {
        col.removeAllViews();
        final String ahora = Datos.p(this).getString("voz_libro", "");
        for (int i = 0; i < l.size(); i++) {
            final android.speech.tts.Voice v = l.get(i);
            final boolean puesta = v.getName().equals(ahora) || (ahora.isEmpty() && i == 0);
            LinearLayout fila = new LinearLayout(this);
            fila.addView(boton((puesta ? "✓ " : "") + "Voz " + (i + 1) + (i == 0 ? "  (la más natural)" : ""), new Runnable() { @Override public void run() { Datos.p(Libros.this).edit().putString("voz_libro", v.getName()).apply(); listaVoces(col, l); aviso("Esta voz quedó para tus audiolibros"); } }), new LinearLayout.LayoutParams(0, -2, 2));
            fila.addView(boton("▶ Probar", new Runnable() { @Override public void run() { if (Voz.actual != null) Voz.actual.probarLibro(v.getName()); } }), new LinearLayout.LayoutParams(0, -2, 1));
            col.addView(fila, alto());
        }
        col.addView(boton("＋ Bajar una voz más natural (gratis)", new Runnable() { @Override public void run() { bajarVoces(); } }), alto());
        col.addView(boton("Usar una voz de Dale Voz", new Runnable() { @Override public void run() { aviso("Dale Voz se conecta en los ajustes de voz de Alexia. Para audiolibros largos conviene una voz del teléfono, porque Dale Voz tiene tope diario gratis."); ir(new Intent(Libros.this, Pantalla.class)); } }), alto());
    }
    private void bajarVoces() {
        aviso("Entra a tu motor de voz (Google), instala una voz de español y regresa aquí.");
        try { startActivity(new Intent(android.speech.tts.TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA)); }
        catch (RuntimeException e) { try { startActivity(new Intent("com.android.settings.TTS_SETTINGS")); } catch (RuntimeException e2) { aviso("Abre Ajustes › Sistema › Idiomas › Texto a voz."); } }
    }
    private final Runnable vida = new Runnable() { @Override public void run() { Voz v = Voz.actual; String t = v == null || v.preparando.isEmpty() ? "" : "Preparando: " + v.preparando + "…"; if (!t.contentEquals(estado.getText())) { estado.setText(t); pintar(); } h.postDelayed(this, 1000); } };
    @Override protected void onResume() { super.onResume(); pintar(); h.post(vida); }
    @Override protected void onPause() { super.onPause(); h.removeCallbacks(vida); }
    private LinearLayout tocando;
    private Button modoBtn;
    private void pintar() {
        boolean ml = Datos.p(this).getBoolean("modo_libro", false);
        modoBtn.setText(ml ? "🎧 Modo audiolibro: PRENDIDO  (toca para apagar)" : "🎧 Modo audiolibro: apagado  (toca para prender)");
        modoBtn.setTextColor(ml ? AMBAR : TEXTO);
        tocando.removeAllViews();
        final Lector r = Lector.actual;
        if (r != null && r.libro() != null) {
            LinearLayout t = tarjeta(tocando, "Sonando ahora");
            t.addView(texto(r.libro().titulo + "\nCapítulo " + (r.libro().cap + 1) + " de " + r.libro().caps.size(), 16, TEXTO));
            LinearLayout f = new LinearLayout(this);
            f.addView(boton(r.reproduciendo() ? "⏸ Pausa" : "▶ Seguir", new Runnable() { @Override public void run() { if (r.reproduciendo()) r.pausar(); else r.seguir(); h.postDelayed(new Runnable() { @Override public void run() { pintar(); } }, 150); } }), new LinearLayout.LayoutParams(0, -2, 2));
            f.addView(boton("‹‹", new Runnable() { @Override public void run() { r.capitulo(-1); } }), new LinearLayout.LayoutParams(0, -2, 1));
            f.addView(boton("››", new Runnable() { @Override public void run() { r.capitulo(1); } }), new LinearLayout.LayoutParams(0, -2, 1));
            t.addView(f);
            LinearLayout vel = new LinearLayout(this);
            vel.addView(boton("− Velocidad", new Runnable() { @Override public void run() { r.velocidad(r.velocidad() - .25f); pintar(); } }), new LinearLayout.LayoutParams(0, -2, 1));
            vel.addView(boton(Math.round(r.velocidad() * 100) + "%", new Runnable() { @Override public void run() { r.velocidad(1); pintar(); } }), new LinearLayout.LayoutParams(0, -2, 1));
            vel.addView(boton("+ Velocidad", new Runnable() { @Override public void run() { r.velocidad(r.velocidad() + .25f); pintar(); } }), new LinearLayout.LayoutParams(0, -2, 1));
            t.addView(vel);
            t.addView(boton("Cerrar el audiolibro", new Runnable() { @Override public void run() { r.cerrar(); h.postDelayed(new Runnable() { @Override public void run() { pintar(); } }, 150); } }), alto());
        }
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

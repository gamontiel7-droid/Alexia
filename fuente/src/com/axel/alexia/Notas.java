package com.axel.alexia;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.media.MediaPlayer;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

/** Mis notas: grabar, leer, oir y decidir que se guarda en Productividad. */
public final class Notas extends Piezas {
    private final Handler h = new Handler(Looper.getMainLooper());
    private LinearLayout lista;
    private Button grabar;
    private String huella = "", sonando = "";
    private MediaPlayer mp;
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        ScrollView s = new ScrollView(this);
        s.setBackgroundColor(FONDO);
        LinearLayout l = columna();
        l.setPadding(dp(16), dp(16), dp(16), dp(30));
        s.addView(l);
        s.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() { @Override public WindowInsets onApplyWindowInsets(View v, WindowInsets i) { v.setPadding(0, i.getSystemWindowInsetTop(), 0, i.getSystemWindowInsetBottom()); return i; } });
        setContentView(s);
        l.addView(texto("Notas de voz", 26, TEXTO));
        l.addView(texto("Di: “Alexa, graba una nota”. Se guarda el audio y se pasa a texto con la hora de cada parte.\nMientras grabas, Alexia no oye su nombre ni tu frase de emergencia. El audio va a Google Gemini para escribirlo. Si grabas a otra persona, avísale.", 16, SUAVE));
        grabar = boton("● Grabar", new Runnable() { @Override public void run() {
            Voz v = Voz.actual;
            if (v == null || v.fingida) { aviso("Primero enciende a Alexia"); return; }
            if (v.grabadora.activa) v.grabadora.terminar(true); else if (!v.grabadora.empezar()) aviso("No pude grabar. Revisa el micrófono y el espacio.");
        } });
        grabar.setTextSize(22);
        l.addView(grabar, alto());
        final EditText e = campo("O escribe una nota");
        l.addView(e);
        l.addView(boton("Guardar nota escrita", new Runnable() { @Override public void run() { String t = e.getText().toString().trim(); if (t.isEmpty()) return; if (Voz.actual == null) { aviso("Primero enciende a Alexia"); return; } Voz.actual.notaEscrita(t); e.setText(""); } }), alto());
        lista = columna(); l.addView(lista);
    }
    private final Runnable vida = new Runnable() { @Override public void run() {
        Voz v = Voz.actual;
        String t = v != null && v.grabadora.activa ? "■ Terminar  " + Apunte.duracion(v.grabadora.segundos()) : "● Grabar";
        if (!t.contentEquals(grabar.getText())) grabar.setText(t);
        List<Apunte> l = Apunte.todos(Apunte.dir(Notas.this));
        StringBuilder s = new StringBuilder(sonando);
        for (Apunte a : l) s.append(a.id).append(a.texto.length()).append(a.mandada).append(a.decidida).append(a.error);
        if (!s.toString().equals(huella)) { huella = s.toString(); pintar(l); }
        h.postDelayed(this, 1000);
    } };
    @Override protected void onResume() { super.onResume(); huella = "-"; h.post(vida); }
    @Override protected void onPause() { super.onPause(); h.removeCallbacks(vida); callar(); }
    private void callar() { if (mp != null) { mp.release(); mp = null; } sonando = ""; }

    private void pintar(List<Apunte> l) {
        lista.removeAllViews();
        for (final Apunte a : l) {
            LinearLayout t = tarjeta(lista, a.titulo.isEmpty() ? a.audio ? "Nota de voz" : "Nota" : a.titulo);
            t.addView(texto(Apunte.fecha(a.hora) + (a.audio ? " · " + Apunte.duracion(a.seg) : "") + (a.mandada ? " · en Productividad ✔" : ""), 15, SUAVE));
            TextView x = texto(!a.texto.isEmpty() ? a.texto : a.error.isEmpty() ? "Pasando a texto…" : a.error, 18, a.texto.isEmpty() ? AMBAR : TEXTO);
            x.setTextIsSelectable(true); t.addView(x);
            final List<Anotar> ac = Analista.acciones(a.acciones, null);
            if (!ac.isEmpty() && !a.decidida) {
                StringBuilder s = new StringBuilder("Encontré:");
                for (Anotar n : ac) s.append("\n• ").append(n.resumen());
                t.addView(texto(s.toString(), 17, AMBAR));
                LinearLayout f = new LinearLayout(this);
                f.addView(boton("Guardar en Productividad", new Runnable() { @Override public void run() { if (Voz.actual == null) { aviso("Primero enciende a Alexia"); return; } Voz.actual.decidirNota(a.id, true); } }), new LinearLayout.LayoutParams(0, -2, 2));
                f.addView(boton("No", new Runnable() { @Override public void run() { a.decidida = true; a.guardar(Apunte.dir(Notas.this)); } }), new LinearLayout.LayoutParams(0, -2, 1));
                t.addView(f);
            }
            LinearLayout f = new LinearLayout(this);
            if (a.audio) f.addView(boton(sonando.equals(a.id) ? "■ Parar" : "▶ Oír", new Runnable() { @Override public void run() {
                boolean era = sonando.equals(a.id);
                callar();
                if (era) return;
                try { mp = new MediaPlayer(); mp.setDataSource(Apunte.sonido(Notas.this, a.id).getPath()); mp.prepare(); mp.start(); sonando = a.id; mp.setOnCompletionListener(new MediaPlayer.OnCompletionListener() { @Override public void onCompletion(MediaPlayer m) { callar(); } }); } catch (Exception e) { callar(); aviso("No pude abrir ese audio"); }
            } }), new LinearLayout.LayoutParams(0, -2, 1));
            f.addView(boton("Compartir", new Runnable() { @Override public void run() { ir(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, (a.titulo.isEmpty() ? "" : a.titulo + "\n") + Apunte.fecha(a.hora) + "\n" + a.texto), "Compartir")); } }), new LinearLayout.LayoutParams(0, -2, 1));
            f.addView(boton("Borrar", new Runnable() { @Override public void run() { new AlertDialog.Builder(Notas.this).setTitle("¿Borrar esta nota?").setMessage(a.mandada ? "La copia de Productividad se queda." : "Se borran el texto y el audio.").setNegativeButton("No", null).setPositiveButton("Borrar", new DialogInterface.OnClickListener() { @Override public void onClick(DialogInterface d, int k) { if (sonando.equals(a.id)) callar(); Apunte.borrar(Notas.this, a.id); if (Voz.actual != null) Voz.actual.cola().quitar(a.id); } }).show(); } }), new LinearLayout.LayoutParams(0, -2, 1));
            t.addView(f);
            if (a.texto.isEmpty() && !a.error.isEmpty() && a.audio) t.addView(boton("Intentar pasar a texto otra vez", new Runnable() { @Override public void run() { if (Voz.actual == null) { aviso("Primero enciende a Alexia"); return; } a.error = ""; a.veces = 0; a.guardar(Apunte.dir(Notas.this)); Voz.actual.transcribir(a.id); } }), alto());
        }
        if (l.isEmpty()) lista.addView(texto("Todavía no hay notas.", 18, SUAVE), alto());
    }
}

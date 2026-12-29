package com.axel.alexia.estereo;

import android.content.Context;
import android.text.InputType;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Musica sin telefono y sin hablar: se escribe o se toca un genero. */
final class Musica {
    static final String[] GENEROS = {"Cumbia", "Banda", "Corridos", "Reggaetón", "Salsa", "Rock en español", "Pop en español", "Baladas", "Electrónica", "Los 80 en español", "Éxitos México", "Música relajante"};
    private final Principal p;
    private final Enlazado e;
    private final TextView red;
    private int redAntes = -1;

    Musica(final Principal p, final Enlazado e, LinearLayout raiz, int tapado, boolean teclado) {
        this.p = p; this.e = e;
        p.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING); // el campo va arriba: el teclado no lo tapa ni mueve nada
        float W = raiz.getWidth(), H = raiz.getHeight() - tapado;
        boolean alta = W < H * 1.6f; // media pantalla
        float u = alta ? Math.min(W / 430f, H / 560f) : Math.min(W / 1024f, H / 456f), w = W / u, a = H / u;
        raiz.setPadding(0, 0, 0, 0);
        FrameLayout f = new FrameLayout(p);
        LinearLayout.LayoutParams q = new LinearLayout.LayoutParams(-1, -1); q.topMargin = tapado;
        raiz.addView(f, q);
        poner(f, boton("Regresar", 19, u, new Runnable() { @Override public void run() { salir(null); } }), 10, 8, 120, 52, u);
        red = p.texto("", 0, 0xFFB6C5DE); p.px(red, 17 * u); red.setGravity(android.view.Gravity.CENTER_VERTICAL); red.setMaxLines(2);
        poner(f, red, 140, 8, w - 150, 52, u);
        campo = new EditText(p);
        campo.setHint("Artista, canción o género"); campo.setHintTextColor(0xFF8FA1C0); campo.setTextColor(0xFFEEF4FF); campo.setSingleLine(true);
        campo.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        campo.setImeOptions(EditorInfo.IME_ACTION_SEARCH | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        campo.setBackground(p.fondo(Principal.VIDRIO)); campo.setPadding(Math.round(14 * u), 0, Math.round(14 * u), 0); p.px(campo, 23 * u);
        campo.setOnEditorActionListener(new TextView.OnEditorActionListener() { @Override public boolean onEditorAction(TextView v, int k, KeyEvent x) { buscar(); return true; } });
        poner(f, campo, 10, 70, w - 140, 60, u);
        Button b = boton("Poner", 21, u, new Runnable() { @Override public void run() { buscar(); } });
        b.setBackground(p.fondo(0xFF19B6D9)); b.setTextColor(0xFF06121F);
        poner(f, b, w - 120, 70, 110, 60, u);
        // Accesos rápidos primero: éxitos, lo nuevo y aleatorio (solo canciones sonadas, se actualiza con lo más nuevo). Luego seguir/descargadas y los géneros.
        final String[][] extra = {{"🔥 Éxitos", "poner:éxitos de hoy"}, {"🆕 Lo nuevo", "poner:lo más nuevo actual"}, {"🔀 Aleatorio", "poner:éxitos variados actuales"}, {"Seguir lo último", "seguir"}, {"Mis descargadas", "descargadas"}};
        int total = extra.length + GENEROS.length;
        int col = alta ? 2 : 4, fil = (total + col - 1) / col;
        float g = 10, an = (w - g * (col + 1)) / col, al = (a - 140 - g * fil) / fil;
        for (int i = 0; i < total; i++) {
            final String t = i < extra.length ? extra[i][0] : GENEROS[i - extra.length];
            final String o = i < extra.length ? extra[i][1] : "poner:" + GENEROS[i - extra.length];
            poner(f, boton(t, 20, u, new Runnable() { @Override public void run() { salir(o); } }), g + i % col * (an + g), 140 + i / col * (al + g), an, al, u);
        }
        if (teclado) { campo.requestFocus(); campo.postDelayed(new Runnable() { @Override public void run() { InputMethodManager m = (InputMethodManager) p.getSystemService(Context.INPUT_METHOD_SERVICE); if (m != null) m.showSoftInput(campo, 0); } }, 300); }
        vuelta();
    }
    private final EditText campo;
    private void buscar() { String t = campo.getText().toString().trim(); if (!t.isEmpty()) salir("poner:" + t); }
    private void salir(String orden) {
        InputMethodManager m = (InputMethodManager) p.getSystemService(Context.INPUT_METHOD_SERVICE);
        if (m != null) m.hideSoftInputFromWindow(campo.getWindowToken(), 0);
        Principal.panel = "";
        e.aviso = "";
        // "poner:" va por orden() para que, conectado, lo reproduzca el teléfono (y suene donde elegiste); solo lo manda al Spotify del estéreo. "seguir"/"descargadas" son del estéreo.
        if (orden != null) { if (orden.startsWith("poner:")) e.orden(orden); else e.aqui(orden); }
    }
    void vuelta() {
        Senal.medir(Solo.hayRed(p), android.os.SystemClock.elapsedRealtime());
        if (Senal.estado == redAntes) return;
        redAntes = Senal.estado;
        red.setText(redAntes == Senal.SIN ? "Sin internet: solo suena lo que tengas descargado en Spotify" : Senal.nombre(redAntes));
        red.setTextColor(Senal.color(redAntes));
    }
    private Button boton(String t, float s, float u, Runnable r) { Button b = p.boton(t, Principal.VIDRIO, 0xFFEEF4FF, 0, r); p.px(b, s * u); b.setPadding(4, 0, 4, 0); b.setMaxLines(2); return b; }
    private void poner(FrameLayout f, View v, float x, float y, float w, float h, float u) { p.en(f, v, x * u, y * u, w * u, h * u); }
}

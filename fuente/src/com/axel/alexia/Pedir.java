package com.axel.alexia;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.RecognizerIntent;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

/** El chat para pedir lo que falte. El familiar le escribe a quien lo invito; el dueño contesta desde su panel. */
public final class Pedir extends Piezas {
    private final Handler h = new Handler(Looper.getMainLooper());
    private LinearLayout hojas; private ScrollView rollo; private EditText campo; private String ruta, llave, antes = ""; private boolean mio, mandando;
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        String id = getIntent().getStringExtra("persona"); mio = id == null || !id.matches("[A-Za-z0-9_-]{12}");
        ruta = mio ? "/mensajes" : "/panel/persona/" + id + "/mensajes"; llave = Datos.p(this).getString(mio ? "fam_llave" : "panel_llave", "");
        getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        final LinearLayout l = columna(); l.setBackgroundColor(FONDO);
        l.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() { @Override public WindowInsets onApplyWindowInsets(View v, WindowInsets i) { v.setPadding(dp(14), i.getSystemWindowInsetTop() + dp(10), dp(14), i.getSystemWindowInsetBottom() + dp(10)); return i; } });
        setContentView(l);
        TextView t = texto(mio ? "¿Qué te gustaría?" : getIntent().getStringExtra("nombre"), 24, TEXTO); t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD); l.addView(t);
        if (mio) l.addView(texto("Pide una función, un cambio o cuenta qué falló. Tócalo y dilo, o escríbelo.", 16, SUAVE));
        rollo = new ScrollView(this); hojas = columna(); rollo.addView(hojas); l.addView(rollo, new LinearLayout.LayoutParams(-1, 0, 1));
        campo = campo("Escribe aquí"); campo.setSingleLine(false); campo.setMaxLines(4); l.addView(campo, alto());
        LinearLayout f = new LinearLayout(this);
        f.addView(boton("🎤 Dictar", new Runnable() { @Override public void run() { dictar(); } }), new LinearLayout.LayoutParams(0, -2, 1));
        f.addView(boton("Enviar", new Runnable() { @Override public void run() { enviar(); } }), new LinearLayout.LayoutParams(0, -2, 1));
        l.addView(f, alto());
    }
    private final Runnable vida = new Runnable() { @Override public void run() { ver(); h.postDelayed(this, 8000); } };
    @Override protected void onResume() { super.onResume(); h.removeCallbacks(vida); h.post(vida); }
    @Override protected void onPause() { super.onPause(); h.removeCallbacks(vida); }
    private void ver() {
        new Thread(new Runnable() { @Override public void run() { try { final JSONArray a = Familia.pedir("GET", ruta, llave, null).getJSONArray("mensajes"); Datos.p(Pedir.this).edit().putInt("fam_nuevos", 0).apply(); h.post(new Runnable() { @Override public void run() { if (!isDestroyed()) pintar(a); } }); } catch (Exception e) { /* a la otra */ } } }, "familia").start();
    }
    private void pintar(JSONArray a) {
        if (a.toString().equals(antes)) return; antes = a.toString(); hojas.removeAllViews();
        for (int i = 0; i < a.length(); i++) {
            JSONObject j = a.optJSONObject(i); boolean yo = j.optString("de").equals(mio ? "f" : "d"); TextView t = texto(j.optString("texto"), 18, TEXTO); t.setTextIsSelectable(true);
            android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable(); g.setColor(yo ? 0xFF1F5FA8 : TARJETA); g.setCornerRadius(dp(16)); t.setBackground(g); t.setPadding(dp(14), dp(10), dp(14), dp(10));
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2); p.topMargin = dp(8); p.gravity = yo ? Gravity.RIGHT : Gravity.LEFT; if (yo) p.leftMargin = dp(40); else p.rightMargin = dp(40); hojas.addView(t, p);
            TextView f = texto(Apunte.fecha(j.optLong("fecha")), 12, SUAVE); f.setPadding(dp(6), 0, dp(6), 0); LinearLayout.LayoutParams q = new LinearLayout.LayoutParams(-2, -2); q.gravity = p.gravity; hojas.addView(f, q);
        }
        rollo.post(new Runnable() { @Override public void run() { rollo.fullScroll(View.FOCUS_DOWN); } });
    }
    private void enviar() {
        final String t = campo.getText().toString().trim(); if (t.isEmpty() || mandando) return; mandando = true;
        new Thread(new Runnable() { @Override public void run() { String m = null; try { Familia.pedir("POST", ruta, llave, new JSONObject().put("texto", t)); } catch (Exception e) { m = e instanceof Familia.Falla ? e.getMessage() : "No se mandó. Intenta otra vez."; } final String z = m; h.post(new Runnable() { @Override public void run() { mandando = false; if (isDestroyed()) return; if (z != null) { aviso(z); return; } campo.setText(""); ver(); } }); } }, "familia").start();
    }
    private void dictar() {
        if (Voz.actual != null) Voz.actual.prestarMicro(true);
        try { startActivityForResult(new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM).putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-MX"), 61); }
        catch (RuntimeException e) { if (Voz.actual != null) Voz.actual.prestarMicro(false); aviso("Tu teléfono no tiene dictado. Escríbelo."); }
    }
    @Override protected void onActivityResult(int c, int r, Intent d) {
        super.onActivityResult(c, r, d); if (c != 61) return;
        if (Voz.actual != null) Voz.actual.prestarMicro(false);
        java.util.ArrayList<String> l = r == RESULT_OK && d != null ? d.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS) : null;
        if (l != null && !l.isEmpty()) { String a = campo.getText().toString().trim(); campo.setText(a.isEmpty() ? l.get(0) : a + " " + l.get(0)); campo.setSelection(campo.getText().length()); }
    }
}

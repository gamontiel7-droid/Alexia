package com.axel.alexia;

import android.os.Bundle;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** Orientación: contestas unas preguntas y te sugiere áreas, aptitudes y trabajos para explorar. Una guía, no un diagnóstico. */
public final class Orientacion extends Piezas {
    private final int[] resp = new int[Orienta.PREGUNTA.length];
    private final Button[][] bots = new Button[Orienta.PREGUNTA.length][3];
    private TextView result;
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        for (int i = 0; i < resp.length; i++) resp[i] = Datos.p(this).getInt("ori_" + i, -1);
        ScrollView s = new ScrollView(this); s.setBackgroundColor(FONDO); LinearLayout l = columna(); l.setPadding(dp(16), dp(16), dp(16), dp(30)); s.addView(l);
        s.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() { @Override public WindowInsets onApplyWindowInsets(View v, WindowInsets i) { v.setPadding(0, i.getSystemWindowInsetTop(), 0, i.getSystemWindowInsetBottom()); return i; } });
        setContentView(s);
        TextView t = texto("¿Qué se me da?", 27, TEXTO); t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD); l.addView(t);
        l.addView(texto("Contesta qué tanto te LLAMA cada cosa, no solo lo que ya haces. La idea es ver tu potencial y tu área, aunque tu día a día vaya por otro lado (muchas veces hacemos lo que el ambiente nos marca). Al final te doy una idea de tus aptitudes, y qué trabajos, hobbies y viajes podrían ir contigo. Es una guía, no un diagnóstico.", 16, SUAVE));
        String[] op = {"Sí", "Más o menos", "No"};
        for (int i = 0; i < Orienta.PREGUNTA.length; i++) {
            final int qi = i;
            LinearLayout c = tarjeta(l, "");
            ((TextView) c.getChildAt(0)).setText(""); // sin título
            c.addView(texto(Orienta.PREGUNTA[i], 18, TEXTO));
            LinearLayout fila = new LinearLayout(this);
            for (int k = 0; k < 3; k++) { final int kk = k; Button bb = boton(op[k], new Runnable() { @Override public void run() { elegir(qi, 2 - kk); } }); bots[i][k] = bb; fila.addView(bb, new LinearLayout.LayoutParams(0, -2, 1)); }
            c.addView(fila, alto());
            pintarFila(i);
        }
        l.addView(boton("Ver mi resultado", new Runnable() { @Override public void run() { ver(); } }), alto());
        result = texto("", 18, TEXTO); result.setPadding(dp(4), dp(10), dp(4), dp(10)); l.addView(result);
        l.addView(boton("Empezar de nuevo", new Runnable() { @Override public void run() { for (int i = 0; i < resp.length; i++) { resp[i] = -1; Datos.p(Orientacion.this).edit().remove("ori_" + i).apply(); pintarFila(i); } result.setText(""); } }), alto());
    }
    private void elegir(int q, int valor) { resp[q] = valor; Datos.p(this).edit().putInt("ori_" + q, valor).apply(); pintarFila(q); }
    private void pintarFila(int q) {
        for (int k = 0; k < 3; k++) { boolean sel = resp[q] == 2 - k; bots[q][k].setBackground(fondoBoton(sel ? AZUL : TARJETA)); }
    }
    private android.graphics.drawable.GradientDrawable fondoBoton(int c) { android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable(); g.setColor(c); g.setCornerRadius(dp(14)); return g; }
    private void ver() {
        int faltan = 0; for (int r : resp) if (r < 0) faltan++;
        List<String> gustos = Voz.actual != null ? Voz.actual.gustosFav() : new ArrayList<String>();
        int[] contesta = new int[resp.length]; for (int i = 0; i < resp.length; i++) contesta[i] = Math.max(0, resp[i]);
        String r = Orienta.resultado(Orienta.puntos(contesta), gustos);
        result.setText((faltan > 0 ? "Te faltan " + faltan + " por contestar, pero con lo que llevas:\n\n" : "") + r);
        if (Voz.actual != null) Voz.actual.leer(r.length() > 600 ? r.substring(0, 600) : r);
    }
}

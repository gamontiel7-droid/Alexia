package com.axel.alexia;

import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Calendar;

/** La pantalla de la alarma: sale aunque el telefono este bloqueado. */
public final class Sonando extends Piezas {
    private final Handler h = new Handler(Looper.getMainLooper());
    private TextView reloj;
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (Build.VERSION.SDK_INT >= 27) { setShowWhenLocked(true); setTurnScreenOn(true); }
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        pintar();
    }
    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); pintar(); }
    private void pintar() {
        final Despertar d = Despertar.actual;
        if (d == null) { finish(); return; }
        LinearLayout l = columna();
        l.setGravity(Gravity.CENTER);
        l.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{0xFF0B1220, 0xFF123A66, 0xFF2F6FA8}));
        l.setPadding(dp(24), dp(24), dp(24), dp(24));
        reloj = texto("", 76, TEXTO); reloj.setGravity(Gravity.CENTER); reloj.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        l.addView(reloj);
        Calendar c = Calendar.getInstance();
        TextView t = texto(d.tipo.equals(Cita.TIEMPO) ? "Se cumplió el tiempo" : d.alarma() ? Cita.saludo(c.get(Calendar.HOUR_OF_DAY)) + ", " + Yo.nombre : d.texto, 30, TEXTO); t.setGravity(Gravity.CENTER); t.setTypeface(Typeface.DEFAULT_BOLD);
        l.addView(t);
        l.addView(grande("Apagar", 0xFF1B8A4B, 120, new Runnable() { @Override public void run() { if (Despertar.actual != null) Despertar.actual.apagar(); finish(); } }));
        if (d.tipo.equals(Cita.ALARMA)) l.addView(grande("Ya desperté, deja la música", 0xFF2A3B5C, 76, new Runnable() { @Override public void run() { if (Despertar.actual != null) Despertar.actual.soloMusica(); finish(); } }));
        l.addView(grande(d.alarma() ? "5 minutos más" : "En 10 minutos", 0xFF2A3B5C, 76, new Runnable() { @Override public void run() { if (Despertar.actual != null) Despertar.actual.luego(); finish(); } }));
        setContentView(l);
    }
    private Button grande(String s, int c, int alto, Runnable r) {
        Button b = boton(s, r); b.setTextSize(24); b.setTypeface(Typeface.DEFAULT_BOLD);
        GradientDrawable g = new GradientDrawable(); g.setColor(c); g.setCornerRadius(dp(24)); b.setBackground(g);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, dp(alto)); p.topMargin = dp(18); b.setLayoutParams(p);
        return b;
    }
    private final Runnable vida = new Runnable() { @Override public void run() {
        if (Despertar.actual == null) { finish(); return; }
        Calendar c = Calendar.getInstance();
        if (reloj != null) reloj.setText(android.text.format.DateFormat.getTimeFormat(Sonando.this).format(c.getTime()));
        h.postDelayed(this, 500);
    } };
    @Override protected void onResume() { super.onResume(); h.removeCallbacks(vida); h.post(vida); }
    @Override protected void onPause() { super.onPause(); h.removeCallbacks(vida); }
    @Override public void onBackPressed() { /* se apaga con el boton, para no apagarla dormido */ }
}

package com.axel.alexia;

import android.app.Activity;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Teclado que pide el codigo. Pase lo que pase, al final dice lo mismo. */
public final class Clave extends Activity {
    private final Handler h = new Handler(Looper.getMainLooper());
    private String n = "";
    private TextView arriba, puntos;
    private LinearLayout teclas;
    private boolean fin;
    static volatile boolean visible;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (Build.VERSION.SDK_INT >= 27) { setShowWhenLocked(true); setTurnScreenOn(true); }
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON | WindowManager.LayoutParams.FLAG_SECURE);
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setGravity(Gravity.CENTER);
        l.setBackgroundColor(0xFF0B1220);
        int m = dp(20);
        l.setPadding(m, dp(36), m, m);
        arriba = texto("", 24); puntos = texto("", 40);
        l.addView(arriba); l.addView(puntos, new LinearLayout.LayoutParams(-1, dp(70)));
        teclas = new LinearLayout(this);
        teclas.setOrientation(LinearLayout.VERTICAL);
        String[][] k = {{"1", "2", "3"}, {"4", "5", "6"}, {"7", "8", "9"}, {"Borrar", "0", "Aceptar"}};
        for (String[] f : k) {
            LinearLayout x = new LinearLayout(this);
            for (final String t : f) {
                Button q = new Button(this);
                q.setText(t); q.setAllCaps(false); q.setTextColor(0xFFEEF4FF); q.setTextSize(t.length() > 1 ? 20 : 32); q.setTypeface(Typeface.DEFAULT_BOLD);
                GradientDrawable g = new GradientDrawable(); g.setColor(t.equals("Aceptar") ? 0xFF1B8A4B : 0xFF14233F); g.setCornerRadius(dp(14)); q.setBackground(g);
                q.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { tecla(t); } });
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -1, 1); p.setMargins(dp(5), dp(5), dp(5), dp(5));
                x.addView(q, p);
            }
            teclas.addView(x, new LinearLayout.LayoutParams(-1, 0, 1));
        }
        l.addView(teclas, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(l);
    }
    private void tecla(String t) {
        Voz v = Voz.actual;
        if (fin || v == null) return;
        if (t.equals("Borrar")) { if (!n.isEmpty()) n = n.substring(0, n.length() - 1); }
        else if (t.equals("Aceptar")) { if (n.isEmpty()) return; String c = n; n = ""; v.aux.codigo(c); }
        else if (n.length() < 12) n += t;
        puntos.setText(n.replaceAll(".", "● "));
    }
    private final Runnable vuelta = new Runnable() { @Override public void run() {
        Voz v = Voz.actual;
        if (v == null || !v.aux.pidiendo()) {
            if (fin) { finish(); return; }
            fin = true;
            teclas.setVisibility(View.GONE); puntos.setText("");
            arriba.setText(Auxilio.FIN);
            h.postDelayed(this, 2600);
            return;
        }
        arriba.setText("Ingresa tu código: " + v.aux.segundos());
        h.postDelayed(this, 200);
    } };
    @Override protected void onResume() { super.onResume(); visible = true; h.post(vuelta); }
    @Override protected void onPause() { super.onPause(); visible = false; h.removeCallbacks(vuelta); }
    @Override public void onBackPressed() { /* hay que contestar */ }
    private int dp(int x) { return Math.round(x * getResources().getDisplayMetrics().density); }
    private TextView texto(String s, int t) { TextView v = new TextView(this); v.setText(s); v.setTextSize(t); v.setTextColor(0xFFEEF4FF); v.setGravity(Gravity.CENTER); return v; }
}

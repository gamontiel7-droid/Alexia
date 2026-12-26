package com.axel.alexia;

import android.app.Activity;
import android.content.Intent;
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

/** Sale aunque el telefono este bloqueado: el boton para callarlo, o el aviso de que esta perdido. */
public final class Hallame extends Activity {
    static final int SUENA = 1, PERDIDO = 2;
    private final Handler h = new Handler(Looper.getMainLooper());
    private int modo;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (Build.VERSION.SDK_INT >= 27) { setShowWhenLocked(true); setTurnScreenOn(true); }
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        pintar(getIntent());
    }
    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); setIntent(i); pintar(i); }

    private void pintar(Intent i) {
        modo = i.getIntExtra("modo", SUENA);
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setGravity(Gravity.CENTER);
        l.setBackgroundColor(modo == SUENA ? 0xFF0B1220 : 0xFF5A1010);
        int m = dp(24);
        l.setPadding(m, m, m, m);
        l.addView(texto(modo == SUENA ? "¡Aquí estoy!" : "Este teléfono está perdido", 34, true));
        if (modo == PERDIDO) {
            l.addView(texto("Su dueño lo está buscando y puede ver dónde está.", 21, false));
            String s = Datos.p(this).getString("gr_mensaje", "");
            if (!s.isEmpty()) l.addView(texto(s, 28, true));
        }
        Button q = new Button(this);
        q.setText(modo == SUENA ? "Ya te encontré" : "Entendido");
        q.setAllCaps(false); q.setTextSize(28); q.setTextColor(0xFFEEF4FF); q.setTypeface(Typeface.DEFAULT_BOLD);
        GradientDrawable g = new GradientDrawable(); g.setColor(modo == SUENA ? 0xFF1B8A4B : 0xFF14233F); g.setCornerRadius(dp(22)); q.setBackground(g);
        q.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { if (modo == SUENA) { if (Voz.actual != null) Voz.actual.sonar.callar(); Aqui.callar(); ((android.app.NotificationManager) getSystemService(NOTIFICATION_SERVICE)).cancel(62); } finish(); } });
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, modo == SUENA ? dp(220) : dp(90)); p.topMargin = dp(36);
        l.addView(q, p);
        setContentView(l);
    }
    private final Runnable vida = new Runnable() { @Override public void run() { if (modo == SUENA && Aqui.actual == null && (Voz.actual == null || !Voz.actual.sonar.activo) && !avisa()) { finish(); return; } h.postDelayed(this, 500); } };
    @Override protected void onResume() { super.onResume(); h.postDelayed(vida, 700); if (modo == PERDIDO && Voz.actual == null && Datos.p(this).getBoolean("robado", false)) try { Voz.encender(this); } catch (RuntimeException e) { /* sin permiso */ } }
    @Override protected void onPause() { super.onPause(); h.removeCallbacks(vida); }
    /** Suena por la notificacion, que es el ultimo recurso. */
    private boolean avisa() { try { for (android.service.notification.StatusBarNotification n : ((android.app.NotificationManager) getSystemService(NOTIFICATION_SERVICE)).getActiveNotifications()) if (n.getId() == 62) return true; } catch (RuntimeException e) { /* no se sabe */ } return false; }
    private int dp(int x) { return Math.round(x * getResources().getDisplayMetrics().density); }
    private TextView texto(String s, int t, boolean n) { TextView v = new TextView(this); v.setText(s); v.setTextSize(t); v.setTextColor(0xFFEEF4FF); v.setGravity(Gravity.CENTER); v.setPadding(0, dp(8), 0, dp(8)); if (n) v.setTypeface(Typeface.DEFAULT_BOLD); return v; }
}

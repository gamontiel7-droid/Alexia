package com.axel.alexia;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.drawable.BitmapDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** El codigo que escanea la otra persona para mandar a donde ir. Cuando llega algo, aqui mismo se acepta o no. */
public final class Ubicame extends Piezas {
    private final Handler h = new Handler(Looper.getMainLooper());
    private TextView titulo, dice;
    private ImageView qr;
    private LinearLayout pie, pide;
    private Button si;
    private String vista = "";

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        ScrollView s = new ScrollView(this);
        s.setBackgroundColor(FONDO); s.setFillViewport(true);
        LinearLayout l = columna();
        l.setGravity(Gravity.CENTER); l.setPadding(dp(16), dp(12), dp(16), dp(16));
        s.addView(l);
        s.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() { @Override public WindowInsets onApplyWindowInsets(View v, WindowInsets i) { v.setPadding(0, i.getSystemWindowInsetTop(), 0, i.getSystemWindowInsetBottom()); return i; } });
        setContentView(s);
        titulo = texto("", 24, TEXTO); titulo.setTypeface(android.graphics.Typeface.DEFAULT_BOLD); titulo.setGravity(Gravity.CENTER); l.addView(titulo);
        qr = new ImageView(this); qr.setScaleType(ImageView.ScaleType.FIT_CENTER); qr.setContentDescription("Código para mandar una dirección");
        LinearLayout.LayoutParams q = new LinearLayout.LayoutParams(1, 1); q.topMargin = dp(8); q.bottomMargin = dp(8);
        l.addView(qr, q);
        dice = texto("", 17, SUAVE); dice.setGravity(Gravity.CENTER); l.addView(dice);
        pide = columna(); l.addView(pide, alto());
        si = boton("Sí, llévame", new Runnable() { @Override public void run() { responder(true); } });
        pide.addView(si, alto());
        pide.addView(boton("No", new Runnable() { @Override public void run() { responder(false); } }), alto());
        pie = columna(); l.addView(pie, alto());
        pie.addView(boton("Mandar el enlace por WhatsApp u otra app", new Runnable() { @Override public void run() {
            Voz v = Voz.actual;
            if (v == null || v.ligaBuzon().isEmpty()) return;
            startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "Mándame aquí la dirección. No se instala nada: " + v.ligaBuzon()), "Mandar enlace"));
        } }), alto());
        pie.addView(boton("Cerrar", new Runnable() { @Override public void run() { if (Voz.actual != null) Voz.actual.cerrarBuzon(); finish(); } }), alto());
    }
    private void responder(boolean x) { if (Voz.actual != null) Voz.actual.responderDireccion(x); if (x) finish(); }
    @Override protected void onResume() { super.onResume(); h.post(vuelta); }
    @Override protected void onPause() { h.removeCallbacks(vuelta); super.onPause(); }

    private final Runnable vuelta = new Runnable() { @Override public void run() {
        Voz v = Voz.actual;
        String liga = v == null ? "" : v.ligaBuzon();
        Permiso p = v == null ? null : v.pideDireccion();
        if (liga.isEmpty() && p == null) { finish(); return; }
        // Que el codigo quepa tambien con la pantalla dividida.
        View r = getWindow().getDecorView();
        int lado = Math.max(dp(170), Math.min(r.getWidth() - dp(48), r.getHeight() - dp(300)));
        lado = Math.min(lado, Math.max(dp(120), r.getWidth() - dp(24)));
        String n = p != null ? "p" + p.hora : liga + lado;
        if (r.getWidth() > 0 && !n.equals(vista)) {
            vista = n;
            boolean c = p == null;
            qr.setVisibility(c ? View.VISIBLE : View.GONE); pie.setVisibility(c ? View.VISIBLE : View.GONE); pide.setVisibility(c ? View.GONE : View.VISIBLE);
            titulo.setText(c ? "Escanea para mandarme a dónde ir" : "Te mandan esta dirección");
            if (c) { qr.setLayoutParams(medida(lado)); qr.setImageDrawable(dibujo(getResources(), liga)); }
            else { dice.setTextSize(24); dice.setTextColor(TEXTO); dice.setText(p.lugar()); }
        }
        if (p == null) {
            long f = Math.max(0, v.venceBuzon() - SystemClock.elapsedRealtime()) / 1000;
            dice.setTextSize(17); dice.setTextColor(SUAVE);
            dice.setText("Con la cámara de cualquier teléfono. No instala nada ni se vincula.\nVence en " + f / 60 + ":" + (f % 60 < 10 ? "0" : "") + f % 60);
        }
        h.postDelayed(this, 500);
    } };
    private LinearLayout.LayoutParams medida(int lado) { LinearLayout.LayoutParams q = new LinearLayout.LayoutParams(lado, lado); q.topMargin = dp(8); q.bottomMargin = dp(8); return q; }

    static BitmapDrawable dibujo(android.content.res.Resources r, String liga) {
        boolean[][] q = Qr.de(liga);
        int n = q.length, m = 4;
        Bitmap b = Bitmap.createBitmap(n + 2 * m, n + 2 * m, Bitmap.Config.ARGB_8888);
        b.eraseColor(0xFFFFFFFF);
        for (int y = 0; y < n; y++) for (int x = 0; x < n; x++) if (q[y][x]) b.setPixel(x + m, y + m, 0xFF000000);
        BitmapDrawable d = new BitmapDrawable(r, b);
        d.setFilterBitmap(false); d.setAntiAlias(false);
        return d;
    }
}

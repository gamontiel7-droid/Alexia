package com.axel.alexia;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

/** Salta en grande cuando llega un SMS de emergencia de la familia: quién, cuándo, dónde, y el rastro de a dónde se mueve. */
public final class AlertaSos extends Piezas {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (Build.VERSION.SDK_INT >= 27) { setShowWhenLocked(true); setTurnScreenOn(true); }
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON | WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
        pintar();
    }
    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); pintar(); }
    private void pintar() {
        final List<Sos.Ping> l = Sos.rastro(this);
        ScrollView sc = new ScrollView(this); sc.setBackgroundColor(0xFF2A0A0A);
        LinearLayout c = columna(); c.setPadding(dp(18), dp(24), dp(18), dp(28)); sc.addView(c);
        setContentView(sc);
        if (l.isEmpty()) { c.addView(texto("No hay avisos de emergencia.", 22, TEXTO)); c.addView(boton("Cerrar", new Runnable() { @Override public void run() { finish(); } }), alto()); return; }
        final Sos.Ping u = l.get(l.size() - 1);
        TextView t = texto("🚨 EMERGENCIA" + (u.quien.isEmpty() ? "" : "\nde " + u.quien), 34, 0xFFFFD2D2); t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD); c.addView(t);
        c.addView(texto("Necesita ayuda. Llama al 911 y dales su ubicación.", 18, 0xFFFFE0E0));
        Sos.Ping lug = Sos.ultimoConLugar(l);
        c.addView(texto(lug == null ? "Todavía sin ubicación (buscando señal de GPS)." : "Última ubicación" + (lug.hora.isEmpty() ? "" : " (" + lug.hora + ")") + ":\n" + String.format(java.util.Locale.US, "%.5f, %.5f", lug.la, lug.lo), 18, TEXTO));
        if (lug != null) {
            final Sos.Ping fl = lug;
            c.addView(boton("Abrir en el mapa", new Runnable() { @Override public void run() { ir(new Intent(Intent.ACTION_VIEW, Uri.parse(Alarma.mapa(fl.la, fl.lo)))); } }), alto());
            Rastro r = new Rastro(this, l); c.addView(r, new LinearLayout.LayoutParams(-1, dp(220)));
            c.addView(texto("El recorrido según los avisos que han llegado (el punto grande es el más reciente).", 14, SUAVE));
        }
        c.addView(boton("Llamar al 911", new Runnable() { @Override public void run() { ir(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:911"))); } }), alto());
        if (!u.numero.isEmpty()) c.addView(boton("Llamar a " + (u.quien.isEmpty() ? "quien avisó" : u.quien.split(" ")[0]), new Runnable() { @Override public void run() { ir(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + u.numero))); } }), alto());
        LinearLayout h = tarjeta(c, "Avisos recibidos");
        for (int i = l.size() - 1; i >= 0 && i >= l.size() - 12; i--) { Sos.Ping p = l.get(i); h.addView(texto((p.hora.isEmpty() ? Apunte.reloj(p.cuando) : p.hora) + "  ·  " + (p.coords ? String.format(java.util.Locale.US, "%.4f, %.4f", p.la, p.lo) : "sin ubicación"), 15, i == l.size() - 1 ? 0xFFFFD2D2 : SUAVE)); }
        c.addView(boton("Ya lo vi (borrar el rastro)", new Runnable() { @Override public void run() { Sos.limpiar(AlertaSos.this); finish(); } }), alto());
    }

    /** Dibuja el recorrido de los puntos, sin mapa: sirve aunque no haya internet. */
    static final class Rastro extends View {
        private final List<Sos.Ping> l; private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Rastro(android.content.Context c, List<Sos.Ping> l) { super(c); this.l = l; setBackgroundColor(0xFF1A0505); }
        @Override protected void onDraw(Canvas g) {
            double miLa = 1e9, maLa = -1e9, miLo = 1e9, maLo = -1e9; int n = 0;
            for (Sos.Ping x : l) if (x.coords) { miLa = Math.min(miLa, x.la); maLa = Math.max(maLa, x.la); miLo = Math.min(miLo, x.lo); maLo = Math.max(maLo, x.lo); n++; }
            if (n == 0) { p.setColor(0xFFB6C5DE); p.setTextSize(getHeight() * .12f); p.setTextAlign(Paint.Align.CENTER); g.drawText("Sin ubicación todavía", getWidth() / 2f, getHeight() / 2f, p); return; }
            float pad = Math.min(getWidth(), getHeight()) * .14f;
            double dla = Math.max(1e-5, maLa - miLa), dlo = Math.max(1e-5, maLo - miLo);
            float[] xs = new float[l.size()], ys = new float[l.size()]; int k = 0; int[] idx = new int[l.size()];
            for (int i = 0; i < l.size(); i++) if (l.get(i).coords) { Sos.Ping x = l.get(i); xs[k] = (float) (pad + (x.lo - miLo) / dlo * (getWidth() - 2 * pad)); ys[k] = (float) (getHeight() - pad - (x.la - miLa) / dla * (getHeight() - 2 * pad)); idx[k] = i; k++; }
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(Math.max(3, getWidth() * .006f)); p.setColor(0xFFFF8A5C);
            for (int i = 1; i < k; i++) g.drawLine(xs[i - 1], ys[i - 1], xs[i], ys[i], p);
            p.setStyle(Paint.Style.FILL);
            for (int i = 0; i < k; i++) { boolean fin = i == k - 1; p.setColor(fin ? 0xFFFF4D4D : 0x88FFD2A0); g.drawCircle(xs[i], ys[i], fin ? getWidth() * .022f : getWidth() * .012f, p); }
        }
    }
}

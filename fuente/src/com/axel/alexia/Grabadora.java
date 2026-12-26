package com.axel.alexia;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaRecorder;
import android.os.Handler;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Graba notas de voz con la pantalla que sea. Cada 15 minutos cierra una parte y sigue con otra, para no perder nada. */
final class Grabadora {
    static final int PARTE = 15 * 60;
    private static final float[][] CUADRO = {{11, 11, 37, 11, 37, 37, 11, 37}};
    private final Voz v;
    private final Handler h;
    private MediaRecorder r;
    private Apunte a;
    private long tramo = 0, junto = 0;
    private boolean pausa;
    private LinearLayout caja;
    private TextView reloj;
    private Simbolo pausar;
    volatile boolean activa;

    Grabadora(Voz v, Handler h) { this.v = v; this.h = h; }
    int segundos() { return (int) ((junto + (pausa || !activa ? 0 : SystemClock.elapsedRealtime() - tramo)) / 1000); }
    boolean pausada() { return pausa; }

    boolean empezar() {
        if (activa) return true;
        v.prestarMicro(true);
        if (!abrir()) { v.prestarMicro(false); return false; }
        activa = true;
        avisar();
        flotar();
        h.postDelayed(vida, 500);
        return true;
    }
    private boolean abrir() {
        a = new Apunte();
        a.id = Datos.azar(); a.hora = System.currentTimeMillis(); a.audio = true;
        if (Apunte.dir(v).getUsableSpace() < 80L << 20) return false;
        try {
            r = new MediaRecorder();
            r.setAudioSource(MediaRecorder.AudioSource.VOICE_RECOGNITION);
            r.setOutputFormat(MediaRecorder.OutputFormat.AAC_ADTS);
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
            r.setAudioChannels(1); r.setAudioSamplingRate(16000); r.setAudioEncodingBitRate(32000);
            r.setOutputFile(Apunte.sonido(v, a.id).getPath());
            r.prepare();
            r.start();
        } catch (Exception e) { soltar(); Apunte.sonido(v, a.id).delete(); return false; }
        a.guardar(Apunte.dir(v)); // si el telefono se apaga, la nota ya existe
        pausa = false; junto = 0; tramo = SystemClock.elapsedRealtime();
        return true;
    }
    private void soltar() { if (r != null) { try { r.release(); } catch (RuntimeException e) { /* ya */ } r = null; } }
    void alternar() {
        if (!activa || r == null) return;
        try { if (pausa) { r.resume(); tramo = SystemClock.elapsedRealtime(); } else { r.pause(); junto += SystemClock.elapsedRealtime() - tramo; } pausa = !pausa; } catch (RuntimeException e) { /* este telefono no puede pausar */ }
        avisar();
    }
    private Apunte cerrarParte() {
        a.seg = segundos();
        boolean bien = true;
        try { r.stop(); } catch (RuntimeException e) { bien = false; } // demasiado corta
        soltar();
        if (!bien || a.seg < 1) { Apunte.borrar(v, a.id); return null; }
        a.guardar(Apunte.dir(v));
        return a;
    }
    void terminar(boolean guardar) {
        if (!activa) return;
        Apunte x = cerrarParte();
        activa = false;
        h.removeCallbacks(vida);
        quitar();
        ((NotificationManager) v.getSystemService(Context.NOTIFICATION_SERVICE)).cancel(60);
        v.prestarMicro(false);
        if (!guardar) { if (x != null) Apunte.borrar(v, x.id); return; }
        v.notaGrabada(x, true);
    }
    private final Runnable vida = new Runnable() { @Override public void run() {
        if (!activa) return;
        if (v.tel.llamada() == 2) { terminar(true); return; } // una llamada usa el microfono
        if (segundos() >= PARTE && !pausa) { Apunte x = cerrarParte(); if (x != null) v.notaGrabada(x, false); if (!abrir()) { activa = false; quitar(); v.prestarMicro(false); return; } }
        if (caja == null) flotar();
        if (reloj != null) reloj.setText((pausa ? "En pausa  " : "Grabando  ") + Apunte.duracion(segundos()));
        if (pausar != null) pausar.musica(!pausa);
        h.postDelayed(this, 500);
    } };

    private void avisar() {
        NotificationManager nm = (NotificationManager) v.getSystemService(Context.NOTIFICATION_SERVICE);
        nm.createNotificationChannel(new NotificationChannel("grabando", "Grabadora de notas", NotificationManager.IMPORTANCE_LOW));
        nm.notify(60, new Notification.Builder(v, "grabando").setSmallIcon(R.drawable.ic_nota).setContentTitle(pausa ? "Nota de voz en pausa" : "Grabando nota de voz").setOngoing(true).setUsesChronometer(!pausa).setWhen(System.currentTimeMillis() - segundos() * 1000L).setVisibility(Notification.VISIBILITY_PUBLIC)
                .addAction(new Notification.Action.Builder(null, pausa ? "Seguir" : "Pausar", accion("nota_pausa", 61)).build()).addAction(new Notification.Action.Builder(null, "Terminar y guardar", accion("nota_fin", 62)).build()).build());
    }
    private PendingIntent accion(String x, int n) { return PendingIntent.getService(v, n, new Intent(v, Voz.class).setAction(x), PendingIntent.FLAG_IMMUTABLE); }

    private int dp(float n) { return Math.round(n * v.getResources().getDisplayMetrics().density); }
    private View boton(float[][] f, String d, final int k) {
        Simbolo s = new Simbolo(v, f); s.setContentDescription(d); s.setLayoutParams(new LinearLayout.LayoutParams(dp(56), dp(54)));
        s.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View x) { if (k == 0) alternar(); else terminar(true); } });
        return s;
    }
    private void flotar() {
        if (caja != null || !Settings.canDrawOverlays(v)) return;
        caja = new LinearLayout(v);
        caja.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable g = new GradientDrawable(); g.setColor(0xF0351218); g.setCornerRadius(dp(28)); g.setStroke(dp(1), 0x88FF5A5A);
        caja.setBackground(g); caja.setPadding(dp(18), dp(2), dp(8), dp(2));
        reloj = new TextView(v); reloj.setTextColor(0xFFFFFFFF); reloj.setTextSize(18); reloj.setTypeface(Typeface.DEFAULT_BOLD); reloj.setMinWidth(dp(150));
        caja.addView(reloj);
        pausar = (Simbolo) boton(Simbolo.PAUSA, "Pausar", 0); caja.addView(pausar);
        caja.addView(boton(CUADRO, "Terminar y guardar", 1));
        WindowManager.LayoutParams l = new WindowManager.LayoutParams(-2, -2, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT);
        l.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL; l.y = dp(48);
        try { ((WindowManager) v.getSystemService(Context.WINDOW_SERVICE)).addView(caja, l); } catch (RuntimeException e) { caja = null; }
    }
    private void quitar() { if (caja != null) { try { ((WindowManager) v.getSystemService(Context.WINDOW_SERVICE)).removeView(caja); } catch (RuntimeException e) { /* ya */ } caja = null; } }
}

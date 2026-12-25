package com.axel.alexia;

import android.content.Context;
import android.content.Intent;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.os.Handler;
import android.os.SystemClock;
import android.os.VibrationEffect;
import android.os.Vibrator;

/** "¿Donde estas?": a todo volumen, por el canal de la alarma para que se oiga aunque este en silencio, hasta que lo encuentren. */
final class Sonar {
    private static final String[] DICE = {"¡Aquí estoy!", "¡Por acá!", "¡Aquí, aquí!", "¡Búscame por acá!", "¡Aquí ando!", "¡Ya casi me encuentras!"};
    private static final long TOPE = 10 * 60000L;
    private final Voz v;
    private final Handler h;
    private final AudioManager audio;
    private ToneGenerator tono;
    private int volAntes = -1, vez;
    private long desde, callado;
    volatile boolean activo;

    Sonar(Voz v, Handler h) {
        this.v = v; this.h = h; audio = (AudioManager) v.getSystemService(Context.AUDIO_SERVICE);
        int n = Datos.p(v).getInt("alarma_antes", -1); // se cerro a medio sonar
        if (n >= 0) { volAntes = n; volumen(false); }
    }
    void empezar() {
        desde = SystemClock.elapsedRealtime();
        callado = 0;
        if (activo) return;
        activo = true;
        vez = 0;
        volumen(true);
        v.lanzar(new Intent(v, Hallame.class).putExtra("modo", Hallame.SUENA), "Alexia");
        v.notaSuena(true);
        h.post(vuelta);
    }
    /** Mientras le hablan guarda silencio un momento para poder oir. */
    void espera(long ms) { if (activo) { callado = SystemClock.elapsedRealtime() + ms; v.callarGrito(); } }
    void callar() {
        if (!activo) return;
        activo = false;
        h.removeCallbacks(vuelta);
        v.callarGrito();
        if (tono != null) { tono.release(); tono = null; }
        volumen(false);
        v.notaSuena(false);
    }
    private void volumen(boolean alto) {
        try {
            if (alto) {
                volAntes = audio.getStreamVolume(AudioManager.STREAM_ALARM);
                Datos.p(v).edit().putInt("alarma_antes", volAntes).commit();
                audio.setStreamVolume(AudioManager.STREAM_ALARM, audio.getStreamMaxVolume(AudioManager.STREAM_ALARM), 0);
            } else if (volAntes >= 0) { audio.setStreamVolume(AudioManager.STREAM_ALARM, volAntes, 0); volAntes = -1; Datos.p(v).edit().remove("alarma_antes").commit(); }
        } catch (RuntimeException e) { /* este telefono no deja cambiarlo */ }
    }
    private final Runnable vuelta = new Runnable() { @Override public void run() {
        if (!activo) return;
        long ahora = SystemClock.elapsedRealtime();
        if (ahora - desde > TOPE) { callar(); return; }
        if (ahora >= callado) {
            if (vez % 6 == 0) volumenTope();
            try { if (tono == null) tono = new ToneGenerator(AudioManager.STREAM_ALARM, 100); tono.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 700); } catch (RuntimeException e) { tono = null; }
            try { ((Vibrator) v.getSystemService(Context.VIBRATOR_SERVICE)).vibrate(VibrationEffect.createOneShot(600, 255)); } catch (RuntimeException e) { /* sin vibracion */ }
            final String t = DICE[vez++ % DICE.length];
            h.postDelayed(new Runnable() { @Override public void run() { if (activo && SystemClock.elapsedRealtime() >= callado) v.gritaFuerte(t); } }, 850);
        }
        h.postDelayed(this, 3300);
    } };
    private void volumenTope() { try { audio.setStreamVolume(AudioManager.STREAM_ALARM, audio.getStreamMaxVolume(AudioManager.STREAM_ALARM), 0); } catch (RuntimeException e) { /* nada */ } }
}

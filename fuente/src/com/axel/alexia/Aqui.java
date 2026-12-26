package com.axel.alexia;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.provider.Settings;
import android.speech.tts.TextToSpeech;

import java.util.Locale;

/** "¡Aqui estoy!" cuando Alexia no esta corriendo en este telefono. A todo volumen, por el canal de la alarma, hasta que lo encuentren. */
public final class Aqui extends Service {
    static volatile Aqui actual;
    private static final long TOPE = 10 * 60000L;
    private final Handler h = new Handler(Looper.getMainLooper());
    private AudioManager audio;
    private ToneGenerator tono;
    private TextToSpeech tts;
    private PowerManager.WakeLock despierto;
    private boolean ttsListo;
    private int volAntes = -1, vez;
    private long desde;

    static void sonar(Context c) {
        try { c.startForegroundService(new Intent(c, Aqui.class)); }
        catch (RuntimeException e) { aviso(c); } // Android no dejo: al menos una notificacion que suena como alarma y no para
    }
    static void callar() { final Aqui a = actual; if (a != null) a.h.post(new Runnable() { @Override public void run() { a.stopSelf(); } }); }
    static void perdido(Context c) {
        if (Settings.canDrawOverlays(c)) try { c.startActivity(new Intent(c, Hallame.class).putExtra("modo", Hallame.PERDIDO).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return; } catch (RuntimeException e) { /* por notificacion */ }
        NotificationManager nm = (NotificationManager) c.getSystemService(NOTIFICATION_SERVICE);
        nm.createNotificationChannel(new NotificationChannel("aviso", "Avisos", NotificationManager.IMPORTANCE_HIGH));
        nm.notify(8, new Notification.Builder(c, "aviso").setSmallIcon(R.drawable.ic_nota).setContentTitle("Este teléfono está marcado como perdido").setContentText("Comparte su ubicación con su dueño").setOngoing(true)
                .setContentIntent(PendingIntent.getActivity(c, 12, new Intent(c, Hallame.class).putExtra("modo", Hallame.PERDIDO), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT)).build());
    }
    private static PendingIntent pantalla(Context c) { return PendingIntent.getActivity(c, 63, new Intent(c, Hallame.class).putExtra("modo", Hallame.SUENA).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT); }
    private static void aviso(Context c) {
        NotificationManager nm = (NotificationManager) c.getSystemService(NOTIFICATION_SERVICE);
        NotificationChannel k = new NotificationChannel("aqui_suena", "Encontrar mi teléfono", NotificationManager.IMPORTANCE_HIGH);
        k.setSound(Settings.System.DEFAULT_ALARM_ALERT_URI, new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build()); k.enableVibration(true); k.setBypassDnd(true);
        nm.createNotificationChannel(k);
        Notification n = new Notification.Builder(c, "aqui_suena").setSmallIcon(R.drawable.ic_nota).setContentTitle("¡Aquí estoy!").setContentText("Toca para que deje de sonar").setCategory(Notification.CATEGORY_ALARM).setAutoCancel(true)
                .setVisibility(Notification.VISIBILITY_PUBLIC).setContentIntent(pantalla(c)).setFullScreenIntent(pantalla(c), true).setTimeoutAfter(TOPE).build();
        n.flags |= Notification.FLAG_INSISTENT;
        nm.notify(62, n);
    }

    @Override public IBinder onBind(Intent i) { return null; }
    @Override public int onStartCommand(Intent i, int f, int id) {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        NotificationChannel k = new NotificationChannel("aqui", "Encontrar mi teléfono", NotificationManager.IMPORTANCE_HIGH);
        k.setSound(null, null); k.setBypassDnd(true); k.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        nm.createNotificationChannel(k);
        PendingIntent ya = PendingIntent.getService(this, 64, new Intent(this, Aqui.class).setAction("calla"), PendingIntent.FLAG_IMMUTABLE);
        Notification n = new Notification.Builder(this, "aqui").setSmallIcon(R.drawable.ic_nota).setContentTitle("¡Aquí estoy!").setContentText("Toca para que deje de sonar").setCategory(Notification.CATEGORY_ALARM).setOngoing(true)
                .setVisibility(Notification.VISIBILITY_PUBLIC).setContentIntent(ya).setFullScreenIntent(pantalla(this), true).addAction(new Notification.Action.Builder(null, "Ya te encontré", ya).build()).build();
        try { if (Build.VERSION.SDK_INT >= 29) startForeground(62, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK); else startForeground(62, n); }
        catch (RuntimeException e) { aviso(this); stopSelf(); return START_NOT_STICKY; }
        if (i != null && "calla".equals(i.getAction())) { stopSelf(); return START_NOT_STICKY; }
        desde = SystemClock.elapsedRealtime();
        if (actual != null) return START_NOT_STICKY;
        actual = this;
        audio = (AudioManager) getSystemService(AUDIO_SERVICE);
        despierto = ((PowerManager) getSystemService(POWER_SERVICE)).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "alexia:aqui");
        despierto.acquire(TOPE + 60000);
        try { int g = Datos.p(this).getInt("alarma_antes", -1); volAntes = g >= 0 ? g : audio.getStreamVolume(AudioManager.STREAM_ALARM); Datos.p(this).edit().putInt("alarma_antes", volAntes).commit(); } catch (RuntimeException e) { /* este telefono no deja */ }
        tope();
        tts = new TextToSpeech(this, new TextToSpeech.OnInitListener() { @Override public void onInit(int s) {
            if (s != TextToSpeech.SUCCESS || tts == null) return;
            if (tts.setLanguage(new Locale("es", "MX")) < 0) tts.setLanguage(new Locale("es"));
            tts.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build());
            ttsListo = true;
        } });
        if (Settings.canDrawOverlays(this)) try { startActivity(new Intent(this, Hallame.class).putExtra("modo", Hallame.SUENA).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (RuntimeException e) { /* queda la notificacion */ }
        h.post(vuelta);
        h.postDelayed(escuchar, 12000);
        return START_NOT_STICKY;
    }
    private void tope() { try { audio.setStreamVolume(AudioManager.STREAM_ALARM, audio.getStreamMaxVolume(AudioManager.STREAM_ALARM), 0); } catch (RuntimeException e) { /* nada */ } }
    private final Runnable vuelta = new Runnable() { @Override public void run() {
        if (SystemClock.elapsedRealtime() - desde > TOPE) { stopSelf(); return; }
        if (vez % 6 == 0) tope();
        try { if (tono == null) tono = new ToneGenerator(AudioManager.STREAM_ALARM, 100); tono.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 700); } catch (RuntimeException e) { tono = null; }
        try { ((Vibrator) getSystemService(VIBRATOR_SERVICE)).vibrate(VibrationEffect.createOneShot(600, 255)); } catch (RuntimeException e) { /* sin vibracion */ }
        final String t = vez++ % 2 == 0 ? "¡Aquí estoy!" : "¡Por acá!";
        h.postDelayed(new Runnable() { @Override public void run() { if (ttsListo && actual == Aqui.this) tts.speak(t, TextToSpeech.QUEUE_FLUSH, null, "aqui"); } }, 850);
        h.postDelayed(this, 3300);
    } };
    /** Mientras suena pregunta mas seguido, por si desde el otro telefono lo callan. */
    private final Runnable escuchar = new Runnable() { @Override public void run() { Vigia.preguntar(getApplicationContext(), null); h.postDelayed(this, 12000); } };

    @Override public void onDestroy() {
        boolean yo = actual == this;
        if (yo) actual = null;
        h.removeCallbacksAndMessages(null);
        if (tono != null) { tono.release(); tono = null; }
        if (tts != null) { ttsListo = false; tts.shutdown(); tts = null; }
        if (volAntes >= 0) try { audio.setStreamVolume(AudioManager.STREAM_ALARM, volAntes, 0); Datos.p(this).edit().remove("alarma_antes").commit(); } catch (RuntimeException e) { /* nada */ }
        if (despierto != null && despierto.isHeld()) despierto.release();
        if (yo) Vigia.preguntar(getApplicationContext(), null); // que el otro telefono vea que ya no suena
        super.onDestroy();
    }
}

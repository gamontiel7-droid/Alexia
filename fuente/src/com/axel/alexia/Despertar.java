package com.axel.alexia;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ResolveInfo;
import android.content.pm.ServiceInfo;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.view.KeyEvent;

import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/** Lo que pasa cuando suena: saluda por su nombre, dice la hora y pone musica. Trabaja aunque Alexia este apagada. */
public final class Despertar extends Service {
    static volatile Despertar actual;
    static final long TOPE = 12 * 60000L;
    private final Handler h = new Handler(Looper.getMainLooper());
    private AudioManager audio;
    private TextToSpeech tts;
    private boolean ttsListo;
    private Melodia melodia;
    private PowerManager.WakeLock despierto;
    private AudioFocusRequest foco;
    private Vibrator vibra;
    private android.media.browse.MediaBrowser puente;
    private volatile int vez = 0;
    private int volAlarma = -1, volMusica = -1;
    private volatile boolean spotify;
    String tipo = "", texto = "", musica = "";
    long hora = 0;
    int fase = 0;
    boolean alarma() { return !tipo.equals(Cita.RECORDATORIO); }

    @Override public IBinder onBind(Intent i) { return null; }
    @Override public void onCreate() {
        super.onCreate();
        audio = (AudioManager) getSystemService(AUDIO_SERVICE);
        vibra = (Vibrator) getSystemService(VIBRATOR_SERVICE);
        despierto = ((PowerManager) getSystemService(POWER_SERVICE)).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "alexia:alarma");
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        NotificationChannel k = new NotificationChannel("despertar", "Alarmas y recordatorios", NotificationManager.IMPORTANCE_HIGH);
        k.setSound(null, null); k.enableVibration(false); k.setBypassDnd(true); k.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        nm.createNotificationChannel(k);
    }
    @Override public int onStartCommand(Intent i, int f, int id) {
        String a = i == null ? "" : String.valueOf(i.getAction());
        if (a.equals("suena")) empezar(i);
        else {
            if (actual == null) { avisarSolo(); }
            if (a.equals("luego")) luego(); else if (a.equals("musica")) soloMusica(); else apagar();
        }
        return START_NOT_STICKY;
    }
    private void avisarSolo() { primerPlano(new Notification.Builder(this, "despertar").setSmallIcon(R.drawable.ic_nota).setContentTitle("Alexia").build()); }
    private void primerPlano(Notification n) { if (Build.VERSION.SDK_INT >= 29) startForeground(31, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK); else startForeground(31, n); }
    private PendingIntent boton(String a, int k) { return PendingIntent.getService(this, k, new Intent(this, Despertar.class).setAction(a), PendingIntent.FLAG_IMMUTABLE); }

    /** Lo que dice al sonar. */
    static String frase(String tipo, String texto, long hora, int fase, long ya) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(ya);
        if (tipo.equals(Cita.TIEMPO)) return Yo.nombre + ", ya se cumplió el tiempo.";
        if (tipo.equals(Cita.ALARMA)) { String t = Cita.horaDicha(c).replaceAll(" (de la|del) .*", ""); return Cita.saludo(c.get(Calendar.HOUR_OF_DAY)) + ", " + Yo.nombre + ". Ya " + (t.startsWith("la ") ? "es " : "son ") + t + "."; }
        String q = texto.isEmpty() ? "tienes un pendiente" : texto;
        return fase == Despertador.ANTES ? Yo.nombre + ", tu recordatorio: " + q + ". Es en " + Cita.faltan(hora - ya) + "." : Yo.nombre + ", ya es hora: " + q + ".";
    }

    private void empezar(Intent i) {
        final int mia = ++vez;
        limpiar();
        actual = this;
        tipo = i.getStringExtra("tipo"); texto = i.getStringExtra("texto"); musica = i.getStringExtra("musica"); hora = i.getLongExtra("hora", 0); fase = i.getIntExtra("fase", Despertador.YA);
        final String dice = frase(tipo, texto, hora, fase, System.currentTimeMillis());
        PendingIntent ver = PendingIntent.getActivity(this, 32, new Intent(this, Sonando.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder n = new Notification.Builder(this, "despertar").setSmallIcon(R.drawable.ic_nota).setContentTitle(alarma() ? tipo.equals(Cita.TIEMPO) ? "Tiempo cumplido" : "Alarma" : fase == Despertador.ANTES ? "Recordatorio en " + Cita.faltan(hora - System.currentTimeMillis()) : "Recordatorio").setContentText(alarma() ? dice : texto)
                .setCategory(Notification.CATEGORY_ALARM).setVisibility(Notification.VISIBILITY_PUBLIC).setOngoing(true).setContentIntent(ver)
                .addAction(new Notification.Action.Builder(null, "Apagar", boton("apagar", 33)).build()).addAction(new Notification.Action.Builder(null, alarma() ? "5 minutos más" : "En 10 minutos", boton("luego", 34)).build());
        if (alarma()) n.setFullScreenIntent(ver, true);
        primerPlano(n.build());
        try { despierto.acquire(TOPE + 60000); } catch (RuntimeException e) { /* sigue sin eso */ }
        final boolean llamada = audio.getMode() == AudioManager.MODE_IN_CALL || audio.getMode() == AudioManager.MODE_IN_COMMUNICATION || audio.getMode() == AudioManager.MODE_RINGTONE;
        try { vibra.vibrate(alarma() ? VibrationEffect.createWaveform(new long[]{0, 500, 900, 500, 2600}, llamada ? -1 : 0) : VibrationEffect.createWaveform(new long[]{0, 300, 200, 300}, -1)); } catch (RuntimeException e) { /* sin vibracion */ }
        if (alarma()) try { startActivity(new Intent(this, Sonando.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (RuntimeException e) { /* sale por la notificacion */ }
        if (llamada) { if (!alarma()) h.postDelayed(new Runnable() { @Override public void run() { if (mia == vez) terminar(true); } }, 20000); return; } // en llamada no se mete a hablar: solo vibra y avisa
        if (Voz.actual != null && Voz.actual.ocupada()) Voz.actual.cancelar();
        volumenes();
        pedirFoco(alarma() && !tipo.equals(Cita.TIEMPO));
        if (alarma()) melodia = new Melodia();
        if (alarma() && musica != null && !musica.isEmpty()) { pedida = true; ponerSpotify(mia); } // pidio una cancion: esa es el tono; la melodia solo cubre mientras empieza
        h.postDelayed(new Runnable() { @Override public void run() { if (mia == vez) hablar(dice, mia, 0); } }, alarma() ? 3500 : 300);
        h.postDelayed(new Runnable() { @Override public void run() { if (mia == vez && actual != null) terminar(true); } }, alarma() ? TOPE : 80000);
    }
    private void volumenes() {
        try {
            int max = audio.getStreamMaxVolume(AudioManager.STREAM_ALARM), v = audio.getStreamVolume(AudioManager.STREAM_ALARM);
            if (v < Math.round(max * .6f)) { volAlarma = v; audio.setStreamVolume(AudioManager.STREAM_ALARM, Math.round(max * .7f), 0); }
        } catch (RuntimeException e) { /* este telefono no deja cambiarlo */ }
    }
    private void pedirFoco(boolean solo) {
        foco = new AudioFocusRequest.Builder(solo ? AudioManager.AUDIOFOCUS_GAIN_TRANSIENT : AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK).setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build()).build();
        audio.requestAudioFocus(foco);
    }
    private void soltarFoco() { if (foco != null) { audio.abandonAudioFocusRequest(foco); foco = null; } }

    private void hablar(final String t, final int mia, final int intento) {
        if (tts == null) tts = new TextToSpeech(this, new TextToSpeech.OnInitListener() { @Override public void onInit(final int s) { h.post(new Runnable() { @Override public void run() { ttsListo = s == TextToSpeech.SUCCESS; } }); } });
        if (!ttsListo) { if (intento < 20) h.postDelayed(new Runnable() { @Override public void run() { if (mia == vez) hablar(t, mia, intento + 1); } }, 400); else dicho(mia); return; }
        if (tts.setLanguage(new Locale("es", "MX")) < 0) tts.setLanguage(new Locale("es"));
        String n = Datos.p(this).getString("voz_tel", "");
        try { if (!n.isEmpty()) for (android.speech.tts.Voice v : tts.getVoices()) if (v.getName().equals(n)) { tts.setVoice(v); break; } } catch (RuntimeException e) { /* la de siempre */ }
        tts.setPitch((float) Math.pow(2, Datos.p(this).getInt("voz_tono", 0) / 12.0));
        tts.setSpeechRate(Datos.p(this).getInt("voz_ritmo", 100) / 100f);
        tts.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build());
        tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
            @Override public void onStart(String id) { }
            @Override public void onDone(String id) { fin(); }
            @Override public void onError(String id) { fin(); }
            private void fin() { h.post(new Runnable() { @Override public void run() { dicho(mia); } }); }
        });
        if (melodia != null) melodia.volumen(.22f);
        ultimoDicho = -1;
        if (tts.speak(t, TextToSpeech.QUEUE_FLUSH, new Bundle(), "a" + mia) != TextToSpeech.SUCCESS) dicho(mia);
    }
    private int ultimoDicho = -1;
    private boolean pedida;
    private volatile boolean alla;
    private void dicho(final int mia) {
        if (mia != vez || ultimoDicho == mia) return;
        ultimoDicho = mia;
        if (melodia != null) melodia.volumen(1);
        if (!alarma() && musica != null && !musica.isEmpty() && fase == Despertador.YA && !pedida) { pedida = true; ponerSpotify(mia); h.postDelayed(new Runnable() { @Override public void run() { if (mia == vez && !spotify) terminar(true); } }, 50000); return; } // un recordatorio con cancion la pone y se quita
        if (!alarma()) { h.postDelayed(new Runnable() { @Override public void run() { if (mia == vez) terminar(true); } }, 1500); return; }
        if (tipo.equals(Cita.ALARMA) && !pedida) { pedida = true; ponerSpotify(mia); }
        // Si no se levanta, se lo vuelve a decir cada minuto y medio.
        h.postDelayed(new Runnable() { @Override public void run() { if (mia == vez && actual != null && !spotify) hablar(frase(tipo, texto, hora, fase, System.currentTimeMillis()), mia, 0); } }, 90000);
    }

    // ---------- Musica ----------
    private boolean internet() {
        try { android.net.ConnectivityManager m = (android.net.ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE); android.net.NetworkCapabilities k = m.getNetworkCapabilities(m.getActiveNetwork()); return k != null && k.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED); } catch (RuntimeException e) { return false; }
    }
    private void ponerSpotify(final int mia) {
        final boolean pedidaPorNombre = musica != null && !musica.isEmpty();
        if (!pedidaPorNombre && !Datos.p(this).getBoolean("des_spotify", true)) return;
        boolean tiene = true;
        try { getPackageManager().getPackageInfo("com.spotify.music", 0); } catch (Exception e) { tiene = false; }
        final boolean aqui = tiene;
        if (!aqui && Voz.actual == null) return;
        new Thread(new Runnable() { @Override public void run() {
            boolean bien = false;
            // Donde se este oyendo la musica en ese momento: si es el estereo, alla. Con Bluetooth, la del telefono ya sale por ahi.
            try {
                Voz v = Voz.actual;
                String que = pedidaPorNombre ? musica : Datos.p(Despertar.this).getString("des_musica", "").trim();
                if (v != null && mia == vez) bien = v.cancionAlla(que.isEmpty() ? "música para despertar con buena vibra" : que, !pedidaPorNombre || !Animo.momento("pon musica " + que).isEmpty());
                alla = bien;
                if (bien && mia != vez) { h.post(new Runnable() { @Override public void run() { if (Voz.actual != null) Voz.actual.callaEstereo(); } }); return; } // la apago mientras empezaba
            } catch (InterruptedException e) { return; } catch (RuntimeException e) { bien = false; }
            if (!bien && !aqui) return;
            if (!bien) try {
                SpotifyWeb web = new SpotifyWeb(Voz.almacen(Despertar.this));
                if (internet() && web.conectado()) {
                    String que = musica == null || musica.isEmpty() ? Datos.p(Despertar.this).getString("des_musica", "") : musica;
                    if (que.trim().isEmpty()) que = "música para despertar con buena vibra";
                    // Si ya junto canciones para ese momento, usa esas; si no, busca una lista.
                    // "Con la cancion Querida": esa, no una lista parecida.
                    boolean esa = musica != null && !musica.isEmpty() && Animo.momento("pon musica " + musica).isEmpty();
                    List<String[]> mias = esa ? new java.util.ArrayList<String[]>() : new Listas(Despertar.this).canciones(musica == null || musica.isEmpty() ? "mañana" : Animo.clave(musica));
                    SpotifyWeb.Eleccion e = mias.size() >= 8 ? SpotifyWeb.conocidas(mias, 30) : web.elegir(que, !esa);
                    String[] yo = {Datos.nombre(Despertar.this), Build.MODEL, Build.MANUFACTURER + " " + Build.MODEL, Build.BRAND + " " + Build.MODEL};
                    String ap = web.aparato(yo, false);
                    if (ap == null) { despertarSpotify(); for (int k = 0; k < 5 && ap == null && mia == vez; k++) { Thread.sleep(1800); ap = web.aparato(yo, false); } }
                    if (e != null && ap != null && mia == vez) { subirMusica(); web.tocar(e, ap); bien = esperarMusica(mia, 8); }
                }
            } catch (Exception e) { /* se intenta con lo descargado */ }
            // Sin la conexion de Spotify, o si fallo: se le pide a su app que busque y toque esa cancion.
            if (!bien && mia == vez && internet() && musica != null && !musica.isEmpty()) try {
                subirMusica();
                startActivity(new Intent(android.provider.MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).setPackage("com.spotify.music").putExtra(android.provider.MediaStore.EXTRA_MEDIA_FOCUS, "vnd.android.cursor.item/*").putExtra(android.app.SearchManager.QUERY, musica).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                bien = esperarMusica(mia, 12);
            } catch (Exception e) { /* queda lo descargado */ }
            // Sin internet, o si fallo: Spotify sigue con lo ultimo que tenia, y eso suena si esta descargado.
            if (!bien && mia == vez) { subirMusica(); despertarSpotify(); try { Thread.sleep(1500); if (!audio.isMusicActive()) { audio.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PLAY)); audio.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_PLAY)); } bien = esperarMusica(mia, 7); } catch (InterruptedException e) { return; } }
            if (bien && mia == vez) h.post(new Runnable() { @Override public void run() { if (mia != vez) return; if (!alarma()) { spotify = true; volMusica = -1; terminar(false); return; } if (melodia == null) return; spotify = true; melodia.callar(); melodia = null; try { vibra.cancel(); } catch (RuntimeException e) { /* nada */ } vigilar(mia); } });
        } }).start();
    }
    private boolean esperarMusica(int mia, int seg) throws InterruptedException { int si = 0; for (int i = 0; i < seg * 2 && mia == vez; i++) { Thread.sleep(500); si = audio.isMusicActive() ? si + 1 : 0; if (si >= 3) return true; } return false; }
    /** Si la musica se corta sin que la apagara, regresa la melodia: una alarma no se puede quedar callada. */
    private void vigilar(final int mia) { h.postDelayed(new Runnable() { int no = 0; @Override public void run() { if (mia != vez || actual == null || !spotify) return; no = (alla ? Voz.actual != null && Voz.actual.suenaEstereo() : audio.isMusicActive()) ? 0 : no + 1; if (no >= 4) { spotify = false; alla = false; melodia = new Melodia(); return; } h.postDelayed(this, 2000); } }, 4000); }
    private void subirMusica() {
        // Para que Spotify no se pause solo, se le deja el lugar del sonido.
        h.post(new Runnable() { @Override public void run() { soltarFoco(); } });
        try { int max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC), v = audio.getStreamVolume(AudioManager.STREAM_MUSIC); if (v < Math.round(max * .45f)) { if (volMusica < 0) volMusica = v; audio.setStreamVolume(AudioManager.STREAM_MUSIC, Math.round(max * .55f), 0); } } catch (RuntimeException e) { /* nada */ }
    }
    private void despertarSpotify() {
        h.post(new Runnable() { @Override public void run() {
            try {
                List<ResolveInfo> l = getPackageManager().queryIntentServices(new Intent("android.media.browse.MediaBrowserService").setPackage("com.spotify.music"), 0);
                if (!l.isEmpty() && puente == null) { puente = new android.media.browse.MediaBrowser(Despertar.this, new android.content.ComponentName("com.spotify.music", l.get(0).serviceInfo.name), new android.media.browse.MediaBrowser.ConnectionCallback(), null); puente.connect(); }
                for (ResolveInfo x : getPackageManager().queryBroadcastReceivers(new Intent(Intent.ACTION_MEDIA_BUTTON).setPackage("com.spotify.music"), 0)) {
                    android.content.ComponentName c = new android.content.ComponentName("com.spotify.music", x.activityInfo.name);
                    for (int a : new int[]{KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP}) sendOrderedBroadcast(new Intent(Intent.ACTION_MEDIA_BUTTON).setComponent(c).putExtra(Intent.EXTRA_KEY_EVENT, new KeyEvent(a, KeyEvent.KEYCODE_MEDIA_PLAY)), null);
                    break;
                }
            } catch (RuntimeException e) { /* se usa el otro camino */ }
        } });
    }

    // ---------- Botones ----------
    void apagar() {
        if (spotify && alla) { if (Voz.actual != null) Voz.actual.callaEstereo(); }
        else if (spotify) { audio.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PAUSE)); audio.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_PAUSE)); }
        terminar(!spotify);
    }
    /** Ya desperto y quiere seguir oyendo la musica. */
    void soloMusica() { volMusica = -1; terminar(false); }
    int luego() {
        int min = alarma() ? 5 : 10;
        if (!tipo.isEmpty()) { Cita q = new Cita(); q.tipo = tipo; q.texto = texto; q.musica = musica == null ? "" : musica; q.antes = 0; q.hora = System.currentTimeMillis() + min * 60000L; Despertador.poner(this, q); }
        apagar();
        return min;
    }
    private void terminar(boolean volumen) {
        vez++;
        limpiar();
        if (volMusica >= 0) try { audio.setStreamVolume(AudioManager.STREAM_MUSIC, volMusica, 0); } catch (RuntimeException e) { /* nada */ }
        volMusica = -1;
        actual = null;
        stopForeground(STOP_FOREGROUND_REMOVE);
        // Un recordatorio se queda a la vista hasta que lo quites.
        if (!alarma() && fase == Despertador.YA && !texto.isEmpty()) ((NotificationManager) getSystemService(NOTIFICATION_SERVICE)).notify((int) (hora / 1000), new Notification.Builder(this, "despertar").setSmallIcon(R.drawable.ic_nota).setContentTitle("Recordatorio").setContentText(texto).setAutoCancel(true).setContentIntent(PendingIntent.getActivity(this, 21, new Intent(this, Citas.class), PendingIntent.FLAG_IMMUTABLE)).build());
        stopSelf();
    }
    private void limpiar() {
        h.removeCallbacksAndMessages(null);
        if (melodia != null) { melodia.callar(); melodia = null; }
        if (tts != null) tts.stop();
        try { vibra.cancel(); } catch (RuntimeException e) { /* nada */ }
        soltarFoco();
        spotify = false; pedida = false; alla = false; ultimoDicho = -1;
        if (volAlarma >= 0) try { audio.setStreamVolume(AudioManager.STREAM_ALARM, volAlarma, 0); } catch (RuntimeException e) { /* nada */ }
        volAlarma = -1;
        if (despierto.isHeld()) despierto.release();
    }
    @Override public void onDestroy() {
        vez++;
        limpiar();
        if (tts != null) tts.shutdown();
        if (puente != null) try { puente.disconnect(); } catch (RuntimeException e) { /* ya */ }
        if (actual == this) actual = null;
        super.onDestroy();
    }
}

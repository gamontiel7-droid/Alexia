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
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaMetadata;
import android.media.MediaPlayer;
import android.media.PlaybackParams;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.view.KeyEvent;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Reproduce los audiolibros por dentro, sin abrir ninguna pantalla: los lee con la voz del telefono o toca su audio. */
public final class Lector extends Service {
    static volatile Lector actual;
    static final float[] VELOCIDADES = {1f, 1.25f, 1.5f, 1.75f, 2f, .75f};
    private final Handler h = new Handler(Looper.getMainLooper());
    private AudioManager audio;
    private AudioFocusRequest foco;
    private MediaSession sesion;
    private PowerManager.WakeLock despierto;
    private TextToSpeech tts;
    private boolean ttsListo, ttsMal;
    private MediaPlayer mp;
    private boolean mpListo;
    private volatile Libro libro;
    private List<String> pedazos = new ArrayList<String>();
    private volatile boolean quiere, dueno, conFoco;
    private int vez = 0;
    volatile String nota = "";

    static void abrir(Context c, String id) {
        Intent i = new Intent(c, Lector.class).setAction("abrir").putExtra("id", id);
        if (Voz.actual != null || Pantalla.visible) c.startService(i); else c.startForegroundService(i);
    }
    Libro libro() { return libro; }
    /** Las ordenes de pausa y siguiente son para el libro, no para la musica. */
    static boolean manda() { Lector l = actual; return l != null && l.libro != null && l.dueno; }
    static boolean hayLibro() { Lector l = actual; return l != null && l.libro != null; }
    boolean reproduciendo() { return quiere; }
    boolean suena() { return quiere && conFoco; }
    boolean quiere() { return quiere; }
    float velocidad() { return Datos.p(this).getInt("libro_vel", 100) / 100f; }

    @Override public IBinder onBind(Intent i) { return null; }
    @Override public void onCreate() {
        super.onCreate();
        actual = this;
        audio = (AudioManager) getSystemService(AUDIO_SERVICE);
        despierto = ((PowerManager) getSystemService(POWER_SERVICE)).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "alexia:libro");
        despierto.setReferenceCounted(false);
        ((NotificationManager) getSystemService(NOTIFICATION_SERVICE)).createNotificationChannel(new NotificationChannel("libro", "Audiolibros", NotificationManager.IMPORTANCE_LOW));
        foco = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN).setAudioAttributes(atributos()).setWillPauseWhenDucked(true).setOnAudioFocusChangeListener(new AudioManager.OnAudioFocusChangeListener() { @Override public void onAudioFocusChange(int c) {
            if (c == AudioManager.AUDIOFOCUS_GAIN) { conFoco = true; if (quiere) sonar(); }
            else { conFoco = false; callar(); if (c == AudioManager.AUDIOFOCUS_LOSS) { quiere = false; dueno = false; } }
            avisar();
        } }, h).build();
        sesion = new MediaSession(this, "Alexia audiolibro");
        sesion.setCallback(new MediaSession.Callback() {
            @Override public void onPlay() { seguir(); }
            @Override public void onPause() { pausar(); }
            @Override public void onStop() { cerrar(); }
            @Override public void onSkipToNext() { capitulo(1); }
            @Override public void onSkipToPrevious() { capitulo(-1); }
            @Override public void onFastForward() { mover(30); }
            @Override public void onRewind() { mover(-30); }
        }, h);
        Mando.de(this);
    }
    private AudioAttributes atributos() { return new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build(); }

    @Override public int onStartCommand(Intent i, int f, int id) {
        String a = i == null ? "" : String.valueOf(i.getAction());
        if (a.equals("abrir")) {
            Libro l = Libro.leer(new File(Biblioteca.dir(this), i.getStringExtra("id") + ".json"));
            if (l == null) { alFrente(); cerrar(); return START_NOT_STICKY; }
            guardar(); callar();
            libro = l;
            alFrente();
            seguir();
            if (l.tipo.equals(Libro.CLASICO)) descargar(l, false);
        } else if (libro == null) { alFrente(); cerrar(); }
        else if (a.equals("cambia")) { if (quiere) pausar(); else seguir(); }
        else if (a.equals("cerrar")) cerrar();
        else if (a.equals("adelante")) mover(30);
        else if (a.equals("atras")) mover(-30);
        return START_NOT_STICKY;
    }

    // ---------- Ordenes ----------
    void seguir() {
        if (libro == null) return;
        dueno = true; quiere = true;
        try { despierto.acquire(4 * 3600000L); } catch (RuntimeException e) { /* sigue sin eso */ }
        conFoco = audio.requestAudioFocus(foco) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
        if (conFoco) sonar();
        avisar();
    }
    void pausar() { quiere = false; callar(); guardar(); audio.abandonAudioFocusRequest(foco); conFoco = false; if (despierto.isHeld()) despierto.release(); avisar(); }
    void cerrar() {
        if (libro != null) pausar();
        libro = null; dueno = false;
        stopForeground(STOP_FOREGROUND_REMOVE);
        stopSelf();
    }
    /** Segundos hacia adelante o atras. */
    void mover(int seg) {
        Libro l = libro;
        if (l == null) return;
        if (deAudio()) {
            if (mp == null || !mpListo) return;
            int t = mp.getCurrentPosition() + seg * 1000;
            if (t >= mp.getDuration()) { capitulo(1); return; }
            mp.seekTo(Math.max(0, t));
            l.pos = Math.max(0, t);
        } else {
            long t = l.pos + (seg > 0 ? Math.max(1, Math.round(seg / 16f)) : -Math.max(1, Math.round(-seg / 16f)));
            if (t >= pedazos.size() && !pedazos.isEmpty()) { capitulo(1); return; }
            l.pos = Math.max(0, t);
            if (suena()) { callar(); sonar(); }
        }
        guardar();
    }
    void capitulo(int d) { Libro l = libro; if (l != null) irA(l.cap + d); }
    boolean irA(int n) {
        Libro l = libro;
        if (l == null || n >= l.caps.size() || n < 0 && l.cap == 0 && l.pos == 0) return false;
        callar();
        l.cap = Math.max(0, n); l.pos = 0;
        pedazos = new ArrayList<String>();
        guardar();
        if (suena()) sonar();
        avisar();
        return true;
    }
    void velocidad(float v) {
        Datos.p(this).edit().putInt("libro_vel", Math.round(Math.max(.5f, Math.min(2.5f, v)) * 100)).apply();
        if (deAudio()) { if (mp != null && mpListo && suena()) try { mp.setPlaybackParams(new PlaybackParams().setSpeed(velocidad())); } catch (RuntimeException e) { /* este audio no la acepta */ } }
        else if (suena()) { callar(); sonar(); }
        avisar();
    }
    void otraVelocidad() { float v = velocidad(); int k = 0; for (int i = 0; i < VELOCIDADES.length; i++) if (Math.abs(VELOCIDADES[i] - v) < .05f) k = i + 1; velocidad(VELOCIDADES[k % VELOCIDADES.length]); }
    boolean tecla(int k) {
        if (k == KeyEvent.KEYCODE_MEDIA_PAUSE) pausar(); else if (k == KeyEvent.KEYCODE_MEDIA_PLAY) seguir();
        else if (k == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) { if (quiere) pausar(); else seguir(); }
        else if (k == KeyEvent.KEYCODE_MEDIA_NEXT) capitulo(1); else if (k == KeyEvent.KEYCODE_MEDIA_PREVIOUS) capitulo(-1); else return false;
        return true;
    }
    String titulo() { Libro l = libro; if (l == null) return ""; String c = l.caps.get(l.cap).titulo; return l.titulo + "\n" + (l.cap + 1) + " de " + l.caps.size() + (c.isEmpty() ? "" : " · " + c); }

    // ---------- Sonar ----------
    private boolean deAudio() { Libro l = libro; return l != null && !l.caps.get(l.cap).audio.isEmpty(); }
    private void callar() {
        vez++;
        if (tts != null) tts.stop();
        if (mp != null) { if (mpListo && libro != null) try { libro.pos = mp.getCurrentPosition(); } catch (RuntimeException e) { /* se queda la de antes */ } MediaPlayer m = mp; mp = null; mpListo = false; m.release(); }
    }
    private void sonar() {
        final Libro l = libro;
        if (l == null) return;
        callar();
        final int mia = vez, n = l.cap;
        final Libro.Capitulo c = l.caps.get(n);
        l.visto = System.currentTimeMillis();
        if (!c.audio.isEmpty()) { deAudio(l, c, mia); return; }
        if (c.texto.isEmpty()) { // se escribe en el momento
            nota = "Preparando el capítulo " + (n + 1) + "…"; avisar();
            new Thread(new Runnable() { @Override public void run() {
                String mal = null;
                try { biblio().escribir(l, n); } catch (IOException e) { mal = e.getMessage(); }
                final String z = mal;
                h.post(new Runnable() { @Override public void run() { if (mia != vez) return; if (z == null) { nota = ""; sonar(); } else { nota = z; quiere = false; pausar(); } } });
            } }).start();
            return;
        }
        nota = "";
        pedazos = Libro.pedazos((l.pos == 0 ? (n == 0 ? l.titulo + ". " : "") + "Capítulo " + (n + 1) + ". " + c.titulo + ". " : "") + c.texto);
        if (l.pos >= pedazos.size()) l.pos = 0;
        if (l.tipo.equals(Libro.HECHO) && n + 1 < l.caps.size() && !l.caps.get(n + 1).listo()) new Thread(new Runnable() { @Override public void run() { try { biblio().escribir(l, n + 1); } catch (IOException e) { /* se intenta al llegar */ } } }).start();
        hablar(mia, 0);
    }
    private Biblioteca biblio() { return new Biblioteca(Biblioteca.dir(this), Datos.p(this).getString("gemini", "")); }

    private void hablar(final int mia, final int intento) {
        if (tts == null) tts = new TextToSpeech(this, new TextToSpeech.OnInitListener() { @Override public void onInit(final int s) { h.post(new Runnable() { @Override public void run() { ttsListo = s == TextToSpeech.SUCCESS; ttsMal = !ttsListo; } }); } });
        if (!ttsListo) { if (!ttsMal && intento < 30) h.postDelayed(new Runnable() { @Override public void run() { if (mia == vez) hablar(mia, intento + 1); } }, 300); else { nota = "La voz de este teléfono no respondió"; pausar(); } return; }
        if (tts.setLanguage(new Locale("es", "MX")) < 0) tts.setLanguage(new Locale("es"));
        // El audiolibro tiene su propia voz; si no se eligió, usa la más natural que haya en el teléfono (distinta a la de Alexia al hablar).
        String n = Datos.p(this).getString("voz_libro", "");
        try {
            java.util.Set<android.speech.tts.Voice> todas = tts.getVoices();
            if (n.isEmpty() && todas != null) {
                android.speech.tts.Voice mejor = null;
                for (android.speech.tts.Voice v : todas) {
                    if (v == null || v.getLocale() == null || !v.getLocale().getLanguage().equals("es") || v.isNetworkConnectionRequired()) continue;
                    if (v.getFeatures() != null && v.getFeatures().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)) continue;
                    if (mejor == null || v.getQuality() > mejor.getQuality()) mejor = v;
                }
                if (mejor != null) n = mejor.getName();
            }
            if (n.isEmpty()) n = Datos.p(this).getString("voz_tel", "");
            if (!n.isEmpty() && todas != null) for (android.speech.tts.Voice v : todas) if (v.getName().equals(n)) { tts.setVoice(v); break; }
        } catch (RuntimeException e) { /* la de siempre */ }
        tts.setPitch((float) Math.pow(2, Datos.p(this).getInt("voz_tono", 0) / 12.0));
        tts.setSpeechRate(velocidad());
        tts.setAudioAttributes(atributos());
        tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
            @Override public void onStart(final String id) { h.post(new Runnable() { @Override public void run() { int k = pedazo(id); if (k >= 0 && libro != null) { libro.pos = k; if (k % 5 == 0) guardar(); } } }); }
            @Override public void onDone(final String id) { h.post(new Runnable() { @Override public void run() { int k = pedazo(id); if (k < 0) return; if (k + 1 >= pedazos.size()) fin(); else decir(k + 2, false); } }); }
            @Override public void onError(final String id) { h.post(new Runnable() { @Override public void run() { if (pedazo(id) >= 0) { nota = "La voz se cortó. Toca play para seguir."; pausar(); } } }); }
        });
        decir((int) libro.pos, true);
        decir((int) libro.pos + 1, false);
    }
    private int pedazo(String id) { String[] p = id.split(":"); return p.length == 2 && p[0].equals("" + vez) ? Integer.parseInt(p[1]) : -1; }
    private void decir(int k, boolean limpia) { if (k < pedazos.size()) tts.speak(pedazos.get(k), limpia ? TextToSpeech.QUEUE_FLUSH : TextToSpeech.QUEUE_ADD, new Bundle(), vez + ":" + k); }
    private void fin() {
        Libro l = libro;
        if (l == null) return;
        if (l.cap + 1 < l.caps.size()) { irA(l.cap + 1); return; }
        l.cap = 0; l.pos = 0;
        nota = "Terminó el audiolibro";
        pausar();
    }

    private void deAudio(final Libro l, final Libro.Capitulo c, final int mia) {
        nota = "Cargando…";
        final MediaPlayer m = new MediaPlayer();
        mp = m; mpListo = false;
        m.setAudioAttributes(atributos());
        m.setWakeMode(this, PowerManager.PARTIAL_WAKE_LOCK);
        m.setOnPreparedListener(new MediaPlayer.OnPreparedListener() { @Override public void onPrepared(MediaPlayer x) {
            if (mia != vez) return;
            mpListo = true; nota = "";
            if (l.pos > 0 && l.pos < x.getDuration() - 1000) x.seekTo((int) l.pos);
            x.start();
            if (Math.abs(velocidad() - 1) > .01f) try { x.setPlaybackParams(new PlaybackParams().setSpeed(velocidad())); } catch (RuntimeException e) { /* normal */ }
            avisar();
            h.postDelayed(new Runnable() { @Override public void run() { if (mia != vez || mp == null || !mpListo) return; l.pos = mp.getCurrentPosition(); guardar(); h.postDelayed(this, 10000); } }, 10000);
        } });
        m.setOnCompletionListener(new MediaPlayer.OnCompletionListener() { @Override public void onCompletion(MediaPlayer x) { if (mia == vez) { mpListo = false; fin(); } } });
        m.setOnErrorListener(new MediaPlayer.OnErrorListener() { @Override public boolean onError(MediaPlayer x, int a, int b) { if (mia == vez) { mpListo = false; nota = "No pude tocar ese audio. Revisa tu internet y toca play."; pausar(); } return true; } });
        try {
            File f = bajado(this, l, l.cap);
            if (f.exists()) m.setDataSource(f.getPath()); else m.setDataSource(this, Uri.parse(c.audio));
            m.prepareAsync();
        } catch (Exception e) { nota = "No pude abrir ese audio"; pausar(); }
    }

    // ---------- Descargar los clasicos, solo con WiFi si no se pide ----------
    static File bajado(Context c, Libro l, int n) { File d = c.getExternalFilesDir("libros"); return new File(new File(d == null ? c.getFilesDir() : d, l.id), n + ".mp3"); }
    private static volatile String bajando = "";
    static String bajando() { return bajando; }
    void descargar(final Libro l, boolean fuerza) {
        if (!bajando.isEmpty() || !fuerza && ((android.net.ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE)).isActiveNetworkMetered()) return;
        bajando = l.id;
        final Context c = getApplicationContext();
        new Thread(new Runnable() { @Override public void run() {
            try {
                for (int i = 0; i < l.caps.size(); i++) {
                    File f = bajado(c, l, i);
                    if (f.exists() || !l.caps.get(i).audio.startsWith("http")) continue;
                    f.getParentFile().mkdirs();
                    if (f.getParentFile().getUsableSpace() < 400L << 20) break; // no llenar el telefono
                    File t = new File(f.getPath() + ".tmp");
                    HttpURLConnection k = (HttpURLConnection) new URL(l.caps.get(i).audio).openConnection();
                    try {
                        k.setConnectTimeout(15000); k.setReadTimeout(30000);
                        if (k.getResponseCode() != 200) break;
                        long largo = k.getContentLengthLong(), van = 0;
                        InputStream in = k.getInputStream();
                        FileOutputStream o = new FileOutputStream(t);
                        try { byte[] b = new byte[32768]; int n; while ((n = in.read(b)) > 0) { o.write(b, 0, n); van += n; } } finally { o.close(); in.close(); }
                        if (largo > 0 && van != largo || !t.renameTo(f)) { t.delete(); break; }
                    } finally { k.disconnect(); }
                }
            } catch (IOException e) { /* lo que falta se oye por internet */ }
            bajando = "";
        } }).start();
    }

    // ---------- Guardar y avisar ----------
    private void guardar() { final Libro l = libro; if (l == null) return; if (mp != null && mpListo) try { l.pos = mp.getCurrentPosition(); } catch (RuntimeException e) { /* igual */ } new Thread(new Runnable() { @Override public void run() { try { l.guardar(Biblioteca.dir(Lector.this)); } catch (IOException e) { /* a la siguiente */ } } }).start(); }
    private PendingIntent boton(String a, int n) { return PendingIntent.getService(this, n, new Intent(this, Lector.class).setAction(a), PendingIntent.FLAG_IMMUTABLE); }
    private Notification notificacion() {
        Libro l = libro;
        String[] t = l == null ? new String[]{"Audiolibro", ""} : titulo().split("\n");
        return new Notification.Builder(this, "libro").setSmallIcon(R.drawable.ic_nota).setContentTitle(t[0]).setContentText(nota.isEmpty() ? t[1] : nota).setVisibility(Notification.VISIBILITY_PUBLIC).setOngoing(quiere)
                .setContentIntent(PendingIntent.getActivity(this, 50, new Intent(this, Libros.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE)).setDeleteIntent(boton("cerrar", 51))
                .addAction(new Notification.Action.Builder(android.R.drawable.ic_media_rew, "Regresar", boton("atras", 52)).build())
                .addAction(new Notification.Action.Builder(quiere ? android.R.drawable.ic_media_pause : android.R.drawable.ic_media_play, quiere ? "Pausa" : "Play", boton("cambia", 53)).build())
                .addAction(new Notification.Action.Builder(android.R.drawable.ic_media_ff, "Adelantar", boton("adelante", 54)).build())
                .addAction(new Notification.Action.Builder(android.R.drawable.ic_menu_close_clear_cancel, "Cerrar", boton("cerrar", 51)).build())
                .setStyle(new Notification.MediaStyle().setMediaSession(sesion.getSessionToken()).setShowActionsInCompactView(0, 1, 3)).build();
    }
    private void alFrente() { try { if (Build.VERSION.SDK_INT >= 29) startForeground(50, notificacion(), ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK); else startForeground(50, notificacion()); } catch (RuntimeException e) { /* Alexia encendida lo mantiene vivo */ } }
    private void avisar() {
        if (libro == null) return;
        String[] t = titulo().split("\n");
        sesion.setMetadata(new MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE, t[1]).putString(MediaMetadata.METADATA_KEY_ARTIST, t[0]).build());
        sesion.setPlaybackState(new PlaybackState.Builder().setActions(PlaybackState.ACTION_PLAY | PlaybackState.ACTION_PAUSE | PlaybackState.ACTION_PLAY_PAUSE | PlaybackState.ACTION_SKIP_TO_NEXT | PlaybackState.ACTION_SKIP_TO_PREVIOUS | PlaybackState.ACTION_STOP | PlaybackState.ACTION_FAST_FORWARD | PlaybackState.ACTION_REWIND)
                .setState(suena() ? PlaybackState.STATE_PLAYING : PlaybackState.STATE_PAUSED, PlaybackState.PLAYBACK_POSITION_UNKNOWN, velocidad()).build());
        sesion.setActive(true);
        alFrente();
    }
    @Override public void onDestroy() {
        callar();
        audio.abandonAudioFocusRequest(foco);
        if (tts != null) tts.shutdown();
        sesion.release();
        if (despierto.isHeld()) despierto.release();
        if (actual == this) actual = null;
        super.onDestroy();
    }
}

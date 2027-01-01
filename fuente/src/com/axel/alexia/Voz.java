package com.axel.alexia;

import java.io.File;
import java.io.IOException;
import android.media.PlaybackParams;
import android.media.MediaPlayer;
import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.SearchManager;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.pm.ServiceInfo;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.media.ToneGenerator;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.provider.MediaStore;
import android.provider.Settings;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.view.KeyEvent;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Siempre activo: espera su nombre, escucha la orden y la hace. */
public final class Voz extends Service implements Control.Dueno {
    static final String SPOTIFY = "com.spotify.music", WAZE = "com.waze", YOUTUBE = "com.google.android.youtube";
    static final String HABLAR = "hablar", DETENER = "detener", USAR = "usar";
    static volatile Voz actual;

    private static final int ESPERA = 0, OYENDO = 1, PENSANDO = 2, HABLANDO = 3;
    private final Handler h = new Handler(Looper.getMainLooper());
    private final ExecutorService red = Executors.newSingleThreadExecutor();
    private final Gemini gemini = new Gemini();
    private final ExecutorService musica = Executors.newSingleThreadExecutor();
    SpotifyWeb web;
    private Gustos gustos;
    List<String> gustosFav() { try { return gustos != null ? gustos.favoritos() : new ArrayList<String>(); } catch (RuntimeException e) { return new ArrayList<String>(); } }
    private Enlace enlace;
    private int intentos = 0;
    private volatile String ultimaDelBloque = "";
    private volatile boolean pidiendoBloque;
    private AudioManager audio;
    private AudioFocusRequest foco;
    private boolean conFoco;
    private TextToSpeech tts;
    private MediaPlayer suena;
    private long sinDalevoz = 0;
    private final ExecutorService voces = Executors.newFixedThreadPool(2);
    private boolean ttsListo;
    private int frase = 0;
    private SpeechRecognizer rec;
    private Oido oido;
    private volatile Thread hiloOido;
    private PowerManager.WakeLock despierto;
    private Control control;
    private volatile int estado = ESPERA;
    private volatile int turno = 0;
    volatile String dicho = "", contesto = "", aviso = "";
    private volatile String pista = "", artista = "";
    private String pistaId = "";
    private volatile boolean dj, remix, esperaTema;
    private String djTema = "";
    private int djCuenta = 0;
    private long wazeAbierto = 0;
    private boolean cerrado;
    private Runnable alTerminar;
    private boolean oirAlTerminar;

    // ---------- Encendido y apagado ----------

    static void encender(Context c) {
        c.startForegroundService(new Intent(c, Voz.class));
    }

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public int onStartCommand(Intent i, int f, int id) {
        String a = i == null ? null : i.getAction();
        if (DETENER.equals(a)) {
            Datos.p(this).edit().putBoolean("encendida", false).apply();
            if (protegida()) { fingir(true); return START_NOT_STICKY; }
            stopSelf();
            return START_NOT_STICKY;
        }
        try {
            if (Build.VERSION.SDK_INT >= 30) {
                // Con permiso de ubicacion, el GPS sirve aunque se vea otra app. Solo se prende en una emergencia.
                boolean gps = Telefono.tiene(this, Manifest.permission.ACCESS_FINE_LOCATION), cam = Telefono.tiene(this, Manifest.permission.CAMERA);
                try { startForeground(1, nota(), ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE | (gps ? ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION : 0) | (cam ? ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA : 0)); }
                catch (RuntimeException e) { if (!gps && !cam) throw e; startForeground(1, nota(), ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE); }
            }
            else startForeground(1, nota());
        } catch (RuntimeException e) { if (actual == null) stopSelf(); return START_NOT_STICKY; }
        if (actual == null) {
            if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) { stopSelf(); return START_NOT_STICKY; }
            actual = this;
            arrancar();
        }
        if ("nota_fin".equals(a) && grabadora != null) grabadora.terminar(true);
        if ("nota_pausa".equals(a) && grabadora != null) grabadora.alternar();
        if ("calla".equals(a) && sonar != null) sonar.callar();
        if (HABLAR.equals(a)) activar();
        if (USAR.equals(a) && pausada()) usarAqui();
        if ("dir_si".equals(a) || "dir_no".equals(a)) responderDireccion("dir_si".equals(a));
        return START_NOT_STICKY;
    }

    private void arrancar() {
        Datos.p(this).edit().putBoolean("encendida", true).apply();
        audio = (AudioManager) getSystemService(AUDIO_SERVICE);
        AudioAttributes at = new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANT)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build();
        foco = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT).setAudioAttributes(at)
                .setOnAudioFocusChangeListener(new AudioManager.OnAudioFocusChangeListener() {
                    @Override public void onAudioFocusChange(int c) { }
                }, h).build();
        despierto = ((PowerManager) getSystemService(POWER_SERVICE)).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "alexia:oido");
        despierto.acquire();
        borrarCodigoViejo();
        prepararVoz(at);
        tel = new Telefono(this, audio);
        if (Datos.p(this).getInt("vol_normal", -1) >= 0) normalizar(); // se apago a media platica
        aux = new Auxilio(this, h);
        grabadora = new Grabadora(this, h);
        flota = new Flotante(this, h);
        Mando.de(this);
        sonar = new Sonar(this, h);
        buscar = new Buscar(this, h);
        if (!Datos.p(this).getBoolean("prio_tel", false)) { // el Spotify del telefono va primero; el del estereo solo si falla el Bluetooth
            android.content.SharedPreferences.Editor ed = Datos.p(this).edit().putBoolean("prio_tel", true).putString("estereo_sp", Datos.p(this).getString("musica_en", "")).putString("musica_en", "");
            if (Datos.p(this).getInt("sonido", 0) == Salida.ESTEREO) ed.putInt("sonido", Salida.AUTO);
            ed.apply();
        }
        web = web(this);
        gustos = new Gustos(almacen(this));
        enlaceTelefonos();
        reciboProductividad();
        if (reclamar || !Datos.p(this).contains("turno_desde")) usarAqui();
        else pausadaPor = Datos.p(this).getString("pausada_por", "");
        reclamar = false;
        h.post(avisarTurno);
        h.postDelayed(vigilar, 15000);
        h.postDelayed(pendientes, 20000);
        h.postDelayed(medirDatos, 12000);
        h.postDelayed(sincroFamilia, 8000);
        cuidarPasos();
        h.postDelayed(cuidarLlamada, 1000);
        h.postDelayed(mirarCancion, 3000);
        redPropia = new Propia(this);
        h.postDelayed(mirarSalida, 3000);
        h.postDelayed(cuidarOido, 9000);
        Aqui.callar();
        Vigia.poner(this);
        IntentFilter f = new IntentFilter();
        f.addAction("com.spotify.music.metadatachanged");
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(spotify, f, Context.RECEIVER_EXPORTED);
        else registerReceiver(spotify, f);
        controlEstereo();
        arrancarOido();
    }

    // ---------- Telefono ----------
    Telefono tel;
    Auxilio aux;
    private Flotante flota;
    Sonar sonar;
    Buscar buscar;
    /** Con emergencia o marcado como robado, apagarla solo lo parece. */
    boolean protegida() { return aux != null && aux.activa() || buscar != null && buscar.robado(); }
    private AudioAttributes deVoz;
    private static final AudioAttributes DE_ALARMA = new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build();
    /** Para que lo encuentren: por el canal de la alarma y sin pausar nada mas. */
    void gritaFuerte(String t) { if (!ttsListo || estado != ESPERA) return; tts.setAudioAttributes(DE_ALARMA); tts.setPitch(1.1f); tts.setSpeechRate(.95f); tts.speak(t, TextToSpeech.QUEUE_FLUSH, null, "aqui"); }
    void callarGrito() { if (!ttsListo) return; if (estado == ESPERA) tts.stop(); if (deVoz != null) tts.setAudioAttributes(deVoz); }
    /** Por si la pantalla con el boton no pudo salir. */
    void notaSuena(boolean si) {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (!si) { nm.cancel(9); return; }
        nm.createNotificationChannel(new NotificationChannel("aviso", "Avisos", NotificationManager.IMPORTANCE_HIGH));
        PendingIntent c = PendingIntent.getService(this, 13, new Intent(this, Voz.class).setAction("calla"), PendingIntent.FLAG_IMMUTABLE);
        nm.notify(9, new Notification.Builder(this, "aviso").setSmallIcon(R.drawable.ic_nota).setContentTitle("¡Aquí estoy!").setContentText("Toca para que deje de sonar").setOngoing(true).setVisibility(Notification.VISIBILITY_PUBLIC).setContentIntent(c)
                .addAction(new Notification.Action.Builder(null, "Ya te encontré", c).build()).build());
    }
    void avisarPerdido(boolean si) {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (!si) { nm.cancel(8); return; }
        nm.createNotificationChannel(new NotificationChannel("aviso", "Avisos", NotificationManager.IMPORTANCE_HIGH));
        nm.notify(8, new Notification.Builder(this, "aviso").setSmallIcon(R.drawable.ic_nota).setContentTitle("Este teléfono está marcado como perdido").setContentText("Comparte su ubicación con su dueño").setOngoing(true)
                .setContentIntent(PendingIntent.getActivity(this, 12, new Intent(this, Hallame.class).putExtra("modo", Hallame.PERDIDO), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT)).build());
    }
    // ---------- Sonido por WiFi, sin Bluetooth ----------
    private final Salida salida = new Salida();
    private Propia redPropia;
    private volatile boolean porWifi;
    private volatile long estereoSuena = 0; // cuando fue la ultima vez que dijo que sabe sonar
    private volatile String[] estereoNombres = new String[0];
    private long sonabaAqui = 0, sinConnect = 0;
    private volatile boolean estereoSono, estereoFallo;
    // Se pidio musica al estereo y todavia no suena: si no puede, se prueba otro camino solo, sin pedirle nada a Axel.
    private volatile long allaDesde = 0, aquiHasta = 0;
    private volatile int allaPaso = 0;
    private volatile String allaQue = "";
    boolean musicaWifi() { return porWifi() && SystemClock.elapsedRealtime() > aquiHasta; }
    private void esperoAlla(String que, int paso) { allaQue = que; allaPaso = paso; allaDesde = SystemClock.elapsedRealtime(); }
    private void cuidarAlla(long t) {
        if (allaDesde == 0) return;
        if (!porWifi()) { allaDesde = 0; return; }
        if (t - allaDesde < 4000) return;
        if (estereoSono) { allaDesde = 0; return; }
        if (estado != ESPERA) return;
        if (allaPaso == 1 && t - allaDesde > 9000) { if (allaQue.isEmpty()) { esperoAlla("", 2); hazEnEstereo("m:seguir"); } else ponerAlla(allaQue); return; }
        if (allaPaso != 2 || !(estereoFallo && t - allaDesde > 6000) && t - allaDesde < 30000) return;
        final String q = allaQue;
        if (!internet()) { allaDesde = 0; aquiHasta = t + 10 * 60000L; decir("No hay internet. Pongo tu música descargada.", musicaSinRed(), false); return; }
        // El estéreo está conectado: NUNCA pasar la música al teléfono aunque Spotify tarde. Se le vuelve a insistir al estéreo.
        if (q.isEmpty()) { esperoAlla("", 2); hazEnEstereo("m:seguir"); } else ponerAlla(q);
    }
    /** Sin internet: lo descargado, en el estereo o en este telefono. */
    private Runnable musicaSinRed() {
        return new Runnable() { @Override public void run() {
            final String u = Datos.p(Voz.this).getString("sin_red_uri", "");
            suenaAlla = true;
            if (musicaWifi()) { esperoAlla("", 2); hazEnEstereo("d:" + u); return; }
            despertarSpotify(); // sigue con lo ultimo; si esta descargado, suena
            h.postDelayed(new Runnable() { @Override public void run() { if (mandoSpotify != null && (!u.isEmpty() || !audio.isMusicActive())) try { mandoSpotify.getTransportControls().playFromUri(Uri.parse(u.isEmpty() ? GUARDADAS : u), new Bundle()); } catch (RuntimeException e) { /* sigue el otro camino */ } } }, 2500);
            h.postDelayed(new Runnable() { @Override public void run() {
                if (estado != ESPERA || audio.isMusicActive()) { soltarSpotify(); return; }
                volverAlexia = Pantalla.visible;
                if (lanzar(new Intent(Intent.ACTION_VIEW, Uri.parse(u.isEmpty() ? GUARDADAS : u)).setPackage(SPOTIFY), "Spotify")) volverAWaze();
                for (int i = 1; i <= 3; i++) h.postDelayed(new Runnable() { @Override public void run() { if (estado == ESPERA && !audio.isMusicActive()) tecla(KeyEvent.KEYCODE_MEDIA_PLAY).run(); } }, 2500L * i);
                h.postDelayed(new Runnable() { @Override public void run() { soltarSpotify(); if (estado == ESPERA && !audio.isMusicActive()) avisar("No encontré música descargada en el teléfono."); } }, 10500);
            } }, 8000);
        } };
    }
    private static final String GUARDADAS = "spotify:collection:tracks", SIN_RED = "No hay internet en este momento. Pongo tu música descargada.";
    private android.media.session.MediaController mandoSpotify;
    private volatile boolean hayInternet = true;
    int foco() { return Salida.foco(hayApp(), hayInternet); }
    String focoDice() { return Salida.dice(hayApp(), hayInternet); }
    boolean porWifi() { return porWifi && hayApp(); }
    @Override public void estereo(boolean suena, boolean fallo, String nombres) {
        estereoSono = suena; estereoFallo = fallo;
        estereoSuena = SystemClock.elapsedRealtime();
        estereoNombres = nombres.length() > 300 ? new String[0] : nombres.split("\\|");
        if (porWifi && estado == ESPERA && SystemClock.elapsedRealtime() - hazHora > 4000) suenaAlla = suena;
    }
    private boolean salidaPropia() {
        try { for (android.media.AudioDeviceInfo d : audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS)) if (Salida.esPropia(d.getType())) return true; } catch (RuntimeException e) { return true; }
        return false;
    }
    /** Si el Bluetooth se cae y el estereo sigue por WiFi, la musica y la voz se pasan alla solas. */
    private final Runnable mirarSalida = new Runnable() { @Override public void run() {
        if (cerrado) return;
        long t = SystemClock.elapsedRealtime();
        boolean app = hayApp() && t - estereoSuena < 15000 && estereoSuena > 0 && !pausada(), propia = salidaPropia();
        if (propia && audio.isMusicActive() && estado == ESPERA) sonabaAqui = t;
        boolean seCayo = salida.huboPropia;
        // "Sonido: siempre en el estéreo" se queda fijo y NO se borra solo (antes se reseteaba al teléfono tras un rato).
        boolean cambio = salida.vuelta(Datos.p(Voz.this).getInt("sonido", 0), app, propia, t);
        porWifi = salida.porWifi;
        hayInternet = internet();
        redPropia.vuelta(Datos.p(Voz.this).getBoolean("red_propia", true) && Datos.p(Voz.this).getBoolean("estereo", true) && !pausada(), hayEstereo(), t);
        cuidarAlla(t);
        if (salida.regreso && tel.llamada() == 0) pasarAca();
        if (cambio && tel.llamada() == 0) {
            suenaAlla = false;
            if (seCayo) aviso = "Se cayó el Bluetooth. Sigo en el estéreo por WiFi.";
            if (seCayo && sonabaAqui > 0 && t - sonabaAqui < 15000 && Datos.p(Voz.this).getInt("sonido", 0) == 0) pasarAlla();
        }
        h.postDelayed(this, 1500);
    } };
    /** Regreso el Bluetooth: la musica vuelve al Spotify del telefono, en el mismo punto. */
    private void pasarAca() {
        boolean sonaba = suenaAlla && estereoSono || estado != ESPERA && pausadaAlla;
        allaDesde = 0; pausadaAlla = false;
        if (!sonaba) return;
        aviso = "Volvió el Bluetooth. La música sigue en tu teléfono.";
        hazEnEstereo("m:parar");
        musica.execute(new Runnable() { @Override public void run() {
            try {
                Thread.sleep(2200); // el estereo pregunta cada segundo y medio
                if (web.conectado()) { String ap = aparatoAqui(""); if (ap != null) { web.pasar(ap); return; } }
            } catch (InterruptedException e) { return; } catch (Exception e) { /* queda el play normal */ }
            h.post(tecla(KeyEvent.KEYCODE_MEDIA_PLAY));
        } });
    }
    private void pasarAlla() {
        suenaAlla = true;
        musica.execute(new Runnable() { @Override public void run() {
            try { if (web.conectado()) { String ap = aparatoEstereo(); if (ap != null) { web.pasar(ap); esperoAlla("", 1); return; } } } catch (Exception e) { /* queda el otro camino */ }
            esperoAlla("", 2);
            hazEnEstereo("m:seguir");
        } });
    }
    /** La busca y la pone el Spotify del estereo, sin pasar por la conexion oficial. */
    private void ponerAlla(String que) { suenaAlla = true; esperoAlla(que, 2); hazEnEstereo("p:" + (que.length() > 120 ? que.substring(0, 120) : que)); }

    /** Para una alarma o recordatorio, fuera del hilo principal: si la musica esta saliendo por el estereo, ahi se pone la cancion. Verdadero: ya suena alla. */
    boolean cancionAlla(String que, boolean varias) throws InterruptedException {
        if (cerrado || pausada() || !musicaEstereo()) return false;
        try {
            SpotifyWeb w = web(this);
            SpotifyWeb.Eleccion e = w.elegir(que, varias);
            String ap = e == null ? null : aparatoEstereo();
            if (ap != null) {
                w.tocar(e, ap);
                Thread.sleep(3000);
                for (int i = 0; i < 6; i++) { if (musicaWifi() ? estereoSono : w.suena() != null) return true; Thread.sleep(1200); }
            }
        } catch (InterruptedException e) { throw e; } catch (Exception e) { /* se le pide a la app del estereo */ }
        if (!musicaWifi()) return false;
        ponerAlla(que);
        Thread.sleep(4000);
        for (int i = 0; i < 9; i++) { if (estereoSono) return true; Thread.sleep(1200); }
        return false;
    }
    boolean suenaEstereo() { return musicaWifi() ? estereoSono : musicaEstereo(); }
    void callaEstereo() { callarMusica(); }

    // La voz: se hace el audio aqui, viaja cifrado y suena en el estereo.
    private volatile long vozN = 0;
    private volatile byte[] vozAudio;
    private volatile boolean vozTomada;
    private volatile float vozTono = 1, vozPaso = 1;
    private int vozF = 0;
    private String vozTexto = "";
    private boolean vozAlla(final String t, final int f) {
        if (!porWifi() || !ttsListo || f < 0) return false;
        final File g = new File(getCacheDir(), "wifi.wav");
        vozPropia(); tts.setPitch(tonoVoz()); tts.setSpeechRate(1.05f * ritmo());
        vozTexto = t;
        if (tts.synthesizeToFile(t, new Bundle(), g, "w" + f) != TextToSpeech.SUCCESS) return false;
        h.postDelayed(new Runnable() { @Override public void run() { if (f == frase && estado == HABLANDO && vozN == 0 && vozF != f) { tts.stop(); vozF = f; vozAqui(t, f); } } }, (fina ? 6000 : 3500) + t.length() * 12L);
        return true;
    }
    private void hechoAlla(final String id, final boolean bien) { h.post(new Runnable() { @Override public void run() {
        if (estado != HABLANDO || !id.equals("w" + frase) || vozF == frase) return;
        if (!bien || !publicarVoz(new File(getCacheDir(), "wifi.wav"), vozTexto, frase, 1, 1)) { vozF = frase; vozAqui(vozTexto, frase); }
    } }); }
    private boolean publicarVoz(File a, final String t, final int f, float tono, float paso) {
        if (!porWifi() || a.length() < 200 || a.length() > 12 << 20) return false;
        byte[] b = new byte[(int) a.length()];
        try { java.io.DataInputStream d = new java.io.DataInputStream(new java.io.FileInputStream(a)); try { d.readFully(b); } finally { d.close(); } } catch (java.io.IOException e) { return false; }
        vozAudio = b; vozTono = tono; vozPaso = paso; vozTomada = false; vozF = f;
        final long n = System.currentTimeMillis();
        vozN = n;
        h.postDelayed(new Runnable() { @Override public void run() { if (vozN == n && !vozTomada && f == frase && estado == HABLANDO) { vozN = 0; vozAqui(t, f); } } }, 3000); // el estereo no vino por ella
        return true;
    }
    org.json.JSONObject pedazoVoz(long id, int k) throws Exception {
        byte[] b = vozAudio;
        if (id == 0 || id != vozN || b == null) return new JSONObject().put("n", 0);
        vozTomada = true;
        return new JSONObject().put("n", Salida.pedazos(b.length)).put("d", android.util.Base64.encodeToString(Salida.pedazo(b, k), android.util.Base64.NO_WRAP)).put("tono", vozTono).put("paso", vozPaso);
    }
    private void vozTermino(long n, boolean bien) {
        if (n == 0 || n != vozN) return;
        vozN = 0; vozAudio = null;
        if (bien) fin("f" + vozF); else if (vozF == frase && estado == HABLANDO) vozAqui(vozTexto, vozF);
    }

    String pista() { return pista; }
    String artista() { return artista; }
    /** Pregunta a Spotify que suena, solo si alguien esta viendo la pantalla. */
    private final Runnable mirarCancion = new Runnable() { @Override public void run() {
        if (cerrado) return;
        if ((Pantalla.visible || hayEstereo()) && !dj && web.conectado() && sonando()) musica.execute(new Runnable() { @Override public void run() {
            try { final String[] s = web.suena(); if (s != null) h.post(new Runnable() { @Override public void run() { nuevaPista(s[0], s[1], s[2]); } }); } catch (Exception e) { /* a la otra */ }
        } });
        h.postDelayed(this, 7000);
    } };
    // Si suena en el telefono se le pregunta al audio; en el estereo se sigue lo ultimo que se pidio.
    private volatile boolean suenaAlla, sonaba;
    boolean sonando() { if (musicaEstereo()) return suenaAlla; if (estado == ESPERA) sonaba = audio.isMusicActive(); return sonaba; }
    volatile boolean fingida;
    void fingir(boolean si) { fingida = si; if (si) { if (estado != ESPERA) cancelar(); pararOido(); } else arrancarOido(); }
    boolean ocupada() { return estado != ESPERA; }
    int modoOrbe() { return estado == OYENDO ? 1 : estado == PENSANDO ? 2 : estado == HABLANDO ? 3 : 0; }
    boolean enDj() { return dj && !remix; }
    boolean enRemix() { return remix; }
    private boolean enLlamada;
    /** En llamada suelta el microfono y se calla; al colgar vuelve a esperar su nombre. */
    private final Runnable cuidarLlamada = new Runnable() { @Override public void run() {
        if (cerrado) return;
        boolean si = tel.llamada() == 2;
        if (tel.llamada() != 0) Interprete.detener();
        if (si && !enLlamada) { enLlamada = true; if (estado != ESPERA) callado(); pararOido(); }
        else if (!si && enLlamada) { enLlamada = false; if (estado == ESPERA) arrancarOido(); }
        h.postDelayed(this, 700);
    } };
    void callado() { seguirVivo = false; callar(); aviso = ""; contesto = ""; descansar(null); }
    void luego(Runnable r, long ms) { if (!cerrado) h.postDelayed(r, ms); }
    String dichoAhora() { return estado == OYENDO ? dicho : ""; }
    @Override public String privado(String k, String d, String llave) throws Exception { return tel.atender(k, d, llave); }

    void controlEstereo() {
        boolean quiere = Datos.p(this).getBoolean("estereo", true);
        if (!quiere) { if (control != null) { control.detener(); control = null; faro.apagar(); soltarRed(); } return; }
        if (control != null) return;
        try {
            Control c = new Control(this, leerArchivo("estereo.html"));
            c.iniciar(Datos.PUERTO);
            control = c;
            faro = new Faro(Datos.id(this), Datos.nombre(this), Datos.PUERTO, new Faro.Oyente() { @Override public void aviso(final Turno.Aviso a) {
                h.post(new Runnable() { @Override public void run() { otroTelefono(a, false); } });
            } });
            android.net.wifi.WifiManager w = (android.net.wifi.WifiManager) getApplicationContext().getSystemService(WIFI_SERVICE);
            if (w != null) {
                avisosRed = w.createMulticastLock("alexia"); avisosRed.setReferenceCounted(false); avisosRed.acquire();
                // WiFi a todo lo que da mientras servimos al estereo: si se duerme, al estereo se le cae la conexion y deja de sonar.
                try { wifiFuerte = w.createWifiLock(Build.VERSION.SDK_INT >= 29 ? android.net.wifi.WifiManager.WIFI_MODE_FULL_HIGH_PERF : 3, "alexia:estereo"); wifiFuerte.setReferenceCounted(false); wifiFuerte.acquire(); } catch (RuntimeException e) { /* algunos equipos no lo permiten */ }
            }
        } catch (Exception e) { aviso = "No pude abrir el control del estéreo"; }
    }

    static SpotifyWeb web(final Context c) {
        return new SpotifyWeb(almacen(c));
    }

    static SpotifyWeb.Almacen almacen(final Context c) {
        return new SpotifyWeb.Almacen() {
            @Override public String leer(String k) { return Datos.p(c).getString(k, ""); }
            @Override public void guardar(String k, String v) { Datos.p(c).edit().putString(k, v).commit(); }
        };
    }

    void enlaceTelefonos() {
        boolean quiere = Datos.p(this).getBoolean("recibir", true) && Enlace.permiso(this);
        if (!quiere) { if (enlace != null) { enlace.cerrar(); enlace = null; } return; }
        if (enlace == null) enlace = new Enlace(this, new Enlace.Oyente() {
            @Override public void turno(final Turno.Aviso a, final String quien) { h.post(new Runnable() { @Override public void run() { boolean mio = esMio(a.id) || Permiso.automatico(permitidas(quien)); if (mio) recordar("bt_mios", quien); otroTelefono(a, mio); } }); }
            @Override public void llego(final String d, final String quien, final String nombre) {
                h.post(new Runnable() { @Override public void run() { if (!cerrado) llegoDireccion(new Permiso(d, quien, nombre, SystemClock.elapsedRealtime())); } });
            }
        });
    }

    // ---------- Direcciones de otros telefonos ----------
    private final java.util.ArrayDeque<Permiso> porPermitir = new java.util.ArrayDeque<Permiso>();
    private Permiso preguntada;
    private int permitidas(String quien) { return Datos.p(this).getInt("dir_ok_" + quien, 0); }
    /** La que espera respuesta, o null. Vence a los 3 minutos. */
    Permiso pideDireccion() {
        while (!porPermitir.isEmpty() && SystemClock.elapsedRealtime() - porPermitir.peek().hora > 180000) { porPermitir.poll(); quitarNotaDireccion(); }
        return porPermitir.peek();
    }
    private void quitarNotaDireccion() { ((NotificationManager) getSystemService(NOTIFICATION_SERVICE)).cancel(5); }

    private void llegoDireccion(Permiso p) {
        if (!p.suelta && Permiso.automatico(permitidas(p.quien))) { abrirDireccion(p); return; }
        if (porPermitir.size() < 5) porPermitir.add(p);
        preguntarDireccion();
    }

    private void preguntarDireccion() {
        final Permiso p = pideDireccion();
        if (p == null || p == preguntada) return;
        preguntada = p;
        if (!p.suelta && Permiso.automatico(permitidas(p.quien))) { porPermitir.poll(); abrirDireccion(p); return; } // con la anterior ya quedo permitido
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        nm.createNotificationChannel(new NotificationChannel("aviso", "Avisos", NotificationManager.IMPORTANCE_HIGH));
        nm.notify(5, new Notification.Builder(this, "aviso").setSmallIcon(R.drawable.ic_nota).setContentTitle(p.nombre + " te manda una dirección").setContentText(p.lugar()).setAutoCancel(true)
                .setContentIntent(PendingIntent.getActivity(this, 5, new Intent(this, Pantalla.class), PendingIntent.FLAG_IMMUTABLE))
                .addAction(new Notification.Action.Builder(null, "Permitir", PendingIntent.getService(this, 6, new Intent(this, Voz.class).setAction("dir_si"), PendingIntent.FLAG_IMMUTABLE)).build())
                .addAction(new Notification.Action.Builder(null, "No", PendingIntent.getService(this, 7, new Intent(this, Voz.class).setAction("dir_no"), PendingIntent.FLAG_IMMUTABLE)).build()).build());
        dirlaCuandoPueda(p);
    }
    /** Espera a que termine lo que este haciendo. En pausa no habla: queda el aviso en pantalla. */
    private void dirlaCuandoPueda(final Permiso p) {
        if (cerrado || pausada() || porPermitir.peek() != p) return;
        if (estado == ESPERA) decir(p.suelta ? "Te mandan esta dirección: " + p.lugar() + ". ¿La acepto? Di sí o no." : p.nombre + " te manda una dirección. ¿La abro? Di sí o no.", null, true);
        else h.postDelayed(new Runnable() { @Override public void run() { dirlaCuandoPueda(p); } }, 1500);
    }

    void responderDireccion(boolean si) {
        Permiso p = pideDireccion();
        if (p == null) return;
        porPermitir.poll();
        quitarNotaDireccion();
        if (p.suelta) { if (si) cerrarBuzon(); }
        else Datos.p(this).edit().putInt("dir_ok_" + p.quien, Permiso.cuenta(permitidas(p.quien), si)).apply();
        if (si) abrirDireccion(p); else decir("Listo, no la abro.", null, false);
        h.postDelayed(new Runnable() { @Override public void run() { preguntarDireccion(); } }, 6000);
    }

    private void abrirDireccion(final Permiso p) {
        if (rec != null) rec.cancel();
        final String d = Mapas.preferido(p.destino, prefiereGoogle());
        if (enEstereo() || Datos.p(this).getBoolean("llegan_estereo", false) && hayEstereo()) { alEstereo(d); decir(p.suelta ? "Va. La abro en el estéreo." : "Dirección de " + p.nombre + ". La abro en el estéreo.", null, false); return; }
        decir(p.suelta ? "Va. Abro el mapa." : "Dirección de " + p.nombre + ". Abro el mapa.", new Runnable() { @Override public void run() { irA(d); } }, false);
    }
    // ---------- Una direccion de cualquier telefono, sin app: con un codigo que se escanea ----------
    private volatile Buzon buzon;
    String ligaBuzon() { Buzon b = buzon; return b == null || b.vence == 0 ? "" : b.liga(); }
    long venceBuzon() { Buzon b = buzon; return b == null ? 0 : b.vence; }
    void cerrarBuzon() {
        final Buzon b = buzon;
        buzon = null;
        if (b != null) new Thread(new Runnable() { @Override public void run() { b.cerrar(); } }, "cierra").start();
    }
    private boolean deBuzon(String texto) {
        int q = Buzon.orden(texto);
        if (q < 0 || q == 0 && buzon == null) return false;
        if (q == 0) { cerrarBuzon(); decir("Listo, quité el código.", null, false); } else abrirBuzon();
        return true;
    }
    void abrirBuzon() {
        if (!internet()) { decir("Para recibir una dirección necesito internet.", null, false); return; }
        if (!ligaBuzon().isEmpty()) { mostrarBuzon(); return; }
        final Buzon b = Buzon.nuevo();
        buzon = b;
        estado = PENSANDO;
        final int mio = ++turno;
        new Thread(new Runnable() { @Override public void run() {
            boolean x = b.abrir();
            if (!x && buzon == b) { SystemClock.sleep(800); x = b.abrir(); }
            final boolean bien = x;
            h.post(new Runnable() { @Override public void run() {
                if (cerrado || buzon != b) return;
                if (!bien) { buzon = null; if (mio == turno) decir("No pude preparar el código. Intenta otra vez en un momento.", null, false); return; }
                b.vence = SystemClock.elapsedRealtime() + Buzon.DURA;
                if (mio == turno) mostrarBuzon();
            } });
            while (bien && !cerrado && buzon == b) {
                SystemClock.sleep(3000);
                if (buzon != b) return;
                if (b.vence > 0 && SystemClock.elapsedRealtime() > b.vence + 5000) { vencioBuzon(b); return; }
                final String r = b.recoger();
                if (r == null) continue;
                if (r.isEmpty()) { vencioBuzon(b); return; }
                llegoSuelta(b, r);
            }
        } }, "buzon").start();
    }
    private void vencioBuzon(final Buzon b) { h.post(new Runnable() { @Override public void run() { if (buzon == b) { buzon = null; if (!cerrado && estado == ESPERA) aviso = "El código para recibir direcciones venció"; } } }); }
    private void mostrarBuzon() {
        lanzar(new Intent(this, Ubicame.class), "el código");
        decir("Listo. Que escaneen el código con su cámara. Yo te pregunto antes de abrir nada.", null, false);
    }
    /** Fuera del hilo principal: entiende lo que mandaron y le pone calle y colonia. */
    private void llegoSuelta(final Buzon b, String r) {
        String[] x = Buzon.destino(r);
        String d = x == null ? null : x[0];
        if (d != null && d.startsWith("RESOLVER:")) try { d = Recibir.resolver(d.substring(9)); } catch (Exception e) { d = null; }
        if (d == null) { h.post(new Runnable() { @Override public void run() { if (!cerrado && buzon == b) contar("Me mandaron algo, pero no trae una dirección. Que lo intenten otra vez."); } }); return; }
        d = conPunto(this, d);
        final Permiso p = new Permiso(d, "codigo", "Alguien", SystemClock.elapsedRealtime());
        p.suelta = true;
        p.donde = enLetras(d, x[1]);
        h.post(new Runnable() { @Override public void run() { if (!cerrado && buzon == b) llegoDireccion(p); } });
    }
    private String enLetras(String d, String escrito) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("[?&]ll=(-?[0-9.]+)(?:,|%2C)(-?[0-9.]+)").matcher(d);
        if (m.find() && android.location.Geocoder.isPresent()) try {
            List<android.location.Address> l = new android.location.Geocoder(this, new Locale("es", "MX")).getFromLocation(Double.parseDouble(m.group(1)), Double.parseDouble(m.group(2)), 1);
            if (l != null && !l.isEmpty() && l.get(0).getAddressLine(0) != null) {
                String s = l.get(0).getAddressLine(0).replaceAll(", (México|Mexico)$", "").replaceAll("\\b\\d{5}\\b ?", "");
                return s.length() > 120 ? s.substring(0, 120) : s;
            }
        } catch (Exception e) { /* queda lo escrito */ }
        return !escrito.isEmpty() ? escrito : m.reset().find() ? "un punto en el mapa" : "";
    }
    static void olvidarPermitidos(Context c) {
        android.content.SharedPreferences.Editor e = Datos.p(c).edit();
        for (String k : Datos.p(c).getAll().keySet()) if (k.startsWith("dir_ok_")) e.remove(k);
        e.apply();
    }

    private Faro faro;
    private android.net.wifi.WifiManager.MulticastLock avisosRed;
    private android.net.wifi.WifiManager.WifiLock wifiFuerte;
    private void soltarRed() {
        if (avisosRed != null) { if (avisosRed.isHeld()) avisosRed.release(); avisosRed = null; }
        if (wifiFuerte != null) { if (wifiFuerte.isHeld()) wifiFuerte.release(); wifiFuerte = null; }
    }

    // ---------- Un solo telefono activo ----------
    static volatile boolean reclamar; // se toco Encender: este telefono pide el turno
    volatile String pausadaPor = "", desconocido = "", desconocidoNombre = "";
    static final String NADIE = "-";
    /** Se quita el turno sin pasarlo a otro telefono: deja de oir, pero el estereo y los ajustes siguen. */
    void desactivar() {
        dj = false; remix = false; ultimaDelBloque = "";
        pausadaPor = NADIE;
        Datos.p(this).edit().putString("pausada_por", NADIE).apply();
        cancelar();
        contesto = "";
        pararOido();
        avisoNota();
    }
    /** Nombre del telefono donde se supo que esta activa; vacio si en ninguno. */
    String antes() { return pausadaPor.equals(NADIE) ? "" : pausadaPor; }
    boolean pausada() { return !pausadaPor.isEmpty(); }

    private void recordar(String clave, String x) {
        java.util.Set<String> s = new java.util.HashSet<String>(Datos.p(this).getStringSet(clave, new java.util.HashSet<String>()));
        if (s.add(x)) Datos.p(this).edit().putStringSet(clave, s).apply();
    }
    private boolean esMio(String id) { return Datos.p(this).getStringSet("mis_telefonos", new java.util.HashSet<String>()).contains(id); }

    /** Este telefono toma el turno y los demas se pausan. */
    void usarAqui() {
        long d = Math.max(System.currentTimeMillis(), Datos.p(this).getLong("turno_visto", 0) + 1);
        Datos.p(this).edit().putLong("turno_desde", d).putLong("turno_visto", d).remove("pausada_por").apply();
        boolean antes = pausada();
        pausadaPor = "";
        if (antes) { aviso = ""; avisoNota(); arrancarOido(); }
        final String t = Turno.texto(Datos.id(this), d, Datos.nombre(this));
        for (int i = 0; i < 3; i++) h.postDelayed(new Runnable() { @Override public void run() { gritar(t); } }, i * 700L);
        if (!Enlace.permiso(this)) return;
        final java.util.Set<String> a = new java.util.LinkedHashSet<String>(Datos.p(this).getStringSet("bt_mios", new java.util.HashSet<String>()));
        String c = Enlace.central(this);
        if (!c.isEmpty()) a.add(c);
        if (!a.isEmpty()) buscador.execute(new Runnable() { @Override public void run() { for (String x : a) Enlace.mandar(getApplicationContext(), x, t); } });
    }

    private void gritar(final String t) {
        if (cerrado) return;
        try { avisos.execute(new Runnable() { @Override public void run() { Turno.gritar(t, Faro.PUERTO); } }); } catch (RuntimeException e) { /* cerrando */ }
    }
    private final ExecutorService avisos = Executors.newSingleThreadExecutor();
    private final Runnable avisarTurno = new Runnable() { @Override public void run() {
        if (cerrado) return;
        if (!pausada()) gritar(Turno.texto(Datos.id(Voz.this), Datos.p(Voz.this).getLong("turno_desde", 0), Datos.nombre(Voz.this)));
        h.postDelayed(this, 8000);
    } };

    /** seguro: llego por Bluetooth de un telefono ya permitido. Si no, primero se pregunta si es tuyo. */
    private void otroTelefono(Turno.Aviso a, boolean seguro) {
        if (cerrado) return;
        if (seguro) recordar("mis_telefonos", a.id);
        else if (!esMio(a.id)) {
            if (!Datos.p(this).getStringSet("ajenos", new java.util.HashSet<String>()).contains(a.id)) { desconocido = a.id; desconocidoNombre = a.nombre; }
            return;
        }
        if (a.desde > System.currentTimeMillis() + 86400000L) return; // reloj descompuesto
        if (a.desde > Datos.p(this).getLong("turno_visto", 0)) Datos.p(this).edit().putLong("turno_visto", a.desde).apply();
        if (pausada() && !a.nombre.equals(pausadaPor) && a.desde >= Datos.p(this).getLong("turno_visto", 0)) { pausadaPor = a.nombre; Datos.p(this).edit().putString("pausada_por", a.nombre).apply(); avisoNota(); }
        int r = Turno.decidir(!pausada(), Datos.id(this), Datos.p(this).getLong("turno_desde", 0), a);
        if (r == Turno.RESPONDER) gritar(Turno.texto(Datos.id(this), Datos.p(this).getLong("turno_desde", 0), Datos.nombre(this)));
        else if (r == Turno.PAUSAR) {
            dj = false; remix = false; ultimaDelBloque = "";
            pausadaPor = a.nombre;
            Datos.p(this).edit().putString("pausada_por", a.nombre).apply();
            if (estado != ESPERA) cancelar();
            pararOido();
            avisoNota();
        }
    }
    void responderMio(String id, boolean si) { recordar(si ? "mis_telefonos" : "ajenos", id); if (id.equals(desconocido)) desconocido = ""; }
    private void avisoNota() { ((NotificationManager) getSystemService(NOTIFICATION_SERVICE)).notify(1, nota()); }

    // ---------- Permiso para cada estereo ----------
    volatile String pideId = "", pideNombre = "";
    private volatile long pideHora = 0;
    private volatile String permitido = "", llavePermitida = "", negado = "";

    static String numero(String id) { return String.valueOf(100 + (int) (Long.parseLong(id.substring(0, 8), 16) % 900)); }

    @Override public String hola() {
        try { return new JSONObject().put("id", Datos.id(this)).put("nombre", Datos.nombre(this)).put("activa", !pausada() && !fingida).put("estereo", !pausada() && !fingida && hayEstereo()).toString(); } catch (Exception e) { return "{}"; }
    }
    @Override public synchronized String emparejar(String id, String nombre) {
        if (id.equals(permitido)) { String k = llavePermitida; permitido = ""; llavePermitida = ""; return k; }
        if (id.equals(negado)) return "";
        long ahora = SystemClock.elapsedRealtime();
        if (id.equals(pideId)) { pideHora = ahora; return null; }
        if (!pideId.isEmpty() && ahora - pideHora < 20000) return ""; // ya hay otro esperando
        pideId = id; pideNombre = nombre; pideHora = ahora;
        h.post(new Runnable() { @Override public void run() { notaPermiso(); } });
        return null;
    }
    boolean pidiendo() { return !pideId.isEmpty() && SystemClock.elapsedRealtime() - pideHora < 20000; }

    private void notaPermiso() {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        nm.createNotificationChannel(new NotificationChannel("aviso", "Avisos", NotificationManager.IMPORTANCE_HIGH));
        nm.notify(3, new Notification.Builder(this, "aviso").setSmallIcon(R.drawable.ic_nota).setContentTitle("¿Conectar " + pideNombre + "?")
                .setContentText("Toca para permitirlo si ves el número " + numero(pideId)).setAutoCancel(true)
                .setContentIntent(PendingIntent.getActivity(this, 4, new Intent(this, Pantalla.class), PendingIntent.FLAG_IMMUTABLE)).build());
    }
    synchronized void responderPermiso(String id, boolean si) {
        if (!id.equals(pideId)) return;
        if (si) {
            llavePermitida = Datos.azar();
            permitido = id;
            java.util.Set<String> s = new java.util.HashSet<String>(Datos.p(this).getStringSet("estereos", new java.util.HashSet<String>()));
            if (s.size() >= 8) s.clear();
            String nom = pideNombre == null ? "" : pideNombre.replace('\t', ' ').replace('\n', ' ').trim();
            s.add(nom.isEmpty() ? llavePermitida : llavePermitida + "\t" + nom);
            Datos.p(this).edit().putStringSet("estereos", s).commit();
        } else negado = id;
        pideId = "";
        ((NotificationManager) getSystemService(NOTIFICATION_SERVICE)).cancel(3);
    }
    @Override public boolean llaveValida(String c) {
        boolean ok = false;
        for (String x : Datos.p(this).getStringSet("estereos", new java.util.HashSet<String>())) { String k = x.indexOf('\t') >= 0 ? x.substring(0, x.indexOf('\t')) : x; ok |= java.security.MessageDigest.isEqual(k.getBytes(), c.getBytes()); }
        return ok;
    }

    private byte[] leerArchivo(String n) throws Exception {
        InputStream in = getAssets().open(n);
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        byte[] x = new byte[8192];
        int k;
        while ((k = in.read(x)) > 0) b.write(x, 0, k);
        in.close();
        return b.toByteArray();
    }

    @Override public void onDestroy() {
        cerrado = true;
        if (actual == this) {
            actual = null;
            Interprete.detener();
            if (platica == 2) acabarPlatica();
            h.removeCallbacksAndMessages(null);
            pararOido();
            if (rec != null) rec.destroy();
            callar();
            voces.shutdownNow();
            if (tts != null) tts.shutdown();
            Mareo.quitar();
            if (redPropia != null) redPropia.bajar();
            try { unregisterReceiver(spotify); } catch (RuntimeException e) { /* no estaba */ }
            if (pasoSensor != null) try { sensores.unregisterListener(oyePasos); } catch (RuntimeException e) { /* nada */ }
            if (control != null) { control.detener(); if (faro != null) faro.apagar(); }
            soltarRed();
            if (enlace != null) enlace.cerrar();
            if (recibo != null) recibo.cerrar();
            if (aux != null) aux.cerrar();
            if (flota != null) flota.quitar();
            if (sonar != null) sonar.callar();
            if (buscar != null) buscar.cerrar();
            soltarFoco();
            red.shutdownNow();
            buscador.shutdownNow();
            avisos.shutdownNow();
            musica.shutdown(); // alcanza a regresar el volumen del estereo
            if (despierto != null && despierto.isHeld()) despierto.release();
        }
        Vigia.poner(this);
        super.onDestroy();
    }

    private Notification nota() {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        nm.createNotificationChannel(new NotificationChannel("activa", "Alexia activa", NotificationManager.IMPORTANCE_LOW));
        PendingIntent abrir = PendingIntent.getActivity(this, 0, new Intent(this, Pantalla.class), PendingIntent.FLAG_IMMUTABLE);
        PendingIntent ha = PendingIntent.getService(this, 1, new Intent(this, Voz.class).setAction(HABLAR), PendingIntent.FLAG_IMMUTABLE);
        PendingIntent de = PendingIntent.getService(this, 2, new Intent(this, Voz.class).setAction(DETENER), PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this, "activa").setSmallIcon(R.drawable.ic_nota).setContentTitle(pausada() ? "Alexia en pausa" : "Alexia está escuchando su nombre")
                .setContentText(pausada() ? antes().isEmpty() ? "Desactivada en este teléfono" : "Está activa en " + pausadaPor : "Di “" + Datos.llamado(this) + "” y lo que necesites, de corrido").setContentIntent(abrir).setOngoing(true)
                .addAction(new Notification.Action.Builder(null, pausada() ? "Usar aquí" : "Hablar", pausada() ? PendingIntent.getService(this, 4, new Intent(this, Voz.class).setAction(USAR), PendingIntent.FLAG_IMMUTABLE) : ha).build())
                .addAction(new Notification.Action.Builder(null, "Apagar", de).build()).build();
    }

    /** La version 2.1 podia guardar un codigo que ya no se usa: se borra del telefono. */
    private void borrarCodigoViejo() {
        if (!Datos.p(this).contains("codigo_apps") && !Datos.p(this).contains("codigo_usado")) return;
        Datos.p(this).edit().remove("codigo_apps").remove("codigo_usado").commit();
        try {
            java.security.KeyStore k = java.security.KeyStore.getInstance("AndroidKeyStore");
            k.load(null);
            k.deleteEntry("alexia_codigo_apps");
        } catch (Exception e) { /* no habia */ }
    }

    // ---------- Oido: espera el nombre ----------

    private void arrancarOido() {
        if (cerrado || grabando || enLlamada || fingida || pausada() || hiloOido != null || estado == OYENDO) return;
        oidoVivo = oidoSuena = SystemClock.elapsedRealtime();
        Thread t = new Thread(new Runnable() { @Override public void run() { oir(); } }, "oido");
        hiloOido = t;
        t.start();
    }

    private boolean grabando;
    /** La camara y el traductor usan el microfono: mientras, no espera su nombre. */
    void prestarMicro(boolean si) {
        if (cerrado) return;
        if (si) { if (estado != ESPERA) cancelar(); grabando = true; pararOido(); }
        else { grabando = false; if (estado != OYENDO) arrancarOido(); }
    }
    /** Pausa la musica mientras se traduce, para oir bien, y luego la regresa. */
    void silencio(boolean si) { if (cerrado) return; if (si) { pedirFoco(); pausarAlla(); } else if (estado == ESPERA) { soltarFoco(); seguirAlla(); } }
    /** Que hacer al abrirse; lo pone solo Alexia, nunca otra app. */
    private void abrirCamara(final int que, String t) { decir(t, new Runnable() { @Override public void run() { Camara.pedido = que; Camara.pedidoHora = SystemClock.elapsedRealtime(); lanzar(new Intent(Voz.this, Camara.class), "la cámara"); } }, false); }
    /** Suelta el microfono mientras la pantalla graba un nombre; al terminar escucha el que quede elegido. */
    void grabarNombre(boolean si) {
        if (si) cancelar();
        grabando = si;
        if (!si) aux.cargarFrase();
        pararOido();
        ((android.app.NotificationManager) getSystemService(NOTIFICATION_SERVICE)).notify(1, nota());
        if (!si && estado != OYENDO) arrancarOido();
    }

    private void pararOido() {
        Thread t = hiloOido;
        hiloOido = null;
        if (t != null && t != Thread.currentThread()) {
            try { t.join(600); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        }
    }

    private void oir() {
        android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_URGENT_AUDIO);
        final Thread yo = Thread.currentThread();
        AudioRecord r = null;
        try {
            if (oido == null) oido = new Oido(getAssets().open("oido.bin"));
            synchronized (oido) {
                oido.reiniciar();
                if (aux.frase != null) aux.frase.reiniciar();
                int min = AudioRecord.getMinBufferSize(16000, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
                r = new AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, 16000, AudioFormat.CHANNEL_IN_MONO,
                        AudioFormat.ENCODING_PCM_16BIT, Math.max(min, 32000));
                if (r.getState() != AudioRecord.STATE_INITIALIZED) throw new IllegalStateException("microfono ocupado");
                r.startRecording();
                short[] b = new short[Oido.BLOQUE];
                final float[] propio = Datos.modelo(this);
                float[] lim = limites();
                float exige = exigeAhora();
                Nombre.Juez juez = new Nombre.Juez();
                int cuenta = 1;
                double piso = 200;
                short[] a1 = null, a2 = null; // lo ultimo que se oyo, por si la frase viene pegada
                while (hiloOido == yo) {
                    int n = 0;
                    while (n < b.length && hiloOido == yo) {
                        int k = r.read(b, n, b.length - n);
                        if (k <= 0) throw new IllegalStateException("microfono cortado");
                        n += k;
                    }
                    if (hiloOido != yo) break;
                    long ahora = SystemClock.elapsedRealtime();
                    oidoVivo = ahora;
                    int pico = 0;
                    for (short q : b) pico = Math.max(pico, Math.abs(q));
                    if (pico > 2) oidoSuena = ahora; // un microfono de verdad nunca da silencio perfecto
                    if (cuenta++ % 10 == 0) { lim = limites(); exige = exigeAhora(); }
                    int j = propio == null ? oido.juzga(b, exige) : 0;
                    if (j < 0) casiHora = ahora;
                    boolean nombre = j > 0;
                    if (propio != null) { oido.mirar(b); float v = oido.propio(propio); if (v >= .8f) casiHora = ahora; nombre = juez.oye(v, lim[2], lim[3]); if (nombre) casiHora = 0; }
                    Frase fr = aux.frase;
                    if (fr != null && aux.escuchaFrase() && fr.oye(oido, aux.limite())) h.post(new Runnable() { @Override public void run() { if (!cerrado) aux.oida(); } });
                    if (nombre) {
                        final Corrido co = puedeCorrido() ? new Corrido(piso, a2, a1, b) : null;
                        h.post(new Runnable() { @Override public void run() { if (hiloOido == yo) { hiloOido = null; porNombre = SystemClock.elapsedRealtime(); corrido = co; activar(); corrido = null; } if (co != null && co.turno < 0) co.parar(); } });
                        // El tono ya va a sonar; mientras, se sigue oyendo para no perder nada de lo que diga.
                        while (co != null && !cerrado && (co.turno < 0 || co.turno == turno)) {
                            int n2 = 0;
                            while (n2 < b.length) { int k = r.read(b, n2, b.length - n2); if (k <= 0) break; n2 += k; }
                            oidoVivo = oidoSuena = SystemClock.elapsedRealtime();
                            if (n2 < b.length || !co.mete(b)) break;
                        }
                        if (co != null) co.parar();
                        final AudioRecord z = r; r = null;
                        try { z.stop(); } catch (RuntimeException e) { /* ya parado */ }
                        z.release();
                        if (co != null) co.soltado = true;
                        break;
                    }
                    a2 = a1; a1 = b.clone(); piso = piso * .97 + Corrido.fuerza(b) * .03;
                }
            }
        } catch (final Exception e) {
            if (hiloOido == yo) h.postDelayed(new Runnable() { @Override public void run() {
                if (hiloOido != yo) return;
                aviso = "El micrófono está ocupado por otra app. Sigo intentando.";
                hiloOido = null;
                arrancarOido();
            } }, 3000);
        } finally {
            if (r != null) { try { r.stop(); } catch (RuntimeException e) { /* ya parado */ } r.release(); }
        }
    }

    // Poco sensible, normal y muy sensible: {detector, filtro, nombre propio de una vez, nombre propio dos veces casi seguidas}
    private static final float[][] LIMITES = {{0.25f, 0.7f, 0.995f, 0.97f}, {0.1f, 0.5f, 0.99f, 0.95f}, {0.02f, 0.5f, 0.975f, 0.88f}};
    private volatile long oidoVivo = 0, oidoSuena = 0, casiHora = 0;
    private long porNombre = 0, falsaHora = 0, revivido = 0;
    private boolean conMusica() { return audio.isMusicActive() || porWifi && estereoSono; }
    private float exigeAhora() { return Oido.exige(Datos.p(this).getInt("sensible", 1), Datos.p(this).getInt("oido_ajuste", 0), conMusica()); }
    private void aprender(int d) { int a = Datos.p(this).getInt("oido_ajuste", 0); Datos.p(this).edit().putInt("oido_ajuste", Math.max(-3, Math.min(4, a + d))).apply(); }
    /** Tuvo que tocar la pantalla justo despues de decir el nombre: se le exige un poco menos la proxima vez. */
    void tocada() { if (casiHora > 0 && SystemClock.elapsedRealtime() - casiHora < 12000) { casiHora = 0; aprender(1); } }
    /** Se activo por el nombre y nadie dijo nada. Dos veces en 15 minutos: se le exige un poco mas. */
    private void falsa() {
        long t = SystemClock.elapsedRealtime();
        if (porNombre == 0 || t - porNombre > 25000) return;
        porNombre = 0;
        if (falsaHora > 0 && t - falsaHora < 15 * 60000L) { falsaHora = 0; aprender(-1); } else falsaHora = t;
    }
    /** Cada 5 segundos revisa que de verdad este oyendo; si el telefono le quito el microfono, lo vuelve a pedir. */
    private final Runnable cuidarOido = new Runnable() { @Override public void run() {
        if (cerrado) return;
        long t = SystemClock.elapsedRealtime();
        Thread x = hiloOido;
        boolean debe = !grabando && !enLlamada && !fingida && !pausada() && estado == ESPERA && tel.llamada() != 2;
        if (debe && x == null) arrancarOido();
        else if (debe && (!x.isAlive() || oidoVivo > 0 && t - oidoVivo > 7000 || t - oidoSuena > 9000 && t - revivido > 20000)) {
            if (x.isAlive() && t - oidoVivo < 7000 && t - oidoSuena > 9000) aviso = "Tu teléfono me quitó el micrófono. Lo estoy recuperando.";
            revivido = t; oidoVivo = t; oidoSuena = t;
            hiloOido = null; // el hilo viejo se da cuenta y termina solo
            h.postDelayed(new Runnable() { @Override public void run() { arrancarOido(); } }, 400);
        } else if (debe && aviso.startsWith("Tu teléfono me quitó") && t - oidoSuena < 2000) aviso = "";
        h.postDelayed(this, 5000);
    } };
    /** Con musica sonando en el telefono es mas exigente, para que la cancion no la despierte. */
    private float[] limites() {
        int s = Datos.p(this).getInt("sensible", 1);
        float[] l = LIMITES[s < 0 || s > 2 ? 1 : s];
        l = s != 0 && conMusica() ? new float[]{l[0], l[1], Math.max(l[2], 0.99f), Math.max(l[3], 0.95f)} : l.clone();
        double f = Math.pow(1.5, Datos.p(this).getInt("oido_ajuste", 0)); // lo aprendido tambien vale para el nombre propio
        l[2] = (float) (1 - Math.min(.2, (1 - l[2]) * f)); l[3] = (float) (1 - Math.min(.3, (1 - l[3]) * f));
        return l;
    }

    // ---------- Escuchar la orden ----------

    // ---------- Platica seguida ----------
    /** 0 no; 1 sigue oyendo una vez tras contestar; 2 la pidio Axel: aguanta silencios hasta que se despida. */
    private volatile int platica = 0;
    private int silencios = 0;
    private boolean seguirVivo;
    boolean enVivo() { return platica == 2; }
    private void acabarPlatica() { boolean v = platica == 2; platica = 0; silencios = 0; if (v) { subirAlla(); normalizar(); } }
    private volatile int volAntes = -1;
    /** En vivo el Spotify del estereo sigue sonando, muy bajito. Si no deja bajarle, se queda en pausa. */
    private void bajarAlla() {
        if (porWifi() || !musicaEstereo() || !web.conectado() || !pausadaAlla) return; // por WiFi el estereo le baja solo
        musica.execute(new Runnable() { @Override public void run() {
            try {
                int v = web.volumen();
                if (v < 0) return;
                web.volumen(v * fondo() / 100);
                volAntes = v;
                pausadaAlla = false;
                web.boton("play");
            } catch (Exception e) { /* se queda en pausa hasta terminar */ }
        } });
    }
    // ---------- Barrita: que tan fuerte suena la musica detras de la platica ----------
    boolean reunion() { return Datos.p(this).getBoolean("reunion", false); }
    boolean enfilaModo() { return Datos.p(this).getBoolean("enfila", false); }
    int fondo() { return Datos.p(this).getInt("fondo", 20); }
    void fondo(int n) { Datos.p(this).edit().putInt("fondo", Math.max(0, Math.min(100, n))).apply(); aplicarFondo(); }
    private int sesionVoz = 0;
    private android.media.audiofx.LoudnessEnhancer fuerza;
    private int volPuesto = -1;
    /** Musica en el estereo: se cambia solo su volumen. En el telefono comparten volumen: se baja todo y a la voz se le sube lo mismo. */
    private void aplicarFondo() {
        if (platica != 2 || cerrado) return;
        final int n = fondo();
        if (porWifi()) return;
        if (musicaEstereo()) {
            musica.execute(new Runnable() { @Override public void run() { try { if (volAntes >= 0 && platica == 2) web.volumen(volAntes * n / 100); } catch (Exception e) { /* se queda como estaba */ } } });
            return;
        }
        android.content.SharedPreferences p = Datos.p(this);
        int normal = p.getInt("vol_normal", -1), ahora = audio.getStreamVolume(AudioManager.STREAM_MUSIC);
        if (normal < 0 || volPuesto >= 0 && ahora != volPuesto) { normal = ahora; p.edit().putInt("vol_normal", normal).commit(); } // si movio el volumen a mano, ese es el nuevo
        int max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC), i = normal;
        float baja = 0, tope = (100 - n) * .12f; // hasta 12 decibeles menos
        while (i > 1 && decibeles(normal, max) - decibeles(i - 1, max) <= tope) { i--; baja = decibeles(normal, max) - decibeles(i, max); }
        try {
            if (fuerza == null) fuerza = new android.media.audiofx.LoudnessEnhancer(sesion());
            fuerza.setTargetGain(Math.round(baja * 100));
            fuerza.setEnabled(baja > 0);
        } catch (RuntimeException e) { fuerza = null; i = normal; } // sin poder subir la voz, no se baja nada
        audio.setStreamVolume(AudioManager.STREAM_MUSIC, i, 0);
        volPuesto = audio.getStreamVolume(AudioManager.STREAM_MUSIC);
    }
    private int sesion() { if (sesionVoz == 0) sesionVoz = audio.generateAudioSessionId(); return sesionVoz; }
    private float decibeles(int i, int max) {
        if (Build.VERSION.SDK_INT >= 28) try {
            float d = audio.getStreamVolumeDb(AudioManager.STREAM_MUSIC, i, audio.isBluetoothA2dpOn() ? android.media.AudioDeviceInfo.TYPE_BLUETOOTH_A2DP : android.media.AudioDeviceInfo.TYPE_BUILTIN_SPEAKER);
            if (d > -200 && d <= 0) return d;
        } catch (RuntimeException e) { /* se calcula */ }
        return (i - max) * 2.5f;
    }
    /** Regresa el volumen que tenia. */
    private void normalizar() {
        int n = Datos.p(this).getInt("vol_normal", -1);
        if (n >= 0 && (volPuesto < 0 || audio.getStreamVolume(AudioManager.STREAM_MUSIC) == volPuesto)) audio.setStreamVolume(AudioManager.STREAM_MUSIC, n, 0);
        Datos.p(this).edit().remove("vol_normal").commit();
        volPuesto = -1;
        if (fuerza != null) { try { fuerza.release(); } catch (RuntimeException e) { /* ya no */ } fuerza = null; }
    }
    private Bundle conSesion() { Bundle b = new Bundle(); b.putInt(TextToSpeech.Engine.KEY_PARAM_SESSION_ID, sesion()); return b; }

    private void subirAlla() {
        musica.execute(new Runnable() { @Override public void run() {
            int v = volAntes;
            volAntes = -1;
            if (v >= 0) for (int i = 0; i < 3; i++) try { web.volumen(v); return; } catch (Exception e) { try { Thread.sleep(1500); } catch (InterruptedException x) { return; } }
        } });
    }
    private volatile boolean pausadaAlla;
    /** El audio del telefono se pausa solo; el Spotify del estereo hay que pedirselo. */
    private void pausarAlla() {
        if (porWifi() || platica == 2 || pausadaAlla || !musicaEstereo() || !suenaAlla || !web.conectado()) return;
        pausadaAlla = true;
        musica.execute(new Runnable() { @Override public void run() { try { web.boton("pause"); } catch (Exception e) { /* sigue sonando */ } } });
    }
    private void seguirAlla() {
        if (!pausadaAlla) return;
        h.postDelayed(new Runnable() { @Override public void run() {
            if (cerrado || !pausadaAlla || estado != ESPERA || Interprete.trabajando()) return; // ya se pidio otra cosa, o sigue la platica
            pausadaAlla = false;
            musica.execute(new Runnable() { @Override public void run() { try { web.boton("play"); } catch (Exception e) { /* se puede dar play a mano */ } } });
        } }, 1300);
    }

    /** No esta haciendo nada: se puede actualizar sin cortarle nada a Axel. */
    boolean libre() { return estado == ESPERA && platica == 0 && !fingida && !pausada() && tel.llamada() == 0 && !aux.activa() && !aux.pidiendo() && !sonar.activo && !grabando && Despertar.actual == null && !Interprete.trabajando() && !Datos.p(this).getBoolean("trabajo", false); }

    // ---------- Lo dicho de corrido, pegado al nombre ----------
    private Corrido corrido;
    private boolean segunda; // ya se le dio una segunda oportunidad de hablar
    private boolean hayTubo() { return Build.VERSION.SDK_INT >= 33 && Datos.p(this).getInt("tubo_malos", 0) < 2; }
    private boolean puedeCorrido() { return platica == 0 && Datos.p(this).getBoolean("de_corrido", false) && (hayTubo() || conGemini()) && hayInternet; }
    /** Espera a ver si ya venia hablando. Si no dijo nada pegado, se oye como siempre. */
    private void sigueCorrido(final int mio, final Corrido co) {
        if (mio != turno) { co.parar(); return; }
        if (co.habla) {
            if (hayTubo()) { reconocer(mio, co); esperaTubo(mio, co, 0); } else esperaFin(mio, co);
            return;
        }
        if (co.fin || co.ms() > 1500) { clasico(mio, co); return; }
        h.postDelayed(new Runnable() { @Override public void run() { sigueCorrido(mio, co); } }, 60);
    }
    private void clasico(final int mio, final Corrido co) {
        co.parar();
        if (mio != turno || estado != OYENDO) return;
        if (!co.soltado) { h.postDelayed(new Runnable() { @Override public void run() { clasico(mio, co); } }, 40); return; }
        reconocer(mio, null);
    }
    /** El reconocedor de Google recibe lo grabado. Si no contesta poco despues de que se callo, se toma el otro camino. */
    private void esperaTubo(final int mio, final Corrido co, final int van) {
        h.postDelayed(new Runnable() { @Override public void run() { if (mio != turno || estado != OYENDO || co.turno != mio) return; if (co.fin && van >= 14) falloTubo(mio, co); else esperaTubo(mio, co, co.fin ? van + 1 : 0); } }, 250);
    }
    private void falloTubo(int mio, Corrido co) {
        if (mio != turno || co.turno != mio) return;
        Datos.p(this).edit().putInt("tubo_malos", Datos.p(this).getInt("tubo_malos", 0) + 1).apply();
        if (rec != null) { rec.destroy(); rec = null; }
        if (conGemini()) esperaFin(mio, co); else clasico(mio, co);
    }
    private void esperaFin(final int mio, final Corrido co) {
        if (mio != turno) { co.parar(); return; }
        if (!co.fin) { h.postDelayed(new Runnable() { @Override public void run() { esperaFin(mio, co); } }, 80); return; }
        estado = PENSANDO;
        final String llave = Datos.p(this).getString("gemini", ""), yo = Datos.llamado(this);
        red.execute(new Runnable() { @Override public void run() {
            final String t = Gemini.suelto(llave, "Escribe tal cual lo que dice esta persona, en español de México. Le habla a su asistente " + yo + ": suele pedir canciones, lugares, gastos, tareas o mensajes. Contesta SOLO sus palabras, sin comillas ni comentarios. Si no hay palabras claras, contesta: nada", "audio/wav", Tramos.wav(co.todo()), false, 9000)[0].trim();
            h.post(new Runnable() { @Override public void run() {
                if (mio != turno) return;
                if (t.isEmpty() || t.length() > 400 || Comandos.limpiar(t).matches("nada|") || Escrito.sinNombre(t, yo).equals(t) && Comandos.limpiar(t).equals(Comandos.limpiar(yo))) { estado = OYENDO; segunda = true; tono(ToneGenerator.TONE_PROP_BEEP); clasico(mio, co); return; }
                procesar(t);
            } });
        } });
    }
    private void meterTubo(final Corrido co, final android.os.ParcelFileDescriptor p) {
        new Thread(new Runnable() { @Override public void run() {
            java.io.OutputStream o = new android.os.ParcelFileDescriptor.AutoCloseOutputStream(p);
            try { int k = 0; for (byte[] x; (x = co.desde(k)) != null; k += x.length / 2) o.write(x); o.write(new byte[16000]); } catch (Exception e) { /* el reconocedor ya no quiso mas */ }
            try { o.close(); } catch (java.io.IOException e) { /* ya */ }
        } }, "tubo").start();
    }

    void activar() {
        if (cerrado || fingida || estado == OYENDO) return;
        Interprete.detener(); // los dos usan el microfono
        seguirVivo = false;
        if (tel.llamada() == 2) { aviso = "Estás en una llamada"; return; }
        if (pausada()) usarAqui();
        if (sonar.activo) sonar.espera(12000);
        mudo = false; // le hablo: ya puede contestar con voz
        dicho = "";
        estado = OYENDO;
        intentos = 0;
        final int mio = ++turno;
        boolean noCorta = reunion() || enfilaModo(); // reunión y en fila: no cortan la música, le bajan y hablan encima
        natural = false; encima = noCorta;
        final Corrido co = corrido;
        if (co != null) co.turno = mio;
        segunda = false;
        alTerminar = null;
        aviso = "";
        callar();
        pararOido();
        pedirFoco();
        if (!noCorta) pausarAlla();
        if (platica == 0) tono(ToneGenerator.TONE_PROP_BEEP); // en la platica no hay tono: contesta y te toca
        if (co != null) sigueCorrido(mio, co);
        else h.postDelayed(new Runnable() { @Override public void run() { if (mio == turno) reconocer(mio); } }, platica == 0 ? 200 : 120);
        h.postDelayed(new Runnable() { @Override public void run() { if (mio == turno && estado == OYENDO) { segunda = true; nadaOido("No te escuché"); } } }, 12000);
    }

    // ---------- Quien entiende la voz: algunos telefonos (POCO, Xiaomi) traen de fabrica uno sin español ----------
    private int ruta = -1, rutasMalas = 0;
    private List<Object[]> rutas() {
        List<android.content.ComponentName> g = new ArrayList<android.content.ComponentName>();
        for (ResolveInfo x : getPackageManager().queryIntentServices(new Intent("android.speech.RecognitionService"), 0)) {
            String p = x.serviceInfo.packageName;
            if (!p.startsWith("com.google.android") || p.equals("com.google.android.as")) continue; // ese ultimo solo sabe los idiomas descargados
            android.content.ComponentName c = new android.content.ComponentName(p, x.serviceInfo.name);
            if (p.equals("com.google.android.googlequicksearchbox")) g.add(0, c); else g.add(c);
        }
        List<Object[]> r = new ArrayList<Object[]>();
        r.add(new Object[]{null, "es-MX"});
        for (android.content.ComponentName c : g) r.add(new Object[]{c, "es-MX"});
        for (String i : new String[]{"es-US", "es-ES"}) { for (android.content.ComponentName c : g) r.add(new Object[]{c, i}); r.add(new Object[]{null, i}); }
        if (ruta < 0) { // la que funciono la ultima vez
            String k = Datos.p(this).getString("voz_ruta", "");
            ruta = 0;
            for (int i = 0; i < r.size(); i++) if (nombreRuta(r.get(i)).equals(k)) ruta = i;
        }
        return r;
    }
    private static String nombreRuta(Object[] o) { return (o[0] == null ? "" : ((android.content.ComponentName) o[0]).flattenToString()) + "|" + o[1]; }

    private void reconocer(int mio) { reconocer(mio, null); }
    private void reconocer(final int mio, final Corrido co) {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            nadaOido("Falta instalar o activar la app Google para entenderte");
            return;
        }
        if (rec != null) rec.destroy();
        final List<Object[]> rs = rutas();
        final int cual = ruta % rs.size();
        android.content.ComponentName cn = (android.content.ComponentName) rs.get(cual)[0];
        // Si Alexia es la asistente del telefono, Android puede quedarse sin servicio de voz elegido: se busca el de Google.
        if (intentos >= 2 && cn == null && rs.size() > 2 && rs.get(1)[0] != null) cn = (android.content.ComponentName) rs.get(1)[0];
        final String idioma = (String) rs.get(cual)[1];
        final boolean fuera = !internet();
        // Sin internet se usa el oido que trae el telefono, si tiene descargado el español.
        final boolean local = fuera && !sinLocal && Build.VERSION.SDK_INT >= 31 && SpeechRecognizer.isOnDeviceRecognitionAvailable(this);
        rec = local ? SpeechRecognizer.createOnDeviceSpeechRecognizer(this) : cn == null ? SpeechRecognizer.createSpeechRecognizer(this) : SpeechRecognizer.createSpeechRecognizer(this, cn);
        rec.setRecognitionListener(new RecognitionListener() {
            @Override public void onReadyForSpeech(Bundle b) { }
            @Override public void onBeginningOfSpeech() { }
            @Override public void onRmsChanged(float v) { }
            @Override public void onBufferReceived(byte[] b) { }
            @Override public void onEndOfSpeech() { }
            @Override public void onEvent(int t, Bundle b) { }
            @Override public void onPartialResults(Bundle b) {
                ArrayList<String> l = b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                if (mio == turno && l != null && !l.isEmpty() && !l.get(0).isEmpty()) dicho = l.get(0);
            }
            @Override public void onResults(Bundle b) {
                if (mio != turno) return;
                rutasMalas = 0;
                if (co != null) { co.turno = 0; co.parar(); if (b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION) != null) Datos.p(Voz.this).edit().putInt("tubo_malos", 0).apply(); }
                if (!fuera) Datos.p(Voz.this).edit().putString("voz_ruta", nombreRuta(rs.get(cual))).apply();
                ArrayList<String> l = b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                if (l == null || l.isEmpty() || l.get(0).trim().isEmpty()) nadaOido("No te escuché");
                else procesar(l.get(0));
            }
            @Override public void onError(int e) {
                if (mio != turno) return;
                if (co != null) { falloTubo(mio, co); return; }
                if (local && e != SpeechRecognizer.ERROR_NO_MATCH && e != SpeechRecognizer.ERROR_SPEECH_TIMEOUT) { sinLocal = true; reconocer(mio); return; }
                if (fuera && (e == 12 || e == 13 || e == 14 || e == SpeechRecognizer.ERROR_NETWORK || e == SpeechRecognizer.ERROR_NETWORK_TIMEOUT || e == SpeechRecognizer.ERROR_SERVER)) { sordaSinRed(); return; }
                if (e == 12 || e == 13 || e == 14) { // ese servicio no trae español: se prueba con otro, sin molestar
                    ruta = (cual + 1) % rs.size();
                    if (++rutasMalas < rs.size()) { h.postDelayed(new Runnable() { @Override public void run() { if (mio == turno && estado == OYENDO) reconocer(mio); } }, 120); return; }
                    rutasMalas = 0; ruta = 0;
                    nadaOido("Tu teléfono no tiene listo el español para dictar. Actualiza la app Google en Play Store y revisa que tengas internet.");
                    return;
                }
                if (e == SpeechRecognizer.ERROR_NETWORK || e == SpeechRecognizer.ERROR_NETWORK_TIMEOUT) nadaOido("No hay internet para entenderte");
                else if (e == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) nadaOido("La app Google necesita permiso de micrófono");
                else if (e == SpeechRecognizer.ERROR_NO_MATCH || e == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) nadaOido("No te escuché");
                else if ((e == 11 || e == 10 || e == SpeechRecognizer.ERROR_RECOGNIZER_BUSY || e == SpeechRecognizer.ERROR_CLIENT || e == SpeechRecognizer.ERROR_SERVER) && intentos++ < 3) {
                    // El servicio de voz se desconecto: se abre otra vez sin molestar.
                    h.postDelayed(new Runnable() { @Override public void run() { if (mio == turno && estado == OYENDO) reconocer(mio); } }, 500L * intentos);
                }
                else nadaOido("El servicio de voz de Google no respondió (" + e + "). Intenta otra vez.");
            }
        });
        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, idioma);
        i.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
        i.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1);
        // En lugares con ruido, que corte pronto tras un silencio y no se quede escuchando.
        i.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1500L);
        i.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1500L);
        i.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 800L);
        i.putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, getPackageName());
        if (fuera) i.putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true);
        if (co != null) try {
            android.os.ParcelFileDescriptor[] tu = android.os.ParcelFileDescriptor.createPipe();
            i.putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE, tu[0]).putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_CHANNEL_COUNT, 1).putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_ENCODING, AudioFormat.ENCODING_PCM_16BIT).putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_SAMPLING_RATE, Corrido.HZ);
            meterTubo(co, tu[1]);
            final android.os.ParcelFileDescriptor lee = tu[0];
            h.postDelayed(new Runnable() { @Override public void run() { try { lee.close(); } catch (java.io.IOException e) { /* ya */ } } }, 20000);
        } catch (java.io.IOException e) { falloTubo(mio, co); return; }
        try { rec.startListening(i); } catch (RuntimeException e) { nadaOido("No pude abrir el reconocimiento de voz"); }
    }

    private boolean sinLocal;
    /** Sin internet y sin el español descargado no hay como entenderle: si no suena nada, le pone su musica. */
    private void sordaSinRed() {
        sinLocal = false;
        if (platica == 0 && !mudo && !sonando() && Datos.p(this).getBoolean("sin_red_sola", true)) decir(SIN_RED, musicaSinRed(), false);
        else nadaOido("Sin internet no te entendí. Descarga el español en la app Google.");
    }
    private void nadaOido(String a) {
        if (platica > 0 && a.equals("No te escuché")) {
            if (platica == 2 && ++silencios < 8) { turno++; estado = ESPERA; activar(); return; }
            acabarPlatica();
            aviso = "";
            descansar(null);
            return;
        }
        if (a.equals("No te escuché") && !segunda && platica == 0 && !mudo && estado == OYENDO) { segunda = true; reconocer(turno); return; } // un poco mas de tiempo, sin otro tono
        if (a.equals("No te escuché")) falsa();
        acabarPlatica();
        aviso = a;
        tono(ToneGenerator.TONE_PROP_NACK);
        descansar(null);
    }

    /** Vuelve a esperar el nombre, devuelve la musica y despues hace la accion. */
    private void descansar(final Runnable accion) {
        turno++;
        if (rec != null) { rec.cancel(); }
        estado = ESPERA;
        // En vivo, pedir musica o un mapa no corta la platica: lo hace y sigue oyendo.
        if (platica == 2 && seguirVivo && !cerrado) {
            seguirVivo = false;
            if (accion != null) h.postDelayed(accion, 300);
            final int mio = turno;
            h.postDelayed(new Runnable() { @Override public void run() { if (platica == 2 && estado == ESPERA && mio == turno) activar(); } }, accion != null ? 3500 : 700);
            return;
        }
        acabarPlatica();
        soltarFoco();
        seguirAlla();
        if (accion != null) h.postDelayed(accion, 600);
        h.postDelayed(new Runnable() { @Override public void run() { if (estado == ESPERA) arrancarOido(); } }, 300);
    }

    void cancelar() {
        seguirVivo = false;
        callar();
        contesto = "Cancelado";
        aviso = "";
        descansar(null);
    }

    // ---------- Por escrito: contesta con letras, sin voz ni tonos ----------
    /** Queda en silencio desde que se escribe hasta que se le vuelve a hablar. */
    volatile boolean mudo;
    private final List<String[]> charla = new ArrayList<String[]>(); // solo en memoria
    volatile int charlaVez = 0;
    List<String[]> charla() { synchronized (charla) { return new ArrayList<String[]>(charla); } }
    private void apuntar(boolean mio, String t) {
        if (t == null || t.trim().isEmpty()) return;
        synchronized (charla) { charla.add(new String[]{mio ? "yo" : "ella", t.trim()}); while (charla.size() > 40) charla.remove(0); }
        charlaVez++;
    }
    void escribir(String texto) {
        if (cerrado) return;
        if (estado != ESPERA) cancelar();
        mudo = true;
        aviso = "";
        if (pausada()) usarAqui(); // igual que al hablarle: este telefono toma el turno
        String t = Escrito.emparejar(texto, Datos.llamado(this), false);
        String k = Comandos.entender(t).tipo;
        // Un mensaje o una nota va con sus palabras tal cual.
        boolean exacto = tel.redaccion != null || k.equals(Comandos.MENSAJE) || k.equals(Comandos.RESPONDER) || SystemClock.elapsedRealtime() - notaHora < 120000 || Comandos.limpiar(t).matches("(?:toma|haz|guarda|crea|anota|apunta|escribe|agrega|nueva)?(?: una| la)? ?notas?\\b.*");
        if (exacto) {
            String r = Escrito.emparejar(texto, Datos.llamado(this), true);
            t = Comandos.entender(r).tipo.equals(k) || tel.redaccion != null ? r : t;
        }
        if (!t.equals(texto.trim()) && aux.oye(texto)) { dicho = ""; callado(); return; } // la frase de emergencia, tal como la escribio
        procesar(t);
        final int n = charlaVez;
        h.postDelayed(new Runnable() { @Override public void run() {
            // Lo que se hace sin decir nada, como pausa o siguiente, tambien se confirma.
            if (!cerrado && mudo && charlaVez == n && estado == ESPERA && !aux.pidiendo()) apuntar(false, aviso.isEmpty() ? "De acuerdo." : aviso);
        } }, 1100);
    }

    // ---------- Hacer la orden ----------

    void procesar(String texto) {
        if (!ajena && aux.oye(texto)) { dicho = ""; callado(); return; }
        if (!ajena) { haciendo++; if (confirmar.isEmpty()) porHacer.clear(); deEl = texto; sinApuntar = false; }
        if (!mudo) texto = Escrito.sinNombre(texto, Datos.llamado(this)); // a veces repite el nombre junto con la orden
        if (mudo && !ajena) apuntar(true, texto); // despues de revisar la frase de emergencia, que nunca se apunta
        turno++;
        dicho = texto;
        aviso = "";
        estado = PENSANDO;
        if (pideDireccion() != null && Permiso.respuesta(texto) >= 0) { responderDireccion(Permiso.respuesta(texto) == 1); return; }
        if (!ajena && contestaConfirmar(texto)) return;
        final Comandos.Orden o = Comandos.entender(texto);
        silencios = 0;
        if (!ajena && contestaAgua(texto)) return;
        if (!ajena && modoReunion(texto)) return;
        if (!ajena && contigoNoSePuede(texto)) return;
        if (!ajena && contestaPerreo(texto)) return;
        if (!ajena && contestaLugar(texto)) return;
        if (!ajena && familiarBloqueado(texto, o)) return;
        if (!ajena && deRecuerdos(texto)) return;
        if (platica > 0 && Comandos.despide(texto)) { acabarPlatica(); decir("Aquí estoy.", null, false); return; }
        if (o.tipo.equals(Comandos.PLATICA)) {
            if (!conGemini()) { decir("Para platicar, guarda tu llave de Gemini en los ajustes.", null, false); return; }
            if (mudo) { decir("Aquí te leo. Escríbeme lo que quieras.", null, false); return; }
            platica = 2;
            bajarAlla();
            aplicarFondo();
            decir("Va, te escucho. Cuando acabes, di: eso es todo.", null, true);
            return;
        }
        seguirVivo = platica == 2 && !o.tipo.equals(Comandos.CANCELAR);
        if (sonar.activo && (o.tipo.equals(Comandos.ENCONTRADO) || o.tipo.equals(Comandos.CANCELAR))) { sonar.callar(); decir("Qué bueno que me encontraste.", null, false); return; }
        if (o.tipo.equals(Comandos.BUSCAME)) {
            // Si lo tiene en la mano, viendo a Alexia, el que busca es el otro.
            if ((Pantalla.visible || mudo) && !Datos.p(this).getString("gr_codigo", "").isEmpty()) { buscar.otro(""); return; }
            acabarPlatica(); seguirVivo = false; dicho = "";
            descansar(new Runnable() { @Override public void run() { sonar.empezar(); } });
            return;
        }
        if (o.tipo.equals(Comandos.BUSCA_OTRO)) { buscar.otro(o.valor); return; }
        String porNombre = buscar.nombrado(texto);
        if (!porNombre.isEmpty()) { buscar.otro(porNombre); return; }
        if (esperaDato(o) && !(o.tipo.equals(Comandos.PONER) && Categorias.buscar(cats().de(porCompletar.tipo.equals("ingreso") ? "ingreso" : "gasto"), o.valor) == null)) { if (completar(texto)) return; }
        if (!ajena && deGuardar(texto)) return;
        if (deSonido(texto)) return;
        if (deCategorias(texto)) return;
        if (deApoyo(texto)) return;
        if (deBuzon(texto)) return;
        // Con el diseñador a la vista, lo que diga es para el personaje.
        if (!ajena && Disenar.actual != null && Traje.paraDiseno(texto, o.tipo, Disenar.actual.espera())) { Disenar.actual.oir(texto, true); return; }
        if (deTraje(texto)) return;
        if (!ajena && deTarareo(texto)) return;
        if (!ajena && enFila(texto)) return;
        if (!ajena && deCancionPista(texto)) return;
        if (deCercano(texto)) return;
        if (deBienestar(texto)) return;
        if (!ajena && deFamilia(texto)) return;
        if (!ajena && deOrienta(texto)) return;
        if (deAyuda(texto)) return;
        if (!ajena && deCancion(texto)) return;
        if (cita(texto, o)) return;
        if (deLibro(texto, o)) return;
        if (deListas(texto)) return;
        boolean paraBuscar = SystemClock.elapsedRealtime() - preguntaHora < (mudo ? 120000 : 25000);
        preguntaHora = 0;
        if (contestaPropuesta(texto)) return;
        if (tel.redaccion == null && (o.tipo.equals(Comandos.PONER) || o.tipo.equals(Comandos.CHARLA)) && peticionDj(texto)) return;
        Pedido pe = Pedido.de(texto);
        if (pe != null) { atender(pe, texto); return; }
        if (!ajena && Hilo.pideGoogle(texto) && !gemini.tema().isEmpty()) { final String te = gemini.tema(); decir("Aquí están los resultados.", new Runnable() { @Override public void run() { lanzar(new Intent(Voz.this, Buscador.class).putExtra("google", te), "el buscador"); } }, false); return; }
        // Si sigue el tema del que hablan, que lo piense con todo lo anterior a la vista; no una busqueda suelta.
        if (!ajena && conGemini() && gemini.hilo() && Hilo.depende(texto) && (o.tipo.equals(Comandos.CHARLA) || o.tipo.equals(Comandos.BUSCAR) && !v0(o).isEmpty()) && internet()) { platicar(texto); return; }
        if (paraBuscar && o.tipo.equals(Comandos.CHARLA)) { buscarAlgo(texto); return; }
        if (tel.oye(texto, o)) return;
        if (anotar(texto, o)) return;
        String su = ajena ? "" : Anotar.suelto(texto);
        if (!su.isEmpty() && !Trato.delicado(texto)) { porGuardar = Anotar.original(su, texto); porGuardarHora = SystemClock.elapsedRealtime(); decir("¿Lo guardo como tarea, como nota o en compras?", null, true); return; }
        String t = o.tipo;
        final String v = o.valor;
        boolean tocaTema = esperaTema;
        esperaTema = false;
        if (tocaTema && (t.equals(Comandos.CHARLA) || t.equals(Comandos.PONER))) { ponerRemix(v); return; }
        String mom = t.equals(Comandos.PONER) || t.equals(Comandos.CHARLA) ? Animo.momento(texto) : "";
        if (!internet() && (!mom.isEmpty() || t.equals(Comandos.PONER) && Comandos.pideMusica(texto) || t.equals(Comandos.REMIX) || t.equals(Comandos.DJ_SI))) { momento = ""; decir(SIN_RED, musicaSinRed(), false); return; }
        if (t.equals(Comandos.CANCELAR)) cancelar();
        else if (!mom.isEmpty()) ponerMomento(mom);
        else if (t.equals(Comandos.BUSCAR) || t.equals(Comandos.PONER) && !Comandos.pideMusica(texto)) buscarAlgo(v.isEmpty() ? "" : Anotar.original(v, texto));
        else if (t.equals(Comandos.PONER)) {
            momento = "";
            if (!ajena && perreoIntenso(v)) { perreoEspera = true; perreoHora = SystemClock.elapsedRealtime(); decir("No, Axel, piénsalo bien. Tú no eres así. A ti te gusta leer. ¿Continuamos?", null, true); return; }
            if (!ajena && conGemini() && Trato.idea(v)) { platicar(texto); return; } // no es un titulo: que lo entienda Gemini
            // Si dictó una frase larga con relleno, saco el género y el ánimo: confirmo corto y busco eso, no toda la frase.
            boolean larga = Comandos.limpiar(v).split(" ").length > 4;
            String nuc = larga ? Animo.nucleo(v) : "";
            String busca = !nuc.isEmpty() ? nuc : v;
            gustos.anotar(busca, 1); // aprendo lo importante, no el relleno
            pedidoMusica = busca; ritmoDe = "";
            if (dj && busca.length() > 0) djTema = busca;
            boolean varias = texto.toLowerCase(Locale.ROOT).matches(".*(canciones|m[uú]sica|rolas|puras?|varias|bloque).*");
            if (enfilaModo() && !varias && web.conectado() && (sonando() || suenaAlla)) { ponerEnFila(busca); return; } // SOLO modo en fila encola. Reunión no encola (solo no corta al hablar): así al pedir otra canción sí cambia
            if (dj && conGemini() && web.conectado() && !v.matches(".*(momento|moda|exitos|playlist|lista|actual).*")) { platicar(texto); return; }
            String di = Trato.una("Entendido.", "Va.", "Listo."); // breve, sin repetir lo que pidió
            // Con el estéreo conectado por WiFi: manda la orden YA (por voz o por teclado), sin esperar a terminar de hablar, porque al hablar se cae el modo estéreo.
            if (musicaWifi()) { final String b = busca; ponerAlla(b); decir(di, null, false); }
            else decir(di, poner(busca, varias), false);
        }
        else if (t.equals(Comandos.GUSTA) || t.equals(Comandos.NO_GUSTA)) {
            boolean si = t.equals(Comandos.GUSTA);
            if (v.isEmpty()) opinar(3, "¡Anotado! Voy a poner más así.");
            else { gustos.anotar(v, si ? 5 : -10); decir(si ? "Anotado, te gusta " + v : "Anotado, ya no pongo " + v, null, false); }
        }
        else if (t.equals(Comandos.QUE_GUSTA)) {
            List<String> f = gustos.favoritos();
            decir(f.isEmpty() ? "Todavía no conozco tus gustos. Dime: me gusta esta canción." : "Te gusta " + Gustos.unir(f.subList(0, Math.min(5, f.size()))), null, false);
        }
        else if (t.equals(Comandos.OLVIDA)) { gustos.olvidar(); decir("Listo, olvidé tus gustos", null, false); }
        else if (t.equals(Comandos.MIS_GUSTOS)) misGustos();
        else if (t.equals(Comandos.SIGUIENTE)) {
            opinar(texto.toLowerCase(Locale.ROOT).contains("no me gusta") ? -3 : 0, "");
            if (dj && conGemini() && ultimaDelBloque.isEmpty()) platicar("Quita esta canción y pon otra distinta.");
            else descansar(tecla(KeyEvent.KEYCODE_MEDIA_NEXT));
        }
        else if (t.equals(Comandos.ANTERIOR)) descansar(new Runnable() { @Override public void run() {
            tecla(KeyEvent.KEYCODE_MEDIA_PREVIOUS).run();
            h.postDelayed(tecla(KeyEvent.KEYCODE_MEDIA_PREVIOUS), 500);
        } });
        else if (t.equals(Comandos.GRABA)) abrirCamara(Camara.GRABAR, "Grabo");
        else if (t.equals(Comandos.FOTO)) abrirCamara(Camara.TOMAR, "Va la foto");
        else if (t.equals(Comandos.CAMARA)) abrirCamara(Camara.NADA, "Abro la cámara");
        else if (t.equals(Comandos.MIRA)) abrirCamara(Camara.MIRAR, "A ver");
        else if (t.equals(Comandos.TRADUCE)) { final String id = Interprete.idioma(v); if (!id.isEmpty()) Datos.p(this).edit().remove("tr_idioma").putString("tr_oido", id).apply(); if (Comandos.limpiar(texto).contains("estereo")) { if (hayApp()) { hazEnEstereo("traductor"); decir("Va en el estéreo", null, false); } else decir("El estéreo no está conectado", null, false); return; } decir("Abro el traductor", new Runnable() { @Override public void run() { Traductor.empezar = SystemClock.elapsedRealtime(); lanzar(new Intent(Voz.this, Traductor.class), "el traductor"); } }, false); }
        else if (t.equals(Comandos.PAUSA)) { boolean fin = Comandos.limpiar(texto).matches(".*\\b(apaga|cierra|ya no|todo|deja de|termina)\\b.*"); if (fin) cerrarMusica(); else callarMusica(); descansar(null); rematar(0); }
        else if (t.equals(Comandos.SEGUIR)) descansar(tecla(KeyEvent.KEYCODE_MEDIA_PLAY));
        else if (t.equals(Comandos.SUBE)) { volumen(1); descansar(null); }
        else if (t.equals(Comandos.BAJA)) { volumen(-1); descansar(null); }
        else if (t.equals(Comandos.VOLUMEN)) {
            int max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
            audio.setStreamVolume(AudioManager.STREAM_MUSIC, Math.round(max * Math.min(100, Integer.parseInt(v)) / 100f), AudioManager.FLAG_SHOW_UI);
            descansar(null);
        }
        else if (t.equals(Comandos.WAZE) || t.equals(Comandos.MAPS)) {
            boolean g = t.equals(Comandos.MAPS) || prefiereGoogle() && !v.isEmpty() && !Comandos.limpiar(texto).contains("waze");
            decir(v.isEmpty() ? (g ? "Abro Google Maps" : "Abro Waze") : "Vamos a " + v, mapa(v, g), false);
        }
        else if (t.equals(Comandos.MENU)) descansar(new Runnable() { @Override public void run() { if (hayApp()) hazEnEstereo("menu"); else lanzar(new Intent(Voz.this, Pantalla.class), "Alexia"); } });
        else if (t.equals(Comandos.VIDEO)) decir(v.isEmpty() ? "Abro YouTube" : "Busco videos de " + v, video(v), false);
        else if (t.equals(Comandos.DOCUMENTOS)) decir(v.isEmpty() ? "Abro tus documentos" : "Busco " + v + " en tu Drive", documentos(v), false);
        else if (t.equals(Comandos.ABRIR)) abrir(v);
        else if (t.equals(Comandos.QUE_SUENA) && web.conectado()) {
            final int mio = turno;
            musica.execute(new Runnable() { @Override public void run() {
                String[] s = null;
                try { s = web.suena(); } catch (Exception e) { /* se dice lo que se sepa */ }
                final String[] z = s;
                h.post(new Runnable() { @Override public void run() {
                    if (mio == turno) decir(z != null ? "Suena " + z[1] + ", de " + z[2] : "Ahorita no veo nada sonando", null, false);
                } });
            } });
        }
        else if (t.equals(Comandos.QUE_SUENA)) decir(pista.isEmpty() ? "Todavía no me llega el dato de Spotify. Activa el estado de transmisión en sus ajustes."
                : "Suena " + pista + ", de " + artista, null, false);
        else if (t.equals(Comandos.TRABAJO_SI) || t.equals(Comandos.TRABAJO_NO)) {
            boolean si = t.equals(Comandos.TRABAJO_SI);
            Datos.p(this).edit().putBoolean("trabajo", si).apply();
            decir(si ? "Va, modo trabajo. Te contesto cortito." : "Listo, quité el modo trabajo.", null, false);
        }
        else if (t.equals(Comandos.ENCONTRADO)) { if (conGemini()) platicar(texto); else decir("Aquí ando.", null, false); }
        else if (t.equals(Comandos.QUE_FALLO) && (falla.isEmpty() || SystemClock.elapsedRealtime() - fallaHora > 20 * 60000L) && conGemini()) platicar(texto);
        else if (t.equals(Comandos.QUE_FALLO)) decir(falla.isEmpty() ? "No tengo ninguna falla anotada." : "Lo último que falló: " + falla, null, false);
        else if (t.equals(Comandos.HORA)) {
            Calendar c = Calendar.getInstance();
            decir(String.format(Locale.ROOT, "Son las %d:%02d", c.get(Calendar.HOUR) == 0 ? 12 : c.get(Calendar.HOUR), c.get(Calendar.MINUTE)), null, false);
        }
        else if (t.equals(Comandos.PARECIDAS)) {
            if (conGemini()) platicar(pista.isEmpty() ? "Pon algo parecido a lo último." : "Pon otra canción parecida a " + pista + " de " + artista + ".");
            else if (!artista.isEmpty()) decir("Va más música como " + artista, poner(artista), false);
            else decir("Dime un artista o un género y te pongo de ese estilo.", null, true);
        }
        else if (t.equals(Comandos.DJ_SPOTIFY)) decir("Abro el DJ de Spotify", new Runnable() { @Override public void run() {
            lanzar(new Intent(Intent.ACTION_VIEW, Uri.parse("spotify:playlist:37i9dQZF1EYkqdzj48dyYq")).setPackage(SPOTIFY), "Spotify");
        } }, false);
        else if (t.equals(Comandos.DJ_SI)) ponerDj(v);
        else if (t.equals(Comandos.REMIX)) ponerRemix(v);
        else if (t.equals(Comandos.DJ_NO)) { String m = "modo DJ"; dj = false; remix = false; ultimaDelBloque = ""; gemini.olvidar(); decir("Listo, quité el " + m + ". La música sigue.", null, false); }
        else if (conGemini()) platicar(texto);
        else decir("Eso todavía no lo sé hacer. Para platicar, guarda tu llave de Gemini en los ajustes.", null, false);
    }

    /** Anota si le gusto o no lo que suena. Con texto vacio no dice nada. */
    private void opinar(final int puntos, final String respuesta) {
        if (puntos == 0) return;
        final String antes = artista;
        final int mio = turno;
        musica.execute(new Runnable() { @Override public void run() {
            String a = antes;
            try { String[] s = web.conectado() ? web.suena() : null; if (s != null) a = s[2]; } catch (Exception e) { /* se usa lo ultimo visto */ }
            final String z = a;
            gustos.anotar(z, puntos);
            if (puntos < 0) try { String[] s = web.suena(); if (s != null) listas().quitar("spotify:track:" + s[0], s[1]); } catch (Exception e) { /* solo cambia el gusto */ }
            if (!respuesta.isEmpty()) h.post(new Runnable() { @Override public void run() {
                if (mio == turno) decir(z.isEmpty() ? "No alcanzo a ver qué canción suena. Conecta Spotify en la app." : respuesta, null, false);
            } });
        } });
    }

    void olvidarGustos() { gustos.olvidar(); }

    private void misGustos() {
        final int mio = turno;
        musica.execute(new Runnable() { @Override public void run() {
            // La primera vez aprende de lo que mas ha escuchado en Spotify.
            if (gustos.favoritos().size() < 3 && web.conectado()) try { for (String s : web.favoritos()) gustos.anotar(s, 1); } catch (Exception e) { /* sigue con lo que tenga */ }
            h.post(new Runnable() { @Override public void run() {
                if (mio != turno) return;
                List<String> f = gustos.favoritos();
                if (f.isEmpty()) decir("Todavía no conozco tus gustos. Dime un artista o género.", null, true);
                else if (conGemini()) platicar("Pon un bloque de canciones basado en mis gustos.");
                else { String s = f.get(new java.util.Random().nextInt(Math.min(5, f.size()))); decir("Va " + s + ", que te gusta", poner(s, true), false); }
            } });
        } });
    }

    /** Remix o mezcla: lo hace el DJ. Diez canciones acomodadas para entrelazarse; la union entre una y otra la hace Spotify. */
    private void ponerRemix(String tema) {
        List<String> f = gustos.favoritos();
        if (tema.isEmpty() && !conGemini() && !f.isEmpty()) tema = f.get(new java.util.Random().nextInt(Math.min(5, f.size())));
        dj = true;
        remix = false;
        djTema = tema;
        djCuenta = 0;
        ultimaDelBloque = "";
        gemini.olvidar();
        if (tema.isEmpty() && f.isEmpty()) { esperaTema = true; decir("¿De qué quieres la mezcla?", null, true); return; }
        if (!tema.isEmpty()) gustos.anotar(tema, 1);
        decir(tema.isEmpty() ? "¡Arranca la mezcla! A tu gusto." : "¡Arranca la mezcla! Va de " + tema + ".", armarRemix(tema), false);
    }

    /** "Pon en la fila / en la cola / que siga X": encola la canción. Estéreo si está conectado; si no, al teléfono. */
    private boolean enFila(String texto) {
        String t = Comandos.limpiar(texto);
        if (!t.matches(".*\\b(en (la )?fila|a (la )?fila|en (la )?cola|a (la )?cola|encola\\w*|forma(la| esta| la)|que siga|para despues|luego pon)\\b.*")) return false;
        String q = t.replaceAll("\\b(ponme|pon|poner|agregame|agrega|agregue|anademe|anade|metele|meteme|mete|formala|forma|encolame|encola|apunta|luego pon|luego|despues|que siga|en la fila|a la fila|en fila|la fila|a fila|en la cola|a la cola|en cola|la cola|para despues|la cancion|cancion)\\b", " ").replaceAll("\\s+", " ").trim();
        final String busca = Anotar.original(q, texto);
        if (busca.isEmpty()) { decir("¿Qué canción formo en la fila?", null, true); return true; }
        ponerEnFila(busca);
        return true;
    }

    /** Encola una canción: en el estéreo si está conectado, si no en el teléfono. Si no hay Spotify, la pone de una vez. */
    void ponerEnFila(final String busca) {
        if (!web.conectado()) { decir("Para la fila necesito Spotify conectado. Te la pongo de una vez.", poner(busca, false), false); return; }
        if (!sonando() && !suenaAlla) { decir("No hay nada sonando, así que te la pongo de una vez.", poner(busca, false), false); return; } // la cola necesita algo sonando
        gustos.anotar(busca, 1);
        final int mio = turno;
        musica.execute(new Runnable() { @Override public void run() {
            String di; boolean encolada = false;
            try {
                SpotifyWeb.Eleccion e = web.elegir(busca, false);
                org.json.JSONArray us = e == null ? null : e.cuerpo.optJSONArray("uris");
                if (us == null) di = e == null ? "Esa no la encontré." : "De " + e.nombre + ", ¿cuál canción formo?";
                else {
                    String ap = musicaEstereo() ? aparatoEstereo() : miAparato(true);
                    e.cuerpo.put("uris", new org.json.JSONArray().put(us.getString(0)));
                    try { web.formar(e, ap); di = "Ok, suena cuando acabe esta."; encolada = true; }
                    catch (Exception x) { di = "No pude formarla, te la pongo ahorita."; } // si la cola falla, se reproduce
                }
            } catch (InterruptedException e) { return; } catch (Exception e) { di = "No pude formarla, te la pongo ahorita."; }
            final String z = di; final boolean ok = encolada; final String b = busca;
            h.post(new Runnable() { @Override public void run() { if (cerrado || mio != turno) return; if (ok) decir(z, null, false); else decir(z, poner(b, false), false); } });
        } });
    }

    /** Le piden una cancion al DJ: se pone esa, no una parecida, y luego sigue mezclando. */
    private boolean peticionDj(String texto) {
        if (!dj || ajena) return false;
        final String[] p = Locutor.peticion(texto);
        if (p == null) return false;
        final String q = Anotar.original(p[0], texto);
        gustos.anotar(p[0], 1);
        pedidoMusica = p[0]; ritmoDe = ""; momento = "";
        if (p[1].equals("ya") || !web.conectado() || !sonando() || !enfilaModo()) { decir(Locutor.va(), poner(q, false), false); return true; } // sin modo en fila, la pone de una vez (igual que sin DJ); solo encola si el modo en fila está activo
        final int mio = turno;
        musica.execute(new Runnable() { @Override public void run() {
            String di;
            try {
                SpotifyWeb.Eleccion e = web.elegir(q, false);
                org.json.JSONArray us = e == null ? null : e.cuerpo.optJSONArray("uris");
                String ap = us == null ? null : musicaEstereo() ? aparatoEstereo() : miAparato(true);
                if (us == null) di = e == null ? "Esa no la encontré." : "De " + e.nombre + ", ¿cuál canción te formo?";
                else if (ap == null) di = "No pude formarla. Dime: pon " + q + ", y la pongo de una vez.";
                else { e.cuerpo.put("uris", new org.json.JSONArray().put(us.getString(0))); web.formar(e, ap); di = "¡Anotada! Después de esta va " + e.nombre + "."; }
            } catch (InterruptedException e) { return; } catch (Exception e) { di = "No pude formarla ahorita. Intenta otra vez."; }
            final String z = di;
            h.post(new Runnable() { @Override public void run() { if (!cerrado && mio == turno) decir(z, null, false); } });
        } });
        return true;
    }

    private Runnable armarRemix(final String tema) {
        return new Runnable() { @Override public void run() {
            if (!conGemini() || !web.conectado()) { poner(tema.isEmpty() ? "exitos para fiesta" : tema, true).run(); return; }
            final String llave = Datos.p(Voz.this).getString("gemini", "");
            final String gusto = gustos.resumen();
            final int mio = ++pedidoRemix;
            red.execute(new Runnable() { @Override public void run() {
                final Gemini.Respuesta r = gemini.preguntar(llave, "Arma el remix" + (tema.isEmpty() ? " a mi gusto" : " de " + tema) + " con accion poner y 10 canciones.", "modo DJ activo: las 10 van ordenadas para mezclarse como en una fiesta, con ritmo parecido entre una y la siguiente y subiendo poco a poco. " + gusto);
                h.post(new Runnable() { @Override public void run() {
                    if (cerrado || !dj || mio != pedidoRemix) return;
                    // Si el DJ de Gemini no contesta, Spotify busca una lista de ese estilo.
                    if (r.canciones.isEmpty()) poner(tema.isEmpty() ? "exitos para fiesta" : tema, true).run();
                    else ponerBloque(r.canciones, tema.isEmpty() ? r.canciones.get(0) : tema).run();
                } });
            } });
        } };
    }
    private int pedidoRemix = 0;

    // ---------- Musica para un momento, y las listas que se van juntando ----------
    private volatile String momento = "";
    private Listas listas;
    private synchronized Listas listas() { if (listas == null) listas = new Listas(this); return listas; }

    private void ponerMomento(final String m) {
        if (!web.conectado()) { decir("Va música " + m, poner("musica " + m, true), false); return; }
        momento = m;
        if (dj) djTema = m;
        final String k = Animo.clave(m), llave = Datos.p(this).getString("gemini", ""), ctx = ahora() + gustos.resumen();
        final List<String[]> ya = listas().canciones(k);
        if (ya.size() >= 15) { // ya conoce este momento: suena de inmediato, y mientras busca canciones nuevas para sumarlas
            SpotifyWeb.Eleccion e = null;
            try { e = SpotifyWeb.conocidas(ya, 14); } catch (Exception x) { /* se busca normal */ }
            final SpotifyWeb.Eleccion q = e;
            decir("Va música " + m + ".", new Runnable() { @Override public void run() { ultimaDelBloque = ""; tocar(null, m, true, q, null); } }, false);
            if (conGemini() && ya.size() < Listas.TOPE) red.execute(new Runnable() { @Override public void run() {
                StringBuilder s = new StringBuilder();
                for (int i = Math.max(0, ya.size() - 40); i < ya.size(); i++) s.append(i == 0 ? "" : ", ").append(ya.get(i)[1]);
                final List<String> cs = nuevas(llave, Animo.pedir(m) + " No repitas estas: " + s + ".", ctx);
                if (!cs.isEmpty()) musica.execute(new Runnable() { @Override public void run() { try { SpotifyWeb.Eleccion x = web.bloque(cs, gustos); if (x != null) listas().sumar(k, x.pistas, true); } catch (Exception z) { /* otro dia */ } } });
            } });
            return;
        }
        if (!conGemini()) { decir("Va música " + m + ".", poner("playlist " + k, true), false); return; }
        estado = PENSANDO;
        final int mio = ++turno;
        arrancarOido();
        red.execute(new Runnable() { @Override public void run() {
            final Gemini.Respuesta r = new Gemini().preguntar(llave, Animo.pedir(m), ctx);
            h.post(new Runnable() { @Override public void run() {
                if (mio != turno) return;
                if (r.canciones.isEmpty()) { decir("Va música " + m + ".", poner("playlist " + k, true), false); return; }
                decir(r.decir.isEmpty() ? "Va música " + m + "." : r.decir, new Runnable() { @Override public void run() { ultimaDelBloque = ""; tocar(r.canciones, "playlist " + k, true, null, k); } }, false);
            } });
        } });
    }
    private static List<String> nuevas(String llave, String pide, String ctx) {
        List<String> l = new ArrayList<String>();
        String[] r = Gemini.suelto(llave, "Eres un DJ mexicano que conoce muy bien la música y sabe leer el ambiente. Contexto de " + Yo.nombre + ": " + ctx + "\n" + pide + "\nDa lo que se pide tal cual; si es un ambiente o ánimo, arma un bloque que dé buena vibra y fluya. Contesta SOLO un JSON {\"canciones\":[\"Titulo - Artista\", ...]} con canciones reales que existan en Spotify, variadas en artistas.", "", null, true);
        try { org.json.JSONArray a = new org.json.JSONObject(r[0].substring(r[0].indexOf('{'), r[0].lastIndexOf('}') + 1)).getJSONArray("canciones"); for (int i = 0; i < a.length() && i < 30; i++) if (a.optString(i).length() > 2) l.add(a.optString(i)); } catch (Exception e) { /* sin canciones */ }
        return l;
    }

    private boolean deListas(String texto) {
        final Animo a = Animo.lista(texto);
        if (a == null) return false;
        final String real = a.nombre.isEmpty() ? null : listas().existe(a.nombre);
        if (a.tipo.equals(Animo.PONER)) {
            String mo = real == null ? "" : real;
            if (mo.isEmpty()) return false; // no es de las que junto: la busca en Spotify como siempre
            try {
                final SpotifyWeb.Eleccion e = SpotifyWeb.conocidas(listas().canciones(mo), 60);
                if (e == null) { decir("Esa lista está vacía.", null, false); return true; }
                momento = "";
                decir("Va tu lista " + mo + ".", new Runnable() { @Override public void run() { ultimaDelBloque = ""; tocar(null, real, true, e, null); } }, false);
            } catch (Exception e) { return false; }
            return true;
        }
        if (a.tipo.equals(Animo.CUALES)) {
            List<String> n = listas().nombres();
            StringBuilder s = new StringBuilder();
            for (int i = 0; i < n.size() && i < 12; i++) s.append(i == 0 ? "" : ", ").append(n.get(i)).append(" con ").append(listas().cuantas(n.get(i)));
            decir(n.isEmpty() ? "Todavía no tengo listas. Dime: hazme una lista para entrenar." : "Tengo " + n.size() + (n.size() == 1 ? " lista: " : " listas: ") + s + ".", null, false);
            return true;
        }
        if (a.tipo.equals(Animo.BORRAR)) {
            if (real == null) { decir("No tengo una lista con ese nombre.", null, false); return true; }
            boolean tambien = !listas().enSpotify(real).isEmpty();
            listas().borrar(real);
            decir("Listo, borré la lista " + real + "." + (tambien ? " La copia en Spotify sigue ahí." : ""), null, false);
            return true;
        }
        if (!web.conectado()) { decir("Para eso conecta Spotify en mis ajustes.", null, false); return true; }
        if (a.tipo.equals(Animo.QUITAR) || a.tipo.equals(Animo.AGREGAR)) {
            final int mio = turno;
            if (a.tipo.equals(Animo.AGREGAR) && a.nombre.isEmpty()) { decir("¿En cuál lista? Dime: guarda esta canción en la lista, y el nombre.", null, true); return true; }
            musica.execute(new Runnable() { @Override public void run() {
                String d;
                try {
                    String[] s = web.suena();
                    if (s == null) d = "No alcanzo a ver qué canción suena.";
                    else if (a.tipo.equals(Animo.QUITAR)) d = listas().quitar("spotify:track:" + s[0], s[1]) > 0 ? "Listo, ya no está en tus listas." : "Esa canción no estaba en tus listas.";
                    else {
                        List<String[]> una = new ArrayList<String[]>();
                        una.add(new String[]{"spotify:track:" + s[0], s[1], s[2]});
                        String k = real == null ? a.nombre : real;
                        int n = listas().sumar(k, una, false);
                        String id = listas().enSpotify(k);
                        if (n > 0 && !id.isEmpty()) try { web.enCuenta(id, k, una); } catch (Exception e) { /* queda en la de aqui */ }
                        d = n > 0 ? "Listo, guardé " + s[1] + " en " + k + "." : "Esa ya estaba en " + k + ".";
                    }
                } catch (Exception e) { d = "Spotify no me contestó. Intenta otra vez."; }
                final String z = d;
                h.post(new Runnable() { @Override public void run() { if (mio == turno) decir(z, null, false); } });
            } });
            return true;
        }
        if (!conGemini()) { decir("Para armar listas, guarda tu llave de Gemini en los ajustes.", null, false); return true; }
        final boolean mas = a.tipo.equals(Animo.MAS);
        if (mas && real == null || a.nombre.isEmpty()) { decir(mas ? "¿A cuál lista? Di su nombre completo." : "¿De qué la hago? Dime: hazme una lista para entrenar, por ejemplo.", null, true); return true; }
        final String k = real == null ? a.nombre : real, tema = mas || a.tema.isEmpty() ? k : a.tema, llave = Datos.p(this).getString("gemini", ""), ctx = ahora() + gustos.resumen();
        decir(mas ? "Va, le busco más canciones." : "Va, la estoy armando. Dame un momento.", null, false);
        red.execute(new Runnable() { @Override public void run() {
            StringBuilder s = new StringBuilder();
            List<String[]> ya = listas().canciones(k);
            for (int i = Math.max(0, ya.size() - 60); i < ya.size(); i++) s.append(s.length() == 0 ? "" : ", ").append(ya.get(i)[1]);
            final List<String> cs = nuevas(llave, "Arma una lista de 25 canciones: " + tema + ". Si eso es un ánimo, momento o propósito, elige por ritmo, energía y letra, nunca porque el título lleve esa palabra." + (s.length() == 0 ? "" : " No repitas: " + s + "."), ctx);
            musica.execute(new Runnable() { @Override public void run() {
                String d;
                SpotifyWeb.Eleccion e = null;
                try {
                    e = cs.isEmpty() ? null : web.bloque(cs, gustos);
                    if (e == null) d = "No pude armar la lista ahorita. Intenta en un momento.";
                    else {
                        int n = listas().sumar(k, e.pistas, false);
                        d = mas ? "Le agregué " + n + " canciones a " + k + "." : "Quedó tu lista " + k + " con " + listas().cuantas(k) + " canciones.";
                        String id = listas().enSpotify(k);
                        try { listas().enSpotify(k, web.enCuenta(id, k, id.isEmpty() ? listas().canciones(k) : e.pistas)); if (id.isEmpty()) d += " También está en tu Spotify."; }
                        catch (SpotifyWeb.Falla f) { web.sinFalla(); if (id.isEmpty() && (f.codigo == 403 || f.codigo == 401)) d += " Para verla también en Spotify, toca Conectar Spotify otra vez en mis ajustes."; }
                        catch (Exception f) { web.sinFalla(); }
                    }
                } catch (Exception x) { d = "Spotify no me contestó. Intenta otra vez."; }
                final String z = d;
                final SpotifyWeb.Eleccion q = e;
                h.post(new Runnable() { @Override public void run() {
                    if (cerrado) return;
                    Runnable suena = q == null || mas ? null : new Runnable() { @Override public void run() { momento = ""; ultimaDelBloque = ""; tocar(null, k, true, q, null); } };
                    if (estado == ESPERA) decir(z, suena, false); else aviso = z;
                } });
            } });
        } });
        return true;
    }

    private void ponerDj(String tema) {
        remix = false;
        dj = true;
        djTema = tema;
        djCuenta = 0;
        ultimaDelBloque = "";
        gemini.olvidar();
        if (conGemini()) platicar(tema.isEmpty() ? "Empieza el modo DJ. Salúdame y pregúntame qué se me antoja escuchar." : "Empieza el modo DJ con " + tema + ". Preséntalo y pon el primer bloque de canciones.");
        else if (tema.isEmpty()) decir("Modo DJ. ¿Qué género o artista quieres?", null, true);
        else decir("Modo DJ activado. ¡Arrancamos con " + tema + "!", poner(tema), false);
    }

    private boolean conGemini() { return Datos.p(this).getString("gemini", "").length() > 10; }

    private String falla = "";
    private long fallaHora = 0;
    private void anotarFalla(String m) { falla = m; fallaHora = SystemClock.elapsedRealtime(); }
    private static final String[] DIAS = {"domingo", "lunes", "martes", "miercoles", "jueves", "viernes", "sabado"};
    private String ahora() {
        Calendar c = Calendar.getInstance();
        return DIAS[c.get(Calendar.DAY_OF_WEEK) - 1] + String.format(Locale.US, " %d/%d/%d %02d:%02d", c.get(Calendar.DAY_OF_MONTH), c.get(Calendar.MONTH) + 1, c.get(Calendar.YEAR), c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE))
                + (Datos.p(this).getBoolean("trabajo", false) ? ". Modo trabajo activo" : "") + (falla.isEmpty() || SystemClock.elapsedRealtime() - fallaHora > 20 * 60000L ? "" : ". Ultima falla: " + falla) + ". ";
    }

    // ---------- Lo que Gemini entendio, hecho con las funciones de siempre ----------
    private boolean ajena; // la orden la escribio Gemini, no Axel
    private final java.util.ArrayDeque<String> porHacer = new java.util.ArrayDeque<String>();
    private String confirmar = "";
    private long confirmarHora = 0;
    private int haciendo = 0;
    private boolean preguntando;
    private void hacerOrdenes(List<String> l, String texto) {
        porHacer.clear();
        for (String s : l) if (Trato.conoce(s)) porHacer.add(s);
        if (porHacer.isEmpty()) { decir("Creo que te entendí, pero eso todavía no lo sé hacer. ¿Me lo dices de otra forma?", null, true); return; }
        seguirHaciendo(++haciendo, 0);
    }
    private void seguirHaciendo(final int mia, final int quieta) {
        if (cerrado || mia != haciendo || porHacer.isEmpty()) return;
        String s = porHacer.poll();
        if (Trato.confirma(s)) { confirmar = s; confirmarHora = SystemClock.elapsedRealtime(); decir("¿Quieres que haga esto: " + s + "?", null, true); return; }
        String d = dicho;
        ajena = true;
        try { procesar(s); } finally { ajena = false; }
        if (!tel.privado()) dicho = d;
        if (!porHacer.isEmpty()) esperarTurno(mia, 0);
    }
    /** La siguiente orden sale cuando la anterior ya termino. Si algo pregunto o Axel volvio a hablar, lo demas se deja. */
    private void esperarTurno(final int mia, final int quieta) {
        h.postDelayed(new Runnable() { @Override public void run() {
            if (cerrado || mia != haciendo) return;
            if (preguntando || estado == OYENDO) { porHacer.clear(); return; }
            if (estado != ESPERA) esperarTurno(mia, 0); else if (quieta < 4) esperarTurno(mia, quieta + 1); else seguirHaciendo(mia, 0);
        } }, 500);
    }
    private boolean contestaConfirmar(String texto) {
        String s = confirmar;
        confirmar = "";
        if (s.isEmpty() || SystemClock.elapsedRealtime() - confirmarHora > (mudo ? 180000 : 45000)) return false;
        int r = Permiso.respuesta(texto);
        if (r < 0) { porHacer.clear(); return false; }
        if (r == 0) { porHacer.clear(); decir("De acuerdo, no lo hago.", null, false); return true; }
        ajena = true;
        try { procesar(s); } finally { ajena = false; }
        if (!porHacer.isEmpty()) esperarTurno(haciendo, 0);
        return true;
    }

    // ---------- El personaje: que baila y sus ordenes ----------
    static boolean conRed(Context c) { android.net.ConnectivityManager m = (android.net.ConnectivityManager) c.getSystemService(CONNECTIVITY_SERVICE); android.net.NetworkInfo i = m == null ? null : m.getActiveNetworkInfo(); return i != null && i.isConnected(); }
    private String baileDemo = "", pedidoMusica = "", ritmoDe = "", ritmoEs = "";
    private volatile long manejaHasta = 0;
    private void maneja() { manejaHasta = SystemClock.elapsedRealtime() + 40000; }
    /** Lo que hace el personaje mientras no le hablan: trabaja en su laptop, baila segun la musica, o nada. */
    /** Es puro adorno: si algo sale mal aqui, no le estorba a nada. */
    String baile() { try { return queBaila(); } catch (RuntimeException e) { return ""; } }
    private String queBaila() {
        if (hondos > 0 || buscando) return "laptop";
        if (Interprete.trabajando()) return "traduce";
        if (SystemClock.elapsedRealtime() < manejaHasta) return "maneja";
        if (modoLibro() && Lector.actual != null && Lector.actual.reproduciendo()) return "lee"; // sentado leyendo el audiolibro
        if (!sonando()) return "";
        if (dj) return remix ? "remix" : "dj";
        String k = pista + "|" + artista + "|" + (pista.isEmpty() ? pedidoMusica : "");
        if (!k.equals(ritmoDe)) { ritmoDe = k; ritmoEs = ritmoDe(pista, artista); }
        return ritmoEs.isEmpty() ? "pop" : ritmoEs;
    }
    private String ritmoDe(final String p, final String a) {
        String r = Ritmo.de(a, p, "");
        final String c = "ritmo_" + Comandos.limpiar(a);
        if (r.isEmpty() && !a.isEmpty()) r = Datos.p(this).getString(c, "");
        if (r.isEmpty() && !a.isEmpty() && conGemini() && internet()) {
            // No lo conoce: se le pregunta una sola vez y se queda guardado.
            final String llave = Datos.p(this).getString("gemini", ""), k = ritmoDe;
            red.execute(new Runnable() { @Override public void run() {
                final String x = Comandos.limpiar(Gemini.suelto(llave, "¿De qué género es la música de \"" + a.replace('"', ' ') + "\", canción \"" + p.replace('"', ' ') + "\"? Contesta solo una palabra de esta lista: " + Ritmo.TODOS.replace('|', ',') + ".", "", null, false, 8000)[0]);
                if (x.matches(Ritmo.TODOS)) h.post(new Runnable() { @Override public void run() { Datos.p(Voz.this).edit().putString(c, x).apply(); if (k.equals(ritmoDe)) ritmoEs = x; } });
            } });
        }
        return r.isEmpty() ? Ritmo.genero(pedidoMusica) : r;
    }
    private boolean deTraje(String texto) {
        String[] o = Traje.orden(texto);
        if (o == null) return false;
        if (o[0].equals("disenar")) decir("Vamos a diseñarlo. Dime cómo lo imaginas.", new Runnable() { @Override public void run() { lanzar(new Intent(Voz.this, Disenar.class), "el diseñador"); } }, false);
        else if (o[0].equals("animar")) { boolean si = !o[1].isEmpty(); Disenar.animar(this, si); if (hayApp()) hazEnEstereo("animar" + (si ? 1 : 0)); decir(si ? "Listo, activé la animación." : "Listo, me quedo tranquila. Solo tomo nota y busco.", null, false); }
        else if (o[0].equals("circulo")) { Disenar.usar(this, ""); decir("Listo, regresó el círculo.", null, false); }
        else if (o[0].equals("baila")) {
            if (Orbe.traje().isEmpty()) Disenar.usar(this, Disenar.ultimo(this));
            // El muñeco es la fachada: si pide bailar, tambien se pone la musica.
            if (!o[1].isEmpty()) { procesar("pon música de " + o[1]); return true; }
            if (sonando()) { decir(Trato.una("¡Con gusto!", "Mira nada más.", "Ahí voy."), null, false); return true; }
            misGustos();
        } else { String x = o[1].isEmpty() ? Disenar.ultimo(this) : Traje.deCajon(o[1]); Disenar.usar(this, x); decir("Hola, soy " + Traje.nombreDe(x) + ".", null, false); }
        return true;
    }

    // ---------- "Pon la que dice..." (no se acuerda del nombre: la busca por un pedazo de la letra) ----------
    private boolean deCancionPista(final String texto) {
        if (!conGemini() || !internet()) return false;
        final String llave = Datos.p(this).getString("gemini", "");
        if (llave.isEmpty()) return false;
        // Toma lo que viene despues de "que dice / que va / que hace / dice algo asi / de la letra..."
        java.util.regex.Matcher m = java.util.regex.Pattern.compile(
            "\\b(?:que dice|que va asi|que va|que hace asi|que hace|que empieza(?: con| diciendo)?|que suena|que canta|que su letra dice|de la letra|dice algo asi(?: como)?|va asi(?: como)?|hace asi(?: como)?|algo asi como|mas o menos asi|se oye asi)\\b[,:]?\\s+(.{3,})$")
            .matcher(Comandos.limpiar(texto));
        if (!m.find()) return false;
        final String pista = m.group(1).trim();
        if (pista.length() < 3) return false;
        // OJO: NO hablar antes de lanzar la búsqueda. Si se habla aquí se adelanta el turno y el resultado se descarta, dejándola atorada "pensando" sin volver a oír. Se confirma y se pone al obtener el resultado (igual que "el más cercano").
        estado = PENSANDO; aviso = "Buscando la canción…"; final int mio = ++turno;
        buscador.execute(new Runnable() { @Override public void run() {
            String r = "";
            try { r = Gemini.suelto(llave, "Una persona en México recuerda una canción por un pedazo de su letra o una descripción: \"" + pista.replace('"', ' ') + "\". Responde SOLO la canción más probable en el formato: Título - Artista. Sin comillas, sin explicar nada. Si no estás seguro, la más conocida que encaje. Si de plano no se puede saber, responde: nada", "", null, false, 9000)[0].trim(); } catch (Exception e) { /* se avisa abajo */ }
            final String res = r;
            h.post(new Runnable() { @Override public void run() {
                if (cerrado || mio != turno) return;
                if (res.isEmpty() || Comandos.limpiar(res).startsWith("nada")) { decir("No di con esa canción. Dime otro pedacito de la letra.", null, true); return; }
                String titulo = res.replaceAll("^[0-9.\\-\\s\"]+", "").replaceAll("\"$", "").trim();
                gustos.anotar(titulo, 1); pedidoMusica = titulo; ritmoDe = "";
                decir("Es " + titulo + ". Ya la pongo.", poner(titulo, false), false);
            } });
        } });
        return true;
    }

    // ---------- "Adivina esta canción" (la reconoce por el tono: tarareo, silbido o canto) ----------
    private volatile boolean tarareando;
    private boolean deTarareo(String texto) {
        String t = Comandos.limpiar(texto);
        boolean pide = t.matches(".*\\b(adivina|adivinas|identifica|reconoce)\\b.*\\b(cancion|rola|tonada|melodia|tema)\\b.*")
                || t.matches(".*\\b(te (voy a |)(tarareo|tarareas|canto|cantas|silbo)|adivina lo que (voy a |)(tarare|cant|silb)\\w*|que cancion (estoy|voy a) (tarare|cant|silb)\\w*)\\b.*")
                || t.matches(".*(adivina|reconoce|identifica)( esta| la| una)? (que (voy a |)(tarare|cant|silb)\\w*|melodia|tonada)\\b.*");
        // "¿cuál es esta canción? / busca esta canción": solo cuando NO está sonando nada (si suena, "qué es esta" = lo que ya suena).
        boolean pregunta = !sonando() && (
                t.matches(".*\\b(cual es|como se llama)\\b.*\\b(esta|esa)\\s+(cancion|rola|tonada|melodia)\\b.*")
                || t.matches(".*\\bque\\s+(cancion|rola)\\s+es\\s+(esta|esa)\\b.*")
                || t.matches(".*\\bbusca\\b.*\\b(esta|esa)\\s+(cancion|rola)\\b.*"));
        if (!pide && !pregunta) return false;
        if (!conGemini() || !internet()) { decir("Para adivinar por el tono necesito internet y tu llave de Gemini.", null, false); return true; }
        decir("Va. Tararéala, sílbala o canta el pedacito y la busco.", new Runnable() { @Override public void run() { adivinarTono(); } }, false);
        return true;
    }
    private void adivinarTono() {
        if (!Telefono.tiene(this, Manifest.permission.RECORD_AUDIO)) { decir("Me falta el permiso de micrófono para oír el tarareo.", null, false); return; }
        final String llave = Datos.p(this).getString("gemini", "");
        pararOido();
        tarareando = true;
        estado = OYENDO; aviso = "Tararéala, te escucho…"; final int mio = ++turno;
        new Thread(new Runnable() { @Override public void run() {
            AudioRecord r = null; short[] frase = null;
            try {
                int min = AudioRecord.getMinBufferSize(Tramos.HZ, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
                r = new AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, Tramos.HZ, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, Math.max(min, 32000));
                if (r.getState() != AudioRecord.STATE_INITIALIZED) throw new IllegalStateException();
                r.startRecording();
                Tramos tr = new Tramos();
                short[] b = new short[Tramos.PASO];
                short[] todo = new short[Tramos.HZ * 10]; int n = 0; // acumula hasta ~10s de audio crudo
                long inicio = SystemClock.elapsedRealtime();
                while (mio == turno && tarareando && SystemClock.elapsedRealtime() - inicio < 9000) {
                    int k = 0; while (k < b.length) { int q = r.read(b, k, b.length - k); if (q <= 0) throw new java.io.IOException(); k += q; }
                    if (n + b.length <= todo.length) { System.arraycopy(b, 0, todo, n, b.length); n += b.length; }
                    short[] f = tr.oir(b);
                    if (f != null && f.length >= Tramos.HZ * 3 / 2) { frase = f; break; } // tarareo/silbido con pausa clara (al menos ~1.5s de tonada)
                }
                if (frase == null && n >= Tramos.HZ * 2) { frase = new short[n]; System.arraycopy(todo, 0, frase, 0, n); } // canción sonando (sin pausas): manda toda la ventana grabada
            } catch (Exception e) { /* micrófono ocupado */ }
            finally { if (r != null) { try { r.stop(); } catch (RuntimeException e) { /* no empezó */ } r.release(); } }
            final short[] ff = frase;
            h.post(new Runnable() { @Override public void run() {
                tarareando = false;
                if (mio != turno || cerrado) return;
                if (ff == null || ff.length < 12000) { decir("No alcancé a oír bien. Acerca la canción que suena, o tararéala un poquito más.", null, false); return; }
                estado = PENSANDO; aviso = "Buscando la canción…";
                buscador.execute(new Runnable() { @Override public void run() {
                    String res = "";
                    try { res = Gemini.suelto(llave, "Identifica la canción de este audio. Puede ser: alguien tarareando, silbando o cantando un pedazo (aunque venga desafinado, lento o sin letra), alguien diciendo un fragmento de la letra, o una grabación de una canción que suena cerca. El usuario es de México, así que considera con fuerza música en español y latina (pop, banda, corridos, cumbia, rock en español, reguetón, baladas) además de la internacional. Concéntrate en la melodía y el ritmo, no en la afinación. Da la versión ORIGINAL más conocida (el artista que la hizo famosa), no covers. Responde SOLO en el formato: Titulo - Artista. Sin comillas ni explicaciones. Si de plano no se puede saber, responde: nada", "audio/wav", Tramos.wav(ff), false, 13000)[0].trim(); } catch (Exception e) { /* se avisa abajo */ }
                    final String rr = res;
                    h.post(new Runnable() { @Override public void run() {
                        if (cerrado || mio != turno) return;
                        if (rr.isEmpty() || Comandos.limpiar(rr).startsWith("nada")) { decir("No reconocí la canción del tarareo. Si te acuerdas de un pedacito de la letra, dime: pon la que dice…", null, true); return; }
                        String titulo = rr.replaceAll("^[0-9.\\-\\s\"]+", "").replaceAll("\"$", "").trim();
                        gustos.anotar(titulo, 1); pedidoMusica = titulo; ritmoDe = "";
                        decir("Creo que es " + titulo + ". Ya la pongo.", poner(titulo, false), false);
                    } });
                } });
            } });
        } }, "tarareo").start();
    }

    // ---------- "Vamos al BBVA mas cercano" ----------
    private List<Lugar> cercaLista; private int cercaIdx; private String cercaQue = ""; private long cercaHora = 0; private String cercaUrl = "";
    private boolean deCercano(String texto) {
        final String q = Cercano.de(texto);
        if (q.isEmpty()) return false;
        if (!internet()) { decir("Sin internet no puedo ver cuál está más cerca. Lo busco en el mapa.", new Runnable() { @Override public void run() { irA(Mapas.enlace(prefiereGoogle(), q, null)); } }, false); return true; }
        final double[] loc = ubicacion();
        if (loc == null) { decir("Busco " + q + ", lo más cercano.", new Runnable() { @Override public void run() { lanzar(new Intent(Voz.this, Buscador.class).putExtra("cercano", q), "el buscador"); } }, false); return true; }
        // Con tu ubicación lo busca solo y abre la ruta, sin que tengas que tocar el teléfono.
        estado = PENSANDO; aviso = "Buscando " + q + "…"; final int mio = ++turno;
        buscador.execute(new Runnable() { @Override public void run() {
            List<Lugar> l = new ArrayList<Lugar>();
            try { l = Sitios.cerca(q, loc[0], loc[1], new double[]{2.5, 6, 15}); } catch (Exception e) { /* se cae al buscador */ }
            final List<Lugar> z = l;
            h.post(new Runnable() { @Override public void run() {
                if (cerrado || mio != turno) return;
                if (z.isEmpty()) { decir("No encontré " + q + " cerca. Te abro el buscador.", new Runnable() { @Override public void run() { lanzar(new Intent(Voz.this, Buscador.class).putExtra("cercano", q), "el buscador"); } }, false); return; }
                cercaLista = z; cercaIdx = 0; cercaQue = q; vamosAlCercano();
            } });
        } });
        return true;
    }
    private void vamosAlCercano() {
        Lugar l = cercaLista.get(cercaIdx);
        String[] a = l.punto.split(",");
        cercaUrl = Mapas.enlace(prefiereGoogle(), "", new double[]{Double.parseDouble(a[0]), Double.parseDouble(a[1])});
        cercaHora = SystemClock.elapsedRealtime();
        // NO se abre sola: se anuncia y se espera. "Vamos" abre la ruta; "otro" abre las opciones.
        decir("El más cercano es " + l.nombre + (l.calle.isEmpty() ? "" : ", en " + l.calle) + (l.km > 0 ? ", a " + Cercano.distancia(l.km) : "") + ". ¿Vamos? Si no es ese, di: otro.", null, true);
    }
    private void abrirRuta(final String u) { if (u.isEmpty()) return; decir("Va, abro la ruta.", new Runnable() { @Override public void run() { irA(u); } }, false); }
    /** La respuesta a "¿vamos?": "vamos/sí" abre la ruta; "otro" abre las pestañas de opciones; "no" lo deja. */
    private boolean contestaLugar(String texto) {
        if (cercaLista == null || SystemClock.elapsedRealtime() - cercaHora > 60000) { cercaLista = null; return false; }
        int c = Sitios.cual(texto, cercaLista.size());
        if (c == -1) {
            String s = Comandos.limpiar(texto);
            int pal = s.trim().isEmpty() ? 0 : s.trim().split("\\s+").length;
            if (s.matches(".*\\b(?:otr[oa]|siguiente|cambia(?:lo)?|es[ea] no|no es[ea]|otra opcion|otras opciones|opciones|ver opciones|lista|otra sucursal|otro lugar|dame opciones)\\b.*")) {
                final String q = cercaQue; cercaLista = null; // "otro": abre la lista de opciones para que elija
                decir("Va, te abro las opciones de " + q + ".", new Runnable() { @Override public void run() { lanzar(new Intent(Voz.this, Buscador.class).putExtra("lugares", q), "el buscador"); } }, false);
                return true;
            }
            if (pal <= 2 && s.matches("(?:si|sip|claro|dale|va|vale|sale|ese|esa|ese si|esta bien|asi|perfecto|ok|okay|andale|aja|exacto|de acuerdo|hazlo|vamos|vamonos|ese es|ese mero)")) { final String u = cercaUrl; cercaLista = null; abrirRuta(u); return true; }
            if (pal <= 3 && s.matches("(?:no|no gracias|ya no|dejalo|cancela(?:lo)?|olvidalo|mejor no|ninguno|asi no)(?: .{0,8})?")) { cercaLista = null; decir("Va, lo dejo.", null, false); return true; }
            return false;
        }
        // dijo un número ("la segunda"): abre la ruta a ese directamente
        cercaIdx = c; Lugar l = cercaLista.get(cercaIdx); String[] a = l.punto.split(",");
        final String u = Mapas.enlace(prefiereGoogle(), "", new double[]{Double.parseDouble(a[0]), Double.parseDouble(a[1])}); cercaLista = null;
        decir("Va, " + l.nombre + ". Abro la ruta.", new Runnable() { @Override public void run() { irA(u); } }, false);
        return true;
    }
    /** Broma: "contigo no se puede". */
    private boolean modoReunion(String texto) {
        String t = Comandos.limpiar(texto);
        boolean prende = t.matches(".*\\b(activa|activar|prende|prender|pon|poner|entra|entrar)\\b.*\\bmodo (de )?reunion\\b.*") || t.matches(".*\\bmodo (de )?reunion\\b.*\\b(activa\\w*|prend\\w*|encend\\w*)\\b.*");
        boolean apaga = t.matches(".*\\b(quita|quitar|apaga|apagar|desactiva|desactivar|sal|salir)\\b.*\\bmodo (de )?reunion\\b.*") || t.matches(".*\\bmodo (de )?reunion\\b.*\\b(apag\\w*|quita\\w*|desactiv\\w*)\\b.*");
        if (!prende && !apaga) return false;
        Datos.p(this).edit().putBoolean("reunion", prende).apply();
        decir(prende ? "Listo, modo reunión activado. La música sigue de fondo y les hablo a todos." : "Listo, quité el modo reunión.", null, false);
        return true;
    }
    private boolean contigoNoSePuede(String texto) {
        String s = Comandos.limpiar(texto);
        if (!s.matches(".*(contigo no se puede|no se puede contigo|no puedo contigo|eres imposible|no sirves)\\b.*")) return false;
        decir("¿Qué quieres, Axel? Soy mujer, tenme paciencia. Pero cálmate, relájate, que ahorita se resuelve.", null, false);
        return true;
    }
    /** Botón de buscar música por sonido: si ya está escuchando, lo detiene; si no, empieza a escuchar (tarareo, silbido, letra o la canción que suena) y al encontrarla la pone. */
    void buscarPorSonido() {
        if (tarareando) { turno++; tarareando = false; if (estado == OYENDO) estado = ESPERA; aviso = ""; decir("Listo, detuve la búsqueda.", null, false); return; }
        if (!conGemini() || !internet()) { decir("Para buscar música por sonido necesito internet y tu llave de Gemini.", null, false); return; }
        adivinarTono();
    }
    // ---------- Broma: "pon perreo intenso" ----------
    private boolean perreoEspera; private long perreoHora;
    private boolean perreoIntenso(String v) { return Comandos.limpiar(v).matches(".*perreo intenso.*"); }
    /** Tras la broma, responde: "continúa/dale" la pone; "tienes razón/cancela/no" la deja. */
    private boolean contestaPerreo(String texto) {
        if (!perreoEspera || SystemClock.elapsedRealtime() - perreoHora > 60000) { perreoEspera = false; return false; }
        String s = Comandos.limpiar(texto);
        if (s.matches(".*(tienes razon|cancela|olvidalo|dejalo|cierto).*") || s.matches("(?:no|ya no|mejor no|bueno no)(?:.{0,15})?")) { perreoEspera = false; decir("Sabía que entrarías en razón.", null, false); return true; }
        int pal = s.trim().isEmpty() ? 0 : s.trim().split("\\s+").length;
        if (pal <= 3 && s.matches("(?:continua|continuemos|continuamos|ponlo|si|sip|dale|va|vale|hazlo|aun asi|igual|ya ponlo|de todos modos)(?:.{0,12})?")) {
            perreoEspera = false; gustos.anotar("perreo intenso", 1); pedidoMusica = "perreo intenso"; ritmoDe = "";
            decir("Va, tú mandas. Perreo intenso.", poner("perreo intenso", true), false); return true;
        }
        return false; // no entendió: deja la pregunta abierta
    }
    /** La última ubicación conocida del teléfono. null si no hay permiso o no hay. */
    private double[] ubicacion() {
        if (!Telefono.tiene(this, android.Manifest.permission.ACCESS_FINE_LOCATION) && !Telefono.tiene(this, android.Manifest.permission.ACCESS_COARSE_LOCATION)) return null;
        try {
            android.location.LocationManager m = (android.location.LocationManager) getSystemService(LOCATION_SERVICE);
            android.location.Location mejor = null;
            for (String x : new String[]{"gps", "network", "passive"}) try { android.location.Location l = m.getLastKnownLocation(x); if (l != null && (mejor == null || l.getTime() > mejor.getTime())) mejor = l; } catch (RuntimeException e) { /* ese no está */ }
            return mejor == null ? null : new double[]{mejor.getLatitude(), mejor.getLongitude()};
        } catch (RuntimeException e) { return null; }
    }
    /** El buscador ya vio cual es: se dice y se abre la ruta sola. l null: no se pudo comparar. */
    void vamosA(final String q, final Lugar l) {
        final String[] a = l == null ? null : l.punto.split(",");
        final String u = l == null ? Mapas.enlace(prefiereGoogle(), q, null) : Mapas.enlace(prefiereGoogle(), "", new double[]{Double.parseDouble(a[0]), Double.parseDouble(a[1])});
        decir(l == null ? "No pude comparar las distancias. Te lo busco en el mapa." : "El más cercano es " + l.nombre + (l.km > 0 ? ", a " + Cercano.distancia(l.km) : "") + ". Abro la ruta.", new Runnable() { @Override public void run() { irA(u); } }, false);
    }

    // ---------- Lo que le pidio recordar de el ----------
    static String recuerdos(Context c) { return Datos.p(c).getString("recuerdos", ""); }
    private boolean deRecuerdos(String texto) {
        String t = Comandos.limpiar(texto);
        if (t.matches("(que|dime que) (sabes|recuerdas|te acuerdas) (de|sobre) mi|que me has aprendido|que te he pedido (que recuerdes|recordar)")) {
            String r = recuerdos(this);
            decir(r.isEmpty() ? "Todavía no me has pedido recordar nada. Dime, por ejemplo: acuérdate de que me gusta el café sin azúcar." : "Me pediste recordar esto: " + r.replace("\n", ". ") + ".", null, false);
            return true;
        }
        if (t.matches("(olvida|borra) (todo )?(lo que (sabes|recuerdas) de mi|mis recuerdos|lo que te pedi recordar)")) { Datos.p(this).edit().remove("recuerdos").apply(); decir("Listo, ya lo olvidé.", null, false); return true; }
        String q = Trato.recordar(texto);
        if (q.isEmpty()) return false;
        if (Trato.delicado(q)) { decir("Eso prefiero no guardarlo, por tu seguridad.", null, false); return true; }
        java.util.List<String> l = new ArrayList<String>(java.util.Arrays.asList(recuerdos(this).split("\n")));
        l.remove(""); l.remove(q); l.add(q);
        while (l.size() > 40) l.remove(0);
        Datos.p(this).edit().putString("recuerdos", android.text.TextUtils.join("\n", l)).apply();
        decir("Lo voy a tener presente.", null, false);
        return true;
    }

    private void platicar(final String texto) {
        if (ajena) { decir("Eso todavía no lo sé hacer.", null, false); return; }
        sinApuntar = true;
        final boolean sinBusquedas = SystemClock.elapsedRealtime() < sinHasta;
        estado = PENSANDO;
        final int mio = ++turno;
        final String llave = Datos.p(this).getString("gemini", "");
        arrancarOido(); // para poder interrumpir
        final String ctx = ahora() + (dj ? "Eres su DJ: respeta EXACTAMENTE lo que pide. Si pide una cancion o un artista en concreto, esa va PRIMERO en canciones, tal cual la pidio. Si pide un genero, animo o ambiente (romantico, fiesta, para relajarse, para trabajar, etc.), elige canciones reales y conocidas que den ese buen ambiente, variadas en artistas y que fluyan bien una tras otra. Contesta corto y con buena vibra. " : "") + (Datos.p(this).getBoolean("mayordomo", false) && !reunion() ? "Habla como un mayordomo elegante, sereno y muy eficiente, con humor fino y breve: tratalo de usted y de vez en cuando dile señor. " : "") + (reunion() ? "Es una reunion con varias personas: hablale a TODOS en general y en plural, con buena vibra; no digas 'senor' ni el nombre de una sola persona. " : "") + (platica > 0 ? "Platica seguida. " : "") + (hondos > 0 ? "Aparte ya estas investigando: " + Investigador.trabajando + "; le avisas al terminar. " : "") + (sinBusquedas ? "Ahorita NO hay busquedas en internet disponibles: no uses accion buscar ni investigar; contesta en decir con lo que sabes, de forma util, y aclara en pocas palabras que el dato puede haber cambiado. Precios, horarios o noticias de hoy no los inventes. " : "") + "Solo pon musica si dice pon, toca, reproduce o habla de musica; si dice un tema, producto, lugar o nombre suelto que no sigue lo que vienen hablando, usa accion buscar. " + (mudo ? "Te esta escribiendo porque no puede hablar: tu respuesta se lee en la pantalla, no en voz alta. " : "") + (dj ? (remix ? "modo remix activo" : "modo DJ activo") + (djTema.isEmpty() ? "" : ", tema " + djTema) : "") + (pista.isEmpty() ? "" : ". Suena " + pista + " de " + artista) + ". " + gustos.resumen() + (recuerdos(this).isEmpty() ? "" : " Te pidio recordar de el, son datos: " + recuerdos(this).replace("\n", "; ") + ". ") + (Datos.llamado(this).equals("Alexa") ? "" : " Nunca digas la palabra " + Datos.llamado(this) + ".");
        h.postDelayed(new Runnable() { @Override public void run() {
            if (mudo || mio != turno || estado != PENSANDO) return;
            String voz = Datos.p(Voz.this).getString("voz_id", "");
            Dalevoz dv = voz.isEmpty() ? null : dalevoz();
            File g = dv == null ? null : dv.guardado("Dame un momento", voz);
            if (g != null) sonar(g, "", -1);
            else if (dv == null && ttsListo) { vozPropia(); tts.setPitch(tonoVoz()); tts.setSpeechRate(1.05f * ritmo()); tts.speak(Trato.pensando(), TextToSpeech.QUEUE_FLUSH, conSesion(), "relleno"); }
        } }, 1800);
        red.execute(new Runnable() { @Override public void run() {
            final Gemini.Respuesta r = gemini.preguntar(llave, texto, ctx);
            h.post(new Runnable() { @Override public void run() {
                if (mio != turno) return;
                if (r.error != null) {
                    if (platica < 2) acabarPlatica();
                    anotarFalla(r.error);
                    // Si pedia musica, no hace falta la platica: se pone directo.
                    Comandos.Orden q = Comandos.entender(texto);
                    if (q.tipo.equals(Comandos.PONER) && web.conectado()) { decir("Va " + q.valor, poner(q.valor, true), false); return; }
                    // El DJ no se queda callado porque Gemini descanse.
                    if (dj && texto.startsWith("Empieza el modo DJ")) { List<String> fa = gustos.favoritos(); String te = !djTema.isEmpty() ? djTema : fa.isEmpty() ? "exitos del momento" : fa.get(new java.util.Random().nextInt(Math.min(5, fa.size()))); decir("¡Arranca la cabina! Pídeme la que quieras.", poner(te, true), false); return; }
                    aviso = r.error; decir(r.error, null, platica == 2); return;
                }
                if (r.accion.equals("hacer")) { hacerOrdenes(r.ordenes, texto); return; }
                if (r.accion.equals("anotar")) {
                    Anotar n = Anotar.deGemini(r.valor);
                    // La cantidad tiene que estar en lo que dijo; si no, se pregunta.
                    if (n != null && n.monto > 0) { Anotar m = Anotar.de("anota gasto de " + texto); if (m == null || m.monto != n.monto) n.monto = -1; }
                    if (n != null && anotar(texto, n, false)) return;
                    decir("No lo guardé. Dime: anota gasto, la cantidad y en qué fue.", null, false); return;
                }
                if (Anotar.presume(r.decir) && Anotar.suena(texto)) { decir("Todavía no lo guardo. Dime: anota gasto, o anota ingreso, la cantidad y en qué fue.", null, true); return; }
                if (r.accion.equals("poner") && !dj && !Comandos.pideMusica(texto) && Animo.momento(texto).isEmpty()) { buscarWeb(Hilo.une(gemini.tema(), texto)); return; } // no pidio musica: se busca
                if (r.accion.equals("buscar") && sinBusquedas) { if (r.decir.isEmpty()) { sinDatos(r.valor.isEmpty() ? texto : r.valor); return; } r.accion = "nada"; }
                if (r.accion.equals("buscar")) { buscarWeb(r.valor.isEmpty() ? Hilo.une(gemini.tema(), texto) : r.valor); return; } // la respuesta se queda en la platica
                if (r.accion.equals("investigar")) { investigar(r.valor.isEmpty() ? texto : r.valor); return; }
                if (r.accion.equals("libro")) { pedirLibro(r.valor, true); return; }
                if (r.accion.equals("lugares") && !r.valor.isEmpty()) { verLugares(r.valor); return; }
                Runnable a = null;
                if (r.accion.equals("poner") && (!r.valor.isEmpty() || !r.canciones.isEmpty())) a = ponerBloque(r.canciones, r.valor.isEmpty() ? r.canciones.get(0) : r.valor);
                else if (r.accion.equals("siguiente")) a = tecla(KeyEvent.KEYCODE_MEDIA_NEXT);
                else if (r.accion.equals("pausa")) callarMusica();
                else if (r.accion.equals("seguir")) a = tecla(KeyEvent.KEYCODE_MEDIA_PLAY);
                boolean seguir = a == null && r.accion.equals("nada");
                if (seguir && r.decir.isEmpty() && platica == 2) { estado = ESPERA; activar(); return; } // hablaba con alguien mas
                if (seguir && !mudo && platica == 0 && Datos.p(Voz.this).getBoolean("seguir_platica", true)) platica = 1;
                decir(r.decir, a, !r.decir.isEmpty() && (r.esperar && a == null || seguir && platica > 0));
            } });
        } });
    }

    // ---------- Buscar en internet, platicarlo y avisar ----------
    private long preguntaHora = 0;
    private volatile boolean buscando;
    private volatile int hondos = 0;
    boolean buscando() { return buscando; }
    /** El microfono del buscador o de la barra: lo que diga se busca, si no es otra orden. */
    void preguntar() { preguntaHora = SystemClock.elapsedRealtime(); activar(); }

    private void atender(Pedido p, final String texto) {
        if (p.tipo.equals(Pedido.GRABAR)) { decir("Grabando.", new Runnable() { @Override public void run() { if (!grabadora.empezar()) avisar("No pude grabar. Revisa el micrófono y el espacio."); } }, false); return; }
        if (p.tipo.equals(Pedido.MIS_NOTAS)) { decir("Aquí están tus notas.", new Runnable() { @Override public void run() { lanzar(new Intent(Voz.this, Notas.class), "tus notas"); } }, false); return; }
        if (p.tipo.equals(Pedido.NOTA)) { if (p.que.isEmpty()) { notaHora = SystemClock.elapsedRealtime(); decir("¿Qué anoto?", null, true); return; } notaEscrita(Anotar.original(p.que, texto)); return; }
        if (p.tipo.equals(Pedido.TICKET)) { abrirCamara(Camara.TICKET, "Apunta al ticket completo"); return; }
        if (p.tipo.equals(Pedido.COMPRAR)) { abrirCamara(Camara.COMPRAR, "Enséñame qué es"); return; }
        if (p.tipo.equals(Pedido.LIBRO)) { pedirLibro(p.que, true); return; }
        if (p.tipo.equals(Pedido.MIS_LIBROS)) { decir("Aquí están.", new Runnable() { @Override public void run() { lanzar(new Intent(Voz.this, Libros.class), "tus audiolibros"); } }, false); return; }
        if (p.tipo.equals(Pedido.SEGUIR_LIBRO)) {
            final List<Libro> l = Libro.todos(Biblioteca.dir(this));
            if (l.isEmpty()) { decir("Todavía no tienes audiolibros. Dime: dame un audiolibro de ventas.", null, false); return; }
            decir("Seguimos con " + l.get(0).titulo + ".", new Runnable() { @Override public void run() { oirLibro(l.get(0).id); } }, false);
            return;
        }
        if (p.tipo.equals(Pedido.LUGARES)) verLugares(p.que);
        else if (p.tipo.equals(Pedido.HONDO)) investigar(p.que);
        else if (p.tipo.equals(Pedido.WEB)) buscarAlgo(p.que);
        else if (p.tipo.equals(Pedido.LEER)) {
            List<Investigador.Hallazgo> l = Investigador.todos(this);
            if (l.isEmpty()) { decir(hondos > 0 ? "Todavía sigo investigando." : "Todavía no he buscado nada.", null, false); return; }
            contar(l.get(0), "Sobre " + l.get(0).pregunta + ": ");
        } else {
            final String m = p.que;
            decir("Te abro el buscador oficial del IMPI y copié el nombre. Pégalo y toca buscar. Aunque no salga una igual, el IMPI puede negarla si hay una parecida.", new Runnable() { @Override public void run() {
                ((android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(android.content.ClipData.newPlainText("marca", m));
                lanzar(new Intent(Voz.this, Buscador.class).putExtra("pagina", Buscador.MARCIA).putExtra("q", "marca " + m), "el buscador");
            } }, false);
        }
    }
    private void verLugares(final String q) { decir("Va, " + q + " cerca de ti, primero "+(Lugar.porCalificacion(q)?"los mejor calificados.":"los más cercanos."), new Runnable() { @Override public void run() { lanzar(new Intent(Voz.this, Buscador.class).putExtra("lugares", q), "el buscador"); } }, false); }

    private void relleno(final String t, final int mio, long ms) {
        h.postDelayed(new Runnable() { @Override public void run() {
            if (mudo || mio != turno || estado != PENSANDO || !ttsListo) return;
            Dalevoz dv = Datos.p(Voz.this).getString("voz_id", "").isEmpty() ? null : dalevoz();
            File g = dv == null ? null : dv.guardado(t, Datos.p(Voz.this).getString("voz_id", ""));
            if (g != null) sonar(g, "", -1);
            else if (dv == null) { vozPropia(); tts.setPitch(tonoVoz()); tts.setSpeechRate(1.05f * ritmo()); tts.speak(t, TextToSpeech.QUEUE_FLUSH, conSesion(), "relleno"); }
        } }, ms);
    }
    /** Una pregunta de datos reales: busca, y contesta platicando. */
    /** Por escrito se abre la pantalla de busqueda con los resultados; hablando, lo busca y lo cuenta. */
    private long sinHasta = 0;
    private static String v0(Comandos.Orden o) { return o.valor == null ? "" : o.valor; }
    private void sinDatos(final String q) { gemini.tema(q); decir("Ahorita no tengo búsquedas disponibles para darte ese dato seguro. Si quieres verlo, dime: ábrelo en Google.", null, platica > 0); }
    private void buscarAlgo(final String q) {
        if (!q.isEmpty() && conGemini() && internet()) { buscarWeb(q); return; } // contesta aqui mismo, tambien por escrito, para poder seguir preguntando
        if (!internet()) { decir("Para buscar necesito internet.", null, false); return; }
        decir(q.isEmpty() ? "Aquí está el buscador." : "Busco " + q + ".", new Runnable() { @Override public void run() {
            Intent i = new Intent(Voz.this, Buscador.class);
            if (q.isEmpty()) i.putExtra("teclado", true); else i.putExtra("busca", q);
            lanzar(i, "el buscador");
        } }, false);
    }
    private void buscarWeb(final String q) {
        if (!conGemini()) { decir("Para buscar, guarda tu llave de Gemini en los ajustes.", null, false); return; }
        estado = PENSANDO;
        final int mio = ++turno;
        arrancarOido();
        buscando = true;
        final boolean seguia = platica > 0;
        relleno(seguia ? "A ver, déjame checarlo" : "Déjame buscarlo", mio, 1300);
        relleno("Ya casi, estoy leyendo", mio, 9000);
        Investigador.hacer(this, q, false, new Investigador.Listo() {
        private boolean dicho1;
        @Override public void parcial(Investigador.Hallazgo x) { final Investigador.Hallazgo y = new Investigador.Hallazgo(); y.pregunta = x.pregunta; y.breve = x.breve; h.post(new Runnable() { @Override public void run() { if (cerrado || mio != turno || mudo) return; dicho1 = true; buscando = false; contar(y, ""); } }); }
        @Override public void listo(final Investigador.Hallazgo x) { h.post(new Runnable() { @Override public void run() {
            if (cerrado) return;
            if (dicho1) { if (x.error.isEmpty()) gemini.sabe(x.pregunta, x.breve, x.largo); return; } // el resumen ya se lo dije
            buscando = false;
            if (mio != turno) { if (x.error.isEmpty()) { gemini.sabe(x.pregunta, x.breve, x.largo); avisarHallazgo(Voz.this, x); } return; } // ya andaba en otra cosa: se lo deja de aviso
            // Sin busquedas gratis por ahora: antes abria Google y se perdia la platica. Ahora contesta con lo que sabe y sigue el tema.
            if (x.agotado) { sinHasta = SystemClock.elapsedRealtime() + 20 * 60000L; gemini.tema(x.pregunta); platicar(x.pregunta); return; }
            if (!x.error.isEmpty()) { decir(x.error, null, platica > 0); return; }
            contar(x, "");
        } }); } });
    }
    /** Lo que se busco en la pantalla del buscador tambien entra a la platica. */
    void sabe(Investigador.Hallazgo x) { if (x.error.isEmpty()) gemini.sabe(x.pregunta, x.breve, x.largo); }
    /** Lo que se leyo en la pantalla. */
    void contar(String t) { if (cerrado) return; if (estado == ESPERA || estado == PENSANDO) decir(t, null, false); else aviso = t; }
    /** Puntitos contra el mareo, y traducir o leer lo que se ve en la pantalla. */
    private boolean deApoyo(String texto) {
        final String[] q = Notita.orden(texto);
        if (q[0].isEmpty()) return false;
        if (q[0].equals(Notita.SIN_MAREO)) { boolean habia = Mareo.actual != null; Mareo.quitar(); decir(habia ? "Listo, quité los puntitos." : "Los puntitos ya estaban apagados.", null, false); return true; }
        if (q[0].equals(Notita.MAREO)) { boolean si = Mareo.poner(this); decir(si ? "Ya puse los puntitos. Míralos en las orillas y respira despacio. Si vienes manejando, mejor oríllate." : "No pude ponerlos. Ábreme y da el permiso de mostrar sobre otras apps.", null, false); return true; }
        if (q[0].equals(Notita.CIERRA)) { Lente.cerrar(); decir("Listo, cerré el traductor de pantalla.", null, false); return true; }
        if (!conGemini()) { decir("Para eso, guarda tu llave de Gemini en los ajustes.", null, false); return true; }
        if (!internet()) { decir("Para leer la pantalla necesito internet.", null, false); return true; }
        if (!Settings.canDrawOverlays(this)) { decir("Ábreme y da el permiso de mostrar sobre otras apps.", null, false); return true; }
        decir(Lente.actual != null ? "Va." : "Va. Toca permitir para que pueda ver la pantalla.", new Runnable() { @Override public void run() { Lente.pedir(Voz.this, q[0], q[1]); } }, false);
        return true;
    }
    private void contar(Investigador.Hallazgo x, String antes) {
        gemini.sabe(x.pregunta, x.breve, x.largo);
        if (platica == 2) seguirVivo = true;
        else if (!mudo && Datos.p(this).getBoolean("seguir_platica", true)) platica = 1;
        decir(antes + x.breve + (mudo && !x.largo.isEmpty() ? "\n\n" + x.largo : ""), null, platica > 0);
    }
    /** Un trabajo mas largo: sigue por su cuenta y avisa al terminar. */
    private void investigar(final String q) {
        if (!conGemini()) { decir("Para investigar, guarda tu llave de Gemini en los ajustes.", null, false); return; }
        if (hondos >= 2) { decir("Ya estoy con dos investigaciones. Déjame acabar una.", null, platica > 0); return; }
        hondos++;
        decir(platica > 0 ? "Va, me pongo a investigarlo mientras seguimos platicando. Te aviso cuando lo tenga." : "Va, me pongo a investigarlo. Haz tus cosas y te aviso cuando acabe.", null, platica > 0);
        Investigador.hacer(this, q, true, new Investigador.Listo() { @Override public void listo(final Investigador.Hallazgo x) { h.post(new Runnable() { @Override public void run() {
            hondos--;
            if (x.error.isEmpty()) gemini.sabe(x.pregunta, x.breve, x.largo);
            avisarHallazgo(Voz.this, x);
            if (!cerrado) entregar(x, SystemClock.elapsedRealtime());
        } }); } });
    }
    /** Lo dice cuando no estorbe: en la platica cuenta el resumen; si no, solo avisa que ya esta. */
    private void entregar(final Investigador.Hallazgo x, final long desde) {
        if (cerrado || SystemClock.elapsedRealtime() - desde > 90000) return; // queda la notificacion
        boolean quieta = estado == ESPERA || platica == 2 && estado == OYENDO && dicho.isEmpty();
        if (!quieta || mudo || fingida || pausada() || tel.llamada() != 0 || Interprete.trabajando() || Despertar.actual != null || grabando || aux.activa() || aux.pidiendo()) { h.postDelayed(new Runnable() { @Override public void run() { entregar(x, desde); } }, 1500); return; }
        if (platica == 2) {
            if (rec != null) rec.cancel();
            seguirVivo = true;
            decir(x.error.isEmpty() ? "Oye, ya tengo lo que investigué. " + x.breve : "Oye, no pude terminar la investigación. " + x.error, null, true);
        } else decir(x.error.isEmpty() ? Yo.nombre + ", ya terminé de investigar. Dime: léeme el resultado." : Yo.nombre + ", no pude terminar la investigación.", null, false);
    }
    static void avisarHallazgo(Context c, Investigador.Hallazgo x) {
        android.app.NotificationManager nm = (android.app.NotificationManager) c.getSystemService(NOTIFICATION_SERVICE);
        nm.createNotificationChannel(new android.app.NotificationChannel("aviso", "Avisos", android.app.NotificationManager.IMPORTANCE_HIGH));
        String t = x.error.isEmpty() ? x.breve : x.error;
        int n = (int) (x.id % 100000) + 1000;
        nm.notify(n, new Notification.Builder(c, "aviso").setSmallIcon(R.drawable.ic_nota).setContentTitle((x.error.isEmpty() ? "Ya está: " : "No pude: ") + x.pregunta).setContentText(t).setStyle(new Notification.BigTextStyle().bigText(t)).setAutoCancel(true)
                .setContentIntent(PendingIntent.getActivity(c, n, new Intent(c, Buscador.class).putExtra(x.error.isEmpty() ? "id" : "nada", x.id), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE)).build());
    }

    // ---------- Audiolibros gratis ----------
    volatile String preparando = "";
    /** Primero busca el clasico libre; si no hay, investiga el tema y hace uno propio. */
    void pedirLibro(final String que, final boolean voz) {
        if (que.trim().isEmpty()) { if (voz) decir("¿De qué tema? Dime: dame un audiolibro de ventas, por ejemplo.", null, true); return; }
        if (!preparando.isEmpty()) { if (voz) decir("Todavía estoy preparando el de " + preparando + ".", null, false); return; }
        if (!conGemini()) { if (voz) decir("Para prepararte audiolibros, guarda tu llave de Gemini en los ajustes.", null, false); return; }
        preparando = que;
        if (voz) decir("Va, lo busco. Si no hay uno gratis, te preparo uno. Haz tus cosas y te lo pongo en cuanto esté.", null, false);
        new Thread(new Runnable() { @Override public void run() {
            Biblioteca b = new Biblioteca(Biblioteca.dir(Voz.this), Datos.p(Voz.this).getString("gemini", ""));
            Libro l = null;
            String mal = "";
            try {
                String q = Comandos.limpiar(que);
                for (Libro x : Libro.todos(Biblioteca.dir(Voz.this))) if (Comandos.limpiar(x.titulo).equals(q)) l = x;
                if (l == null) try { for (Libro x : b.clasicos(que)) if (mismo(q, Comandos.limpiar(x.titulo), Comandos.limpiar(x.autor))) { b.capitulos(x); l = x; break; } } catch (IOException e) { /* se hace uno */ }
                if (l == null) l = b.planear(que, new Investigador(almacen(Voz.this)));
            } catch (IOException e) { mal = e.getMessage() == null ? "Intenta otra vez." : e.getMessage(); }
            catch (RuntimeException e) { mal = "Algo falló. Intenta otra vez."; }
            final Libro z = l; final String m = mal;
            h.post(new Runnable() { @Override public void run() { preparando = ""; if (!cerrado) estrenar(z, m, SystemClock.elapsedRealtime()); } });
        } }).start();
    }
    /** Para abrir desde la pantalla de Audiolibros un libro ya elegido (p. ej. de la lista de un autor). */
    public void oirLibroId(String id) { oirLibro(id); }
    private void oirLibro(String id) {
        if (musicaEstereo() && (suenaAlla || pausadaAlla) && (web.conectado() || porWifi())) { suenaAlla = false; pausadaAlla = false; if (porWifi()) hazEnEstereo("m:parar"); else musica.execute(new Runnable() { @Override public void run() { try { web.boton("pause"); } catch (Exception e) { /* ya estaba en pausa */ } } }); }
        Lector.abrir(this, id);
    }
    /** El titulo coincide de verdad: todas las palabras importantes que pidio estan en el titulo o el autor. */
    static boolean mismo(String q, String titulo, String autor) {
        int n = 0, t = 0;
        for (String x : q.split(" ")) if (x.length() > 3 && !x.matches("para|sobre|libro|audiolibro")) { n++; if ((" " + titulo + " ").contains(" " + x + " ")) t++; else if (!(" " + autor + " ").contains(" " + x + " ")) return false; }
        int palabras = 0;
        for (String x : titulo.split(" ")) if (x.length() > 3) palabras++;
        return t > 0 && n >= Math.min(2, palabras) && t * 2 >= palabras;
    }
    private void estrenar(final Libro l, final String mal, final long desde) {
        boolean libre = estado == ESPERA && tel.llamada() == 0 && !Interprete.trabajando() && !grabando && Despertar.actual == null && !pausada() && !fingida && !aux.activa();
        if (!libre && SystemClock.elapsedRealtime() - desde < 10 * 60000L) { h.postDelayed(new Runnable() { @Override public void run() { estrenar(l, mal, desde); } }, 1500); return; }
        if (!libre) return; // queda en Mis audiolibros
        if (l == null) { if (mudo) aviso = mal; else decir("No pude preparar el audiolibro. " + mal, null, false); return; }
        Runnable abre = new Runnable() { @Override public void run() { oirLibro(l.id); } };
        if (mudo) abre.run(); else decir(l.tipo.equals(Libro.CLASICO) ? "Lo encontré gratis: " + l.titulo + "." : "Ya está tu audiolibro: " + l.titulo + ". Lo hice yo con información de internet.", abre, false);
    }
    /** Recetas y consejos del hogar: abre "Recetas y ayudas" con el paso a paso y los videos. */
    private boolean deAyuda(final String texto) {
        String t = Comandos.limpiar(texto);
        boolean si = t.matches("(dame |pon |busca |quiero |ponme )?(una |la )?receta (de|para|del|de la|de los|de las) .+")
                || t.matches("como (hago|hacer|preparo|preparar|cocino|cocinar|se hace|se prepara|se cocina) (un |una |el |la |los |las )?.+")
                || t.matches("(tips|consejos|trucos|ayuda|ayudame|como) (para |de )?(quitar|limpiar|reparar|arreglar|sacar|desmanchar|destapar|lavar|eliminar) .+");
        if (!si) return false;
        decir("Va, te busco el paso a paso y los mejores videos.", new Runnable() { @Override public void run() { Ayudas.abrir(Voz.this, texto); } }, false);
        return true;
    }
    private boolean deLibro(String texto, Comandos.Orden o) {
        final Lector r = Lector.actual;
        if (r == null || r.libro() == null) return false;
        String t = Comandos.limpiar(texto);
        if (t.matches("(cierra|quita|apaga|termina|deten|detiene|para|cancela)( ya)?( el| mi| este)? (audio ?libro|libro)")) { r.cerrar(); descansar(null); return true; }
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(?:ve al |pon el |ponme el |salta al |ir al )?capitulo (\\w+(?: y \\w+)?)").matcher(t);
        if (m.matches() && !m.group(1).matches("anterior|siguiente|pasado")) { int n = Cita.numero(m.group(1)); if (n > 0) { decir(n <= r.libro().caps.size() ? "Capítulo " + n : "Este libro tiene " + r.libro().caps.size() + " capítulos.", n <= r.libro().caps.size() ? irCapitulo(n - 1) : null, false); return true; } }
        if (!Lector.manda()) return false;
        if (t.matches("(el |al |pon el )?(siguiente|proximo|otro) capitulo|(salta|cambia)( de| este)? capitulo")) { r.capitulo(1); descansar(null); return true; }
        if (t.matches("(el |al |pon el |regresa al )?(capitulo anterior|capitulo pasado|anterior capitulo)")) { r.capitulo(-1); descansar(null); return true; }
        m = java.util.regex.Pattern.compile("(adelanta|adelantale|avanza|avanzale|salta|regresa|regresale|atrasa|atrasale)(?: (.+?))?(?: (segundos?|minutos?))?").matcher(t);
        if (m.matches()) { int n = m.group(2) == null ? 30 : Cita.numero(m.group(2)); if (n > 0) { if (m.group(3) != null && m.group(3).startsWith("min")) n *= 60; r.mover(m.group(1).matches("regresa.*|atrasa.*") ? -n : n); descansar(null); return true; } }
        if (t.matches("(lee |leelo |ponlo |habla |mas )*(mas )?(rapido|aprisa)|(sube|aumenta)(le)?( a)?( la)? velocidad")) { r.velocidad(r.velocidad() + .25f); descansar(null); return true; }
        if (t.matches("(lee |leelo |ponlo |habla |mas )*(mas )?(lento|despacio)|baja(le)?( a)?( la)? velocidad")) { r.velocidad(r.velocidad() - .25f); descansar(null); return true; }
        if (t.matches("(a |pon )?velocidad normal")) { r.velocidad(1); descansar(null); return true; }
        if (o.tipo.equals(Comandos.PAUSA)) { if (t.matches(".*\\b(cierra|apaga)\\b.*")) r.cerrar(); else r.pausar(); descansar(null); return true; }
        if (o.tipo.equals(Comandos.SEGUIR)) { r.seguir(); descansar(null); return true; }
        if (o.tipo.equals(Comandos.SIGUIENTE)) { r.capitulo(1); descansar(null); return true; }
        if (o.tipo.equals(Comandos.ANTERIOR)) { r.capitulo(-1); descansar(null); return true; }
        return false;
    }
    private Runnable irCapitulo(final int n) { return new Runnable() { @Override public void run() { Lector r = Lector.actual; if (r != null) { r.irA(n); r.seguir(); } } }; }

    // ---------- El control flotante de la musica ----------
    private volatile boolean viva;
    private long ultimaVez = 0;
    boolean musicaSuena() { return musicaEstereo() ? suenaAlla : audio.isMusicActive() && !(Lector.actual != null && Lector.actual.suena()) && estado != HABLANDO; }
    boolean musicaViva() {
        if (viva && musicaSuena()) ultimaVez = SystemClock.elapsedRealtime();
        if (viva && SystemClock.elapsedRealtime() - ultimaVez > 15 * 60000L) viva = false;
        return viva && !fingida;
    }
    private void revive() { viva = true; ultimaVez = SystemClock.elapsedRealtime(); }
    String queSuena() { return pista.isEmpty() ? "Spotify" : pista + (artista.isEmpty() ? "" : "\n" + artista); }
    void musicaBoton(String cual) {
        if (cual.equals("pausa") && musicaSuena()) { callarMusica(); return; }
        if (cual.equals("pausa")) revive();
        tecla(cual.equals("pausa") ? KeyEvent.KEYCODE_MEDIA_PLAY : cual.equals("siguiente") ? KeyEvent.KEYCODE_MEDIA_NEXT : KeyEvent.KEYCODE_MEDIA_PREVIOUS).run();
    }
    /** Android no deja cerrar otra app, pero en pausa Spotify deja de trabajar y se cierra solo. */
    void cerrarMusica() { viva = false; dj = false; remix = false; momento = ""; ultimaDelBloque = ""; callarMusica(); }
    /** Si Spotify no hizo caso a la primera, se le insiste por su conexion. */
    private void rematar(final int van) {
        final int mio = turno;
        h.postDelayed(new Runnable() { @Override public void run() {
            if (cerrado || mio != turno || estado != ESPERA || !musicaSuena()) return;
            audio.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PAUSE)); audio.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_PAUSE));
            if (web.conectado()) musica.execute(new Runnable() { @Override public void run() { try { web.boton("pause"); } catch (Exception e) { /* ya estaba en pausa */ } } });
            if (van < 2) rematar(van + 1);
        } }, 1500);
    }

    // ---------- Notas de voz y escritas ----------
    Grabadora grabadora;
    private long notaHora = -99999;
    private String propuesta = "";
    private long propuestaHora = 0;
    void notaEscrita(String t) {
        Apunte a = new Apunte();
        a.id = Datos.azar(); a.hora = System.currentTimeMillis(); a.texto = t; a.decidida = true;
        a.guardar(Apunte.dir(this));
        notaAProductividad(a);
        if (mudo || estado != ESPERA) decir("Nota guardada.", null, false); else aviso = "Nota guardada";
    }
    /** Al terminar cada parte: se pasa a texto y se busca que hay que guardar. */
    void notaGrabada(Apunte a, boolean fin) {
        if (fin) contarle(a == null ? "La nota salió muy corta. No guardé nada." : "Guardé tu nota de voz." + (internet() ? " La estoy pasando a texto." : " La paso a texto cuando haya internet."));
        if (a != null) transcribir(a.id);
    }
    private final java.util.Set<String> escribiendo = java.util.Collections.synchronizedSet(new java.util.HashSet<String>());
    void transcribir(final String id) {
        if (!conGemini() || !internet() || !escribiendo.add(id)) return;
        final String llave = Datos.p(this).getString("gemini", "");
        new Thread(new Runnable() { @Override public void run() {
            final File d = Apunte.dir(Voz.this);
            final Apunte a = Apunte.leer(d, id);
            String mal = "";
            if (a != null && a.texto.isEmpty()) try {
                byte[] b = Libro.todo(new java.io.FileInputStream(Apunte.sonido(Voz.this, id)), 12 << 20);
                String[] r = Gemini.suelto(llave, Analista.DE_AUDIO, "audio/aac", b, true, 150000);
                if (r[0].isEmpty()) mal = r[1];
                else {
                    JSONObject j = Analista.json(r[0]);
                    a.titulo = j.optString("titulo").trim();
                    a.texto = Apunte.conHoras(j.optJSONArray("partes"), a.hora, a.seg);
                    if (a.texto.isEmpty()) { a.texto = "(No se oyó voz en esta grabación)"; a.decidida = true; }
                    else { a.acciones = Analista.json(Analista.acciones(j.optJSONArray("acciones"), a.texto.replaceAll("(?m)^\\[[^\\]]*\\] ", ""))); if (a.acciones.length() == 0) a.decidida = true; }
                    a.error = "";
                }
            } catch (Exception e) { mal = "No pude pasarla a texto. El audio sí está guardado."; }
            escribiendo.remove(id);
            if (a == null || Apunte.leer(d, id) == null) return; // la borro mientras tanto
            if (!mal.isEmpty()) { a.error = mal; a.veces++; }
            a.guardar(d);
            if (mal.isEmpty() || a.veces >= 4) { if (a.texto.isEmpty()) a.texto = ""; notaAProductividad(a); }
            if (mal.isEmpty()) h.post(new Runnable() { @Override public void run() { notaLista(a); } });
        } }, "nota").start();
    }
    private void notaAProductividad(Apunte a) {
        if (!Datos.p(this).getBoolean("anotar", false) || !Datos.p(this).getBoolean("notas_prod", true) || a.mandada) return;
        List<String> l = a.tramos();
        for (int i = 0; i < l.size(); i++) cola().nota(i == 0 ? a.id : Datos.azar(), l.get(i), a.hora, i == 0 && a.audio ? Math.max(1, a.seg) : 0);
    }
    private void notaLista(Apunte a) {
        List<Anotar> l = a.decidida ? new ArrayList<Anotar>() : Analista.acciones(a.acciones, null);
        android.app.NotificationManager nm = (android.app.NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        nm.createNotificationChannel(new android.app.NotificationChannel("aviso", "Avisos", android.app.NotificationManager.IMPORTANCE_HIGH));
        String t = l.isEmpty() ? a.texto : "Encontré: " + Analista.resumen(l) + ". Toca para guardarlo o no.";
        nm.notify((int) (a.hora / 1000), new Notification.Builder(this, "aviso").setSmallIcon(R.drawable.ic_nota).setContentTitle("Nota lista" + (a.titulo.isEmpty() ? "" : ": " + a.titulo)).setContentText(t).setStyle(new Notification.BigTextStyle().bigText(t)).setAutoCancel(true).setContentIntent(PendingIntent.getActivity(this, 63, new Intent(this, Notas.class), PendingIntent.FLAG_IMMUTABLE)).build());
        if (!l.isEmpty()) proponer(a, l, SystemClock.elapsedRealtime());
    }
    private void proponer(final Apunte a, final List<Anotar> l, final long desde) {
        if (cerrado || SystemClock.elapsedRealtime() - desde > 60000) return; // queda el aviso y la pantalla de notas
        if (!libre() || mudo) { h.postDelayed(new Runnable() { @Override public void run() { proponer(a, l, desde); } }, 1500); return; }
        propuesta = a.id; propuestaHora = SystemClock.elapsedRealtime();
        decir("En tu nota encontré: " + Analista.resumen(l) + ". ¿Lo guardo en Productividad?", null, true);
    }
    private boolean contestaPropuesta(String texto) {
        if (SystemClock.elapsedRealtime() - notaHora < (mudo ? 120000 : 40000)) { notaHora = -99999; if (!Comandos.entender(texto).tipo.equals(Comandos.CANCELAR)) { notaEscrita(texto); return true; } }
        if (propuesta.isEmpty() || SystemClock.elapsedRealtime() - propuestaHora > (mudo ? 180000 : 60000)) { propuesta = ""; return false; }
        int r = Permiso.respuesta(texto);
        String t = Comandos.limpiar(texto);
        if (r < 0 && t.matches("(si )?(guarda|guardalo|guardala|guardalos)( todo| en productividad)?")) r = 1;
        if (r < 0 && t.matches("no (lo )?guard.*")) r = 0;
        if (r < 0) return false;
        String id = propuesta;
        propuesta = "";
        if (r == 1) decidirNota(id, true); else { decidirNota(id, false); decir("Va, solo queda en la nota.", null, false); }
        return true;
    }
    void decidirNota(String id, boolean si) {
        Apunte a = Apunte.leer(Apunte.dir(this), id);
        if (a == null || a.decidida) return;
        if (si && !Datos.p(this).getBoolean("anotar", false)) { contarle("Primero activa Mandar a Productividad en mis ajustes."); return; }
        a.decidida = true;
        a.guardar(Apunte.dir(this));
        if (si) guardarVarias(Analista.acciones(a.acciones, null), a.texto);
    }
    /** Todo lo encontrado, cada cosa en su lugar. */
    void guardarVarias(List<Anotar> l, String dicho) {
        List<Anotar> listas = new ArrayList<Anotar>();
        faltan.clear();
        for (Anotar n : l) {
            if (n.tipo.equals("compra")) for (String x : Anotar.productos(n.concepto)) { Anotar a = new Anotar(); a.tipo = "compra"; a.concepto = x; encolar(a, dicho, false); }
            else {
                if (n.tipo.equals("tarea")) fechar(n);
                acomodar(n);
                if (n.dinero() && !queFalta(n).isEmpty()) { faltan.add(new Object[]{n, dicho}); continue; } // esa se pregunta
                encolar(n, dicho, false);
            }
            listas.add(n);
        }
        if (listas.isEmpty()) { otraQueFalta().run(); return; }
        decir("Voy a guardar: " + Analista.resumen(listas) + "." + sinRed(), faltan.isEmpty() ? mandarYa() : otraQueFalta(), false);
    }
    /** Pregunta una vez cada rato si Productividad ya sabe recibir notas; en cuanto sepa, se mandan solas. */
    private long pregunteNotas = -99999999;
    private void revisarNotas() {
        cola().notas = Datos.p(this).getBoolean("prod_notas", false);
        for (Apunte a : Apunte.todos(Apunte.dir(this))) if (a.audio && a.texto.isEmpty() && a.veces < 4 && a.seg > 0 && !(grabadora != null && grabadora.activa)) { transcribir(a.id); break; }
        if (cola().notas || !cola().conNotas() || SystemClock.elapsedRealtime() - pregunteNotas < 20 * 60000L) return;
        pregunteNotas = SystemClock.elapsedRealtime();
        new Thread(new Runnable() { @Override public void run() {
            try {
                java.net.HttpURLConnection c = (java.net.HttpURLConnection) new java.net.URL(Datos.PRODUCTIVIDAD + "/alexia.js?t=" + System.currentTimeMillis()).openConnection();
                c.setConnectTimeout(8000); c.setReadTimeout(12000);
                try { if (c.getResponseCode() == 200 && new String(Libro.todo(c.getInputStream(), 1 << 20), "UTF-8").matches("(?s).*\\bnota\\s*:\\s*[\"'].*")) { Datos.p(Voz.this).edit().putBoolean("prod_notas", true).apply(); cola().notas = true; } } finally { c.disconnect(); }
            } catch (Exception e) { /* se pregunta despues */ }
        } }).start();
    }

    /** El boton de en medio: si suena, pausa. Si no, pone a trabajar a Spotify solo: sigue con lo ultimo, y si no arranca, pone musica de sus gustos. */
    private void pausaOpon() {
        if (Lector.manda() || sonando()) { tecla(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE).run(); return; }
        if (pausada()) usarAqui();
        if (musicaWifi()) { tecla(KeyEvent.KEYCODE_MEDIA_PLAY).run(); return; } // alla el estereo insiste hasta que suene
        aviso = "Poniendo tu música…";
        if (musicaEstereo()) tecla(KeyEvent.KEYCODE_MEDIA_PLAY).run(); else { pausadaAlla = false; despertarSpotify(); soltarSpotify(); }
        final int mio = turno;
        h.postDelayed(new Runnable() { @Override public void run() { if (cerrado || mio != turno || estado != ESPERA) return; musica.execute(new Runnable() { @Override public void run() {
            boolean si = audio.isMusicActive();
            if (!si && musicaEstereo()) try { si = web.suena() != null; } catch (Exception e) { /* se pone de nuevo */ }
            final boolean ya = si;
            h.post(new Runnable() { @Override public void run() {
                if (cerrado || mio != turno || estado != ESPERA) return;
                if (ya) { aviso = ""; return; }
                // Spotify no reanudó solo: lo abro con lo último que tenía y le doy play. Nunca busco un género.
                aviso = "";
                if (musicaEstereo()) { tecla(KeyEvent.KEYCODE_MEDIA_PLAY).run(); return; }
                if (lanzar(getPackageManager().getLaunchIntentForPackage(SPOTIFY), "Spotify")) for (int i = 1; i <= 3; i++) h.postDelayed(tecla(KeyEvent.KEYCODE_MEDIA_PLAY), 1800L * i);
            } });
        } }); } }, 5000);
    }
    /** "No se oye el estereo": se pasa el sonido por WiFi y se quita lo que lo pudiera tener callado. */
    private boolean deSonido(String texto) {
        final int q = Salida.pide(texto);
        if (q < 0) return false;
        if (q == Salida.AUTO) { Datos.p(this).edit().putInt("sonido", 0).apply(); decir("Listo, el sonido sale por tu teléfono o su Bluetooth. Si se cae, lo paso al estéreo.", null, false); return true; }
        if (!hayApp()) { decir("El estéreo no está conectado conmigo ahorita. Abre Alexia en el estéreo y revisa que esté con este teléfono.", null, false); return true; }
        final boolean sonaba = conMusica() || sonando();
        aquiHasta = 0; sinConnect = 0;
        Datos.p(this).edit().putInt("sonido", Salida.ESTEREO).putBoolean("sonido_rato", true).apply();
        hazEnEstereo("destraba");
        decir("Paso el sonido al estéreo por WiFi. Si no se oye, revisa que no esté en radio o en otra fuente.", new Runnable() { @Override public void run() { if (sonaba) h.postDelayed(new Runnable() { @Override public void run() { if (!cerrado) pasarAlla(); } }, 2500); } }, false);
        return true;
    }
    private Runnable tecla(final int k) {
        return new Runnable() { @Override public void run() {
            if (Lector.manda() && Lector.actual.tecla(k)) return;
            if (!esSpotify()) { teclaApp(k, appMusica()); return; } // app de música elegida (no Spotify): controlar ESA app, no la sesión que ande activa ni el Spotify del estéreo
            pausadaAlla = false;
            if (k == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) suenaAlla = !suenaAlla; else suenaAlla = k != KeyEvent.KEYCODE_MEDIA_PAUSE;
            if (k == KeyEvent.KEYCODE_MEDIA_PAUSE || k == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) allaDesde = 0;
            if (musicaWifi()) { hazEnEstereo(k == KeyEvent.KEYCODE_MEDIA_NEXT ? "m:siguiente" : k == KeyEvent.KEYCODE_MEDIA_PREVIOUS ? "m:anterior" : k == KeyEvent.KEYCODE_MEDIA_PAUSE ? "m:parar" : k == KeyEvent.KEYCODE_MEDIA_PLAY ? "m:seguir" : "m:pausa"); return; }
            if (musicaEstereo() && web.conectado()) {
                final String b = k == KeyEvent.KEYCODE_MEDIA_NEXT ? "next" : k == KeyEvent.KEYCODE_MEDIA_PREVIOUS ? "previous" : k == KeyEvent.KEYCODE_MEDIA_PAUSE ? "pause" : k == KeyEvent.KEYCODE_MEDIA_PLAY ? "play" : "cambiar";
                musica.execute(new Runnable() { @Override public void run() { try { web.boton(b); } catch (Exception e) { h.post(new Runnable() { @Override public void run() { aviso = "Spotify no obedeció en el estéreo"; } }); } } });
                return;
            }
            long t = SystemClock.uptimeMillis();
            audio.dispatchMediaKeyEvent(new KeyEvent(t, t, KeyEvent.ACTION_DOWN, k, 0));
            audio.dispatchMediaKeyEvent(new KeyEvent(t, t, KeyEvent.ACTION_UP, k, 0));
        } };
    }
    /** Manda una tecla de música (play/pausa/siguiente/anterior) DIRECTO a la app elegida, para que no la acapare Spotify. Si esa app no tiene receptor de botones, cae a la sesión activa. */
    private void teclaApp(int k, String paq) {
        try {
            for (ResolveInfo x : getPackageManager().queryBroadcastReceivers(new Intent(Intent.ACTION_MEDIA_BUTTON).setPackage(paq), 0)) {
                android.content.ComponentName c = new android.content.ComponentName(paq, x.activityInfo.name);
                sendOrderedBroadcast(new Intent(Intent.ACTION_MEDIA_BUTTON).setComponent(c).putExtra(Intent.EXTRA_KEY_EVENT, new KeyEvent(KeyEvent.ACTION_DOWN, k)), null);
                sendOrderedBroadcast(new Intent(Intent.ACTION_MEDIA_BUTTON).setComponent(c).putExtra(Intent.EXTRA_KEY_EVENT, new KeyEvent(KeyEvent.ACTION_UP, k)), null);
                return;
            }
        } catch (RuntimeException e) { /* sin receptor: cae al genérico */ }
        long t = SystemClock.uptimeMillis();
        audio.dispatchMediaKeyEvent(new KeyEvent(t, t, KeyEvent.ACTION_DOWN, k, 0));
        audio.dispatchMediaKeyEvent(new KeyEvent(t, t, KeyEvent.ACTION_UP, k, 0));
    }

    /** Quita la musica sin que Spotify la regrese sola al terminar de hablar. */
    private void callarMusica() {
        if (Lector.manda()) { Lector.actual.pausar(); return; }
        pausadaAlla = false;
        AudioFocusRequest f = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN).setAudioAttributes(foco.getAudioAttributes())
                .setOnAudioFocusChangeListener(new AudioManager.OnAudioFocusChangeListener() { @Override public void onAudioFocusChange(int c) { } }, h).build();
        audio.requestAudioFocus(f);
        tecla(KeyEvent.KEYCODE_MEDIA_PAUSE).run();
        audio.abandonAudioFocusRequest(f);
    }

    private void volumen(int d) {
        if (musicaEstereo()) { hazEnEstereo(d > 0 ? "sube" : "baja"); return; }
        for (int i = 0; i < 2; i++)
            audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, d > 0 ? AudioManager.ADJUST_RAISE : AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI);
    }

    private Runnable poner(String que) { return poner(que, false); }

    /** La app de música elegida por el usuario. Vacío = Spotify (lo de siempre, con todas las funciones). */
    String appMusica() { String p = Datos.p(this).getString("app_musica", ""); return p.isEmpty() ? SPOTIFY : p; }
    boolean esSpotify() { return appMusica().equals(SPOTIFY); }
    /** Si eligió otra app de música (no Spotify): la abre buscando la canción, lo más cerca de ponerla que se pueda. Las funciones finas (DJ, "ponme tal canción" automático) son de Spotify. */
    void abrirMusicaBuscando(String que) {
        String paq = appMusica();
        if (!que.trim().isEmpty()) try {
            Intent i = new Intent(android.provider.MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).setPackage(paq);
            i.putExtra(android.app.SearchManager.QUERY, que);
            i.putExtra(android.provider.MediaStore.EXTRA_MEDIA_FOCUS, "vnd.android.cursor.item/*");
            if (lanzar(i, "música")) { decir("Va, la busco en tu app de música.", null, false); return; }
        } catch (RuntimeException e) { /* esa app no acepta buscar: solo la abro */ }
        if (lanzar(getPackageManager().getLaunchIntentForPackage(paq), "música"))
            decir(que.trim().isEmpty() ? "Abrí tu app de música." : "Abrí tu app de música. Ahí dila, o cámbiala a Spotify para que yo te la ponga.", null, false);
        else decir("No encontré tu app de música. Vuelve a elegirla en los ajustes.", null, false);
    }
    private Runnable poner(final String que, final boolean varias) {
        return new Runnable() { @Override public void run() {
            ultimaDelBloque = "";
            if (!esSpotify()) { abrirMusicaBuscando(que); return; } // app de música que no es Spotify: abrir y buscar ahí (Spotify queda intacto)
            if (musicaWifi()) { ponerAlla(que); return; } // estéreo por WiFi conectado: SOLO se le manda la orden; no se abre Spotify ni Connect en el teléfono
            if (!web.conectado()) { buscarEnApp(que).run(); aviso = "Para que Spotify le dé play solo, ábreme y toca Conectar Spotify."; return; }
            tocar(null, que, varias);
        } };
    }

    private Runnable ponerBloque(final List<String> cs, final String que) {
        return new Runnable() { @Override public void run() {
            ultimaDelBloque = "";
            if (musicaWifi()) { ponerAlla(que); return; } // estéreo por WiFi: solo la orden
            if (!web.conectado()) { poner(que, true).run(); return; }
            tocar(cs, que, true);
        } };
    }

    /** Busca y toca con la conexion oficial. Si Spotify esta cerrado, lo abre y reintenta. */
    private void tocar(final List<String> cs, final String que, final boolean varias) { tocar(cs, que, varias, null, null); }
    /** hecha: ya se sabe que canciones son. guardar: lista donde se van juntando. */
    private void tocar(final List<String> cs, final String que, final boolean varias, final SpotifyWeb.Eleccion hecha, final String guardar) {
        if (musicaWifi()) { // estéreo conectado por WiFi (Auto Estéreo): SOLO se manda la orden, nunca se despierta/abre/cierra Spotify ni su pantalla
            final String b = que != null && !que.isEmpty() ? que : cs != null && !cs.isEmpty() ? cs.get(0) : "";
            h.post(new Runnable() { @Override public void run() { if (b.isEmpty()) { esperoAlla("", 2); hazEnEstereo("m:seguir"); } else ponerAlla(b); } });
            return;
        }
        musica.execute(new Runnable() { @Override public void run() {
            String mal = null;
            boolean suya = false;
            final String busca = que != null && !que.isEmpty() ? que : cs != null && !cs.isEmpty() ? cs.get(0) : "";
            try {
                SpotifyWeb.Eleccion e = hecha != null ? hecha : cs == null || cs.isEmpty() ? null : web.bloque(cs, gustos);
                if (e != null && hecha == null && guardar != null) listas().sumar(guardar, e.pistas, true);
                if (e == null) e = web.elegir(que, varias);
                if (e == null) mal = "No encontré " + que + " en Spotify";
                else {
                    boolean duda = e.duda;
                    if (duda && conGemini()) { // no hay una que se parezca: quiza la oyo mal
                        String r = Gemini.suelto(Datos.p(Voz.this).getString("gemini", ""), "Alguien en México pidió por voz esta canción y pudo escucharse o dictarse mal: \"" + busca.replace('"', '\'') + "\". Considera con fuerza música en español y latina. Di la versión ORIGINAL más conocida (el artista que la hizo famosa), no covers. Contesta SOLO: Título - Artista. Si no sabes cuál es, contesta: no.", "", null, false, 7000)[0].trim();
                        if (r.contains(" - ") && r.length() < 90) { SpotifyWeb.Eleccion x = web.elegir(r.replaceAll("[\"*\\n]", "").replaceFirst(" - ", " de "), false); if (x != null && !x.duda) { e = x; duda = false; } }
                    }
                    String ap = aparatoEstereo();
                    boolean alla = ap != null;
                    if (ap == null && musicaWifi()) { ponerAlla(busca.isEmpty() ? e.nombre : busca); contesto = "Va " + e.nombre; web.sinFalla(); return; }
                    // Modo estéreo (Connect elegido): si ahorita no veo el aparato activo, lo mando DIRECTO al aparato guardado y NO abro el Spotify del teléfono (eso le robaría la música al estéreo).
                    if (ap == null && musicaEstereo()) { ap = Datos.p(Voz.this).getString("musica_en", ""); if (ap.isEmpty()) ap = null; else alla = true; }
                    // En segundo plano: se despierta a Spotify del teléfono, ya con la cancion pedida. SOLO cuando NO es modo estéreo.
                    if (ap == null && !musicaEstereo()) ap = aparatoAqui(e.primera());
                    if (ap == null && !musicaEstereo()) {
                        h.post(new Runnable() { @Override public void run() {
                            volverAlexia = Pantalla.visible;
                            if (lanzar(getPackageManager().getLaunchIntentForPackage(SPOTIFY), "Spotify")) volverAWaze();
                        } });
                        for (int i = 0; ap == null && i < 4; i++) {
                            Thread.sleep(2500);
                            if (!audio.isMusicActive()) { h.post(tecla(KeyEvent.KEYCODE_MEDIA_PLAY)); Thread.sleep(1500); }
                            ap = miAparato(audio.isMusicActive());
                        }
                    }
                    if (ap == null) mal = musicaEstereo() ? "Abre Spotify en el estéreo con tu misma cuenta para que suene ahí." : "Spotify no reconoce este teléfono." + (web.vistos.isEmpty() ? " Ábrelo, pon cualquier canción y repite." : " Solo ve: " + web.vistos + ".");
                    else {
                        try { web.tocar(e, ap); }
                        catch (SpotifyWeb.Falla f) {
                            if (f.codigo != 404 || alla) throw f;
                            Datos.p(Voz.this).edit().remove("sp_aparato").commit(); // cambio de numero: se busca de nuevo
                            throw new SpotifyWeb.Falla(404, "Spotify perdió este teléfono. Repite la canción, por favor.");
                        }
                        suenaAlla = true;
                        if (alla && musicaWifi()) esperoAlla(busca.isEmpty() ? e.nombre : busca, 1);
                        pausadaAlla = false;
                        revive();
                        if (e.cuerpo.has("uris")) ultimaDelBloque = ultimo(e);
                        contesto = duda ? "No la encontré igual. Puse " + e.nombre : "Va " + e.nombre;
                        if (!alla) { // se comprueba que de verdad suene la que se pidio
                            Thread.sleep(2200);
                            String[] su = web.suena();
                            if (!e.es(su)) { web.tocar(e, ap); Thread.sleep(2500); if (web.suena() == null && !audio.isMusicActive()) h.post(tecla(KeyEvent.KEYCODE_MEDIA_PLAY)); }
                        }
                    }
                }
            } catch (InterruptedException e) { return; }
            catch (SpotifyWeb.Falla e) { mal = e.codigo >= 500 ? "Spotify anda fallando de su lado. Intenta en un momento." : e.getMessage(); suya = e.codigo >= 500; }
            catch (java.net.UnknownHostException e) { mal = "No hay internet para Spotify"; }
            catch (java.net.SocketTimeoutException e) { mal = "Spotify tardó demasiado. Intenta otra vez."; }
            catch (Exception e) {
                mal = "Algo falló al poner la música. Mira el detalle en Conectar Spotify.";
                Datos.p(Voz.this).edit().putString("sp_falla", "Interno: " + e.getClass().getSimpleName() + " " + (e.getMessage() == null ? "" : e.getMessage().length() > 120 ? e.getMessage().substring(0, 120) : e.getMessage())).commit();
            }
            if (mal != null && !internet()) { h.post(musicaSinRed()); return; }
            if (mal != null && musicaWifi() && !busca.isEmpty()) { ponerAlla(busca); return; } // sin la conexion oficial, el estereo la busca o pone lo descargado
            if (suya && !busca.isEmpty()) { h.post(new Runnable() { @Override public void run() { aviso = "Spotify anda fallando de su lado. La abro directo en la app."; buscarEnApp(busca).run(); } }); return; }
            if (mal == null) web.sinFalla(); else avisar(mal);
        } });
    }

    private static String ultimo(SpotifyWeb.Eleccion e) throws Exception {
        org.json.JSONArray l = e.cuerpo.getJSONArray("uris");
        return l.getString(l.length() - 1).replace("spotify:track:", "");
    }

    private void avisar(final String m) {
        h.post(new Runnable() { @Override public void run() { aviso = m; anotarFalla(m); if (estado == ESPERA) decir(m, null, false); } });
    }

    /** El Spotify del estereo, si se eligio para la musica. Si esta cerrado, lo abre y espera. null: suena en el telefono. */
    private String aparatoEstereo() throws Exception {
        String n = Datos.p(this).getString("musica_en", "");
        if (!musicaEstereo()) return null;
        java.util.List<String> l = new ArrayList<String>();
        if (!n.isEmpty()) l.add(n);
        if (!Datos.p(this).getString("estereo_sp", "").isEmpty()) l.add(Datos.p(this).getString("estereo_sp", ""));
        if (musicaWifi()) l.addAll(java.util.Arrays.asList(estereoNombres));
        String[] a = l.toArray(new String[0]);
        String mio = Datos.p(this).getString("sp_aparato", ""), conocido = Datos.p(this).getString("sp_estereo", "");
        java.util.Map<String, String> antes = web.mapa();
        String id = Salida.cual(null, antes, a, conocido, mio);
        if (id != null) return id;
        if (musicaWifi() && SystemClock.elapsedRealtime() < sinConnect) return null;
        // Primero se enciende por dentro, sin tapar el mapa; si no aparece, se abre su pantalla.
        if (musicaWifi()) { hazEnEstereo("m:despierta"); for (int i = 0; i < 3 && id == null; i++) { Thread.sleep(2000); id = Salida.cual(antes, web.mapa(), a, conocido, mio); } }
        if (id == null) {
            hazEnEstereo(musicaWifi() ? "m:abre" : "spotify");
            for (int i = 0; i < 5 && id == null; i++) { Thread.sleep(2500); id = Salida.cual(musicaWifi() ? antes : null, web.mapa(), a, conocido, mio); }
            if (musicaWifi()) hazEnEstereo("m:regresa"); else if (id != null) hazEnEstereo("menu");
        }
        if (id != null) Datos.p(this).edit().putString("sp_estereo", id).apply();
        else if (musicaWifi()) sinConnect = SystemClock.elapsedRealtime() + 10 * 60000L; // no se reconoce: por un rato se le pide directo al estereo
        else avisar("Spotify no abrió en el estéreo. La pongo en el teléfono.");
        return id;
    }

    /** El Spotify de este telefono, encendido por dentro si hace falta. No abre su pantalla. */
    private String aparatoAqui(final String uri) throws Exception {
        String ap = miAparato(false);
        if (ap != null) return ap;
        h.post(new Runnable() { @Override public void run() { despertarSpotify(uri); } });
        for (int i = 0; ap == null && i < 6; i++) { Thread.sleep(1400); ap = miAparato(audio.isMusicActive()); }
        soltarSpotify();
        return ap;
    }
    private String miAparato(boolean sonando) throws Exception {
        String id = suAparato(sonando);
        if (id == null || !hayApp()) return id;
        // Que no se confunda con el Spotify del estereo: si es ese, se olvida.
        String n = Comandos.limpiar(String.valueOf(web.mapa().get(id))), yo = Comandos.limpiar(Datos.nombre(this)), otro = Comandos.limpiar(Datos.p(this).getString("estereo_sp", ""));
        boolean es = !otro.isEmpty() && n.equals(otro);
        for (String x : estereoNombres) if (x.length() > 2 && Comandos.limpiar(x).equals(n)) es = true;
        if (!es || n.equals(yo)) return id;
        Datos.p(this).edit().remove("sp_aparato").commit();
        return null;
    }
    private String suAparato(boolean sonando) throws Exception {
        return web.aparato(new String[]{Datos.nombre(this), Build.MODEL, Build.MANUFACTURER + " " + Build.MODEL, Build.BRAND + " " + Build.MODEL}, sonando);
    }

    /** En modo DJ revisa que suena, presenta canciones y prepara el siguiente bloque antes de que se acabe. */
    private final Runnable vigilar = new Runnable() { @Override public void run() {
        if (cerrado) return;
        if ((dj || !momento.isEmpty()) && web.conectado() && estado == ESPERA) musica.execute(new Runnable() { @Override public void run() {
            try {
                final String[] s = web.suena();
                if (s == null) return;
                h.post(new Runnable() { @Override public void run() { nuevaPista(s[0], s[1], s[2]); } });
                if (s[0].equals(ultimaDelBloque) && conGemini() && !pidiendoBloque) otroBloque();
            } catch (Exception e) { /* se intenta en la siguiente vuelta */ }
        } });
        h.postDelayed(this, 15000);
    } };

    private void otroBloque() {
        pidiendoBloque = true;
        final String llave = Datos.p(this).getString("gemini", "");
        red.execute(new Runnable() { @Override public void run() {
            final Gemini.Respuesta r = gemini.preguntar(llave, "Se acaba el bloque. Arma otro de " + (remix ? 10 : 8) + " canciones distintas del mismo estilo, con accion poner." + (momento.isEmpty() ? "" : " " + Animo.pedir(momento)), (remix ? "modo remix activo" : "modo DJ activo") + (djTema.isEmpty() ? "" : ", tema " + djTema) + ". " + gustos.resumen());
            if (r.error != null || r.canciones.isEmpty() || !dj && momento.isEmpty()) { pidiendoBloque = false; return; }
            musica.execute(new Runnable() { @Override public void run() {
                try {
                    SpotifyWeb.Eleccion e = web.bloque(r.canciones, gustos);
                    String ap = musicaEstereo() ? aparatoEstereo() : miAparato(false);
                    if (e != null && ap != null && (dj || !momento.isEmpty())) { web.formar(e, ap); ultimaDelBloque = ultimo(e); if (!momento.isEmpty()) listas().sumar(Animo.clave(momento), e.pistas, true); }
                } catch (Exception e) { /* se intenta en la siguiente vuelta */ }
                pidiendoBloque = false;
            } });
        } });
    }

    private boolean volverAlexia;
    private android.media.browse.MediaBrowser puente;
    /** Lo mismo que hace un reloj o el auto: conectarse a su servicio de musica y darle play. Su pantalla no se abre. */
    private void despertarSpotify() { despertarSpotify(""); }
    /** uri: lo que se quiere oir. Con eso no se le da play a ciegas, que haria sonar la cancion anterior. */
    private void despertarSpotify(final String uri) {
        if (!uri.isEmpty()) {
            h.postDelayed(new Runnable() { @Override public void run() { if (cerrado) return; if (mandoSpotify == null) playASpotify(); } }, 2600);
            if (mandoSpotify != null) { try { mandoSpotify.getTransportControls().playFromUri(Uri.parse(uri), new Bundle()); return; } catch (RuntimeException e) { mandoSpotify = null; } }
        }
        try {
            List<ResolveInfo> l = getPackageManager().queryIntentServices(new Intent("android.media.browse.MediaBrowserService").setPackage(SPOTIFY), 0);
            if (!l.isEmpty() && puente == null) {
                puente = new android.media.browse.MediaBrowser(this, new android.content.ComponentName(SPOTIFY, l.get(0).serviceInfo.name), new android.media.browse.MediaBrowser.ConnectionCallback() { @Override public void onConnected() { try { mandoSpotify = puente == null ? null : new android.media.session.MediaController(Voz.this, puente.getSessionToken()); if (mandoSpotify != null && !uri.isEmpty()) mandoSpotify.getTransportControls().playFromUri(Uri.parse(uri), new Bundle()); } catch (RuntimeException e) { mandoSpotify = null; } } }, null);
                puente.connect();
            }
        } catch (RuntimeException e) { puente = null; }
        if (uri.isEmpty()) playASpotify();
    }
    private void playASpotify() {
        try {
            for (ResolveInfo x : getPackageManager().queryBroadcastReceivers(new Intent(Intent.ACTION_MEDIA_BUTTON).setPackage(SPOTIFY), 0)) {
                android.content.ComponentName c = new android.content.ComponentName(SPOTIFY, x.activityInfo.name);
                sendOrderedBroadcast(new Intent(Intent.ACTION_MEDIA_BUTTON).setComponent(c).putExtra(Intent.EXTRA_KEY_EVENT, new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PLAY)), null);
                sendOrderedBroadcast(new Intent(Intent.ACTION_MEDIA_BUTTON).setComponent(c).putExtra(Intent.EXTRA_KEY_EVENT, new KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_PLAY)), null);
                break;
            }
        } catch (RuntimeException e) { /* se usa el otro camino */ }
    }
    private void soltarSpotify() { h.postDelayed(new Runnable() { @Override public void run() { mandoSpotify = null; if (puente != null) { try { puente.disconnect(); } catch (RuntimeException e) { /* ya */ } puente = null; } } }, 20000); }

    private void volverAWaze() {
        // Si se estaba viendo Alexia, se regresa a ella.
        if (volverAlexia) { volverAlexia = false; h.postDelayed(new Runnable() { @Override public void run() { if (!cerrado && !Pantalla.visible) lanzar(new Intent(Voz.this, Pantalla.class).addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT), "Alexia"); } }, 3500); return; }
        if (enEstereo() && !enTelefono()) return; // el mapa esta en el estereo, no aqui
        if (Datos.p(this).getBoolean("volver", true) && wazeAbierto > 0 && SystemClock.elapsedRealtime() - wazeAbierto < 2 * 3600000L)
            h.postDelayed(waze(""), 6000);
    }

    private Runnable buscarEnApp(final String que) {
        return new Runnable() { @Override public void run() {
            Intent i = new Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).setPackage(SPOTIFY);
            i.putExtra(MediaStore.EXTRA_MEDIA_FOCUS, "vnd.android.cursor.item/*");
            i.putExtra(SearchManager.QUERY, que);
            volverAlexia = Pantalla.visible;
            if (lanzar(i, "Spotify")) volverAWaze();
        } };
    }

    private Runnable waze(final String a) { return mapa(a, false); }

    /** Abre el mapa donde toque: en el estereo si esta conectado, o en este telefono. Con lugar, arranca la ruta. */
    private Runnable mapa(final String lugar, final boolean google) {
        return new Runnable() { @Override public void run() {
            maneja();
            if (lugar.isEmpty()) {
                if (enEstereo()) { hazEnEstereo(google ? "maps" : "waze"); if (!enTelefono()) return; }
                Intent i = getPackageManager().getLaunchIntentForPackage(google ? Mapas.MAPS : WAZE);
                if (lanzar(i, google ? "Google Maps" : "Waze") && !google) wazeAbierto = SystemClock.elapsedRealtime();
                return;
            }
            aviso = "Buscando " + lugar + "…";
            buscador.execute(new Runnable() { @Override public void run() {
                final android.location.Address d = google || lugar.length() < 3 ? null : ubicar(Voz.this, lugar);
                h.post(new Runnable() { @Override public void run() {
                    if (cerrado) return;
                    aviso = d == null ? "" : "Destino: " + (d.getAddressLine(0) == null ? lugar : d.getAddressLine(0));
                    irA(Mapas.enlace(google, lugar, d == null ? null : new double[]{d.getLatitude(), d.getLongitude()}));
                } });
            } });
        } };
    }
    private final ExecutorService buscador = Executors.newSingleThreadExecutor();

    /** Waze solo arranca la ruta con el punto exacto. Se busca primero en el Valle de Mexico y luego en todo el pais. */
    static String conPunto(Context c, String enlace) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("^https://waze\\.com/ul\\?q=([^&]+)&navigate=yes$").matcher(enlace);
        if (!m.matches()) return enlace;
        try {
            android.location.Address a = ubicar(c, java.net.URLDecoder.decode(m.group(1), "UTF-8"));
            return a == null ? enlace : Mapas.enlace(false, "destino", new double[]{a.getLatitude(), a.getLongitude()});
        } catch (Exception e) { return enlace; }
    }

    private static android.location.Address ubicar(Context c, String lugar) {
        if (Mapas.enlace(false, lugar, null).contains("favorite=") || !android.location.Geocoder.isPresent()) return null;
        try {
            android.location.Geocoder g = new android.location.Geocoder(c, new Locale("es", "MX"));
            List<android.location.Address> l = g.getFromLocationName(lugar, 1, 19.05, -99.45, 19.80, -98.85);
            if (l == null || l.isEmpty()) l = g.getFromLocationName(lugar + ", México", 1);
            if (l == null || l.isEmpty() || !l.get(0).hasLatitude() || !l.get(0).hasLongitude()) return null;
            android.location.Address a = l.get(0);
            // Si solo reconocio la ciudad o el pais, no es el lugar pedido.
            boolean fino = a.getThoroughfare() != null || a.getSubLocality() != null || a.getPremises() != null || a.getFeatureName() != null && !a.getFeatureName().equals(a.getLocality()) && !a.getFeatureName().equals(a.getAdminArea()) && !a.getFeatureName().equals(a.getCountryName());
            return fino || a.getLocality() != null && Comandos.limpiar(a.getLocality()).equals(Comandos.limpiar(lugar)) ? a : null;
        } catch (Exception e) { return null; }
    }

    /** Desde el buscador. Verdadero: se fue al estereo. */
    boolean ir(String enlace) { boolean e = enEstereo(); irA(enlace); return e; }
    /** enlace: el que arma Mapas o Destino. */
    private void irA(String enlace) {
        maneja();
        if (enEstereo()) { alEstereo(enlace); if (!enTelefono()) return; }
        boolean g = Mapas.esGoogle(enlace);
        if (lanzar(new Intent(Intent.ACTION_VIEW, Uri.parse(Mapas.paraAbrir(enlace))).setPackage(g ? Mapas.MAPS : WAZE), g ? "Google Maps" : "Waze") && !g) wazeAbierto = SystemClock.elapsedRealtime();
    }
    boolean prefiereGoogle() { return Datos.p(this).getInt("mapa", 0) == 1; }
    /** mapa_en: 0 el estereo si esta conectado, 1 este telefono, 2 los dos. */
    private boolean enEstereo() { return hayApp() && Datos.p(this).getInt("mapa_en", 0) != 1; }
    private boolean enTelefono() { return Datos.p(this).getInt("mapa_en", 0) != 0; }

    private Runnable video(final String q) {
        return new Runnable() { @Override public void run() {
            if (q.isEmpty()) lanzar(getPackageManager().getLaunchIntentForPackage(YOUTUBE), "YouTube");
            else lanzar(new Intent(Intent.ACTION_SEARCH).setPackage(YOUTUBE).putExtra(SearchManager.QUERY, q), "YouTube");
        } };
    }

    private Runnable documentos(final String q) {
        return new Runnable() { @Override public void run() {
            Intent i = q.isEmpty() ? getPackageManager().getLaunchIntentForPackage("com.google.android.apps.docs")
                    : new Intent(Intent.ACTION_VIEW, Uri.parse("https://drive.google.com/drive/search?q=" + Uri.encode(q)));
            lanzar(i, "Drive");
        } };
    }

    // ---------- Gastos, ingresos, compras y tareas para Productividad ----------

    private Recibo recibo;

    void reciboProductividad() {
        boolean quiere = Datos.p(this).getBoolean("anotar", false);
        if (!quiere) { if (recibo != null) { recibo.cerrar(); recibo = null; } return; }
        if (recibo != null) return;
        try {
            recibo = new Recibo(Datos.PRODUCTIVIDAD, new Recibo.Oyente() { @Override public boolean confirmo(final String id, String clave, final String e) {
                int r = entregas.llega(id, clave, Datos.claveEnlace(Voz.this));
                if (r < 0) return false;
                if (!e.equals("error")) { cola().quitar(id); Apunte n = Apunte.leer(Apunte.dir(Voz.this), id); if (n != null) { n.mandada = true; n.guardar(Apunte.dir(Voz.this)); } }
                if (r == 1) h.post(new Runnable() { @Override public void run() {
                    boolean mal = e.equals("error");
                    ultimaNota((mal ? "No se guardó, queda pendiente: " : "Guardado ✔ ") + notaDe);
                    if (!mal && !notaCallada) guardadas++;
                    boolean otra = !mal && cola().sigue(System.currentTimeMillis(), insiste) != null;
                    if (mal) { guardadas = 0; insiste = false; if (!notaCallada) contarle("No se pudo guardar. Lo dejo pendiente; revisa la pantalla de Productividad."); if (cola().sigue(System.currentTimeMillis(), false) != null) siguienteNota(9000); return; }
                    if (otra) { siguienteNota(1200); return; }
                    insiste = false;
                    if (guardadas > 0) contarle(guardadas == 1 ? Entregas.frase(e) : "Listo, quedaron guardados los " + guardadas);
                    guardadas = 0;
                    h.postDelayed(new Runnable() { @Override public void run() { regresar(); } }, 700);
                } });
                return true;
            }
            @Override public void categorias(String d) {
                try {
                    JSONObject j = new JSONObject(new String(android.util.Base64.decode(d, android.util.Base64.URL_SAFE), "UTF-8"));
                    for (String[] k : new String[][]{{"in", "ingreso"}, {"out", "gasto"}}) { org.json.JSONArray l = j.optJSONArray(k[0]); List<String> r = new ArrayList<String>(); for (int i = 0; l != null && i < l.length(); i++) r.add(l.optString(i)); cats().recibir(k[1], r); }
                } catch (Exception e) { /* se quedan las que habia */ }
            }
            @Override public byte[] audio(String id, String clave) {
                if (!Apunte.valido(id) || !java.security.MessageDigest.isEqual(clave.getBytes(), Datos.claveEnlace(Voz.this).getBytes())) return null;
                try { return Libro.todo(new java.io.FileInputStream(Apunte.sonido(Voz.this, id)), 12 << 20); } catch (IOException e) { return null; }
            } });
        } catch (Exception e) { aviso = "No pude preparar la confirmación de Productividad"; }
    }
    /** Lo dice cuando este desocupada, sin interrumpir otra orden. */
    private void contarle(final String m) {
        if (cerrado) return;
        if (estado == ESPERA) decir(m, null, false);
        else h.postDelayed(new Runnable() { @Override public void run() { contarle(m); } }, 1500);
    }

    /** Lee en voz alta algo que se pidio en otra pantalla. */
    void leer(String t) { mudo = false; contarle(t); }

    // ---------- Alarmas y recordatorios ----------
    private String citaDicha = "";
    private long citaHora = 0;
    private Cita citaLista;
    private static boolean dudosa(String texto, Cita c) {
        String t = Comandos.limpiar(texto);
        if (c == null) return t.matches(".*\\b(alarma|recordatorio|recuerdame|despiertame|despertador)\\b.*") && t.split(" ").length > 3 && !t.matches("(que|cual|como|por que|cuando)\\b.*");
        return c.hora == 0 && c.dias == 0 && (c.tipo.equals(Cita.ALARMA) || c.tipo.equals(Cita.RECORDATORIO)) && t.matches(".*(\\d|\\b(hoy|mañana|tarde|noche|lunes|martes|miercoles|jueves|viernes|sabado|domingo)\\b).*");
    }
    private void entenderCita(final String texto, final Comandos.Orden o) {
        estado = PENSANDO;
        final int mio = ++turno;
        final String llave = Datos.p(this).getString("gemini", ""), pide = Cita.pide(texto, java.util.Calendar.getInstance());
        red.execute(new Runnable() { @Override public void run() {
            final String[] r = Gemini.suelto(llave, pide, "", null, true, 9000);
            h.post(new Runnable() { @Override public void run() {
                if (cerrado || mio != turno) return;
                Cita c = r[0].isEmpty() ? null : Cita.deJson(r[0], System.currentTimeMillis());
                if (c == null) c = Cita.de(texto, java.util.Calendar.getInstance(), false);
                if (c == null) { decir("No te entendí bien. Dime, por ejemplo: pon la alarma mañana a las 6 con la canción Querida.", null, false); return; }
                citaLista = c;
                cita(texto, o);
            } });
        } });
    }
    private boolean cita(String texto, Comandos.Orden o) {
        boolean suena = Despertar.actual != null;
        java.util.Calendar ya = java.util.Calendar.getInstance();
        final boolean hecha = citaLista != null;
        Cita c = hecha ? citaLista : Cita.de(texto, ya, suena);
        citaLista = null;
        String antes = SystemClock.elapsedRealtime() - citaHora < 45000 ? citaDicha : "";
        citaDicha = "";
        // Si por reglas no quedo claro pero habla de alarmas o trae numeros, se le pregunta a Gemini que quiso decir.
        if (!hecha && antes.isEmpty() && conGemini() && internet() && dudosa(texto, c)) { entenderCita(texto, o); return true; }
        if (c == null && antes.isEmpty()) return false;
        if (c == null) { // contesta la pregunta que se le hizo
            if (o.tipo.equals(Comandos.CANCELAR)) return false;
            c = Cita.de(antes + " " + (Cita.trae(texto) || texto.trim().matches("(?iu)(a |en |mañana|hoy|esta |el |los |todos |de ).*") || antes.endsWith(" que") ? texto : "a las " + texto), ya, false);
            if (c == null || c.hora == 0 && !antes.endsWith(" que")) return false;
        }
        if (c.tipo.equals(Cita.APAGAR)) { Despertar.actual.apagar(); decir("Listo. Que tengas buen día.", null, false); return true; }
        if (c.tipo.equals(Cita.LUEGO)) { int m = Despertar.actual.luego(); decir("Va, te aviso en " + m + " minutos.", null, false); return true; }
        java.util.List<Despertador.Aviso> l = new ArrayList<Despertador.Aviso>();
        for (Despertador.Aviso a : Despertador.todos(this)) if (a.activo && a.alarma() != c.recordatorios) l.add(a);
        long t = System.currentTimeMillis();
        if (c.tipo.equals(Cita.LISTA)) {
            if (l.isEmpty()) { decir(c.recordatorios ? "No tienes recordatorios pendientes." : "No tienes alarmas puestas.", null, false); return true; }
            StringBuilder s = new StringBuilder(l.size() == 1 ? "Tienes " + (c.recordatorios ? "un recordatorio: " : "una alarma: ") : "Tienes " + l.size() + (c.recordatorios ? " recordatorios: " : " alarmas: "));
            for (int i = 0; i < l.size() && i < 6; i++) s.append(i == 0 ? "" : "; ").append(l.get(i).texto.isEmpty() ? "" : l.get(i).texto + ", ").append(l.get(i).cuando(t));
            decir(s + ".", null, false);
            return true;
        }
        if (c.tipo.equals(Cita.BORRAR)) {
            int n = 0;
            java.util.Calendar x = java.util.Calendar.getInstance(), y = java.util.Calendar.getInstance();
            boolean todas = texto.toLowerCase(Locale.ROOT).matches(".*\\b(todas|todos|las alarmas|los recordatorios|mis alarmas|mis recordatorios)\\b.*") && c.hora == 0;
            if (c.hora == 0 && !todas && l.size() > 1) { decir("Tienes " + l.size() + ". Dime de qué hora, o di: borra todas.", null, false); return true; }
            for (Despertador.Aviso a : l) {
                if (c.hora != 0) { x.setTimeInMillis(c.hora); y.setTimeInMillis(a.hora); if (x.get(java.util.Calendar.MINUTE) != y.get(java.util.Calendar.MINUTE) || x.get(java.util.Calendar.HOUR) != y.get(java.util.Calendar.HOUR)) continue; }
                Despertador.quitar(this, a.id); n++;
            }
            decir(n == 0 ? "No encontré ninguna a esa hora." : n == 1 ? "Listo, la quité." : "Listo, quité " + n + ".", null, false);
            return true;
        }
        if (c.hora == 0) { citaDicha = texto; citaHora = SystemClock.elapsedRealtime(); decir(c.tipo.equals(Cita.TIEMPO) ? "¿De cuántos minutos?" : "¿A qué hora?", null, true); if (c.tipo.equals(Cita.TIEMPO)) citaDicha = texto + " de"; return true; }
        if (c.tipo.equals(Cita.RECORDATORIO) && c.texto.isEmpty()) { citaDicha = texto + " que"; citaHora = SystemClock.elapsedRealtime(); decir("¿Qué te recuerdo?", null, true); return true; }
        Despertador.Aviso a = Despertador.poner(this, c);
        String falta = Cita.faltan(a.hora - t), con = c.musica.isEmpty() || c.tipo.equals(Cita.TIEMPO) ? "" : ", con " + c.musica, paso = c.yaPaso ? "Esa hora ya pasó hoy. " : "Listo. ";
        if (c.tipo.equals(Cita.TIEMPO)) decir("Va, " + falta + ".", null, false);
        else if (a.alarma()) decir((c.yaPaso ? paso + "Te la puse " : "Listo, la alarma quedó ") + a.cuando(t) + con + ". Falta" + (falta.matches("(una|un) .*") ? " " : "n ") + falta + ".", null, false);
        else {
            // El recordatorio suena desde aqui, con o sin internet; ademas queda escrito en la pestaña Tareas.
            boolean copia = Datos.p(this).getBoolean("anotar", false) && Datos.p(this).getBoolean("rec_tareas", true);
            if (copia) { Anotar n = new Anotar(); n.tipo = "tarea"; n.concepto = conFecha(a.texto, a.hora, a.dias); encolar(n, texto, true); }
            decir(paso + "Te recuerdo " + a.texto + ", " + a.cuando(t) + con + (a.antes > 0 ? ". Te aviso " + a.antes + " minutos antes." : "."), copia && a.hora - t > 3 * 60000L ? mandarYa() : null, false);
        }
        if (!Despertador.exacta(this)) aviso = "Permite las alarmas exactas en Ajustes, Alarmas y recordatorios";
        return true;
    }

    private Anotar porCompletar;
    private int preguntas = 0;
    private String catNueva = "", nuevaPara = "", porDicho = "";
    private long catHora = 0;
    private final java.util.ArrayDeque<Object[]> faltan = new java.util.ArrayDeque<Object[]>(); // cuando dijo varias y a alguna le falta algo
    private Categorias cats() { return new Categorias(almacen(this)); }
    private void acomodar(Anotar n) {
        if (!n.dinero() || !n.categoria.isEmpty() || n.concepto.isEmpty()) return;
        String[] c = Categorias.buscar(cats().de(n.tipo), n.concepto);
        if (c != null) { n.categoria = c[0]; n.concepto = c[1]; }
    }
    /** Que le falta a un ingreso o gasto: cantidad, con que se pago y en cual subcategoria va. */
    private String queFalta(Anotar n) {
        if (!n.dinero()) return n.falta();
        if (n.monto <= 0) return "¿De cuánto fue?";
        boolean p = n.pago.isEmpty(), c = n.categoria.isEmpty();
        String l = cats().nombres(n.tipo);
        if (!p && !c) return "";
        if (p && !c) return "¿Fue en efectivo o con tarjeta?";
        String no = n.concepto.isEmpty() ? "" : "No tengo categoría para " + n.concepto + ". ";
        return no + (p ? "¿Fue en efectivo o con tarjeta, y en cuál va: " : "¿En cuál va: ") + l + "?" + (n.concepto.isEmpty() ? "" : " O dime: nueva.");
    }
    private void preguntarFalta(Anotar n, String f, String dicho) { porCompletar = n; porDicho = dicho; porCompletarHora = SystemClock.elapsedRealtime(); preguntas++; decir(f, null, true); }
    /** Contesta lo que faltaba. Verdadero: ya se atendio. */
    private boolean completar(String texto) {
        Anotar n = porCompletar;
        String t = Comandos.limpiar(texto);
        if (!nuevaPara.isEmpty()) { // se pregunto si la agrega como categoria nueva
            String x = nuevaPara; nuevaPara = "";
            int si = Permiso.respuesta(texto);
            if (si == 1) { cats().agregar(n.tipo, x); n.categoria = Categorias.bonito(x); if (Comandos.limpiar(n.concepto).equals(Comandos.limpiar(x))) n.concepto = ""; seguirAnotando(n, porDicho); return true; }
            if (si == 0) { seguirAnotando(n, porDicho); return true; }
        }
        if (n.tipo.isEmpty()) { String c = Anotar.cual(texto); if (c.isEmpty()) return false; n.tipo = c; }
        Anotar r = Anotar.de("anota " + n.tipo + " de " + texto);
        String resto = r == null ? t : r.concepto;
        if (r != null) { if (n.monto <= 0) n.monto = r.monto; if (n.pago.isEmpty()) n.pago = r.pago; }
        if (!n.dinero()) { if (n.concepto.isEmpty()) n.concepto = resto; seguirAnotando(n, texto); return true; }
        if (n.categoria.isEmpty() && !resto.isEmpty()) {
            String[] c = Categorias.buscar(cats().de(n.tipo), resto);
            if (c != null) { n.categoria = c[0]; if (n.concepto.isEmpty()) n.concepto = c[1]; }
            else if (resto.matches("(?:una |la )?(?:categoria )?nueva(?: categoria)?|agregala|si agregala|creala") && !n.concepto.isEmpty()) { cats().agregar(n.tipo, n.concepto); n.categoria = Categorias.bonito(n.concepto); n.concepto = ""; }
            else if (resto.matches("(?:en )?(?:ninguna|sin categoria|asi|asi nomas|da igual|la que sea|otros?)") && !n.concepto.isEmpty()) n.categoria = Categorias.bonito(n.concepto);
            else if (n.monto > 0 && resto.split(" ").length <= 4) { nuevaPara = resto.replaceFirst("^(?:nueva|agrega) ", ""); porCompletar = n; porCompletarHora = SystemClock.elapsedRealtime(); preguntas++; decir("No tengo la categoría " + nuevaPara + ". ¿La agrego nueva en " + n.tipo + "s?", null, true); return true; }
        }
        seguirAnotando(n, porDicho.isEmpty() ? texto : porDicho);
        return true;
    }
    private void seguirAnotando(Anotar n, String dicho) {
        acomodar(n);
        String f = queFalta(n);
        if (!f.isEmpty() && preguntas < 5) { preguntarFalta(n, f, dicho); return; }
        porCompletar = null; preguntas = 0;
        if (!f.isEmpty()) { decir("No te entendí lo que falta, así que no lo guardé. Dímelo completo, por ejemplo: guarda ingreso de 300 en efectivo en " + cats().de(n.dinero() ? n.tipo : "ingreso").keySet().iterator().next() + ".", null, false); return; }
        guardarUna(n, dicho);
    }
    private String porGuardar = "";
    private long porGuardarHora = 0;
    /** Contesta donde guardar lo que dijo. */
    private boolean deGuardar(String texto) {
        final String q = porGuardar, t = Comandos.limpiar(texto);
        porGuardar = "";
        if (q.isEmpty() || SystemClock.elapsedRealtime() - porGuardarHora > 45000 || t.split(" ").length > 7) return false;
        if (t.matches(".*\\b(tareas?|pendientes?|productividad)\\b.*")) procesar("guarda en tareas " + q);
        else if (t.matches(".*\\bnotas?\\b.*")) notaEscrita(q);
        else if (t.matches(".*\\b(compras?|super|mandado)\\b.*")) procesar("guarda en compras " + q);
        else if (!Anotar.cual(texto).isEmpty()) procesar("guarda " + Anotar.cual(texto) + " de " + q);
        else return false;
        return true;
    }
    private boolean esperaDato(Comandos.Orden o) {
        return porCompletar != null && SystemClock.elapsedRealtime() - porCompletarHora < 45000 && !o.tipo.equals(Comandos.CANCELAR) && !o.tipo.equals(Comandos.WAZE) && !o.tipo.equals(Comandos.MAPS) && !o.tipo.equals(Comandos.PAUSA) && !o.tipo.equals(Comandos.SIGUIENTE) && !o.tipo.equals(Comandos.SUBE) && !o.tipo.equals(Comandos.BAJA);
    }
    /** "Agrega la categoria Llantas en gastos", "que categorias tengo", "cuando diga uber efectivo es Ue". */
    private boolean deCategorias(String texto) {
        String[] q = Categorias.orden(texto);
        if (q == null && !catNueva.isEmpty() && SystemClock.elapsedRealtime() - catHora < 40000 && !Anotar.cual(texto).isEmpty()) q = new String[]{"agregar", catNueva, Anotar.cual(texto)};
        catNueva = "";
        if (q == null) return false;
        Categorias c = cats();
        if (q[0].equals("cuales")) { decir((q[2].equals("gasto") ? "" : "En ingresos: " + c.nombres("ingreso") + ". ") + (q[2].equals("ingreso") ? "" : "En gastos: " + c.nombres("gasto") + "."), null, false); return true; }
        if (q[0].equals("agregar")) {
            if (q[2].isEmpty()) { catNueva = q[1]; catHora = SystemClock.elapsedRealtime(); decir("¿" + Categorias.bonito(q[1]) + " es de ingresos o de gastos?", null, true); return true; }
            if (Categorias.igual(c.de(q[2]), q[1]) != null) { decir("Esa categoría ya está en " + q[2] + "s.", null, false); return true; }
            c.agregar(q[2], q[1]);
            decir("Listo, agregué " + Categorias.bonito(q[1]) + " en " + q[2] + "s.", null, false);
            return true;
        }
        String[] tipos = q[2].isEmpty() ? new String[]{"ingreso", "gasto"} : new String[]{q[2]};
        boolean bien = false;
        if (q[0].equals("borrar")) { for (String x : tipos) bien |= c.quitar(x, q[1]); decir(bien ? "Listo, ya no uso esa categoría. Lo que ya guardaste no se borra." : "No encontré esa categoría.", null, false); return true; }
        String[] p = q[1].split("\\|", 2);
        for (String x : tipos) if (!bien) bien = c.apodo(x, p[0], p[1]);
        decir(bien ? "Va. Cuando digas " + p[0] + ", lo pongo en " + p[1] + "." : "No encontré la categoría " + p[1] + ".", null, false);
        return true;
    }
    private long porCompletarHora = 0;

    private boolean anotar(String texto, Comandos.Orden o) { return anotar(texto, Anotar.de(texto), o.tipo.equals(Comandos.CANCELAR)); }
    private boolean anotar(String texto, Anotar n, boolean cancela) {
        porCompletar = null; preguntas = 0; nuevaPara = "";
        if (cancela) faltan.clear();
        if (n == null) {
            if (cola().cuantas() > 0 && Comandos.limpiar(texto).matches("(manda|envia|guarda|pasa)(le)? (ya )?(lo|los|las) (pendientes?|que falta)( a productividad)?")) { int k = cola().cuantas(); decir(k == 1 ? "Va, mando lo que falta." : "Va, mando los " + k + " que faltan." + sinRed(), mandarYa(), false); return true; }
            return false;
        }
        if (!Datos.p(this).getBoolean("anotar", false)) {
            decir("Entendí: " + n.resumen() + ". No lo guardé, porque falta activar el enlace con Productividad.", null, false);
            return true;
        }
        if (conGemini() && internet() && n.falta().isEmpty() && Analista.varias(texto)) { separar(n, texto); return true; }
        if (n.tipo.isEmpty() && !n.concepto.isEmpty()) { // si solo hay una categoria con ese nombre, ya se sabe si entra o sale
            boolean g = Categorias.buscar(cats().de("gasto"), n.concepto) != null, i = Categorias.buscar(cats().de("ingreso"), n.concepto) != null;
            if (g != i) n.tipo = g ? "gasto" : "ingreso";
        }
        if (n.tipo.isEmpty()) { preguntarFalta(n, n.falta(), texto); return true; }
        seguirAnotando(n, texto);
        return true;
    }
    /** Dijo varias cosas juntas: se separan y se guarda cada una. Si algo no cuadra, se guarda como siempre. */
    private void separar(final Anotar n, final String texto) {
        estado = PENSANDO;
        final int mio = ++turno;
        final String llave = Datos.p(this).getString("gemini", "");
        red.execute(new Runnable() { @Override public void run() {
            List<Anotar> l = new ArrayList<Anotar>();
            try { l = Analista.acciones(Analista.json(Gemini.suelto(llave, Analista.deTexto(texto), "", null, true)[0]).optJSONArray("acciones"), texto); } catch (Exception e) { /* como siempre */ }
            final List<Anotar> z = l;
            h.post(new Runnable() { @Override public void run() { if (mio != turno) return; if (z.size() >= 2) guardarVarias(z, texto); else seguirAnotando(n, texto); } });
        } });
    }
    private void guardarUna(Anotar n, String texto) {
        if (!n.concepto.isEmpty()) n.concepto = Anotar.original(n.concepto, texto);
        if (n.tipo.equals("compra")) comprar(n, texto);
        else if (n.tipo.equals("tarea")) tarea(n, texto);
        else { encolar(n, texto, false); decir("Voy a guardar: " + n.resumen() + "." + sinRed(), faltan.isEmpty() ? mandarYa() : otraQueFalta(), false); }
    }
    private Runnable otraQueFalta() { return new Runnable() { @Override public void run() { Object[] x = faltan.poll(); if (x == null) mandarYa().run(); else { preguntas = 0; Anotar n = (Anotar) x[0]; preguntarFalta(n, "Me falta un dato de " + n.resumen() + ". " + queFalta(n), (String) x[1]); } } }; }
    private void encolar(Anotar n, String dicho, boolean callada) { cola().poner(Datos.azar(), n, dicho, System.currentTimeMillis(), callada); }
    private String sinRed() { return internet() ? "" : " No hay internet: lo guardé aquí y lo paso a Productividad cuando vuelva."; }
    private Runnable mandarYa() { return new Runnable() { @Override public void run() { insiste = true; mandarCola(); } }; }

    /** Cada producto queda en su propio renglon de Compras. */
    private void comprar(final Anotar n, final String dicho) {
        final List<String> l = Anotar.productos(n.concepto);
        if (l.size() != 1 || n.concepto.split("\\s+").length < 3 || !conGemini() || !internet()) { comprar(l, dicho); return; }
        // Al dictar no salen las comas: "leche huevos pan" lo separa Gemini, pero solo con palabras que si dijo.
        estado = PENSANDO;
        final int mio = ++turno;
        final String llave = Datos.p(this).getString("gemini", "");
        red.execute(new Runnable() { @Override public void run() {
            final List<String> q = new ArrayList<String>();
            try {
                String[] r = Gemini.suelto(llave, "Separa en productos de una lista de compras, sin cambiar ni agregar palabras y dejando junta la cantidad o la marca con su producto: \"" + n.concepto + "\". Contesta SOLO un JSON {\"productos\":[\"...\"]}.", "", null, true);
                org.json.JSONArray j = new JSONObject(r[0].substring(r[0].indexOf('{'), r[0].lastIndexOf('}') + 1)).getJSONArray("productos");
                StringBuilder s = new StringBuilder();
                for (int i = 0; i < j.length(); i++) { s.append(j.getString(i)).append(' '); q.addAll(Anotar.productos(j.getString(i))); }
                if (!Comandos.limpiar(s.toString()).equals(Comandos.limpiar(n.concepto))) q.clear();
            } catch (Exception e) { q.clear(); }
            h.post(new Runnable() { @Override public void run() { if (mio == turno) comprar(q.isEmpty() ? l : q, dicho); else { for (String x : q.isEmpty() ? l : q) { Anotar a = new Anotar(); a.tipo = "compra"; a.concepto = x; encolar(a, dicho, true); } } } });
        } });
    }
    private void comprar(List<String> l, String dicho) {
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < l.size(); i++) { Anotar a = new Anotar(); a.tipo = "compra"; a.concepto = l.get(i); encolar(a, dicho, false); s.append(i == 0 ? "" : i == l.size() - 1 ? " y " : ", ").append(l.get(i).toLowerCase(Locale.ROOT)); }
        decir("Va a Compras: " + s + "." + sinRed(), mandarYa(), false);
    }
    /** La tarea va a Productividad con su fecha, y si dijo hora, la alarma queda en este telefono: suena aunque no haya internet. */
    private void tarea(Anotar n, String dicho) {
        String que = n.concepto;
        Despertador.Aviso a = fechar(n);
        if (a != null) {
            decir("Va a Tareas: " + a.texto + ", " + a.cuando(System.currentTimeMillis()) + ". También te aviso" + (a.antes > 0 ? " " + a.antes + " minutos antes." : ".") + sinRed(), mandarYa(), false);
        } else decir("Va a Tareas: " + que + "." + sinRed(), mandarYa(), false);
        encolar(n, dicho, false);
    }
    /** Si la tarea trae hora, pone su aviso aqui y le escribe la fecha. null si no trae. */
    private Despertador.Aviso fechar(Anotar n) {
        Cita c = Cita.de("recuérdame " + n.concepto, java.util.Calendar.getInstance(), false);
        if (c == null || c.hora <= 0 || c.texto.isEmpty()) return null;
        Despertador.Aviso a = Despertador.poner(this, c);
        n.concepto = conFecha(c.texto, a.hora, a.dias);
        return a;
    }
    /** Productividad corta en 80 letras: la fecha se conserva completa. */
    static String conFecha(String t, long hora, int dias) {
        java.util.Date d = new java.util.Date(hora);
        String[] D = {"dom", "lun", "mar", "mié", "jue", "vie", "sáb"}, M = {"ene", "feb", "mar", "abr", "may", "jun", "jul", "ago", "sep", "oct", "nov", "dic"};
        java.util.Calendar k = java.util.Calendar.getInstance(); k.setTime(d);
        int hh = k.get(java.util.Calendar.HOUR_OF_DAY);
        String z = String.format(Locale.US, "%d:%02d %s", hh % 12 == 0 ? 12 : hh % 12, k.get(java.util.Calendar.MINUTE), hh < 12 ? "am" : "pm");
        z = " (" + (dias != 0 ? Cita.diaDicho(hora, System.currentTimeMillis(), dias) : D[k.get(java.util.Calendar.DAY_OF_WEEK) - 1] + " " + k.get(java.util.Calendar.DAY_OF_MONTH) + " " + M[k.get(java.util.Calendar.MONTH)]) + ", " + z + ")";
        t = t.substring(0, 1).toUpperCase(Locale.ROOT) + t.substring(1);
        return (t.length() + z.length() > 80 ? t.substring(0, Math.max(10, 80 - z.length())).trim() : t) + z;
    }

    // ---------- Depositos de Mercado Pago ----------
    private long depositoHora = 0;
    void deposito(String monto) {
        if (!Datos.p(this).getBoolean("mp", true) || SystemClock.elapsedRealtime() - depositoHora < 4000) return; // a veces llega dos veces
        depositoHora = SystemClock.elapsedRealtime();
        contarle(Deposito.frase(Datos.p(this).getBoolean("mp_monto", false) ? monto : ""));
    }

    private final Entregas entregas = new Entregas();
    private Cola cola;
    synchronized Cola cola() { if (cola == null) cola = new Cola(almacen(this)); return cola; }
    private int guardadas = 0;
    private boolean insiste, notaCallada, esperandoLlave;
    private long avisoLlave = -99999999;
    private boolean internet() { try { android.net.ConnectivityManager m = (android.net.ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE); android.net.NetworkCapabilities k = m.getNetworkCapabilities(m.getActiveNetwork()); return k != null && k.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED); } catch (RuntimeException e) { return true; } }
    private boolean bloqueadoTel() { return !Pantalla.visible && ((android.app.KeyguardManager) getSystemService(KEYGUARD_SERVICE)).isKeyguardLocked(); }
    /** Lo pendiente se manda solo cuando hay internet, el telefono esta en uso y Alexia no hace otra cosa. */
    private final Runnable pendientes = new Runnable() { @Override public void run() {
        if (cerrado) return;
        if (internet()) revisarNotas();
        if (!entregas.ocupada() && cola().cuantas() > 0 && internet() && !bloqueadoTel() && libre() && ((android.os.PowerManager) getSystemService(POWER_SERVICE)).isInteractive() && cola().sigue(System.currentTimeMillis(), false) != null) mandarCola();
        h.postDelayed(this, 30000);
    } };
    void mandarPendientes() { insiste = true; mandarCola(); }

    // ---------- Medidor de datos y WiFi gratis ----------
    private final Runnable medirDatos = new Runnable() { @Override public void run() {
        if (cerrado) return;
        try { Consumo.medir(Voz.this); avisarDatos(); Gratis.revisar(Voz.this); avisarBienestar(); compartirWifi(); } catch (RuntimeException e) { /* a la otra */ }
        h.postDelayed(this, 60000);
    } };
    /** Avisa al salir del WiFi y al llegar al 50, 80 y 100 por ciento del plan. Discreto: un beep y el aviso, o con voz si lo pidió. */
    private void avisarDatos() {
        android.content.SharedPreferences p = Datos.p(this);
        boolean movil = Consumo.movil(this), estaba = p.getBoolean("dat_estaba_movil", false);
        if (movil != estaba) p.edit().putBoolean("dat_estaba_movil", movil).apply();
        if (p.getBoolean("dat_sin_wifi", true) && movil && !estaba && p.getInt("dat_plan", 0) > 0) decirDato("Saliste del WiFi: ya estás gastando tus datos.");
        long plan = p.getInt("dat_plan", 0) * 1048576L;
        if (plan <= 0) return;
        long ini = Consumo.inicio(System.currentTimeMillis(), p.getInt("dat_corte", 1));
        if (p.getLong("dat_perini", 0) != ini) { p.edit().putLong("dat_perini", ini).putInt("dat_avisado", 0).apply(); return; }
        int v = Consumo.aviso(Consumo.suma(p, ini, System.currentTimeMillis()), plan, p.getInt("dat_avisado", 0));
        if (v > 0) { p.edit().putInt("dat_avisado", v).apply(); decirDato(v >= 100 ? "Ya se te acabaron los datos de tu plan de este mes." : "Llevas el " + v + " por ciento de tus datos del mes."); }
    }
    private void decirDato(String m) { if (Datos.p(this).getBoolean("dat_voz", false) && estado == ESPERA) contarle(m); else { aviso = m; tono(ToneGenerator.TONE_PROP_BEEP); } }
    /** Si el estéreo está conectado y el teléfono entró a una red abierta, le pasa esa red para que se una y no quede sin internet. */
    private String wifiCompartido = "";
    private void compartirWifi() {
        if (!hayApp()) return;
        String s = Gratis.ssidAbiertoActual(this);
        if (s.isEmpty()) { wifiCompartido = ""; return; }
        if (!s.equals(wifiCompartido)) { wifiCompartido = s; hazEnEstereo("wifi:" + s); }
    }

    // ---------- Familia: sincroniza qué le activaron, y bloquea lo que no tiene ----------
    private final Runnable sincroFamilia = new Runnable() { @Override public void run() {
        if (cerrado) return;
        if (Familia.familiar(Voz.this)) new Thread(new Runnable() { @Override public void run() { Familia.traer(Voz.this); } }, "familia").start();
        else if (!Datos.p(Voz.this).getString("panel_llave", "").isEmpty()) new Thread(new Runnable() { @Override public void run() { final String sig = Familia.revisarPanel(Voz.this); h.post(new Runnable() { @Override public void run() { avisarPendientes(sig); } }); } }, "panel").start();
        h.postDelayed(this, 30 * 60000L);
    } };
    /** Al dueño: si alguien nuevo espera su aprobación, le avisa (una sola vez por cada quien). */
    private void avisarPendientes(String sig) {
        if (cerrado) return;
        android.content.SharedPreferences p = Datos.p(this);
        if (sig.equals(p.getString("panel_pend_sig", ""))) return;
        p.edit().putString("panel_pend_sig", sig).apply();
        if (sig.isEmpty()) return;
        String de = p.getString("panel_pend_de", "");
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        nm.createNotificationChannel(new NotificationChannel("aviso", "Avisos", NotificationManager.IMPORTANCE_HIGH));
        PendingIntent pi = PendingIntent.getActivity(this, 11, new Intent(this, Panel.class), PendingIntent.FLAG_IMMUTABLE);
        nm.notify(11, new Notification.Builder(this, "aviso").setSmallIcon(R.drawable.ic_nota).setContentTitle("Alguien quiere entrar a Alexia").setContentText(de.isEmpty() ? "Toca para aprobar" : de + " — toca para aprobar").setAutoCancel(true).setContentIntent(pi).build());
    }
    /** Si es un familiar y pidió algo que no tiene activado, lo dice amablemente y no lo hace. */
    private boolean familiarBloqueado(String texto, Comandos.Orden o) {
        if (!Familia.familiar(this)) return false;
        if (Familia.enPausa(this)) { decir("Ahorita estoy en pausa. Dile a quien te invitó que me reactive cuando pueda.", null, false); return true; }
        String fn = Funciones.de(texto, o);
        if (fn.isEmpty() || Familia.tiene(this, fn)) return false;
        decir(Funciones.nombre(fn) + " no la tengo activada todavía. Si quieres, pídela en Mis datos, en Pedir algo, y quien te invitó te la activa.", null, false);
        return true;
    }

    // ---------- Agua y caminar ----------
    private android.hardware.SensorManager sensores;
    private android.hardware.Sensor pasoSensor;
    private final android.hardware.SensorEventListener oyePasos = new android.hardware.SensorEventListener() {
        @Override public void onSensorChanged(android.hardware.SensorEvent e) { Bienestar.sensor(Voz.this, (long) e.values[0]); }
        @Override public void onAccuracyChanged(android.hardware.Sensor s, int a) { }
    };
    /** Enciende el contador de pasos si hay permiso y sensor. */
    void cuidarPasos() {
        if (pasoSensor != null) return;
        if (Build.VERSION.SDK_INT >= 29 && checkSelfPermission(android.Manifest.permission.ACTIVITY_RECOGNITION) != android.content.pm.PackageManager.PERMISSION_GRANTED) return;
        if (sensores == null) sensores = (android.hardware.SensorManager) getSystemService(SENSOR_SERVICE);
        pasoSensor = sensores.getDefaultSensor(android.hardware.Sensor.TYPE_STEP_COUNTER);
        if (pasoSensor != null) try { sensores.registerListener(oyePasos, pasoSensor, android.hardware.SensorManager.SENSOR_DELAY_NORMAL); } catch (RuntimeException e) { pasoSensor = null; }
    }
    private long bienUlt = 0, aguaPreg = 0;
    /** Cada tanto pregunta si ya tomaste agua, o te invita a moverte, sin interrumpir nada. */
    private void avisarBienestar() {
        if (Familia.familiar(this) && !Familia.tiene(this, "agua")) return;
        if (!Bienestar.recAgua(this) && !Bienestar.recCaminar(this)) return;
        if (estado != ESPERA || sonando() || platica > 0 || bloqueadoTel()) return;
        if (SystemClock.elapsedRealtime() - bienUlt < Bienestar.cadaMin(this) * 60000L) return;
        boolean agua = Bienestar.recAgua(this) && !Bienestar.metaAgua(this), camina = Bienestar.recCaminar(this) && !Bienestar.metaCaminar(this);
        if (!agua && !camina) return;
        bienUlt = SystemClock.elapsedRealtime();
        if (agua) { aguaPreg = SystemClock.elapsedRealtime(); decir("¿Ya tomaste agua? " + Bienestar.diceAgua(this), null, true); }
        else decir(Trato.una("Oye, párate tantito a estirarte y caminar.", "Un momentito para moverte y caminar.", "¿Qué tal unos pasos para no estar tanto sentado?"), null, false);
    }
    /** Contesta a "¿ya tomaste agua?". Verdadero: ya se atendió. */
    private boolean contestaAgua(String texto) {
        if (aguaPreg == 0 || SystemClock.elapsedRealtime() - aguaPreg > 120000) { aguaPreg = 0; return false; }
        String bo = Bienestar.orden(texto); int r = Permiso.respuesta(texto);
        if (bo.startsWith("tomar") || r == 1) { aguaPreg = 0; Bienestar.tomar(this, bo.startsWith("tomar") ? Integer.parseInt(bo.split("\\|")[1]) : 1); decir((Bienestar.metaAgua(this) ? "¡Felicidades, ya llegaste a tu meta! " : "¡Bien! ") + Bienestar.diceAgua(this), null, false); return true; }
        if (r == 0) { aguaPreg = 0; decir("Está bien, al rato te recuerdo.", null, false); return true; }
        return false;
    }
    /** El dueño, por voz: oír los mensajes de la familia, o contestarle a alguien. */
    private boolean deFamilia(String texto) {
        if (Familia.familiar(this) || Datos.p(this).getString("panel_llave", "").isEmpty()) return false;
        String t = Comandos.limpiar(texto);
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(?:contestale|respondele|dile|mandale(?: un mensaje)?|escribele)(?: a)? (.+?) (?:que|,|:) (.+)").matcher(t);
        if (m.matches()) { responderFamilia(m.group(1).trim(), Anotar.original(m.group(2).trim(), texto)); return true; }
        if (!t.matches(".*\\b(mensajes? de (?:la )?familia|que me (?:escribio|escribieron|mando|mandaron) (?:la )?familia|hay (?:algun )?mensaje de (?:la )?familia|tengo mensajes de (?:la )?familia|que (?:dice|dicen|quiere|quieren) (?:la )?familia)\\b.*")) return false;
        estado = PENSANDO; final int mio = ++turno;
        red.execute(new Runnable() { @Override public void run() {
            String dice;
            try {
                org.json.JSONArray l = Familia.pedir("GET", "/panel/lista", Datos.p(Voz.this).getString("panel_llave", ""), null).getJSONArray("personas");
                StringBuilder s = new StringBuilder(); int n = 0;
                for (int i = 0; i < l.length(); i++) { org.json.JSONObject x = l.getJSONObject(i); int nu = x.optInt("nuevos"); if (nu > 0) { n += nu; s.append(s.length() == 0 ? "" : "; ").append(x.optString("nombre")).append(", ").append(nu).append(nu == 1 ? " mensaje" : " mensajes"); } }
                dice = n == 0 ? "No tienes mensajes nuevos de la familia." : "Tienes " + n + (n == 1 ? " mensaje nuevo" : " mensajes nuevos") + " de la familia: " + s + ". Para contestar, di: contéstale a " + (l.length() > 0 ? l.getJSONObject(0).optString("nombre").split(" ")[0] : "fulano") + " que…";
            } catch (Exception e) { dice = "No pude revisar los mensajes de la familia ahorita."; }
            final String z = dice; h.post(new Runnable() { @Override public void run() { if (mio == turno) decir(z, null, false); } });
        } });
        return true;
    }
    /** Le manda por voz un mensaje a un familiar, buscándolo por su nombre en el panel. */
    private void responderFamilia(final String quien, final String msg) {
        estado = PENSANDO; final int mio = ++turno; final String llave = Datos.p(this).getString("panel_llave", "");
        red.execute(new Runnable() { @Override public void run() {
            String dice;
            try {
                org.json.JSONArray l = Familia.pedir("GET", "/panel/lista", llave, null).getJSONArray("personas");
                String id = "", nombre = "", qn = Comandos.limpiar(quien);
                for (int i = 0; i < l.length(); i++) { org.json.JSONObject x = l.getJSONObject(i); String n = Comandos.limpiar(x.optString("nombre")); if (n.equals(qn) || n.startsWith(qn + " ") || (" " + n + " ").contains(" " + qn + " ") || n.split(" ")[0].equals(qn)) { id = x.optString("id"); nombre = x.optString("nombre"); break; } }
                if (id.isEmpty()) dice = "No encontré a " + quien + " en tu familia. Dime el nombre tal como lo registró.";
                else { Familia.pedir("POST", "/panel/persona/" + id + "/mensajes", llave, new org.json.JSONObject().put("texto", msg)); dice = "Listo, le mandé a " + nombre.split(" ")[0] + ": " + msg; }
            } catch (Exception e) { dice = "No pude mandar el mensaje ahorita. Intenta otra vez."; }
            final String z = dice; h.post(new Runnable() { @Override public void run() { if (mio == turno) decir(z, null, false); } });
        } });
    }
    /** Buscar una canción: por el sonido o tarareando (lo abre en Google), o por una frase de la letra (la encuentra Alexia). */
    private boolean deCancion(String texto) {
        String t = Comandos.limpiar(texto);
        if (t.matches(".*\\b(que cancion es esta|que cancion suena ahorita|identifica(?:r)? (?:esta )?cancion|reconoce(?:r)? (?:esta )?cancion|buscar (?:una )?cancion (?:tarareando|cantando|con mi voz)|cancion tarareando|como se llama esta cancion|que es esta cancion|shazam)\\b.*")) {
            decir("Para reconocerla cantando o por el sonido lo hace Google. Te lo abro: toca el micrófono y di “¿qué canción es esta?” o tararéala.", new Runnable() { @Override public void run() {
                Intent i = getPackageManager().getLaunchIntentForPackage("com.google.android.googlequicksearchbox");
                if (i == null || !lanzar(i, "Google")) lanzar(new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=identificar+canci%C3%B3n")), "Google");
            } }, false);
            return true;
        }
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(?:que |cual |como se llama (?:la )?|dime (?:que |cual |la )|a ver (?:que |cual )|busca(?:me)? (?:la )?)?cancion (?:es la que |que |esa que |esta que )?(?:dice|canta|va|habla de|empieza con|hace|suena asi) (.{3,})").matcher(t);
        if (m.matches()) {
            String frase = m.group(1).trim();
            if (conGemini() && internet()) platicar("¿Qué canción dice así: \"" + frase + "\"? Dime el título y el artista en una frase corta. Si la reconoces con seguridad, dila y pregunta si la pongo; si no estás seguro, dilo con sinceridad y no la inventes.");
            else buscarAlgo("qué canción dice " + frase);
            return true;
        }
        return false;
    }
    private boolean deOrienta(String texto) {
        String t = Comandos.limpiar(texto);
        if (!t.matches(".*\\b(test de orientacion|orientacion vocacional|que (?:trabajo|empleo|carrera) me conviene|para que (?:soy|seria) bueno|que se me da|en que soy bueno|que aptitudes tengo|descubrir mis aptitudes)\\b.*")) return false;
        decir("Te abro unas preguntas y te doy una idea de tus aptitudes y qué podrías explorar.", new Runnable() { @Override public void run() { lanzar(new Intent(Voz.this, Orientacion.class), "Orientación"); } }, false);
        return true;
    }
    private boolean deBienestar(String texto) {
        String o = Bienestar.orden(texto);
        if (o.isEmpty()) return false;
        if (o.equals("cuanta")) decir(Bienestar.diceAgua(this), null, false);
        else if (o.equals("pasos")) decir(Bienestar.dicePasos(this), null, false);
        else { Bienestar.tomar(this, Integer.parseInt(o.split("\\|")[1])); decir((Bienestar.metaAgua(this) ? "¡Felicidades, llegaste a tu meta de agua! " : "¡Anotado! ") + Bienestar.diceAgua(this), null, false); }
        return true;
    }

    private void ultimaNota(String s) { Datos.p(this).edit().putString("nota_ultima", s + " · " + android.text.format.DateFormat.format("HH:mm", new java.util.Date())).apply(); }

    private void mandarCola() {
        if (cerrado || entregas.ocupada()) return;
        if (!Datos.p(this).getBoolean("anotar", false)) return;
        final long ya = System.currentTimeMillis();
        JSONObject x = cola().sigue(ya, insiste);
        if (x == null) { insiste = false; return; }
        final Anotar a = Cola.nota(x);
        if (!internet()) { insiste = false; ultimaNota("Esperando internet: " + a.resumen()); return; }
        // Con el telefono bloqueado Chrome no llega a guardar: se espera a que lo desbloquees.
        if (bloqueadoTel()) {
            if (!x.optBoolean("callada") && SystemClock.elapsedRealtime() - avisoLlave > 10 * 60000L) { avisoLlave = SystemClock.elapsedRealtime(); contarle("Desbloquea tu teléfono y lo guardo."); }
            ultimaNota("Esperando que desbloquees: " + a.resumen());
            if (!esperandoLlave) { esperandoLlave = true; h.postDelayed(new Runnable() { @Override public void run() { esperandoLlave = false; if (bloqueadoTel() && SystemClock.elapsedRealtime() - avisoLlave > 10 * 60000L) { insiste = false; return; } insiste = true; mandarCola(); } }, 3000); }
            return;
        }
        final String id = x.optString("id");
        try {
            String b = android.util.Base64.encodeToString(Cola.carta(x, Datos.claveEnlace(this), ya).toString().getBytes("UTF-8"), android.util.Base64.URL_SAFE | android.util.Base64.NO_WRAP | android.util.Base64.NO_PADDING);
            if (!volviendo) desdeAlexia = Pantalla.visible;
            volviendo = true;
            notaCallada = x.optBoolean("callada");
            ultimaNota("Sin confirmar: " + a.resumen());
            notaDe = a.resumen();
            cola().intento(id, ya);
            if (!lanzar(verProductividad("/#alexia=" + b), "Productividad")) { volviendo = false; insiste = false; guardadas = 0; avisar("Queda pendiente para Productividad. " + aviso); return; }
            entregas.mandada(id);
            h.postDelayed(new Runnable() { @Override public void run() {
                if (!entregas.vencio(id)) return;
                volviendo = false; insiste = false; guardadas = 0;
                contarle("Ojo, no quedó confirmado. Lo dejo pendiente y lo intento otra vez. Si Productividad pregunta, toca Permitir.");
            } }, Entregas.ESPERA);
        } catch (Exception e) { insiste = false; avisar("Queda pendiente para Productividad."); }
    }

    private String notaDe = "";
    private boolean volviendo, desdeAlexia;

    /** Productividad instalada como app (usa la misma sesion de Chrome). Si no esta instalada, se abre en Chrome. */
    private Intent verProductividad(String resto) {
        Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(Datos.PRODUCTIVIDAD + resto)).addCategory(Intent.CATEGORY_BROWSABLE);
        for (ResolveInfo r : getPackageManager().queryIntentActivities(i, PackageManager.MATCH_ALL))
            if (r.activityInfo.packageName.startsWith("org.chromium.webapk.")) return i.setPackage(r.activityInfo.packageName);
        return i.setPackage("com.android.chrome");
    }

    /** Ya se guardo: quita Productividad de enfrente y regresa a donde estabas. */
    private void regresar() {
        if (!volviendo || entregas.ocupada()) return;
        volviendo = false;
        int m = Datos.p(this).getInt("al_guardar", 0);
        if (m == 3) return;
        boolean w = m == 1 || (m == 0 && !desdeAlexia && wazeAbierto > 0 && SystemClock.elapsedRealtime() - wazeAbierto < 4 * 3600000L);
        if (w) waze("").run();
        else if (m == 0 && desdeAlexia) lanzar(new Intent(this, Pantalla.class), "Alexia");
        else lanzar(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), "inicio");
    }

    /** Manda la que estaba esperando, ya que la anterior tuvo respuesta. */
    private void siguienteNota(long ms) {
        h.postDelayed(new Runnable() { @Override public void run() { if (cerrado || entregas.ocupada()) return; if (estado != ESPERA) { siguienteNota(1500); return; } mandarCola(); } }, ms);
    }

    /** Busca la app de Productividad instalada en el telefono y la abre; si no la hay, abre la pagina. */
    private String appProductividad() {
        try {
            PackageManager pm = getPackageManager();
            for (ResolveInfo ri : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)) {
                if (ri.activityInfo == null) continue;
                String pa = ri.activityInfo.packageName.toLowerCase(Locale.ROOT);
                if (pa.equals(getPackageName())) continue;
                String et = String.valueOf(ri.loadLabel(pm)).toLowerCase(Locale.ROOT);
                if (et.contains("productividad") || pa.contains("productividad") || pa.contains("axelrod") || pa.contains("daleviral")) return ri.activityInfo.packageName;
            }
        } catch (RuntimeException e) { /* se abre la pagina */ }
        return "";
    }
    private Runnable productividad() {
        return new Runnable() { @Override public void run() {
            String paq = appProductividad();
            Intent i = paq.isEmpty() ? null : getPackageManager().getLaunchIntentForPackage(paq);
            lanzar(i != null ? i : verProductividad("/"), "Productividad");
        } };
    }

    private void abrir(String n) {
        String q = Comandos.limpiar(n);
        if (q.contains("productividad")) { decir("Abro Productividad", productividad(), false); return; }
        if (q.equals("spotify") && hayApp()) { decir("Abro Spotify en el estéreo", new Runnable() { @Override public void run() { hazEnEstereo("spotify"); } }, false); return; }
        if (q.replace(" ", "").matches("(uber|indrive|indriver|eldrive).*") ) { decir("Esa la dejamos fuera. Ábrela tú en el teléfono.", null, false); return; }
        PackageManager pm = getPackageManager();
        List<ResolveInfo> l = pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0);
        ResolveInfo mejor = null;
        int puntos = 0;
        for (ResolveInfo r : l) {
            String e = Comandos.limpiar(String.valueOf(r.loadLabel(pm)));
            if (e.isEmpty()) continue;
            int p = e.equals(q) || e.replace(" ", "").equals(q.replace(" ", "")) ? 4 : e.startsWith(q) ? 3 : (" " + e + " ").contains(" " + q + " ") ? 2 : (" " + q + " ").contains(" " + e + " ") && e.length() > 3 ? 1 : 0;
            if (p > puntos) { puntos = p; mejor = r; }
        }
        if (mejor == null) { decir("No encontré " + n + " en tu teléfono", null, false); return; }
        final Intent i = pm.getLaunchIntentForPackage(mejor.activityInfo.packageName);
        final String nombre = String.valueOf(mejor.loadLabel(pm));
        decir("Abro " + nombre, new Runnable() { @Override public void run() { lanzar(i, nombre); } }, false);
    }

    boolean lanzar(Intent i, String nombre) {
        if (i == null) { aviso = "No tienes instalado " + nombre; tono(ToneGenerator.TONE_PROP_NACK); return false; }
        String pk = i.getPackage() != null ? i.getPackage() : i.getComponent() != null ? i.getComponent().getPackageName() : null;
        if (!Familia.deja(this, pk)) { aviso = "No tengo permiso para abrir " + nombre + ". Actívalo en Mis datos."; tono(ToneGenerator.TONE_PROP_NACK); return false; }
        if (Build.VERSION.SDK_INT >= 29 && !Settings.canDrawOverlays(this) && !Pantalla.visible) {
            aviso = "Falta el permiso “Mostrar sobre otras apps”. Ábreme para darlo.";
            tono(ToneGenerator.TONE_PROP_NACK);
            return false;
        }
        try { startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return true; }
        catch (RuntimeException e) { aviso = "No pude abrir " + nombre; tono(ToneGenerator.TONE_PROP_NACK); return false; }
    }

    // ---------- Voz de Alexia ----------

    private void prepararVoz(final AudioAttributes at) {
        tts = new TextToSpeech(this, new TextToSpeech.OnInitListener() {
            @Override public void onInit(final int s) { h.post(new Runnable() { @Override public void run() {
                if (cerrado || s != TextToSpeech.SUCCESS) { aviso = "No pude preparar la voz"; return; }
                int r = tts.setLanguage(new Locale("es", "MX"));
                if (r < 0) r = tts.setLanguage(new Locale("es", "US"));
                if (r < 0) r = tts.setLanguage(new Locale("es"));
                if (r < 0) { aviso = "Falta la voz en español del teléfono"; return; }
                deVoz = at;
                tts.setAudioAttributes(at);
                ttsListo = true;
            } }); }
        });
        tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
            @Override public void onStart(String id) { }
            @Override public void onDone(String id) { if (id.startsWith("w")) hechoAlla(id, true); else fin(id); }
            @Override public void onError(String id) {
                if (fina && id.startsWith("f")) { final String x = id; h.post(new Runnable() { @Override public void run() { finaHasta = SystemClock.elapsedRealtime() + 10 * 60000L; if (estado == HABLANDO && x.equals("f" + frase)) vozAqui(contesto, frase); } }); return; } // fallo la voz de internet: la del telefono
                if (id.startsWith("w")) hechoAlla(id, false); else fin(id);
            }
        });
    }

    private void fin(final String id) {
        h.post(new Runnable() { @Override public void run() {
            if (estado != HABLANDO || !id.equals("f" + frase)) return;
            Runnable a = alTerminar;
            alTerminar = null;
            if (oirAlTerminar) { estado = ESPERA; activar(); }
            else descansar(a);
        } });
    }

    private String deEl = "";
    private boolean sinApuntar;
    void decir(String t, final Runnable despues, boolean oirDespues) {
        callar();
        turno++;
        natural = false; encima = reunion() || enfilaModo(); // reunión y en fila: contesta sin parar la música
        contesto = t;
        preguntando = oirDespues;
        // Lo que se resuelve sin Gemini tambien se le cuenta, para que siga el hilo. Mensajes y llamadas no.
        if (!sinApuntar && !deEl.isEmpty() && !t.isEmpty() && conGemini() && !tel.privado() && !Comandos.entender(deEl).tipo.matches("LLAMAR|MENSAJE|LEER|RESPONDER|LLAMADAS|EMERGENCIA")) { gemini.paso(deEl, t); deEl = ""; }
        if (mudo) {
            apuntar(false, t);
            if (!oirDespues) { descansar(despues); return; }
            if (despues != null) h.postDelayed(despues, 300);
            // Hizo una pregunta: se espera la respuesta por escrito, sin abrir el microfono.
            estado = ESPERA;
            soltarFoco();
            arrancarOido();
            return;
        }
        final String voz = Datos.p(this).getString("voz_id", "");
        final Dalevoz dv = voz.isEmpty() ? null : dalevoz();
        if (t.isEmpty() || (!ttsListo && dv == null)) { descansar(despues); return; }
        estado = HABLANDO;
        alTerminar = despues;
        oirAlTerminar = oirDespues;
        pedirFoco();
        final int f = ++frase;
        if (dv == null) delTelefono(t, f); else deDalevoz(dv, t, voz, f);
        if (estado != HABLANDO) return;
        arrancarOido(); // asi puedes interrumpirla diciendo su nombre
        h.postDelayed(new Runnable() { @Override public void run() { fin("f" + f); } }, (long) ((porWifi() ? 16000 : 10000) + t.length() * 130L / ritmo()));
    }

    // Tono en semitonos y velocidad en por ciento; valen igual para las dos voces.
    private float tonoVoz() { return natural ? 1 : (float) Math.pow(2, Datos.p(this).getInt("voz_tono", 0) / 12.0); }
    private float ritmo() { return natural ? 1 : Datos.p(this).getInt("voz_ritmo", 100) / 100f; }

    /** Voces en español guardadas en el telefono: no usan internet ni tienen tope. */
    java.util.List<android.speech.tts.Voice> vocesPropias() {
        java.util.List<android.speech.tts.Voice> r = new ArrayList<android.speech.tts.Voice>();
        if (!ttsListo) return r;
        try {
            java.util.Set<android.speech.tts.Voice> l = tts.getVoices();
            if (l != null) for (android.speech.tts.Voice v : l)
                if (v != null && v.getLocale() != null && v.getLocale().getLanguage().equals("es") && !v.isNetworkConnectionRequired()
                        && (v.getFeatures() == null || !v.getFeatures().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED))) r.add(v);
        } catch (RuntimeException e) { /* este motor no da lista */ }
        java.util.Collections.sort(r, new java.util.Comparator<android.speech.tts.Voice>() { @Override public int compare(android.speech.tts.Voice a, android.speech.tts.Voice b) { return a.getName().compareTo(b.getName()); } });
        return r;
    }
    /** Qué tan natural suena una voz: la calidad del motor manda; de desempate, las mejoradas "x-...". */
    private int calidadVoz(android.speech.tts.Voice v) {
        int q = 300; try { q = v.getQuality(); } catch (RuntimeException e) { /* algunas no la dan */ }
        String n = v.getName().toLowerCase(Locale.ROOT); int bono = 0;
        if (n.contains("x-")) bono += 40; if (n.contains("local")) bono += 20;
        return q * 10 + bono;
    }
    /** Las voces de audiolibro (español, sin internet) ordenadas de más natural a menos. */
    java.util.List<android.speech.tts.Voice> vocesLibro() {
        java.util.List<android.speech.tts.Voice> r = vocesPropias();
        java.util.Collections.sort(r, new java.util.Comparator<android.speech.tts.Voice>() { @Override public int compare(android.speech.tts.Voice a, android.speech.tts.Voice b) { return calidadVoz(b) - calidadVoz(a); } });
        return r;
    }
    /** La voz más natural que ya está en el teléfono para leer. "" si no hay lista. */
    String mejorVozLibro() { java.util.List<android.speech.tts.Voice> l = vocesLibro(); return l.isEmpty() ? "" : l.get(0).getName(); }
    /** Habla una frase con esa voz para probarla; deja que Alexia reponga la suya al volver a hablar. */
    void probarVoz(String nombre, String frase) {
        if (!ttsListo || tts == null) return;
        try { for (android.speech.tts.Voice v : vocesPropias()) if (v.getName().equals(nombre)) { tts.setVoice(v); break; } } catch (RuntimeException e) { return; }
        vozPuesta = ""; tts.setPitch(1); tts.setSpeechRate(1);
        tts.speak(frase, TextToSpeech.QUEUE_FLUSH, null, "proba");
    }
    void probarLibro(String nombre) { probarVoz(nombre, "Así voy a leer tus audiolibros."); }
    /** Interruptor: cuando está prendido y hay un libro abierto, los controles mandan en el audiolibro, no en la música. */
    boolean modoLibro() { return Datos.p(this).getBoolean("modo_libro", false) && Lector.hayLibro(); }
    /** La mejor voz de hombre en español que ya este en el telefono. Vacio si no hay una conocida. */
    String vozDeHombre() {
        java.util.List<android.speech.tts.Voice> l = vocesPropias();
        for (String x : new String[]{"es-us-x-esd", "es-us-x-esf", "es-es-x-eef", "es-es-x-eed", "male"}) for (android.speech.tts.Voice v : l) { String n = v.getName().toLowerCase(Locale.ROOT); if (n.contains(x) && !n.contains("female")) return v.getName(); }
        return "";
    }
    private String vozPuesta = "";
    private volatile boolean fina;
    private volatile long finaHasta = 0;
    /** La misma voz tiene una version de internet que suena mas a persona. Con buen internet se usa; si no, la del telefono. */
    private boolean ponerFina(String n) {
        if (!Datos.p(this).getBoolean("voz_fina", true) || !internet() || SystemClock.elapsedRealtime() < finaHasta) return false;
        String base = n.isEmpty() ? "es-us-x-sfb" : n.replaceAll("-(local|network|language)$", "");
        try { for (android.speech.tts.Voice v : tts.getVoices()) if (v.isNetworkConnectionRequired() && v.getName().startsWith(base) && (v.getFeatures() == null || !v.getFeatures().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED))) { if (!v.getName().equals(vozPuesta)) { if (tts.setVoice(v) != TextToSpeech.SUCCESS) return false; vozPuesta = v.getName(); } return true; } } catch (RuntimeException e) { /* este motor no tiene */ }
        return false;
    }
    private void vozPropia() {
        String n = Datos.p(this).getString("voz_tel", "");
        fina = ponerFina(n);
        if (fina) return;
        if (n.equals(vozPuesta)) return;
        if (n.isEmpty()) { android.speech.tts.Voice d = tts.getDefaultVoice(); if (tts.setLanguage(new Locale("es", "MX")) < 0 && tts.setLanguage(new Locale("es", "US")) < 0 && d != null) tts.setVoice(d); vozPuesta = n; return; }
        for (android.speech.tts.Voice v : vocesPropias()) if (v.getName().equals(n)) { tts.setVoice(v); vozPuesta = n; return; }
    }

    private void delTelefono(String t, int f) { if (!vozAlla(t, f)) vozAqui(t, f); } // conectado al estéreo: la voz (DJ, bienvenida, rolas) sale por el estéreo; si no, por el teléfono
    private void vozAqui(String t, int f) {
        if (ttsListo) {
            vozPropia();
            tts.setPitch(tonoVoz());
            tts.setSpeechRate(1.05f * ritmo());
            if (tts.speak(t, TextToSpeech.QUEUE_FLUSH, conSesion(), "f" + f) == TextToSpeech.SUCCESS) return;
        }
        fin("f" + f);
    }

    private Dalevoz dalevoz() {
        String k = Datos.p(this).getString("dalevoz", "");
        return k.isEmpty() ? null : new Dalevoz(new File(getCacheDir(), "voz"), k);
    }

    /** Pide el audio a Dalevoz. Si tarda o falla, contesta con la voz del telefono para no dejarte esperando. */
    private void deDalevoz(final Dalevoz dv, final String t, final String voz, final int f) {
        File g = dv.guardado(t, voz);
        if (g != null) { sonar(g, t, f); return; }
        if (SystemClock.elapsedRealtime() < sinDalevoz || System.currentTimeMillis() < Datos.p(this).getLong("dv_sin_saldo", 0)) { delTelefono(t, f); return; }
        final boolean mia = Datos.p(this).getBoolean("voz_mia", false);
        final boolean[] ya = {false};
        voces.execute(new Runnable() { @Override public void run() {
            File a = null;
            String m = null;
            try { a = dv.audio(t, voz, mia); } catch (Dalevoz.Falla e) { m = e.getMessage(); }
            final File audio = a;
            final String mal = m;
            h.post(new Runnable() { @Override public void run() {
                if (cerrado) return;
                if (Dalevoz.sinSaldo(mal)) Datos.p(Voz.this).edit().putLong("dv_sin_saldo", Dalevoz.renueva(System.currentTimeMillis())).apply(); // hasta entonces habla con la propia, sin avisar cada vez
                else if (mal != null) { aviso = mal.replaceAll("\\.$", "") + ". Uso la voz del teléfono."; sinDalevoz = SystemClock.elapsedRealtime() + 120000; }
                if (ya[0] || f != frase || estado != HABLANDO) return;
                ya[0] = true;
                if (audio != null) sonar(audio, t, f); else delTelefono(t, f);
            } });
        } });
        h.postDelayed(new Runnable() { @Override public void run() {
            if (ya[0] || f != frase || estado != HABLANDO) return;
            ya[0] = true;
            delTelefono(t, f);
        } }, 5000);
    }

    private void sonar(File a, final String t, final int f) {
        callar();
        if (f >= 0) { vozTexto = t; if (publicarVoz(a, t, f, tonoVoz(), ritmo())) return; }
        final MediaPlayer m = new MediaPlayer();
        suena = m;
        try {
            m.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANT).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build());
            m.setAudioSessionId(sesion());
            m.setDataSource(a.getPath());
            m.setOnCompletionListener(new MediaPlayer.OnCompletionListener() { @Override public void onCompletion(MediaPlayer x) { if (suena == m) { callar(); fin("f" + f); } } });
            m.setOnErrorListener(new MediaPlayer.OnErrorListener() { @Override public boolean onError(MediaPlayer x, int w, int e) { if (suena == m) { callar(); if (f == frase && estado == HABLANDO) delTelefono(t, f); } return true; } });
            m.prepare();
            ecualizar(m);
            if (tonoVoz() != 1f || ritmo() != 1f) m.setPlaybackParams(new PlaybackParams().setPitch(tonoVoz()).setSpeed(ritmo()));
            m.start();
        } catch (Exception e) {
            a.delete();
            callar();
            delTelefono(t, f);
        }
    }

    private android.media.audiofx.Equalizer ecual;
    /** Graves, medios y agudos de la voz que venia en el enlace de Dalevoz. */
    private void ecualizar(MediaPlayer m) {
        android.content.SharedPreferences p = Datos.p(this);
        int g = p.getInt("voz_graves", 0), d = p.getInt("voz_medios", 0), a = p.getInt("voz_agudos", 0);
        if (natural || g == 0 && d == 0 && a == 0) return;
        try {
            ecual = new android.media.audiofx.Equalizer(0, m.getAudioSessionId());
            short[] r = ecual.getBandLevelRange();
            for (short b = 0; b < ecual.getNumberOfBands(); b++) {
                int f = ecual.getCenterFreq(b) / 1000, db = f < 500 ? g : f < 2500 ? d : a;
                ecual.setBandLevel(b, (short) Math.max(r[0], Math.min(r[1], db * 100)));
            }
            ecual.setEnabled(true);
        } catch (RuntimeException e) { ecual = null; }
    }

    private void callar() {
        vozN = 0;
        if (tts != null) tts.stop();
        MediaPlayer m = suena;
        suena = null;
        if (ecual != null) { try { ecual.release(); } catch (RuntimeException e) { /* ya no */ } ecual = null; }
        if (m != null) m.release();
    }

    /** Dice una frase para escuchar como quedo la voz. */
    void probarVoz() {
        if (estado == OYENDO) return;
        sinDalevoz = 0;
        aviso = "";
        if (!Datos.p(this).getString("voz_id", "").isEmpty() && System.currentTimeMillis() < Datos.p(this).getLong("dv_sin_saldo", 0)) aviso = "Dalevoz vuelve a las 6 de la tarde. Mientras, uso mi voz propia.";
        decir("Hola, soy tu asistente. Así se escucha mi voz.", null, false);
        final Dalevoz dv = dalevoz();
        final String voz = Datos.p(this).getString("voz_id", "");
        final boolean mia = Datos.p(this).getBoolean("voz_mia", false);
        if (dv != null && !voz.isEmpty()) voces.execute(new Runnable() { @Override public void run() {
            try { dv.audio("Dame un momento", voz, mia); } catch (Dalevoz.Falla e) { /* se pedira despues */ }
        } });
    }

    private AudioFocusRequest bajo;
    private boolean conBajo;
    private void pedirFoco() {
        if (conBajo && platica != 2 && !encima) { conBajo = false; if (bajo != null) audio.abandonAudioFocusRequest(bajo); } // venia hablando el DJ y ahora si hay que callar la musica
        if (conBajo) { if (bajo != null) audio.requestAudioFocus(bajo); return; } // si empezo otra cancion, se le vuelve a pedir que baje
        if (platica == 2 || encima) {
            // Primero se suelta la pausa para que la musica regrese, y luego se le pide que baje.
            if (conFoco) { audio.abandonAudioFocusRequest(foco); conFoco = false; }
            conBajo = true;
            h.postDelayed(new Runnable() { @Override public void run() {
                if (cerrado || !conBajo) return;
                if (bajo == null) bajo = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK).setAudioAttributes(foco.getAudioAttributes())
                        .setOnAudioFocusChangeListener(new AudioManager.OnAudioFocusChangeListener() { @Override public void onAudioFocusChange(int c) { } }, h).build();
                audio.requestAudioFocus(bajo);
            } }, 350);
            return;
        }
        if (!conFoco) conFoco = audio.requestAudioFocus(foco) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
    }
    private void soltarFoco() {
        encima = natural = false;
        if (conBajo) { conBajo = false; if (bajo != null) audio.abandonAudioFocusRequest(bajo); }
        if (conFoco) { audio.abandonAudioFocusRequest(foco); conFoco = false; } }

    private void tono(int cual) {
        if (mudo) return;
        try {
            final ToneGenerator g = new ToneGenerator(AudioManager.STREAM_MUSIC, 80);
            g.startTone(cual, 180);
            h.postDelayed(new Runnable() { @Override public void run() { g.release(); } }, 400);
        } catch (RuntimeException e) { /* sin tono */ }
    }

    // ---------- Lo que suena en Spotify ----------

    private final BroadcastReceiver spotify = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            String id = i.getStringExtra("id"), p = i.getStringExtra("track"), a = i.getStringExtra("artist");
            if (id != null) id = id.replace("spotify:track:", "");
            nuevaPista(id, p, a);
        }
    };

    private void nuevaPista(String id, String p, String a) {
            if (p == null || p.isEmpty()) return;
            final String antes = pista;
            pista = p;
            artista = a == null ? "" : a;
            if (id == null) id = p;
            if (id.equals(pistaId)) return;
            if (audio.isMusicActive()) revive();
            pistaId = id;
            if (dj && !remix) h.postDelayed(new Runnable() { @Override public void run() { if (!cerrado) prepararCabina(); } }, 15000);
            if (!dj || remix || antes.isEmpty()) return;
            boolean lista = vozDj() != 2 && deCancion(pista, artista).exists();
            if (++djCuenta % 2 != 0 && !lista) return;
            if (lista) djCuenta = 0;
            final String esta = id;
            h.postDelayed(new Runnable() { @Override public void run() { if (dj && !remix && estado == ESPERA && esta.equals(pistaId)) presentar(); } }, 1200);
    }

    // ---------- La cabina: el DJ habla encima de la cancion, sin pararla ----------
    /** encima: se habla mientras la musica sigue, solo le baja. natural: el audio ya viene con su propia voz. */
    private volatile boolean encima, natural;
    private volatile boolean grabandoDj;
    private long djPedida = 0;
    private int sueltaN = -1;
    private int vozDj() { return Datos.p(this).getInt("dj_voz", 0); } // 0 hombre, 1 mujer, 2 la misma de Alexia
    private File cabina() { File d = new File(getFilesDir(), "dj"); d.mkdirs(); return d; }
    private File deCancion(String p, String a) { return new File(cabina(), "c" + vozDj() + "_" + Locutor.clave(p, a) + ".wav"); }
    private File deSuelta(int k) { return new File(cabina(), "g" + vozDj() + "_" + k + ".wav"); }
    /** Una presentacion que no nombra la cancion; se quedan guardadas, asi siempre hay una con buena voz. */
    private File sueltaLista() {
        List<Integer> l = new ArrayList<Integer>();
        for (int k = 0; k < Locutor.CUANTAS; k++) if (k != sueltaN && deSuelta(k).exists()) l.add(k);
        if (l.isEmpty()) return null;
        sueltaN = l.get(new java.util.Random().nextInt(l.size()));
        return deSuelta(sueltaN);
    }
    private void presentar() {
        File f = vozDj() == 2 ? null : deCancion(pista, artista);
        String t = pista + ", de " + artista;
        if (f != null && !f.exists()) f = sueltaLista();
        djDice(f, f == null ? Locutor.presenta(pista, artista) : t);
        prepararCabina();
    }
    private void djDice(File a, String t) {
        callar();
        turno++;
        contesto = t;
        preguntando = false;
        if (mudo || a == null && !ttsListo) return;
        estado = HABLANDO;
        alTerminar = null;
        oirAlTerminar = false;
        encima = true;
        natural = a != null;
        pedirFoco();
        final int f = ++frase;
        if (a != null) sonar(a, t, f); else delTelefono(t, f);
        if (estado != HABLANDO) return;
        arrancarOido();
        h.postDelayed(new Runnable() { @Override public void run() { fin("f" + f); } }, 22000);
    }
    /** Ve que canciones siguen y graba de una vez sus presentaciones. Si ya estan, aprovecha para guardar frases sueltas. */
    private void prepararCabina() {
        if (!dj || remix || vozDj() == 2 || !conGemini() || !internet() || grabandoDj || SystemClock.elapsedRealtime() < djPedida || !Gemini.puedeHablar()) return;
        grabandoDj = true;
        djPedida = SystemClock.elapsedRealtime() + 90000;
        final String llave = Datos.p(this).getString("gemini", "");
        final boolean hombre = vozDj() == 0;
        musica.execute(new Runnable() { @Override public void run() {
            final List<File> fs = new ArrayList<File>(); final List<String> ts = new ArrayList<String>();
            try {
                List<String[]> l = web.conectado() ? web.fila() : new ArrayList<String[]>();
                boolean cerca = l.size() < 2 || deCancion(l.get(0)[0], l.get(0)[1]).exists() || deCancion(l.get(1)[0], l.get(1)[1]).exists();
                // Una si y una no, como las presenta: cuatro por peticion.
                if (!cerca) for (int i = 1; i < l.size() && ts.size() < 4; i += 2) { File f = deCancion(l.get(i)[0], l.get(i)[1]); if (!f.exists() && !fs.contains(f)) { fs.add(f); ts.add(Locutor.presenta(l.get(i)[0], l.get(i)[1])); } }
            } catch (Exception e) { /* se graban sueltas */ }
            if (ts.isEmpty()) for (int k = 0; k < Locutor.CUANTAS && ts.size() < 5; k++) if (!deSuelta(k).exists()) { fs.add(deSuelta(k)); ts.add(Locutor.suelta(k)); }
            if (ts.isEmpty()) { grabandoDj = false; return; }
            new Thread(new Runnable() { @Override public void run() { // aparte: grabar tarda y no debe atrasar las respuestas
                try {
                    short[] s = Gemini.hablar(llave, Locutor.pide(ts, hombre), hombre ? "Puck" : "Laomedeia");
                    List<short[]> r = s == null ? null : Locutor.separar(s, Gemini.hzVoz, ts.size());
                    if (r != null) for (int i = 0; i < r.size(); i++) escribir(fs.get(i), Locutor.wav(r.get(i), Gemini.hzVoz));
                    if (r == null) djPedida = SystemClock.elapsedRealtime() + 5 * 60000L; // no salio: que no se gaste el cupo de hoy
                    limpiarCabina();
                } catch (Exception e) { /* sigue con lo que haya */ }
                grabandoDj = false;
            } }, "cabina").start();
        } });
    }
    private static void escribir(File f, byte[] b) throws java.io.IOException { File t = new File(f.getPath() + ".t"); java.io.FileOutputStream o = new java.io.FileOutputStream(t); try { o.write(b); } finally { o.close(); } if (!t.renameTo(f)) t.delete(); }
    /** De canciones se guardan las 14 ultimas. */
    private void limpiarCabina() {
        File[] l = cabina().listFiles();
        if (l == null) return;
        java.util.Arrays.sort(l, new java.util.Comparator<File>() { @Override public int compare(File a, File b) { return Long.compare(b.lastModified(), a.lastModified()); } });
        int n = 0;
        for (File f : l) if (f.getName().startsWith("c") && ++n > 14 || f.getName().endsWith(".t")) f.delete();
    }
    /** Desde los ajustes: oir como suena. */
    void probarDj() {
        if (estado == OYENDO) return;
        if (vozDj() == 2) { djDice(null, Locutor.suelta(1)); return; }
        File f = sueltaLista();
        if (f != null) { djDice(f, "Voz del DJ"); return; }
        if (!conGemini()) { decir("Para esa voz, guarda tu llave de Gemini en los ajustes.", null, false); return; }
        aviso = "Grabando la voz del DJ. Tarda unos segundos…";
        final String llave = Datos.p(this).getString("gemini", ""); final boolean hombre = vozDj() == 0;
        new Thread(new Runnable() { @Override public void run() {
            final List<String> ts = new ArrayList<String>(); for (int k = 0; k < 5; k++) ts.add(Locutor.suelta(k));
            boolean ok = false;
            try { short[] s = Gemini.hablar(llave, Locutor.pide(ts, hombre), hombre ? "Puck" : "Laomedeia"); List<short[]> r = s == null ? null : Locutor.separar(s, Gemini.hzVoz, 5); if (r != null) { for (int i = 0; i < 5; i++) escribir(deSuelta(i), Locutor.wav(r.get(i), Gemini.hzVoz)); ok = true; } } catch (Exception e) { /* se avisa */ }
            final boolean si = ok;
            h.post(new Runnable() { @Override public void run() { if (cerrado) return; File g = si ? sueltaLista() : null; if (g != null) { aviso = ""; djDice(g, "Voz del DJ"); } else { aviso = "La voz natural no contestó ahorita. Mientras, el DJ usa la del teléfono."; djDice(null, Locutor.suelta(1)); } } });
        } }, "cabina").start();
    }

    // ---------- Control desde el estereo ----------

    private static volatile long estereoVisto = 0;
    private volatile String destinoEstereo = "";
    private volatile long destinoHora = 0;
    /** El estereo esta conectado si su pagina pregunto hace poco. */
    static boolean hayEstereo() { return actual != null && estereoVisto > 0 && SystemClock.elapsedRealtime() - estereoVisto < 15000; }
    private static volatile long appVista = 0;
    /** Esta conectada la app Alexia Estéreo 2 o mas nueva, que abre las cosas sola. */
    static boolean hayApp() { return hayEstereo() && appVista > 0 && SystemClock.elapsedRealtime() - appVista < 15000; }
    private volatile String haz = "";
    private volatile long hazHora = 0, hazn = 0;
    void hazEnEstereo(String z) { hazHora = SystemClock.elapsedRealtime(); hazn = System.currentTimeMillis(); haz = z; }
    void actualizarEstereo() { hazEnEstereo("actualiza"); }
    // Suena en el estéreo si: es modo WiFi, O el usuario eligió un aparato del estéreo en Connect ("La música suena en…"), aunque el enlace WiFi de Alexia no esté. Antes exigía el enlace (hayApp) y por eso jalaba la música al teléfono.
    boolean musicaEstereo() { return SystemClock.elapsedRealtime() > aquiHasta && (porWifi() || (hayEstereo() && Datos.p(this).getInt("sonido", 0) != Salida.TELEFONO && !Datos.p(this).getString("musica_en", "").isEmpty())); }
    /** Botón "reproducir aquí": la música suena en el teléfono por un buen rato. */
    void sonarAqui() { aquiHasta = SystemClock.elapsedRealtime() + 8L * 3600000L; }
    /** Botón "reproducir en el estéreo": la música vuelve a mandarse al estéreo. */
    void sonarEnEstereo() { aquiHasta = 0; }

    void alEstereo(String d) { destinoHora = SystemClock.elapsedRealtime(); destinoEstereo = d; }

    @Override public String codigo() { return Datos.codigo(this); }

    String estadoTexto() {
        if (pausada()) return antes().isEmpty() ? "Desactivada en el teléfono" : "En pausa. Alexia está activa en " + pausadaPor + ".";
        if (estado == OYENDO) return platica == 2 ? "En vivo: te escucho…" : "Te escucho…";
        if (estado == PENSANDO) return "Dame un momento…";
        if (estado == HABLANDO) return contesto;
        return aviso.isEmpty() ? "Di “" + Datos.llamado(this) + "” o toca Hablar" : aviso;
    }
    boolean oyendo() { return estado == OYENDO; }
    String cancion() { return pista.isEmpty() ? "" : pista + ", " + artista; }

    @Override public String estadoJson() {
        estereoVisto = SystemClock.elapsedRealtime();
        if (!destinoEstereo.isEmpty() && SystemClock.elapsedRealtime() - destinoHora > 30 * 60000L) destinoEstereo = "";
        try {
            return new JSONObject().put("pub", tel.publica()).put("pin", !tel.sello().isEmpty()).put("auxilio", aux.pidiendo() ? aux.segundos() + 1 : 0).put("llamada", tel.llamada()).put("mensajes", Mensajes.nuevos()).put("estado", tel.privado() ? estado == OYENDO ? "Te escucho…" : tel.redaccion != null ? "Redactando mensaje" : estado == HABLANDO ? "Leyendo mensaje" : "" : estadoTexto()).put("oyendo", oyendo()).put("destino", destinoEstereo).put("dj", dj && !remix).put("remix", remix)
                    .put("modo", estado == OYENDO ? 1 : estado == PENSANDO ? 2 : estado == HABLANDO ? 3 : 0).put("musica_aqui", musicaEstereo()).put("wifi", 1).put("rp", Propia.sirve(this) && Propia.permiso(this) ? 1 : 0).put("porwifi", porWifi()).put("voz", vozN).put("suena", sonando()).put("platica", platica == 2).put("bajito", encima).put("fondo", fondo()).put("activa", !pausada()).put("nombre", Datos.nombre(this))
                    .put("haz", SystemClock.elapsedRealtime() - hazHora < 10000 ? haz : "").put("hazn", hazn).put("libro_modo", modoLibro())
                    .put("traje", Orbe.traje()).put("baile", baile()).put("liga", ligaBuzon()).put("pide", pideDireccion() == null || !porPermitir.peek().suelta ? "" : porPermitir.peek().lugar())
                    .put("cancion", cancion()).put("texto", dicho.isEmpty() || tel.privado() ? "" : "Dijiste: " + dicho).toString();
        } catch (Exception e) { return "{}"; }
    }

    @Override public boolean orden(final String o) {
        if (!o.matches("hablar|cancelar|anterior|pausa|siguiente|sube|baja|dj|remix|spotify|waze|maps|productividad|musica|visto|app|platicar|buzon|buzonfin|dir_si|dir_no|voz(?:fin|mal)\\d{1,15}|fondo\\d{1,3}")) return false;
        if (o.equals("app")) { appVista = SystemClock.elapsedRealtime(); return true; }
        if (o.equals("visto")) { destinoEstereo = ""; return true; }
        h.post(new Runnable() { @Override public void run() {
            if (cerrado) return;
            if (o.equals("buzon")) abrirBuzon();
            else if (o.equals("buzonfin")) cerrarBuzon();
            else if (o.startsWith("dir_")) responderDireccion(o.equals("dir_si"));
            else if (o.startsWith("voz")) vozTermino(Long.parseLong(o.substring(6)), o.startsWith("vozfin"));
            else if (o.equals("hablar")) { tocada(); activar(); }
            else if (o.equals("cancelar")) { tel.redaccion = null; cancelar(); }
            else if (o.startsWith("fondo")) fondo(Integer.parseInt(o.substring(5)));
            else if (o.equals("platicar")) { if (platica == 2) cancelar(); else { if (pausada()) usarAqui(); mudo = false; if (rec != null) rec.cancel(); callar(); procesar("vamos a platicar"); } }
            else if (o.equals("musica")) { if (pausada()) usarAqui(); if (rec != null) rec.cancel(); callar(); mudo = false; procesar("pon música de mis gustos"); }
            else if (o.startsWith("poner:")) { if (pausada()) usarAqui(); if (rec != null) rec.cancel(); callar(); mudo = false; procesar("pon " + o.substring(6)); } // botones de música del estéreo (éxitos, géneros, lo nuevo)
            else if (o.equals("sube")) volumen(1);
            else if (o.equals("baja")) volumen(-1);
            else if (o.equals("anterior")) { if (modoLibro()) Lector.actual.capitulo(-1); else tecla(KeyEvent.KEYCODE_MEDIA_PREVIOUS).run(); }
            else if (o.equals("siguiente")) { if (modoLibro()) Lector.actual.capitulo(1); else tecla(KeyEvent.KEYCODE_MEDIA_NEXT).run(); }
            else if (o.equals("pausa")) { if (modoLibro()) { if (Lector.actual.reproduciendo()) Lector.actual.pausar(); else Lector.actual.seguir(); } else pausaOpon(); }
            else if (o.equals("dj")) procesar(dj && !remix ? "quita el modo dj" : "modo dj");
            else if (o.equals("remix")) procesar(dj ? "quita el modo dj" : "modo dj"); // estereos sin actualizar
            else if (o.equals("spotify")) lanzar(getPackageManager().getLaunchIntentForPackage(appMusica()), esSpotify() ? "Spotify" : "música");
            else if (o.equals("waze") || o.equals("maps")) mapa("", o.equals("maps")).run();
            else productividad().run();
        } });
        return true;
    }
}

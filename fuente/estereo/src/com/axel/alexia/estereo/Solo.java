package com.axel.alexia.estereo;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.media.AudioManager;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.SystemClock;
import android.provider.MediaStore;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.view.KeyEvent;

import com.axel.alexia.Comandos;

import java.util.ArrayList;
import java.util.Locale;

/** El estereo sin telefono: usa su propio Spotify, Waze, Google Maps y microfono. No deja nada trabajando de fondo. */
final class Solo {
    private final Enlazado e;
    private final Handler h;
    private SpeechRecognizer rec;
    private int turno = 0;

    Solo(Enlazado e, Handler h) {
        this.e = e; this.h = h; mando = new Mando(e, h);
        IntentFilter f = new IntentFilter();
        f.addAction("com.spotify.music.metadatachanged");
        e.registerReceiver(suena, f);
    }
    final Mando mando;
    boolean fallo; // se acabaron los intentos: el telefono decide que hacer
    void cerrar() { callar(); mando.cerrar(); try { e.unregisterReceiver(suena); } catch (RuntimeException x) { /* no estaba */ } }

    private final BroadcastReceiver suena = new BroadcastReceiver() { @Override public void onReceive(Context c, Intent i) {
        String p = i.getStringExtra("track"), a = i.getStringExtra("artist");
        if ((e.fase == Enlazado.SOLO || e.porWifi) && p != null) e.cancion = p + (a == null || a.isEmpty() ? "" : ", " + a);
    } };

    static boolean hayRed(Context c) {
        ConnectivityManager m = (ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
        NetworkInfo n = m == null ? null : m.getActiveNetworkInfo();
        return n != null && n.isConnected();
    }

    /** Hay WiFi y ademas llega a internet. */
    static boolean internet(Context c) {
        if (!hayRed(c)) return false;
        if (Senal.estado == Senal.BUENA || Senal.estado == Senal.LENTA) return true;
        if (Build.VERSION.SDK_INT >= 23) try {
            ConnectivityManager m = (ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
            android.net.NetworkCapabilities k = m.getNetworkCapabilities(m.getActiveNetwork());
            return k != null && k.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED);
        } catch (RuntimeException x) { /* no se sabe */ }
        return Senal.estado != Senal.SIN;
    }

    void orden(String o) {
        if (o.matches("pausa|seguir|musica|descargadas|poner:.*|sinred:.*")) fallo = false;
        if (o.equals("hablar")) escuchar();
        else if (o.equals("cancelar")) { callar(); e.aviso = ""; }
        else if (o.equals("anterior")) tecla(KeyEvent.KEYCODE_MEDIA_PREVIOUS);
        else if (o.equals("siguiente")) tecla(KeyEvent.KEYCODE_MEDIA_NEXT);
        else if (o.equals("pausa")) { intento++; if (sonando()) tecla(KeyEvent.KEYCODE_MEDIA_PAUSE); else seguir(); }
        else if (o.equals("remix")) Principal.panel = "musicateclado";
        else if (o.equals("dj")) Principal.panel = "musica";
        else if (o.equals("parar")) { intento++; e.sonido.parar(new Runnable() { @Override public void run() { tecla(KeyEvent.KEYCODE_MEDIA_PAUSE); } }); }
        else if (o.equals("despierta")) despertar();
        else if (o.equals("abre")) { if (!falta()) { apuntar(); e.abrir(Mapas.SPOTIFY, "Spotify"); } }
        else if (o.equals("regresa")) regresa();
        else if (o.equals("seguir") || o.equals("musica")) seguir();
        else if (o.equals("descargadas")) descargadas();
        else if (o.startsWith("sinred:")) { String u = o.substring(7); if (u.startsWith("spotify:")) Enlazado.p(e).edit().putString("sin_red", u).apply(); sinRed(); }
        else if (o.startsWith("poner:")) poner(o.substring(6));
    }

    private void tecla(int k) {
        String q = k == KeyEvent.KEYCODE_MEDIA_PLAY ? "play" : k == KeyEvent.KEYCODE_MEDIA_PAUSE ? "pausa" : k == KeyEvent.KEYCODE_MEDIA_NEXT ? "siguiente" : "anterior";
        // Si suena otra cosa (el radio, un video), los botones siguen mandando en esa.
        if ((mando.suena() == 1 || !activa()) && mando.haz(q, "")) return;
        AudioManager m = (AudioManager) e.getSystemService(Context.AUDIO_SERVICE);
        long t = SystemClock.uptimeMillis();
        m.dispatchMediaKeyEvent(new KeyEvent(t, t, KeyEvent.ACTION_DOWN, k, 0));
        m.dispatchMediaKeyEvent(new KeyEvent(t, t, KeyEvent.ACTION_UP, k, 0));
    }

    // ---------- Darle play a Spotify ----------

    private int intento = 0;
    /** El play va derecho a Spotify. El general de Android le cae a la ultima app que sono, que en un estereo suele ser el radio. */
    private void playSpotify() { despertar(); if (!mando.haz("play", "")) darPlay(); }
    private void despertar() { mando.despertar(); }
    private void darPlay() {
        try {
            for (android.content.pm.ResolveInfo x : e.getPackageManager().queryBroadcastReceivers(new Intent(Intent.ACTION_MEDIA_BUTTON).setPackage(Mapas.SPOTIFY), 0)) {
                android.content.ComponentName c = new android.content.ComponentName(Mapas.SPOTIFY, x.activityInfo.name);
                for (int a : new int[]{KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP})
                    e.sendOrderedBroadcast(new Intent(Intent.ACTION_MEDIA_BUTTON).setComponent(c).addFlags(Intent.FLAG_RECEIVER_FOREGROUND).putExtra(Intent.EXTRA_KEY_EVENT, new KeyEvent(a, KeyEvent.KEYCODE_MEDIA_PLAY)), null);
                return;
            }
        } catch (RuntimeException x) { /* se usa el general */ }
        tecla(KeyEvent.KEYCODE_MEDIA_PLAY);
    }
    private boolean instalado() { return e.getPackageManager().getLaunchIntentForPackage(Mapas.SPOTIFY) != null; }
    private boolean activa() { return ((AudioManager) e.getSystemService(Context.AUDIO_SERVICE)).isMusicActive(); }
    private boolean sonando() { int m = mando.suena(); return m >= 0 ? m == 1 : activa(); }
    private static final String GUARDADAS = "spotify:collection:tracks";
    /** Lo que sigue si todavia no suena. Cada paso espera su tiempo; en cuanto suena, se acaba. */
    private void siNo(final int yo, int ms, final Runnable otro) {
        h.postDelayed(new Runnable() { @Override public void run() { if (yo != intento) return; if (sonando()) { e.aviso = ""; regresa(); return; } otro.run(); } }, ms);
    }
    private boolean abri; // se abrio la pantalla de Spotify: hay que regresar a lo que estaba viendo
    private boolean veia;
    private String mapa = Mapas.WAZE;
    private void apuntar() { if (abri) return; abri = true; veia = Principal.visible; if (!e.ultima.equals(Mapas.SPOTIFY)) mapa = e.ultima; }
    private void regresa() {
        if (!abri) return;
        abri = false;
        e.ultima = mapa;
        if (Mitad.dividida() || !veia) e.abrir(mapa, mapa.equals(Mapas.MAPS) ? "Google Maps" : "Waze"); else e.menu();
    }
    private boolean falta() { if (instalado()) return false; e.aviso = "Este estéreo no tiene Spotify"; fallo = true; return true; }

    /** Sigue con lo ultimo. Si Spotify estaba cerrado, lo enciende por dentro; solo si no hay de otra abre su pantalla. */
    private void seguir() {
        if (falta()) return;
        final int yo = ++intento;
        e.aviso = "Poniendo tu música…";
        playSpotify();
        siNo(yo, 4000, new Runnable() { @Override public void run() { if (internet(e)) abrirla(yo, null); else sinRed(); } });
    }
    /** Lo descargado: la lista que eligio Axel para cuando no hay internet, y si no, sus canciones guardadas. */
    private void sinRed() {
        if (falta()) return;
        final int yo = ++intento;
        final String u = Enlazado.p(e).getString("sin_red", GUARDADAS);
        e.aviso = "Sin internet: pongo lo que tienes descargado";
        despertar();
        h.postDelayed(new Runnable() { @Override public void run() {
            if (yo != intento) return;
            mando.haz("uri", u);
            siNo(yo, 4500, new Runnable() { @Override public void run() {
                playSpotify();
                siNo(yo, 3500, new Runnable() { @Override public void run() { abrirla(yo, u); } });
            } });
        } }, mando.listo() ? 100 : 2500);
    }
    /** Con su pantalla abierta, Spotify ya puede recibir el play aunque estuviera cerrado del todo. */
    private void abrirla(final int yo, String u) {
        // Si Spotify ya responde al control, no se reabre (eso traba el estéreo): se le insiste por el mando.
        if (mando.listo()) { if (u != null) mando.haz("uri", u); else mando.haz("play", ""); insistirMando(yo, 3, "", u == null ? "" : u); return; }
        apuntar();
        if (u == null) e.abrir(Mapas.SPOTIFY, "Spotify");
        else try { e.lanzar(new Intent(Intent.ACTION_VIEW, Uri.parse(u)).setPackage(Mapas.SPOTIFY)); } catch (RuntimeException x) { e.abrir(Mapas.SPOTIFY, "Spotify"); }
        insistir(yo, 5, "", u == null ? "" : u);
    }
    /** SIN reabrir Spotify (reabrir es lo lento y traba el estéreo). Mientras la app esté abierta (el control responde), SOLO se le manda la orden por el control, nunca se reabre. Solo si de plano NO hay control (app cerrada del todo) se abre su pantalla, una sola vez. */
    private void insistirMando(final int yo, final int faltan, final String que, final String u) {
        siNo(yo, 3000, new Runnable() { @Override public void run() {
            if (mando.suena() == 1) { e.aviso = ""; regresa(); return; } // ya está sonando de verdad: listo
            if (faltan == 0) {
                if (mando.listo()) { e.aviso = ""; regresa(); return; } // la app está abierta y el control responde: NO se reabre; con el control basta
                conPantalla(yo, que, false); return; // de plano no hay control (app cerrada): se abre su pantalla una sola vez
            }
            if (!que.isEmpty()) mando.haz("buscar", que);
            else if (!u.isEmpty()) mando.haz("uri", u);
            else mando.haz("play", "");
            insistirMando(yo, faltan - 1, que, u);
        } });
    }
    /** Cada 3 segundos, hasta que suene. Nunca se queda esperando a que Axel toque algo: si no pudo, regresa y le avisa al telefono. */
    private void insistir(final int yo, final int faltan, final String que, final String u) {
        siNo(yo, 3000, new Runnable() { @Override public void run() {
            if (faltan == 0) { fallo = true; e.aviso = Mando.permitido(e) ? "Spotify no arrancó en el estéreo" : "Falta el permiso para manejar Spotify"; regresa(); return; }
            if (faltan % 2 == 1 && !que.isEmpty() && mando.haz("buscar", que) || faltan % 2 == 1 && !u.isEmpty() && mando.haz("uri", u)) { insistir(yo, faltan - 1, que, u); return; }
            playSpotify();
            insistir(yo, faltan - 1, que, u);
        } });
    }
    private void descargadas() { sinRed(); }

    private void poner(final String que) {
        if (falta()) return;
        if (!internet(e)) { sinRed(); return; }
        final int yo = ++intento;
        final boolean ya = sonando();
        e.aviso = "Va " + que;
        despertar();
        h.postDelayed(new Runnable() { @Override public void run() {
            if (yo != intento) return;
            boolean directo = mando.haz("buscar", que);
            if (directo && ya) { h.postDelayed(new Runnable() { @Override public void run() { if (yo == intento) e.aviso = ""; } }, 4000); return; }
            // Si la app está abierta (el control responde), NO se reabre: se controla por el mando. Su pantalla se abre únicamente si de plano NO hay control (app cerrada).
            if (directo || mando.listo()) insistirMando(yo, 3, que, ""); else conPantalla(yo, que, ya);
        } }, mando.listo() ? 100 : 2500);
    }
    private void conPantalla(final int yo, final String que, final boolean ya) {
        apuntar();
        try { e.lanzar(new Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).setPackage(Mapas.SPOTIFY).putExtra(MediaStore.EXTRA_MEDIA_FOCUS, "vnd.android.cursor.item/*").putExtra("query", que).putExtra(android.app.SearchManager.QUERY, que)); }
        catch (RuntimeException x) { e.abrir(Mapas.SPOTIFY, "Spotify"); }
        h.postDelayed(new Runnable() { @Override public void run() { if (yo == intento) insistir(yo, 5, que, ""); } }, ya ? 5000 : 2500);
    }

    // ---------- Escuchar con el microfono del estereo ----------

    private void callar() {
        turno++;
        if (rec != null) { rec.destroy(); rec = null; }
        e.modo = 0; e.oyendo = false;
    }

    private void escuchar() {
        if (Build.VERSION.SDK_INT >= 23 && e.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            Principal p = Principal.esta;
            if (p != null) p.requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO}, 3); else e.menu();
            return;
        }
        if (!SpeechRecognizer.isRecognitionAvailable(e)) { e.aviso = "Este estéreo no tiene la voz de Google. Usa los botones."; return; }
        callar();
        final int mio = turno;
        e.aviso = ""; e.estado = "Te escucho…"; e.modo = 1; e.oyendo = true;
        rec = SpeechRecognizer.createSpeechRecognizer(e);
        rec.setRecognitionListener(new RecognitionListener() {
            @Override public void onReadyForSpeech(Bundle b) { }
            @Override public void onBeginningOfSpeech() { }
            @Override public void onRmsChanged(float v) { }
            @Override public void onBufferReceived(byte[] b) { }
            @Override public void onEndOfSpeech() { if (mio == turno) e.modo = 2; }
            @Override public void onEvent(int t, Bundle b) { }
            @Override public void onPartialResults(Bundle b) { }
            @Override public void onResults(Bundle b) {
                if (mio != turno) return;
                ArrayList<String> l = b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                callar();
                if (l == null || l.isEmpty()) e.aviso = "No te escuché"; else hacer(l.get(0));
            }
            @Override public void onError(int k) {
                if (mio != turno) return;
                callar();
                e.aviso = k == SpeechRecognizer.ERROR_NETWORK || k == SpeechRecognizer.ERROR_NETWORK_TIMEOUT || k == SpeechRecognizer.ERROR_SERVER ? "Sin internet no entiendo tu voz. Usa los botones." : k == SpeechRecognizer.ERROR_NO_MATCH || k == SpeechRecognizer.ERROR_SPEECH_TIMEOUT ? "No te escuché" : "El micrófono no respondió (" + k + ")";
            }
        });
        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-MX").putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, e.getPackageName());
        if (Build.VERSION.SDK_INT >= 23 && !hayRed(e)) i.putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true);
        try { rec.startListening(i); } catch (RuntimeException x) { callar(); e.aviso = "No pude abrir el micrófono"; }
        h.postDelayed(new Runnable() { @Override public void run() { if (mio == turno) { callar(); e.aviso = "No te escuché"; } } }, 15000);
    }

    void hacer(String dicho) {
        Comandos.Orden o = Comandos.entender(dicho);
        String t = o.tipo, v = o.valor;
        if (t.equals(Comandos.PONER) || t.equals(Comandos.REMIX) || t.equals(Comandos.DJ_SI)) { if (v.isEmpty()) seguir(); else poner(t.equals(Comandos.PONER) ? v : v + " mix"); }
        else if (t.equals(Comandos.SIGUIENTE)) orden("siguiente");
        else if (t.equals(Comandos.ANTERIOR)) orden("anterior");
        else if (t.equals(Comandos.PAUSA)) { intento++; tecla(KeyEvent.KEYCODE_MEDIA_PAUSE); }
        else if (t.equals(Comandos.SEGUIR)) seguir();
        else if (t.equals(Comandos.SUBE) || t.equals(Comandos.BAJA)) e.volumen(t.equals(Comandos.SUBE));
        else if (t.equals(Comandos.BUSCAR)) e.aviso = "Para buscar en internet usa tu teléfono. Aquí di: pon, y la canción";
        else if (t.equals(Comandos.MENU)) e.menu();
        else if (t.equals(Comandos.CANCELAR)) e.aviso = "";
        else if (t.equals(Comandos.WAZE) || t.equals(Comandos.MAPS)) {
            boolean g = t.equals(Comandos.MAPS);
            if (v.isEmpty()) e.hacer(g ? "maps" : "waze"); else { e.aviso = "Vamos a " + v; e.navegar(Mapas.enlace(v, usarGoogle(g, dicho, hayRed(e)))); }
        }
        else if (t.equals(Comandos.ABRIR) && v.contains("spotify")) e.abrir(Mapas.SPOTIFY, "Spotify");
        else if (t.equals(Comandos.ABRIR) && v.contains("productividad")) e.productividad();
        else e.aviso = "“" + dicho + "”: eso necesita tu teléfono";
    }

    /** Por nombre, Maps arranca la ruta y ademas tiene mapas descargados. Waze solo si lo pides y hay internet. */
    static boolean usarGoogle(boolean pidioMaps, String dicho, boolean red) { return pidioMaps || !red || !dicho.toLowerCase(Locale.ROOT).contains("waze"); }
}

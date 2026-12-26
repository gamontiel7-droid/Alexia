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
        this.e = e; this.h = h;
        IntentFilter f = new IntentFilter();
        f.addAction("com.spotify.music.metadatachanged");
        e.registerReceiver(suena, f);
    }
    void cerrar() { callar(); soltar.run(); try { e.unregisterReceiver(suena); } catch (RuntimeException x) { /* no estaba */ } }

    private final BroadcastReceiver suena = new BroadcastReceiver() { @Override public void onReceive(Context c, Intent i) {
        String p = i.getStringExtra("track"), a = i.getStringExtra("artist");
        if (e.fase == Enlazado.SOLO && p != null) e.cancion = p + (a == null || a.isEmpty() ? "" : ", " + a);
    } };

    static boolean hayRed(Context c) {
        ConnectivityManager m = (ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
        NetworkInfo n = m == null ? null : m.getActiveNetworkInfo();
        return n != null && n.isConnected();
    }

    void orden(String o) {
        if (o.equals("hablar")) escuchar();
        else if (o.equals("cancelar")) { callar(); e.aviso = ""; }
        else if (o.equals("anterior")) tecla(KeyEvent.KEYCODE_MEDIA_PREVIOUS);
        else if (o.equals("siguiente")) tecla(KeyEvent.KEYCODE_MEDIA_NEXT);
        else if (o.equals("pausa")) { intento++; if (sonando()) tecla(KeyEvent.KEYCODE_MEDIA_PAUSE); else seguir(); }
        else if (o.equals("remix")) Principal.panel = "musicateclado";
        else if (o.equals("dj")) Principal.panel = "musica";
        else if (o.equals("parar")) { intento++; e.sonido.parar(new Runnable() { @Override public void run() { tecla(KeyEvent.KEYCODE_MEDIA_PAUSE); } }); }
        else if (o.equals("despierta")) despertar();
        else if (o.equals("seguir")) seguir();
        else if (o.equals("descargadas")) descargadas();
        else if (o.startsWith("poner:")) poner(o.substring(6));
    }

    private void tecla(int k) {
        AudioManager m = (AudioManager) e.getSystemService(Context.AUDIO_SERVICE);
        long t = SystemClock.uptimeMillis();
        m.dispatchMediaKeyEvent(new KeyEvent(t, t, KeyEvent.ACTION_DOWN, k, 0));
        m.dispatchMediaKeyEvent(new KeyEvent(t, t, KeyEvent.ACTION_UP, k, 0));
    }

    // ---------- Darle play a Spotify ----------

    private int intento = 0;
    private android.media.browse.MediaBrowser puente;
    private final Runnable soltar = new Runnable() { @Override public void run() { if (puente != null) { try { puente.disconnect(); } catch (RuntimeException x) { /* ya */ } puente = null; } } };
    /** El play va derecho a Spotify. El general de Android le cae a la ultima app que sono, que en un estereo suele ser el radio. */
    private void playSpotify() { despertar(); darPlay(); }
    private void despertar() {
        h.removeCallbacks(soltar);
        try {
            java.util.List<android.content.pm.ResolveInfo> l = e.getPackageManager().queryIntentServices(new Intent("android.media.browse.MediaBrowserService").setPackage(Mapas.SPOTIFY), 0);
            if (!l.isEmpty() && puente == null) {
                puente = new android.media.browse.MediaBrowser(e, new android.content.ComponentName(Mapas.SPOTIFY, l.get(0).serviceInfo.name), new android.media.browse.MediaBrowser.ConnectionCallback(), null);
                puente.connect();
            }
        } catch (RuntimeException x) { puente = null; }
        h.postDelayed(soltar, 20000);
    }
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
    /** Sigue con lo ultimo, sin abrir Spotify si se puede. Si en 4 segundos no suena, lo abre, le da play y regresa. */
    private void seguir() {
        if (!instalado()) { e.aviso = "Este estéreo no tiene Spotify"; return; }
        final int yo = ++intento;
        e.aviso = "Poniendo tu música…";
        playSpotify();
        h.postDelayed(new Runnable() { @Override public void run() {
            if (yo != intento) return;
            if (sonando()) { e.aviso = ""; return; }
            if (hayRed(e)) e.abrir(Mapas.SPOTIFY, "Spotify"); else guardadas();
            insistir(yo, 4);
        } }, 4000);
    }
    /** Este estereo es lento para abrir Spotify: le da play cada 3 segundos hasta que suene, y entonces regresa. */
    private void insistir(final int yo, final int faltan) {
        h.postDelayed(new Runnable() { @Override public void run() {
            if (yo != intento) return;
            if (sonando()) { e.aviso = ""; e.menu(); return; }
            if (faltan == 0) { e.aviso = hayRed(e) ? "Spotify no arrancó. Elige algo ahí una vez y ya queda." : "No encontré canciones descargadas. Descárgalas en el Spotify de este estéreo."; return; }
            playSpotify();
            insistir(yo, faltan - 1);
        } }, 3000);
    }
    private boolean sonando() { return ((AudioManager) e.getSystemService(Context.AUDIO_SERVICE)).isMusicActive(); }
    private void guardadas() {
        try { e.lanzar(new Intent(Intent.ACTION_VIEW, Uri.parse("spotify:collection:tracks")).setPackage(Mapas.SPOTIFY)); }
        catch (RuntimeException x) { e.abrir(Mapas.SPOTIFY, "Spotify"); }
    }
    /** Abre tus canciones guardadas. Con internet no se toca nada mas, para que elijas. */
    private void descargadas() { if (!instalado()) { e.aviso = "Este estéreo no tiene Spotify"; return; } int yo = ++intento; guardadas(); if (!sonando()) insistir(yo, 4); }

    private void poner(String que) {
        if (!instalado()) { e.aviso = "Este estéreo no tiene Spotify"; return; }
        if (!hayRed(e) || Senal.estado == Senal.SIN) { seguir(); e.aviso = "Sin internet: pongo lo que tengas descargado"; return; }
        final int yo = ++intento;
        final boolean ya = sonando();
        e.aviso = "Va " + que;
        try { e.lanzar(new Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).setPackage(Mapas.SPOTIFY).putExtra(MediaStore.EXTRA_MEDIA_FOCUS, "vnd.android.cursor.item/*").putExtra("query", que).putExtra(android.app.SearchManager.QUERY, que)); }
        catch (RuntimeException x) { e.abrir(Mapas.SPOTIFY, "Spotify"); }
        // Si ya sonaba algo no se puede saber si cambio: se deja un momento y regresa.
        h.postDelayed(new Runnable() { @Override public void run() { if (yo != intento) return; if (ya || sonando()) { e.aviso = ""; if (sonando()) e.menu(); } else insistir(yo, 4); } }, 8000);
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

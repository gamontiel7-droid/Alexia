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
    void cerrar() { callar(); try { e.unregisterReceiver(suena); } catch (RuntimeException x) { /* no estaba */ } }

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
        else if (o.equals("pausa")) { if (((AudioManager) e.getSystemService(Context.AUDIO_SERVICE)).isMusicActive()) tecla(KeyEvent.KEYCODE_MEDIA_PAUSE); else seguir(); }
        else if (o.equals("remix") || o.equals("dj")) e.aviso = "DJ y Remix necesitan tu teléfono con Alexia";
    }

    private void tecla(int k) {
        AudioManager m = (AudioManager) e.getSystemService(Context.AUDIO_SERVICE);
        long t = SystemClock.uptimeMillis();
        m.dispatchMediaKeyEvent(new KeyEvent(t, t, KeyEvent.ACTION_DOWN, k, 0));
        m.dispatchMediaKeyEvent(new KeyEvent(t, t, KeyEvent.ACTION_UP, k, 0));
    }

    /** Sigue con lo ultimo. Si Spotify estaba cerrado lo abre: sin internet, en tus canciones guardadas, donde suenan las descargadas. */
    private void seguir() {
        tecla(KeyEvent.KEYCODE_MEDIA_PLAY);
        h.postDelayed(new Runnable() { @Override public void run() {
            if (sonando()) return;
            if (hayRed(e)) e.abrir(Mapas.SPOTIFY, "Spotify"); else guardadas();
            h.postDelayed(new Runnable() { @Override public void run() { if (!sonando()) tecla(KeyEvent.KEYCODE_MEDIA_PLAY); regresar(); } }, 5000);
        } }, 1800);
    }
    private boolean sonando() { return ((AudioManager) e.getSystemService(Context.AUDIO_SERVICE)).isMusicActive(); }
    private void guardadas() {
        try { e.lanzar(new Intent(Intent.ACTION_VIEW, Uri.parse("spotify:collection:tracks")).setPackage(Mapas.SPOTIFY)); }
        catch (RuntimeException x) { e.abrir(Mapas.SPOTIFY, "Spotify"); }
    }
    /** Vuelve al menu solo si ya suena; si no, deja Spotify a la vista para que elijas. */
    private void regresar() { h.postDelayed(new Runnable() { @Override public void run() { if (sonando()) e.menu(); } }, 2500); }

    private void poner(String que) {
        if (!hayRed(e)) {
            e.aviso = "Sin internet: pongo lo que tengas descargado";
            guardadas();
            h.postDelayed(new Runnable() { @Override public void run() { if (!sonando()) tecla(KeyEvent.KEYCODE_MEDIA_PLAY); regresar(); } }, 4500);
            return;
        }
        e.aviso = "Va " + que;
        try {
            e.lanzar(new Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).setPackage(Mapas.SPOTIFY).putExtra(MediaStore.EXTRA_MEDIA_FOCUS, "vnd.android.cursor.item/*").putExtra("query", que));
            regresar(6000);
        } catch (RuntimeException x) { e.abrir(Mapas.SPOTIFY, "Spotify"); }
    }
    private void regresar(int ms) { h.postDelayed(new Runnable() { @Override public void run() { regresar(); } }, ms); }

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
        else if (t.equals(Comandos.PAUSA)) tecla(KeyEvent.KEYCODE_MEDIA_PAUSE);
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

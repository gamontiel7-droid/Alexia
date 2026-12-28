package com.axel.alexia.estereo;

import android.content.Context;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.media.PlaybackParams;
import android.os.Build;
import android.os.Handler;
import android.util.Base64;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;

/** La voz de Alexia sonando en este estereo por WiFi, y la musica de aqui que se calla mientras te oye o te contesta. */
final class Sonido {
    private final Enlazado e;
    private final Handler h;
    private final AudioManager audio;
    private MediaPlayer voz;
    private long ya = 0; // la ultima voz que se empezo a traer
    private int foco = 0;
    private int alguno = 0;

    Sonido(Enlazado e, Handler h) { this.e = e; this.h = h; audio = (AudioManager) e.getSystemService(Context.AUDIO_SERVICE); }

    private final AudioManager.OnAudioFocusChangeListener oye = new AudioManager.OnAudioFocusChangeListener() { @Override public void onAudioFocusChange(int c) { if (c == AudioManager.AUDIOFOCUS_LOSS) foco = 0; } };

    /** Que hacer con la musica: 0 nada, 1 callarla un momento, 2 bajarla (platica en vivo). */
    static int cual(boolean aqui, int modo, boolean platica) { return !aqui ? 0 : platica ? 2 : modo != 0 ? 1 : 0; }

    private boolean reanudar;
    void fijar(boolean aqui, int modo, boolean platica, long n) {
        int f = cual(aqui, modo, platica);
        if (f != foco) {
            if (f == 0) {
                audio.abandonAudioFocus(oye);
                // Muchos estereos pausan Spotify al quitarle el foco y no lo reanudan solos: lo reanudamos nosotros.
                if (reanudar) { reanudar = false; h.removeCallbacks(reanuda); h.postDelayed(reanuda, 350); }
            } else {
                if (foco == 0) reanudar = audio.isMusicActive(); // la musica sonaba cuando Alexia empezo a hablar
                audio.requestAudioFocus(oye, AudioManager.STREAM_MUSIC, f == 1 ? AudioManager.AUDIOFOCUS_GAIN_TRANSIENT : AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK);
            }
            foco = f;
        }
        if (n == 0) { if (ya != 0) { ya = 0; callar(); } return; }
        if (n != ya) { ya = n; callar(); traer(n, 0, null); }
    }
    /** Le da PLAY a la musica (sin reabrir la app). MEDIA_PLAY no pausa si ya suena, asi que es seguro. */
    private final Runnable reanuda = new Runnable() { @Override public void run() {
        if (foco != 0) return; // Alexia volvio a hablar: todavia no reanudamos
        try {
            audio.dispatchMediaKeyEvent(new android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN, android.view.KeyEvent.KEYCODE_MEDIA_PLAY));
            audio.dispatchMediaKeyEvent(new android.view.KeyEvent(android.view.KeyEvent.ACTION_UP, android.view.KeyEvent.KEYCODE_MEDIA_PLAY));
        } catch (RuntimeException e) { /* este estereo no deja mandar la tecla */ }
    } };
    /** Se perdio al telefono: no se queda callando a los demas. */
    void soltarFoco() { if (foco != 0) { audio.abandonAudioFocus(oye); foco = 0; } }
    void soltar() { fijar(false, 0, false, 0); }
    /** Pausa de verdad: Spotify ya no regresa solo cuando Alexia termina de hablar. */
    void parar(Runnable tecla) {
        audio.requestAudioFocus(oye, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN);
        tecla.run();
        audio.abandonAudioFocus(oye);
        foco = 0;
    }

    private void traer(final long n, final int k, final File a) {
        try {
            e.privado(new JSONObject().put("a", "voz").put("id", n).put("p", k), new Enlazado.Respuesta() { @Override public void llego(JSONObject j) {
                if (n != ya) return;
                int de = j == null ? 0 : j.optInt("n");
                if (de == 0) { avisar("vozmal", n); return; }
                // Dos nombres que se turnan: asi no se escribe encima de la que todavia suena.
                File f = a != null ? a : new File(e.getCacheDir(), "voz" + (alguno = 1 - alguno));
                try { FileOutputStream o = new FileOutputStream(f, k > 0); try { o.write(Base64.decode(j.optString("d"), Base64.NO_WRAP)); } finally { o.close(); } }
                catch (Exception x) { avisar("vozmal", n); return; }
                if (k + 1 < de) traer(n, k + 1, f); else sonar(n, f, (float) j.optDouble("tono", 1), (float) j.optDouble("paso", 1));
            } });
        } catch (JSONException x) { avisar("vozmal", n); }
    }

    private void sonar(final long n, File f, float tono, float paso) {
        callar();
        final MediaPlayer m = new MediaPlayer();
        voz = m;
        try {
            m.setAudioStreamType(AudioManager.STREAM_MUSIC);
            m.setDataSource(f.getPath());
            m.setOnCompletionListener(new MediaPlayer.OnCompletionListener() { @Override public void onCompletion(MediaPlayer x) { if (voz == m) { callar(); avisar("vozfin", n); } } });
            m.setOnErrorListener(new MediaPlayer.OnErrorListener() { @Override public boolean onError(MediaPlayer x, int w, int i) { if (voz == m) { callar(); avisar("vozmal", n); } return true; } });
            m.prepare();
            if (Build.VERSION.SDK_INT >= 23 && (tono != 1 || paso != 1)) m.setPlaybackParams(new PlaybackParams().setPitch(tono).setSpeed(paso));
            m.start();
        } catch (Exception x) { callar(); avisar("vozmal", n); }
    }
    private void avisar(String que, long n) { if (n == ya) e.alTelefono(que + n); }
    private void callar() { MediaPlayer m = voz; voz = null; if (m != null) m.release(); }
}

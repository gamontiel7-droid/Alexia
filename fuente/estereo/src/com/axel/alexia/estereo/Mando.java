package com.axel.alexia.estereo;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ResolveInfo;
import android.media.browse.MediaBrowser;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.provider.Settings;

import java.util.List;

/** El control de verdad del Spotify de este estereo, como el de un reloj o el volante. Todo pasa aqui adentro: no usa internet. */
final class Mando {
    private final Context c;
    private final Handler h;
    private MediaBrowser puente;
    private MediaController propio;
    Mando(Context c, Handler h) { this.c = c; this.h = h; }

    static boolean permitido(Context c) {
        String s = Settings.Secure.getString(c.getContentResolver(), "enabled_notification_listeners");
        return s != null && s.contains(new ComponentName(c, Permiso.class).flattenToString());
    }
    /** Enciende el servicio de musica de Spotify por dentro, sin abrir su pantalla. */
    void despertar() {
        h.removeCallbacks(soltar);
        h.postDelayed(soltar, 10 * 60000L);
        if (puente != null) return;
        try {
            List<ResolveInfo> l = c.getPackageManager().queryIntentServices(new Intent("android.media.browse.MediaBrowserService").setPackage(Mapas.SPOTIFY), 0);
            if (l.isEmpty()) return;
            puente = new MediaBrowser(c, new ComponentName(Mapas.SPOTIFY, l.get(0).serviceInfo.name), new MediaBrowser.ConnectionCallback() {
                @Override public void onConnected() { try { propio = puente == null ? null : new MediaController(c, puente.getSessionToken()); } catch (RuntimeException e) { propio = null; } }
                @Override public void onConnectionSuspended() { propio = null; }
                @Override public void onConnectionFailed() { propio = null; }
            }, null);
            puente.connect();
        } catch (RuntimeException e) { puente = null; }
    }
    private final Runnable soltar = new Runnable() { @Override public void run() { cerrar(); } };
    void cerrar() { h.removeCallbacks(soltar); propio = null; if (puente != null) { try { puente.disconnect(); } catch (RuntimeException e) { /* ya */ } puente = null; } }

    /** null: Spotify esta cerrado o falta el permiso. */
    private MediaController control() {
        if (permitido(c)) try {
            for (MediaController x : ((MediaSessionManager) c.getSystemService(Context.MEDIA_SESSION_SERVICE)).getActiveSessions(new ComponentName(c, Permiso.class))) if (Mapas.SPOTIFY.equals(x.getPackageName())) return x;
        } catch (RuntimeException e) { /* todavia no lo activa Android */ }
        return propio;
    }
    boolean listo() { return control() != null; }
    /** -1 no se sabe, 0 en pausa, 1 sonando. */
    int suena() {
        MediaController x = control();
        PlaybackState s = null;
        try { s = x == null ? null : x.getPlaybackState(); } catch (RuntimeException e) { /* se cerro */ }
        return s == null ? -1 : s.getState() == PlaybackState.STATE_PLAYING || s.getState() == PlaybackState.STATE_BUFFERING ? 1 : 0;
    }
    /** play, pausa, siguiente, anterior, buscar o uri. Falso: no hay control. */
    boolean haz(String que, String valor) {
        MediaController x = control();
        if (x == null) return false;
        try {
            MediaController.TransportControls t = x.getTransportControls();
            if (que.equals("play")) t.play();
            else if (que.equals("pausa")) t.pause();
            else if (que.equals("siguiente")) t.skipToNext();
            else if (que.equals("anterior")) t.skipToPrevious();
            else if (que.equals("buscar")) { Bundle b = new Bundle(); b.putString(android.provider.MediaStore.EXTRA_MEDIA_FOCUS, "vnd.android.cursor.item/*"); t.playFromSearch(valor, b); }
            else if (que.equals("uri") && Build.VERSION.SDK_INT >= 23) t.playFromUri(Uri.parse(valor), new Bundle());
            else return false;
            return true;
        } catch (RuntimeException e) { return false; }
    }
}

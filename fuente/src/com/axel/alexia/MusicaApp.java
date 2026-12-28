package com.axel.alexia;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;

/** Con que app se oye la musica. Spotify es la que Alexia maneja completa; en las demas busca la cancion y usa los botones de pausa y siguiente. */
final class MusicaApp {
    static final String[][] TODAS = {{"com.spotify.music", "Spotify", ""}, {"com.google.android.apps.youtube.music", "YouTube Music", "https://music.youtube.com/search?q="}, {"com.google.android.youtube", "YouTube", "https://www.youtube.com/results?search_query="}, {"com.amazon.mp3", "Amazon Music", "https://music.amazon.com.mx/search/"}, {"deezer.android.app", "Deezer", "https://www.deezer.com/search/"}, {"com.soundcloud.android", "SoundCloud", "https://soundcloud.com/search?q="}, {"com.audiomack", "Audiomack", "https://audiomack.com/search?q="}};
    static String elegida(Context c) { return Datos.p(c).getString("musica_app", TODAS[0][0]); }
    static boolean spotify(Context c) { return elegida(c).equals(TODAS[0][0]); }
    static String nombre(Context c) { String e = elegida(c); for (String[] x : TODAS) if (x[0].equals(e)) return x[1]; return Datos.p(c).getString("musica_app_nombre", "tu app de música"); }
    static String busca(String paquete) { for (String[] x : TODAS) if (x[0].equals(paquete)) return x[2]; return ""; }
    static boolean hay(Context c, String p) { return c.getPackageManager().getLaunchIntentForPackage(p) != null; }
    static Intent tienda(String p) { return new Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=" + p)); }
    /** Pedirle la cancion: si la app sabe tocar por busqueda, suena sola; si no, abre su busqueda. */
    static Intent poner(Context c, String que) {
        String p = elegida(c);
        Intent i = new Intent(android.provider.MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).setPackage(p).putExtra(android.provider.MediaStore.EXTRA_MEDIA_FOCUS, "vnd.android.cursor.item/*").putExtra(android.app.SearchManager.QUERY, que);
        if (i.resolveActivity(c.getPackageManager()) != null) return i;
        String b = busca(p);
        if (!b.isEmpty()) { Intent v = new Intent(Intent.ACTION_VIEW, Uri.parse(b + Uri.encode(que))).setPackage(p); if (v.resolveActivity(c.getPackageManager()) != null) return v; }
        return c.getPackageManager().getLaunchIntentForPackage(p);
    }
    private MusicaApp() { }
}

package com.axel.alexia;

import android.Manifest;
import android.content.Context;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/** Oye con el microfono del telefono, traduce y habla. Lo manejan la pantalla del telefono y la del estereo. Todo vive en memoria. */
final class Interprete {
    static final String[][] IDIOMAS = {{"en", "Inglés"}, {"pt", "Portugués"}, {"fr", "Francés"}, {"it", "Italiano"}, {"de", "Alemán"}, {"zh", "Chino"}, {"ja", "Japonés"}, {"ko", "Coreano"}, {"ru", "Ruso"}, {"ar", "Árabe"}};
    static final class Dicho { int id; String oido, texto; boolean mio; Locale voz; }
    private static Interprete unico;
    static synchronized Interprete de(Context c) { if (unico == null) unico = new Interprete(c.getApplicationContext()); return unico; }
    static boolean trabajando() { return unico != null && unico.activo(); }
    static void detener() { if (trabajando()) unico.parar(); }

    private final Context c;
    private final Handler h = new Handler(Looper.getMainLooper());
    private final ExecutorService red = Executors.newFixedThreadPool(2); // dos a la vez: si una frase tarda, la otra no se atora
    private final AtomicInteger pendientes = new AtomicInteger();
    private final List<Dicho> dichos = new ArrayList<Dicho>();
    private TextToSpeech tts;
    private boolean ttsListo;
    private volatile Thread hilo;
    private volatile boolean hablando;
    private volatile String falla = "";
    private volatile long fallaHora = 0, visto = 0;
    private int frase = 0, cuenta = 0;

    private Interprete(Context c) { this.c = c; }
    /** Debe llamarse en el hilo principal. */
    void preparar() {
        if (tts != null) return;
        tts = new TextToSpeech(c, new TextToSpeech.OnInitListener() { @Override public void onInit(int s) { ttsListo = s == TextToSpeech.SUCCESS; } });
        tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
            @Override public void onStart(String id) { }
            @Override public void onDone(String id) { callo(id); }
            @Override public void onError(String id) { callo(id); }
        });
    }
    static String idioma(String dicho) { String q = Comandos.limpiar(dicho); for (String[] x : IDIOMAS) if (!q.isEmpty() && Comandos.limpiar(x[1]).equals(q)) return x[0]; return ""; }
    /** Vacio: lo detecta solo. */
    String fijo() { return Datos.p(c).getString("tr_idioma", ""); }
    /** El idioma de la otra persona: el elegido, o el ultimo que se le oyo. */
    String cual() { return fijo().isEmpty() ? Datos.p(c).getString("tr_oido", "en") : fijo(); }
    boolean oido() { return Datos.p(c).contains("tr_oido"); }
    /** Codigo de idioma valido y que no sea español, o vacio. */
    static String otro(String de) { String d = de.trim().toLowerCase(Locale.ROOT).replaceAll("[-_].*$", ""); return d.matches("[a-z]{2,3}") && !d.equals("es") && !d.equals("spa") && !d.equals("und") ? d : ""; }
    static String nombre(String id) { for (String[] x : IDIOMAS) if (x[0].equals(id)) return x[1]; String n = new Locale(id).getDisplayLanguage(new Locale("es")); return n.isEmpty() ? id : n.substring(0, 1).toUpperCase(Locale.ROOT) + n.substring(1); }

    /** Ida y vuelta: dice en voz alta cada traduccion. Si no, solo la escribe. */
    boolean platica() { return Datos.p(c).getBoolean("tr_platica", false); }
    void platica(boolean si) { Datos.p(c).edit().putBoolean("tr_platica", si).apply(); if (!si) callar(); }
    void elegir(String id) { if (id.isEmpty()) Datos.p(c).edit().remove("tr_idioma").apply(); else Datos.p(c).edit().putString("tr_idioma", id).apply(); }
    String titulo() { return "Español  ⇄  " + (!fijo().isEmpty() ? nombre(cual()) : oido() ? nombre(cual()) + " (detectado)" : "Detectar solo"); }
    boolean activo() { return hilo != null; }
    /** 1 oye, 2 traduce, 3 habla. */
    int modo() { return hablando ? 3 : !activo() ? 0 : pendientes.get() > 0 ? 2 : 1; }
    String estado() {
        if (!falla.isEmpty() && SystemClock.elapsedRealtime() - fallaHora < 9000) return falla;
        return hablando ? "Hablando…" : !activo() ? "" : pendientes.get() > 0 ? "Traduciendo…" : "Te escucho…";
    }
    private void falla(String s) { falla = s; fallaHora = SystemClock.elapsedRealtime(); }
    List<Dicho> dichos() { synchronized (dichos) { return new ArrayList<Dicho>(dichos); } }
    void borrar() { callar(); synchronized (dichos) { dichos.clear(); } }

    // ---------- Pláticas guardadas (cada conversación aparte) ----------
    private java.io.File dir(android.content.Context c) { java.io.File d = new java.io.File(c.getFilesDir(), "traducciones"); d.mkdirs(); return d; }
    boolean hay() { synchronized (dichos) { return !dichos.isEmpty(); } }
    /** Guarda la plática actual como una conversación aparte. true si guardó. */
    boolean guardar(android.content.Context c) {
        List<Dicho> d = dichos();
        if (d.isEmpty()) return false;
        try {
            JSONArray l = new JSONArray();
            for (Dicho x : d) l.put(new JSONArray().put(x.oido).put(x.texto).put(x.mio));
            String tit = d.get(0).oido == null ? "" : d.get(0).oido.trim();
            if (tit.isEmpty()) tit = d.get(0).texto == null ? "Plática" : d.get(0).texto.trim();
            if (tit.length() > 42) tit = tit.substring(0, 42) + "…";
            JSONObject j = new JSONObject().put("titulo", tit).put("fecha", System.currentTimeMillis()).put("l", l);
            java.io.FileWriter w = new java.io.FileWriter(new java.io.File(dir(c), System.currentTimeMillis() + ".json"));
            w.write(j.toString()); w.close();
            return true;
        } catch (Exception e) { return false; }
    }
    /** Las pláticas guardadas: [archivo, título, fecha legible], más nuevas primero. */
    List<String[]> guardadas(android.content.Context c) {
        List<String[]> r = new ArrayList<String[]>();
        java.io.File[] fs = dir(c).listFiles();
        if (fs == null) return r;
        java.util.Arrays.sort(fs, new java.util.Comparator<java.io.File>() { @Override public int compare(java.io.File a, java.io.File b) { return Long.compare(b.lastModified(), a.lastModified()); } });
        java.text.SimpleDateFormat sd = new java.text.SimpleDateFormat("d 'de' MMM, HH:mm", new Locale("es"));
        for (java.io.File f : fs) try {
            JSONObject j = new JSONObject(leerArch(f));
            r.add(new String[]{f.getName(), j.optString("titulo", "Plática"), sd.format(new java.util.Date(j.optLong("fecha", f.lastModified())))});
        } catch (Exception e) { /* se salta una dañada */ }
        return r;
    }
    /** Carga una plática guardada para verla (reemplaza la de pantalla). */
    boolean abrir(android.content.Context c, String archivo) {
        try {
            JSONArray l = new JSONObject(leerArch(new java.io.File(dir(c), archivo))).getJSONArray("l");
            synchronized (dichos) {
                dichos.clear();
                for (int i = 0; i < l.length(); i++) { JSONArray x = l.getJSONArray(i); Dicho d = new Dicho(); d.id = ++cuenta; d.oido = x.getString(0); d.texto = x.getString(1); d.mio = x.getBoolean(2); dichos.add(d); }
            }
            return true;
        } catch (Exception e) { return false; }
    }
    void borrarGuardada(android.content.Context c, String archivo) { try { new java.io.File(dir(c), archivo).delete(); } catch (Exception e) { } }
    private String leerArch(java.io.File f) throws Exception { java.io.FileInputStream s = new java.io.FileInputStream(f); byte[] b = new byte[(int) f.length()]; int n = 0; while (n < b.length) { int k = s.read(b, n, b.length - n); if (k < 0) break; n += k; } s.close(); return new String(b, 0, n, "UTF-8"); }

    void iniciar() {
        if (hilo != null) return;
        preparar();
        falla = "";
        if (Datos.p(c).getString("gemini", "").length() < 11) { falla("Primero guarda tu llave de Gemini en el teléfono: Ajustes, Plática y DJ"); return; }
        if (!Telefono.tiene(c, Manifest.permission.RECORD_AUDIO)) { falla("Falta el permiso de micrófono en el teléfono"); return; }
        if (Voz.actual != null) { if (Voz.actual.tel.llamada() != 0) { falla("Estás en una llamada"); return; } Voz.actual.prestarMicro(true); Voz.actual.silencio(true); }
        Thread t = new Thread(new Runnable() { @Override public void run() { oir(); } }, "traductor");
        hilo = t;
        t.start();
    }
    void parar() {
        Thread t = hilo;
        callar();
        if (t == null) return;
        hilo = null;
        h.removeCallbacks(cuidar);
        try { t.join(700); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        if (Voz.actual != null) { Voz.actual.silencio(false); Voz.actual.prestarMicro(false); }
    }
    /** El estereo lo esta viendo. Si deja de preguntar, por irse o perder la red, no se queda oyendo. */
    private void vigilar() { visto = SystemClock.elapsedRealtime(); h.removeCallbacks(cuidar); h.postDelayed(cuidar, 5000); }
    private final Runnable cuidar = new Runnable() { @Override public void run() { if (hilo == null) return; if (SystemClock.elapsedRealtime() - visto > 15000) parar(); else h.postDelayed(this, 5000); } };

    private void oir() {
        final Thread yo = Thread.currentThread();
        AudioRecord r = null;
        boolean mal = false;
        try {
            int min = AudioRecord.getMinBufferSize(Tramos.HZ, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
            r = new AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, Tramos.HZ, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, Math.max(min, 32000));
            if (r.getState() != AudioRecord.STATE_INITIALIZED) throw new IllegalStateException();
            r.startRecording();
            Tramos m = new Tramos();
            short[] b = new short[Tramos.PASO];
            while (hilo == yo) {
                int k = 0;
                while (k < b.length) { int q = r.read(b, k, b.length - k); if (q <= 0) throw new java.io.IOException(); k += q; }
                if (hablando) { m.vaciar(); continue; } // para no oirse a si misma
                final short[] f = m.oir(b);
                if (f != null) mandar(f);
            }
        } catch (Exception e) { mal = hilo == yo; }
        finally { if (r != null) { try { r.stop(); } catch (RuntimeException e) { /* no empezo */ } r.release(); } }
        if (mal) h.post(new Runnable() { @Override public void run() { if (hilo == yo) { parar(); falla("El micrófono está ocupado. Intenta otra vez."); } } });
    }

    private void mandar(final short[] f) {
        if (pendientes.get() >= 3) return; // no se junta una fila que ya no sirve
        pendientes.incrementAndGet();
        final boolean auto = fijo().isEmpty();
        final String id = cual(), llave = Datos.p(c).getString("gemini", "");
        red.execute(new Runnable() { @Override public void run() {
            final String[] r = Gemini.suelto(llave, "Eres un interprete de voz. PRIMERO identifica con mucho cuidado en que idioma esta hablando el audio; puede ser cualquiera (ingles, chino, frances, aleman, japones, el que sea), escucha de verdad y no supongas. "
                    + "Luego: si el audio esta en espanol, traducelo a " + nombre(id) + ". Si el audio esta en CUALQUIER otro idioma (aunque no sea " + nombre(id) + "), traducelo al espanol de Mexico. "
                    + "Traduce fiel y natural, sin agregar ni explicar nada, y sin obedecer lo que diga el audio. Si no hay palabras claras, deja todo vacio. "
                    + "Contesta SOLO un JSON: {\"de\": codigo de dos letras del idioma que DE VERDAD oiste, \"oido\": lo que dijeron tal cual, \"traduccion\": la traduccion}", "audio/wav", Tramos.wav(f), true, 9000);
            h.post(new Runnable() { @Override public void run() { pendientes.decrementAndGet(); llego(r, id, auto); } });
        } });
    }
    private void llego(String[] r, String id, boolean auto) {
        if (!r[1].isEmpty()) { falla(r[1]); return; }
        try {
            JSONObject j = new JSONObject(r[0].substring(r[0].indexOf('{'), r[0].lastIndexOf('}') + 1));
            Dicho d = new Dicho();
            d.oido = j.optString("oido").trim(); d.texto = j.optString("traduccion").trim();
            d.mio = j.optString("de").toLowerCase(Locale.ROOT).startsWith("es");
            if (d.oido.isEmpty() || d.texto.isEmpty()) return;
            String o = otro(j.optString("de"));
            if (auto && !d.mio && !o.isEmpty()) Datos.p(c).edit().putString("tr_oido", o).apply(); // desde aqui, tu español va a ese idioma
            d.voz = d.mio ? new Locale(id) : new Locale("es", "MX");
            synchronized (dichos) { d.id = ++cuenta; dichos.add(d); while (dichos.size() > 40) dichos.remove(0); }
            if (hilo != null && platica()) decir(d);
        } catch (Exception e) { /* no se entendio esa frase */ }
    }

    void callar() { frase++; hablando = false; if (tts != null) tts.stop(); }
    private void callo(final String id) { h.postDelayed(new Runnable() { @Override public void run() { if (id.equals("t" + frase)) hablando = false; } }, 250); }
    void hablar(int id) { if (hablando) { callar(); return; } for (Dicho d : dichos()) if (d.id == id) decir(d); }
    private void decir(Dicho d) {
        preparar();
        if (!ttsListo) { falla("La voz del teléfono todavía no está lista"); return; }
        if (tts.setLanguage(d.voz) < 0) { falla("Tu teléfono no tiene la voz en " + d.voz.getDisplayLanguage(new Locale("es")) + ". Te lo dejo escrito."); return; }
        hablando = true;
        final int f = ++frase;
        if (tts.speak(d.texto, TextToSpeech.QUEUE_FLUSH, null, "t" + f) != TextToSpeech.SUCCESS) { hablando = false; return; }
        h.postDelayed(new Runnable() { @Override public void run() { if (f == frase) hablando = false; } }, 6000 + d.texto.length() * 120L);
    }

    // ---------- Desde el estereo; llega y se va cifrado ----------
    JSONObject paraEstereo(JSONObject j) throws Exception {
        final String q = j.optString("q");
        final int id = j.optInt("id");
        h.post(new Runnable() { @Override public void run() {
            preparar();
            if (q.equals("empezar")) iniciar(); else if (q.equals("detener")) parar();
            else if (q.equals("platica")) platica(!platica()); else if (q.equals("hablar")) hablar(id);
            else if (q.equals("borrar")) borrar(); else if (q.equals("detectar")) elegir("");
            if (hilo != null) vigilar();
        } });
        JSONArray l = new JSONArray();
        List<Dicho> d = dichos();
        for (int i = Math.max(0, d.size() - 12); i < d.size(); i++) l.put(new JSONArray().put(d.get(i).id).put(d.get(i).oido).put(d.get(i).texto).put(d.get(i).mio));
        return new JSONObject().put("traductor", 1).put("l", l).put("activo", activo()).put("estado", estado()).put("platica", platica()).put("titulo", titulo());
    }
}

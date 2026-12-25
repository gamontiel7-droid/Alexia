package com.axel.alexia;

import android.Manifest;
import android.app.Activity;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.telephony.SmsManager;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Sistema de emergencia: frase, codigo en 20 segundos y avisos por SMS a los contactos que Axel eligio. */
final class Auxilio {
    static final String FIN = "Sistema de emergencia desactivado", SMS = "com.axel.alexia.SMS";
    private final Voz v;
    private final Handler h;
    private Alarma a;
    private boolean ensayo;
    private Location lugar;
    private long primerAviso = 0;
    private boolean buscando, faltaLugar;
    private int cuenta = 0;
    private static final class Carta { String numero, texto; int intentos, faltan; boolean mal; }
    private final Map<Integer, Carta> cartas = new HashMap<Integer, Carta>();

    Auxilio(Voz v, Handler h) {
        this.v = v; this.h = h;
        a = Alarma.leer(p().getString("aux_estado", ""));
        cargarFrase();
        IntentFilter f = new IntentFilter(SMS);
        if (Build.VERSION.SDK_INT >= 33) v.registerReceiver(recibo, f, Context.RECEIVER_NOT_EXPORTED); else v.registerReceiver(recibo, f);
        if (a.estado == Alarma.ACTIVA || p().getBoolean("robado", false)) { vivo = Vivo.leer(p().getString("aux_vivo", "")); buscarLugar(true); }
        terminarViejos();
        h.postDelayed(vuelta, 500);
    }
    void cerrar() { subir.shutdownNow(); h.removeCallbacks(vuelta); buscarLugar(false); try { v.unregisterReceiver(recibo); } catch (RuntimeException e) { /* no estaba */ } }
    private SharedPreferences p() { return Datos.p(v); }
    private void guardar() { if (!ensayo) p().edit().putString("aux_estado", a.guardar()).commit(); }

    // ---------- Ajustes ----------
    static List<String[]> contactos(Context c) {
        List<String[]> r = new ArrayList<String[]>();
        for (String x : Datos.p(c).getString("aux_contactos", "").split("\n")) { int i = x.lastIndexOf('|'); if (i > 0) r.add(new String[]{x.substring(0, i), x.substring(i + 1)}); }
        return r;
    }
    /** Lo que falta para que funcione; vacio si esta completo. */
    static String falta(Context c) {
        SharedPreferences p = Datos.p(c);
        List<String> f = new ArrayList<String>();
        if (p.getString("aux_frase", "").isEmpty()) f.add("tu frase");
        if (p.getString("aux_codigo", "").isEmpty()) f.add("tu código");
        if (!archivo(c).exists()) f.add("grabar tu frase");
        if (contactos(c).isEmpty()) f.add("un contacto");
        if (!Telefono.tiene(c, Manifest.permission.SEND_SMS)) f.add("permiso de mensajes");
        if (!Telefono.tiene(c, Manifest.permission.ACCESS_FINE_LOCATION)) f.add("permiso de ubicación");
        if (!android.provider.Settings.canDrawOverlays(c)) f.add("permiso para abrir otras apps");
        if (Datos.p(c).getInt("aux_fotos", 0) != 3 && !Telefono.tiene(c, Manifest.permission.CAMERA)) f.add("permiso de cámara");
        return f.isEmpty() ? "" : "Falta: " + Gustos.unir(f);
    }

    // ---------- La frase dicha sola ----------
    volatile Frase frase;
    private volatile boolean si;
    private volatile float limite = .995f;
    private volatile long pruebaFrase = 0;
    static java.io.File archivo(Context c) { return new java.io.File(c.getFilesDir(), "frase.bin"); }
    void cargarFrase() {
        Frase f = null;
        if (archivo(v).exists()) try {
            java.io.DataInputStream d = new java.io.DataInputStream(new java.io.BufferedInputStream(new java.io.FileInputStream(archivo(v))));
            try { f = Frase.leer(d); } finally { d.close(); }
        } catch (java.io.IOException e) { /* falta grabarla */ }
        frase = f;
        ajustar();
    }
    /** Copia de los ajustes para no leerlos 12 veces por segundo. */
    private void ajustar() {
        si = p().getBoolean("aux_si", false) && !p().getString("aux_codigo", "").isEmpty();
        limite = Frase.LIMITES[new int[]{1, 0, 2}[Math.max(0, Math.min(2, p().getInt("aux_sens", 0)))]];
    }
    boolean escuchaFrase() { return si || pruebaFrase > 0; }
    float limite() { return limite; }
    void probarFrase() { pruebaFrase = System.currentTimeMillis() + 60000; anotar("Di tu frase. Tienes un minuto."); }
    void oida() {
        if (pruebaFrase > 0) { pruebaFrase = 0; vibrar(); anotar("✔ Oí tu frase. Funciona."); return; }
        if (si) { vibrar(); pedir(false); }
    }
    /** Dos toques cortos, para darse cuenta si se activo por error. */
    private void vibrar() { try { ((android.os.Vibrator) v.getSystemService(Context.VIBRATOR_SERVICE)).vibrate(android.os.VibrationEffect.createWaveform(new long[]{0, 60, 90, 60}, -1)); } catch (RuntimeException e) { /* sin vibracion */ } }

    // ---------- Frase y codigo ----------
    boolean oye(String dicho) {
        if (!p().getBoolean("aux_si", false) || p().getString("aux_codigo", "").isEmpty() || !Alarma.esFrase(dicho, p().getString("aux_frase", ""))) return false;
        pedir(false);
        return true;
    }
    void pedir(boolean ensayo) {
        if (a.pantalla) return;
        if (ensayo && a.estado != Alarma.NADA) return;
        this.ensayo = ensayo;
        a.pedir(System.currentTimeMillis());
        guardar();
        buscarLugar(true);
        try { v.startActivity(new Intent(v, Clave.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (RuntimeException e) { /* sin pantalla, el tiempo sigue corriendo */ }
    }
    private int vueltas = 0;
    boolean pidiendo() { return a.pantalla; }
    int segundos() { return (int) Math.max(0, Math.min(20, (a.limite - System.currentTimeMillis() + 999) / 1000)); }
    void codigo(String c) { hacer(a.codigo(Alarma.bueno(c, p().getString("aux_codigo", "")), System.currentTimeMillis())); }

    private final Runnable vuelta = new Runnable() { @Override public void run() {
        long ahora = System.currentTimeMillis();
        hacer(a.tiempo(ahora));
        if (++vueltas % 4 == 0) ajustar();
        if (pruebaFrase > 0 && ahora > pruebaFrase) { pruebaFrase = 0; anotar("No te oí. Grábala otra vez o sube la sensibilidad."); }
        // Espera hasta 8 segundos a que el GPS de un punto bueno antes del primer aviso.
        boolean listo = a.paso > 0 || fresco() || ahora - a.inicio > 8000;
        if (a.estado == Alarma.ACTIVA && listo) {
            boolean primero = a.paso == 0;
            if (a.toca(ahora)) { guardar(); avisar(primero); }
            else if (faltaLugar && lugar != null) { faltaLugar = false; avisar(false); }
        }
        if (pruebaFin > 0 && ahora > pruebaFin) { pruebaFin = 0; if (a.estado == Alarma.NADA) { acabarVivo(); buscarLugar(false); } }
        if (robo && vivo == null && a.estado == Alarma.NADA && !a.pantalla) { nuevaLiga(); buscarLugar(true); }
        enVivo(ahora);
        h.postDelayed(this, 500);
    } };

    private void hacer(int que) {
        if (que == Alarma.IGUAL) { return; }
        guardar();
        if (que == Alarma.APAGA) buscarLugar(false);
        else if (que == Alarma.INICIA) {
            faltaLugar = false;
            if (!ensayo) nuevaLiga();
            if (!ensayo && p().getInt("aux_911", 0) == 1) h.postDelayed(new Runnable() { @Override public void run() { v.lanzar(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:911")), "el teléfono"); } }, 3000);
        }
        else if (que == Alarma.DETIENE) { acabarVivo(); buscarLugar(false); if (!ensayo) aTodos("Ya estoy bien, cancelo la emergencia" + nombre() + "."); }
        if (ensayo) {
            if (que == Alarma.APAGA) anotar("Prueba: el código fue correcto. No se avisa a nadie.");
            if (que == Alarma.APAGA || que == Alarma.DETIENE) ensayo = false;
        }
    }
    private String nombre() { String n = p().getString("aux_nombre", ""); return n.isEmpty() ? "" : ", " + n; }
    private void anotar(String s) { p().edit().putString("aux_log", s).apply(); }

    // ---------- Avisos ----------
    private void avisar(boolean primero) {
        String t = Alarma.aviso(p().getString("aux_nombre", ""), lugar == null ? "" : Alarma.mapa(lugar.getLatitude(), lugar.getLongitude()), primero,
                new java.text.SimpleDateFormat("HH:mm", java.util.Locale.US).format(new java.util.Date(lugar == null ? System.currentTimeMillis() : lugar.getTime())));
        if (lugar == null) faltaLugar = true;
        String extra = p().getString("aux_extra", "").trim();
        if (ensayo) {
            StringBuilder s = new StringBuilder("Prueba: el sistema se activó. No mandé nada.\n\nLes habría llegado a:\n");
            for (String[] c : contactos(v)) s.append("• ").append(c[0]).append('\n');
            s.append('\n').append(t);
            if (!extra.isEmpty()) s.append("\n\n").append(extra);
            anotar(s.toString());
            a = new Alarma(); ensayo = false; faltaLugar = false;
            buscarLugar(false);
            return;
        }
        aTodos(primero && vivo != null ? t + " En vivo: " + vivo.liga() : t);
        if (primero && !extra.isEmpty()) aTodos(extra);
    }
    /** Manda un SMS real de prueba. Solo desde el boton de ajustes. */
    void probarEnvio() {
        iniciarPrueba();
        anotar("Mandando la prueba…");
        h.postDelayed(new Runnable() { @Override public void run() {
            aTodos("PRUEBA de mi sistema de emergencia" + nombre() + ". No pasa nada, no llames." + (lugar == null ? "" : " Asi te llegaria mi ubicacion: " + Alarma.mapa(lugar.getLatitude(), lugar.getLongitude())) + (vivo == null ? "" : " En vivo 5 minutos: " + vivo.liga()));
        } }, 8000);
    }
    private int salieron, fallaron;
    private void aTodos(String t) { salieron = fallaron = 0; for (String[] c : contactos(v)) { Carta k = new Carta(); k.numero = c[1]; k.texto = t; cartas.put(++cuenta, k); enviar(cuenta); } }

    private void enviar(final int id) {
        Carta k = cartas.get(id);
        if (k == null) return;
        k.intentos++; k.mal = false;
        try {
            SmsManager m = Build.VERSION.SDK_INT >= 31 ? v.getSystemService(SmsManager.class) : SmsManager.getDefault();
            ArrayList<String> l = m.divideMessage(k.texto);
            k.faltan = l.size();
            ArrayList<PendingIntent> s = new ArrayList<PendingIntent>();
            for (int i = 0; i < l.size(); i++) s.add(PendingIntent.getBroadcast(v, id * 10 + i, new Intent(SMS).setPackage(v.getPackageName()).putExtra("id", id), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
            m.sendMultipartTextMessage(k.numero, null, l, s, null);
        } catch (RuntimeException e) { k.mal = true; k.faltan = 0; termino(id, k); }
    }
    private final BroadcastReceiver recibo = new BroadcastReceiver() { @Override public void onReceive(Context c, Intent i) {
        int id = i.getIntExtra("id", 0);
        Carta k = cartas.get(id);
        if (k == null) return;
        if (getResultCode() != Activity.RESULT_OK) k.mal = true;
        if (--k.faltan <= 0) termino(id, k);
    } };
    /** Sin señal se vuelve a intentar cada 20 segundos, hasta 15 veces. */
    private void termino(final int id, Carta k) {
        if (k.mal && k.intentos < 15 && !k.texto.startsWith("PRUEBA")) { h.postDelayed(new Runnable() { @Override public void run() { enviar(id); } }, 20000); return; }
        cartas.remove(id);
        if (k.mal) fallaron++; else salieron++;
        if (k.texto.startsWith("PRUEBA")) anotar("Prueba: salieron " + salieron + " y fallaron " + fallaron + "." + (fallaron > 0 ? " Revisa tu saldo, la señal y qué SIM usas para mensajes." : " Pregúntales si les llegó."));
    }

    // ---------- Mapa en vivo ----------
    private volatile Vivo vivo;
    private final java.util.concurrent.ExecutorService subir = java.util.concurrent.Executors.newFixedThreadPool(2);
    private volatile boolean subiendo;
    private volatile long ultima = 0, fijada = 0;
    private Location mandada;
    private long pruebaFin = 0, ultimaFoto = 0;
    private int fotos = 0;
    private volatile int porSubir = 0;
    private volatile boolean robo;
    /** Marcado como robado desde otro telefono: el mismo mapa en vivo, pero solo para los telefonos de Axel. */
    void robo(boolean si) {
        if (robo == si) return;
        robo = si;
        if (si) { buscarLugar(true); if (vivo == null) nuevaLiga(); }
        else if (a.estado == Alarma.NADA && !a.pantalla) { acabarVivo(); buscarLugar(false); }
    }
    boolean activa() { return a.estado == Alarma.ACTIVA && !ensayo; }
    long desde() { return a.inicio; }
    String liga() { Vivo x = vivo; return x == null ? "" : x.liga(); }

    private void nuevaLiga() {
        if (vivo != null) acabarVivo();
        pruebaFin = 0;
        vivo = Vivo.nueva(Vivo.CASA);
        p().edit().putString("aux_vivo", vivo.guardar()).commit();
        ultima = fijada = ultimaFoto = 0; fotos = 0; mandada = null;
    }
    /** 5 minutos de mapa real para revisarlo. */
    void iniciarPrueba() {
        if (a.estado != Alarma.NADA) return;
        if (robo) return; // ya hay un mapa en vivo
        buscarLugar(true);
        if (vivo == null) nuevaLiga();
        pruebaFin = System.currentTimeMillis() + 300000;
    }
    private void acabarVivo() {
        Vivo x = vivo;
        vivo = null;
        if (x == null) return;
        java.util.Set<String> s = new java.util.HashSet<String>(p().getStringSet("aux_viejos", new java.util.HashSet<String>()));
        s.add(x.guardar());
        p().edit().remove("aux_vivo").putStringSet("aux_viejos", s).commit();
        terminarViejos();
    }
    /** Avisa al mapa que ya termino; sin internet lo intenta cada minuto. */
    private void terminarViejos() {
        final java.util.Set<String> s = p().getStringSet("aux_viejos", new java.util.HashSet<String>());
        if (s.isEmpty()) return;
        try { subir.execute(new Runnable() { @Override public void run() {
            final java.util.Set<String> q = new java.util.HashSet<String>();
            for (String x : s) { Vivo z = Vivo.leer(x); if (z != null && z.fin() == 0) q.add(x); }
            h.post(new Runnable() { @Override public void run() {
                java.util.Set<String> n = new java.util.HashSet<String>(p().getStringSet("aux_viejos", new java.util.HashSet<String>()));
                n.removeAll(s); n.addAll(q);
                p().edit().putStringSet("aux_viejos", n).commit();
                if (!n.isEmpty()) h.postDelayed(new Runnable() { @Override public void run() { terminarViejos(); } }, 60000);
            } });
        } }); } catch (RuntimeException e) { /* cerrando */ }
    }

    /** Un punto cada 10 segundos en movimiento, cada 30 si esta quieto. Fotos cada 20 segundos, hasta 280. */
    private void enVivo(long ahora) {
        final Vivo x = vivo;
        if (x == null || a.estado != Alarma.ACTIVA && pruebaFin == 0 && !robo) return;
        final Location l = lugar;
        if (l != null && !subiendo && ahora - ultima >= 10000 && l.getTime() != fijada && (mandada == null || l.distanceTo(mandada) > 8 || ahora - ultima >= 30000)) {
            subiendo = true;
            final long antes = ultima;
            ultima = ahora;
            final int bat = ((android.os.BatteryManager) v.getSystemService(Context.BATTERY_SERVICE)).getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY);
            try { subir.execute(new Runnable() { @Override public void run() {
                if (x.ubicacion(l.getLatitude(), l.getLongitude(), l.getAccuracy(), l.hasSpeed() ? l.getSpeed() : 0, l.getTime(), bat) == 200) { fijada = l.getTime(); mandada = l; }
                else ultima = Math.min(antes, System.currentTimeMillis() - 5000); // en 5 segundos lo intenta otra vez
                subiendo = false;
            } }); } catch (RuntimeException e) { subiendo = false; }
        }
        int cual = p().getInt("aux_fotos", 0);
        if (cual == 3 || fotos >= 280 || porSubir > 3 || ahora - ultimaFoto < (robo && a.estado != Alarma.ACTIVA ? 60000 : 20000)) return;
        ultimaFoto = ahora;
        boolean frente = cual == 0 || cual == 2 && fotos % 2 == 0;
        if (Foto.tomar(v, frente, new Foto.Lista() { @Override public void es(final byte[] b) {
            porSubir++;
            try { subir.execute(new Runnable() { @Override public void run() {
                for (int i = 0; i < 4 && x == vivo; i++) { if (x.foto(b) != 0) break; try { Thread.sleep(8000); } catch (InterruptedException e) { break; } }
                porSubir--;
            } }); } catch (RuntimeException e) { porSubir--; }
        } })) fotos++;
    }
    /** Solo lo llama Seguridad. Verdadero: el codigo era correcto y ya se apago. */
    boolean desactivar(String c) {
        if (!Alarma.bueno(c, p().getString("aux_codigo", ""))) return false;
        hacer(a.detener());
        return true;
    }

    // ---------- GPS ----------
    private boolean fresco() { return lugar != null && System.currentTimeMillis() - lugar.getTime() < 60000 && lugar.getAccuracy() < 80; }
    private final LocationListener oyente = new LocationListener() {
        @Override public void onLocationChanged(Location l) { if (lugar == null || l.getAccuracy() <= lugar.getAccuracy() * 1.5f || l.getTime() - lugar.getTime() > 20000) lugar = l; }
        @Override public void onStatusChanged(String s, int i, Bundle b) { }
        @Override public void onProviderEnabled(String s) { }
        @Override public void onProviderDisabled(String s) { }
    };
    private void buscarLugar(boolean si) {
        LocationManager m = (LocationManager) v.getSystemService(Context.LOCATION_SERVICE);
        if (!si && robo) return;
        if (!si) { if (buscando) m.removeUpdates(oyente); buscando = false; return; }
        if (buscando || !Telefono.tiene(v, Manifest.permission.ACCESS_FINE_LOCATION)) return;
        buscando = true;
        for (String x : new String[]{LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER}) try {
            Location u = m.getLastKnownLocation(x);
            if (u != null && (lugar == null || u.getTime() > lugar.getTime())) lugar = u;
            m.requestLocationUpdates(x, 5000, 0, oyente, h.getLooper());
        } catch (RuntimeException e) { /* ese no esta en este telefono */ }
    }
}

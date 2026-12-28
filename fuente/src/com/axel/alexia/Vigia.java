package com.axel.alexia;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.PowerManager;
import android.os.SystemClock;

import org.json.JSONObject;

/** Para encontrar este telefono aunque Alexia este en pausa, apagada, recien actualizada o que Android la haya cerrado:
 *  Android despierta a Vigia cada minuto, pregunta si lo estan buscando y se vuelve a dormir. No usa microfono. */
public final class Vigia extends BroadcastReceiver {
    static final long APAGADA = 60000L, VIVA = 5 * 60000L;
    private static Grupo grupo;
    private static String deCodigo = "";
    private static boolean ocupado;

    /** Verdadero si una orden de sonar todavia vale: si estuvo sin internet, no suena horas despues. */
    static boolean aTiempo(long ahora, long mandada) { return Math.abs(ahora - mandada) < 15 * 60000L; }
    /** Lo que se hace con lo que llego: "suena", "calla", "robado", "normal" o nada. */
    static String que(JSONObject o, long ahora, long ultima) {
        String a = o == null ? "" : o.optString("a");
        long t = o == null ? 0 : o.optLong("t");
        if (a.equals("suena")) return aTiempo(ahora, t) ? a : "";
        if (a.equals("calla")) return a;
        return (a.equals("robado") || a.equals("normal")) && t > ultima ? a : "";
    }

    static void poner(Context c) { poner(c, Voz.actual != null ? VIVA : APAGADA); }
    private static void poner(Context c, long en) {
        AlarmManager m = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        PendingIntent p = PendingIntent.getBroadcast(c, 61, new Intent(c, Vigia.class).setAction("vigia"), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        if (Datos.p(c).getString("gr_codigo", "").isEmpty() && !Datos.p(c).getBoolean("wifi_gratis", false)) { m.cancel(p); return; }
        long cuando = SystemClock.elapsedRealtime() + en;
        try { m.setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, cuando, p); }
        catch (RuntimeException e) { try { m.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, cuando, p); } catch (RuntimeException x) { /* sin alarmas */ } }
    }

    @Override public void onReceive(final Context c, Intent i) {
        poner(c);
        if (Voz.actual != null) { if (Voz.actual.buscar != null) Voz.actual.buscar.cuidar(); return; }
        try { Gratis.revisar(c); } catch (RuntimeException e) { /* a la otra */ } // el WiFi gratis sigue aunque Alexia esté apagada
        if (Datos.p(c).getString("gr_codigo", "").isEmpty()) return; // sin grupo, solo era el WiFi
        final PendingResult r = goAsync();
        preguntar(c.getApplicationContext(), new Runnable() { @Override public void run() { r.finish(); } });
    }

    static void preguntar(final Context c, final Runnable fin) {
        synchronized (Vigia.class) { if (ocupado) { if (fin != null) fin.run(); return; } ocupado = true; }
        final PowerManager.WakeLock w = ((PowerManager) c.getSystemService(Context.POWER_SERVICE)).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "alexia:vigia");
        w.acquire(25000);
        new Thread(new Runnable() { @Override public void run() {
            try { una(c); } catch (Exception e) { /* sin internet: a la siguiente */ }
            synchronized (Vigia.class) { ocupado = false; }
            if (fin != null) try { fin.run(); } catch (RuntimeException e) { /* ya habia terminado */ }
            if (w.isHeld()) try { w.release(); } catch (RuntimeException e) { /* ya se solto */ }
        } }, "vigia").start();
    }
    private static void una(Context c) throws Exception {
        SharedPreferences p = Datos.p(c);
        String k = p.getString("gr_codigo", "");
        if (k.isEmpty()) return;
        if (grupo == null || !deCodigo.equals(k)) { grupo = new Grupo(k, Vivo.CASA); deCodigo = k; }
        long ahora = System.currentTimeMillis();
        boolean suena = Aqui.actual != null, nuevo = suena != p.getBoolean("vg_suena", false) || !(Datos.nombre(c) + Datos.llamado(c)).equals(p.getString("vg_nombre", "")) || Math.abs(ahora - p.getLong("vg_hora", 0)) > 30 * 60000L;
        String[] r = grupo.reportar(Datos.id(c), nuevo ? Buscar.estado(c, suena, "") : null);
        if (nuevo) p.edit().putString("vg_nombre", Datos.nombre(c) + Datos.llamado(c)).putLong("vg_hora", ahora).putBoolean("vg_suena", suena).commit();
        long n = Long.parseLong(r[0]);
        if (r[1].isEmpty() || n == p.getLong("gr_n", 0)) return;
        JSONObject o = grupo.orden(r[1], Datos.id(c));
        p.edit().putLong("gr_n", n).commit();
        String q = que(o, ahora, p.getLong("gr_t", 0));
        if (q.equals("suena")) Aqui.sonar(c);
        else if (q.equals("calla")) Aqui.callar();
        else if (!q.isEmpty()) {
            String m = o.optString("m");
            p.edit().putLong("gr_t", o.optLong("t")).putBoolean("robado", q.equals("robado")).putString("gr_mensaje", m.length() > 120 ? m.substring(0, 120) : m).commit();
            if (q.equals("robado")) Aqui.perdido(c);
        }
        if (q.isEmpty()) return;
        // Que el otro telefono se entere luego luego.
        SystemClock.sleep(1500);
        suena = Aqui.actual != null;
        grupo.reportar(Datos.id(c), Buscar.estado(c, suena, ""));
        p.edit().putBoolean("vg_suena", suena).commit();
    }
}

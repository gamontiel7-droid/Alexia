package com.axel.alexia;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.net.TrafficStats;

import java.util.Calendar;
import java.util.Locale;

/** Mide los datos moviles de este telefono y avisa. Solo cuenta cuanto; no ve que apps ni que paginas. */
final class Consumo {
    static String dia(long t) { Calendar c = Calendar.getInstance(); c.setTimeInMillis(t); return String.format(Locale.US, "%04d%02d%02d", c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH)); }
    /** Lo que se gasto desde la ultima vez. Al reiniciar el telefono, el contador de Android vuelve a cero. */
    static long nuevo(long antes, long ahora) { return antes < 0 || ahora < 0 ? 0 : ahora >= antes ? ahora - antes : ahora; }
    static synchronized void medir(Context c) {
        long a = TrafficStats.getMobileRxBytes(), b = TrafficStats.getMobileTxBytes(); if (a < 0 || b < 0) return;
        SharedPreferences p = Datos.p(c); long n = nuevo(p.getLong("dat_ult", -1), a + b); String k = "dat_" + dia(System.currentTimeMillis());
        SharedPreferences.Editor e = p.edit().putLong("dat_ult", a + b); if (n > 0) e.putLong(k, p.getLong(k, 0) + n);
        if (!p.contains("dat_desde")) e.putLong("dat_desde", System.currentTimeMillis());
        e.apply();
    }
    /** Cuando empezo el periodo del plan: el ultimo dia de corte. */
    static long inicio(long ya, int corte) {
        Calendar c = Calendar.getInstance(); c.setTimeInMillis(ya); c.set(Calendar.HOUR_OF_DAY, 0); c.set(Calendar.MINUTE, 0); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0);
        int k = Math.max(1, Math.min(28, corte)); if (c.get(Calendar.DAY_OF_MONTH) < k) c.add(Calendar.MONTH, -1); c.set(Calendar.DAY_OF_MONTH, k); return c.getTimeInMillis();
    }
    static long siguiente(long inicio) { Calendar c = Calendar.getInstance(); c.setTimeInMillis(inicio); c.add(Calendar.MONTH, 1); return c.getTimeInMillis(); }
    static long suma(SharedPreferences p, long desde, long hasta) { long s = 0; Calendar c = Calendar.getInstance(); c.setTimeInMillis(desde); for (int i = 0; i < 40 && c.getTimeInMillis() <= hasta; i++) { s += p.getLong("dat_" + dia(c.getTimeInMillis()), 0); c.add(Calendar.DAY_OF_MONTH, 1); } return s; }
    static String bonito(long b) { return b < 1048576 ? Math.max(0, b / 1024) + " KB" : b < 1073741824L ? Math.round(b / 1048576.0) + " MB" : String.format(Locale.US, "%.1f GB", b / 1073741824.0); }
    static boolean movil(Context c) { try { ConnectivityManager m = (ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE); NetworkCapabilities n = m.getNetworkCapabilities(m.getActiveNetwork()); return n != null && n.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR); } catch (RuntimeException e) { return false; } }
    /** Que porcentaje toca avisar: 100, 80 o 50; 0 si todavia no o ya se aviso. */
    static int aviso(long usado, long plan, int avisado) { if (plan <= 0) return 0; int k = (int) (usado * 100 / plan), v = k >= 100 ? 100 : k >= 80 ? 80 : k >= 50 ? 50 : 0; return v > avisado ? v : 0; }
    /** A este paso, si alcanza o en cuantos dias se acaba. */
    static String ritmo(long usado, long plan, double dias, double faltan) {
        if (plan <= 0 || usado <= 0 || dias < 1) return "";
        if (usado >= plan) return "Ya se acabó tu plan de este mes.";
        double d = (plan - usado) / (usado / dias);
        return d >= faltan ? "A este paso te alcanza hasta tu corte." : "A este paso se te acaban en " + (Math.floor(d) <= 1 ? "un día" : (int) Math.floor(d) + " días") + ", y faltan " + (int) Math.ceil(faltan) + " para tu corte.";
    }
    static String resumen(Context c) {
        medir(c); SharedPreferences p = Datos.p(c); long ya = System.currentTimeMillis(), i = Math.max(inicio(ya, p.getInt("dat_corte", 1)), 0), plan = p.getInt("dat_plan", 0) * 1048576L, u = suma(p, i, ya), hoy = p.getLong("dat_" + dia(ya), 0), d = Math.max(i, p.getLong("dat_desde", ya));
        return "Hoy llevas " + bonito(hoy) + " de datos y " + bonito(u) + (plan > 0 ? " de " + bonito(plan) : "") + " en este periodo. " + ritmo(u, plan, (ya - d) / 86400000.0, (siguiente(i) - ya) / 86400000.0);
    }
    private Consumo() { }
}

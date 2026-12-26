package com.axel.alexia;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/** Guarda las alarmas y recordatorios, y le pide a Android que despierte a Alexia a la hora exacta. Todo queda en este telefono. */
final class Despertador {
    static final int ANTES = 1, YA = 2;
    static final class Aviso {
        int id, dias, antes;
        String tipo, texto, musica;
        long hora;
        boolean activo = true;
        boolean alarma() { return !tipo.equals(Cita.RECORDATORIO); }
        /** Que sigue: el aviso con anticipacion, o la hora. */
        int fase(long ya) { return antes > 0 && hora - antes * 60000L > ya ? ANTES : YA; }
        long toca(long ya) { return fase(ya) == ANTES ? hora - antes * 60000L : hora; }
        String cuando(long ya) { Calendar c = Calendar.getInstance(); c.setTimeInMillis(hora); return Cita.diaDicho(hora, ya, dias) + " a " + Cita.horaDicha(c); }
    }

    static synchronized List<Aviso> todos(Context c) {
        List<Aviso> r = new ArrayList<Aviso>();
        try {
            JSONArray l = new JSONArray(Datos.p(c).getString("citas", "[]"));
            for (int i = 0; i < l.length(); i++) {
                JSONObject j = l.getJSONObject(i);
                Aviso a = new Aviso();
                a.id = j.getInt("id"); a.tipo = j.getString("tipo"); a.texto = j.optString("texto"); a.musica = j.optString("musica"); a.hora = j.getLong("hora"); a.dias = j.optInt("dias"); a.antes = j.optInt("antes"); a.activo = j.optBoolean("activo", true);
                r.add(a);
            }
        } catch (JSONException e) { /* se empieza de nuevo */ }
        java.util.Collections.sort(r, new java.util.Comparator<Aviso>() { @Override public int compare(Aviso a, Aviso b) { return Long.compare(a.hora, b.hora); } });
        return r;
    }
    private static void guardar(Context c, List<Aviso> l) {
        JSONArray r = new JSONArray();
        try { for (Aviso a : l) r.put(new JSONObject().put("id", a.id).put("tipo", a.tipo).put("texto", a.texto).put("musica", a.musica).put("hora", a.hora).put("dias", a.dias).put("antes", a.antes).put("activo", a.activo)); } catch (JSONException e) { return; }
        Datos.p(c).edit().putString("citas", r.toString()).commit();
    }
    static Aviso buscar(Context c, int id) { for (Aviso a : todos(c)) if (a.id == id) return a; return null; }

    static Aviso poner(Context c, Cita q) {
        long ya = System.currentTimeMillis();
        Aviso a = new Aviso();
        a.tipo = q.tipo; a.texto = q.texto; a.musica = q.musica; a.hora = q.hora; a.dias = q.dias;
        // Sin decir cuanto, un recordatorio avisa 10 minutos antes, si es que falta mas que eso.
        a.antes = q.antes >= 0 ? q.antes : a.alarma() ? 0 : 10;
        if (a.dias == 0 && a.antes > 0 && a.hora - a.antes * 60000L < ya + 60000) a.antes = 0;
        return poner(c, a);
    }
    static synchronized Aviso poner(Context c, Aviso a) {
        List<Aviso> l = todos(c);
        if (a.id == 0) { a.id = Datos.p(c).getInt("cita_id", 100) + 1; Datos.p(c).edit().putInt("cita_id", a.id).commit(); }
        for (int i = l.size() - 1; i >= 0; i--) if (l.get(i).id == a.id) l.remove(i);
        l.add(a);
        guardar(c, l);
        pedir(c, a);
        return a;
    }
    static synchronized void quitar(Context c, int id) {
        List<Aviso> l = todos(c);
        for (int i = l.size() - 1; i >= 0; i--) if (l.get(i).id == id) l.remove(i);
        guardar(c, l);
        AlarmManager m = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        m.cancel(timbre(c, id, 0, 0));
    }
    private static PendingIntent timbre(Context c, int id, int fase, long hora) {
        return PendingIntent.getBroadcast(c, id, new Intent(c, Timbre.class).setAction("cita").putExtra("id", id).putExtra("fase", fase).putExtra("hora", hora), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
    static boolean exacta(Context c) { return Build.VERSION.SDK_INT < 31 || ((AlarmManager) c.getSystemService(Context.ALARM_SERVICE)).canScheduleExactAlarms(); }
    private static void pedir(Context c, Aviso a) {
        AlarmManager m = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (!a.activo) { m.cancel(timbre(c, a.id, 0, 0)); return; }
        long ya = System.currentTimeMillis(), t = a.toca(ya);
        PendingIntent p = timbre(c, a.id, a.fase(ya), a.hora);
        try {
            if (exacta(c)) m.setAlarmClock(new AlarmManager.AlarmClockInfo(t, PendingIntent.getActivity(c, 21, new Intent(c, Citas.class), PendingIntent.FLAG_IMMUTABLE)), p);
            else m.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, p);
        } catch (SecurityException e) { m.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, p); }
    }
    /** Ya sono: se deja lista la siguiente vez, o se apaga si era de una sola. */
    static synchronized void sono(Context c, Aviso a, int fase) {
        if (fase == ANTES) { pedir(c, a); return; }
        if (a.dias != 0) { Calendar k = Calendar.getInstance(); k.setTimeInMillis(a.hora); a.hora = Cita.siguiente(System.currentTimeMillis(), k.get(Calendar.HOUR_OF_DAY), k.get(Calendar.MINUTE), a.dias); poner(c, a); }
        else if (a.alarma() && !a.tipo.equals(Cita.TIEMPO)) { a.activo = false; poner(c, a); }
        else quitar(c, a.id);
    }
    /** Al prender el telefono, actualizar la app o cambiar la hora, Android olvida las alarmas. */
    static void reponer(Context c) {
        long ya = System.currentTimeMillis();
        for (Aviso a : todos(c)) {
            if (!a.activo) continue;
            if (a.hora < ya - 60000) { if (a.dias != 0) sono(c, a, YA); else if (a.alarma()) { a.activo = false; poner(c, a); Timbre.perdida(c, a); } else { quitar(c, a.id); Timbre.perdida(c, a); } }
            else pedir(c, a);
        }
    }
    private Despertador() { }
}

package com.axel.alexia;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Android la llama a la hora exacta de una alarma o recordatorio. */
public final class Timbre extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        if (!"cita".equals(i.getAction())) { Despertador.reponer(c); return; } // cambio la hora del telefono
        int fase = i.getIntExtra("fase", 0);
        Despertador.Aviso a = Despertador.buscar(c, i.getIntExtra("id", 0));
        if (a == null || !a.activo || a.hora != i.getLongExtra("hora", 0)) return;
        long hora = a.hora;
        Intent s = new Intent(c, Despertar.class).setAction("suena").putExtra("tipo", a.tipo).putExtra("texto", a.texto).putExtra("musica", a.musica).putExtra("hora", hora).putExtra("fase", fase);
        Despertador.sono(c, a, fase);
        try { c.startForegroundService(s); } catch (RuntimeException e) { perdida(c, a); }
    }
    static void perdida(Context c, Despertador.Aviso a) {
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        nm.createNotificationChannel(new NotificationChannel("aviso", "Avisos", NotificationManager.IMPORTANCE_HIGH));
        nm.notify(a.id, new Notification.Builder(c, "aviso").setSmallIcon(R.drawable.ic_nota).setContentTitle(a.alarma() ? "Una alarma no pudo sonar" : "Recordatorio pasado").setContentText(a.alarma() ? "El teléfono estaba apagado" : a.texto).setAutoCancel(true)
                .setContentIntent(PendingIntent.getActivity(c, 21, new Intent(c, Citas.class), PendingIntent.FLAG_IMMUTABLE)).build());
    }
}

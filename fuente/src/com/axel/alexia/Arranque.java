package com.axel.alexia;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Android no deja usar el microfono solo al prender el telefono: por eso avisa para tocar una vez. */
public final class Arranque extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        if (Intent.ACTION_BOOT_COMPLETED.equals(i.getAction()) || Intent.ACTION_MY_PACKAGE_REPLACED.equals(i.getAction())) Despertador.reponer(c);
        if (!(Intent.ACTION_BOOT_COMPLETED.equals(i.getAction()) || Intent.ACTION_MY_PACKAGE_REPLACED.equals(i.getAction())) || Voz.actual != null || Pantalla.visible || !Datos.p(c).getBoolean("encendida", false)) return;
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        nm.createNotificationChannel(new NotificationChannel("aviso", "Avisos", NotificationManager.IMPORTANCE_HIGH));
        nm.notify(2, new Notification.Builder(c, "aviso").setSmallIcon(R.drawable.ic_nota).setContentTitle("Toca para activar a Alexia")
                .setContentText("Se apagó al reiniciar o actualizar").setAutoCancel(true)
                .setContentIntent(PendingIntent.getActivity(c, 3, new Intent(c, Pantalla.class), PendingIntent.FLAG_IMMUTABLE)).build());
    }
}

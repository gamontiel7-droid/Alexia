package com.axel.alexia;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.telephony.SmsMessage;

/** Oye los SMS que llegan: si es un aviso de emergencia de otra Alexia, lo guarda y salta la pantalla grande. No guarda ni toca los demás mensajes. */
public final class Recibe911 extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        if (i == null || !"android.provider.Telephony.SMS_RECEIVED".equals(i.getAction())) return;
        try {
            Bundle b = i.getExtras(); if (b == null) return;
            Object[] pdus = (Object[]) b.get("pdus"); if (pdus == null) return;
            String fmt = b.getString("format");
            StringBuilder cuerpo = new StringBuilder(); String num = "";
            for (Object o : pdus) { SmsMessage m = android.os.Build.VERSION.SDK_INT >= 23 ? SmsMessage.createFromPdu((byte[]) o, fmt) : SmsMessage.createFromPdu((byte[]) o); if (m == null) continue; if (m.getDisplayMessageBody() != null) cuerpo.append(m.getDisplayMessageBody()); if (num.isEmpty() && m.getOriginatingAddress() != null) num = m.getOriginatingAddress(); }
            Sos.Ping p = Sos.leer(cuerpo.toString(), num, System.currentTimeMillis());
            if (!p.es) return;
            Sos.guardar(c, p);
            try { c.startActivity(new Intent(c, AlertaSos.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)); }
            catch (RuntimeException e) { aviso(c, p); } // si no puede abrir la pantalla, al menos una notificación fuerte
        } catch (RuntimeException e) { /* un SMS raro: se ignora */ }
    }
    private void aviso(Context c, Sos.Ping p) {
        android.app.NotificationManager nm = (android.app.NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        nm.createNotificationChannel(new android.app.NotificationChannel("sos", "Emergencias", android.app.NotificationManager.IMPORTANCE_HIGH));
        android.app.PendingIntent pi = android.app.PendingIntent.getActivity(c, 71, new Intent(c, AlertaSos.class), android.app.PendingIntent.FLAG_IMMUTABLE | android.app.PendingIntent.FLAG_UPDATE_CURRENT);
        nm.notify(71, new android.app.Notification.Builder(c, "sos").setSmallIcon(R.drawable.ic_nota).setContentTitle("EMERGENCIA" + (p.quien.isEmpty() ? "" : " de " + p.quien)).setContentText("Toca para ver dónde está").setOngoing(true).setFullScreenIntent(pi, true).setContentIntent(pi).build());
    }
}

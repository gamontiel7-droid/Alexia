package com.axel.alexia.mensajes;

import android.app.Notification;
import android.content.Intent;
import android.os.Bundle;
import android.os.Parcelable;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

/** Solo mira avisos de WhatsApp y se los pasa a Alexia en este mismo telefono. No tiene internet ni guarda nada. */
public final class Lector extends NotificationListenerService {
    private final java.util.LinkedList<String> vistos = new java.util.LinkedList<String>();

    @Override public void onNotificationPosted(StatusBarNotification s) {
        String app = s.getPackageName();
        if (!app.equals("com.whatsapp") && !app.equals("com.whatsapp.w4b")) return; // Uber, inDrive y lo demas ni se abren
        Notification n = s.getNotification();
        if (n == null || s.isOngoing() || (n.flags & Notification.FLAG_GROUP_SUMMARY) != 0 || Notification.CATEGORY_CALL.equals(n.category)) return;
        Bundle x = n.extras;
        Parcelable[] l = x.getParcelableArray(Notification.EXTRA_MESSAGES);
        if (l == null || l.length == 0 || !(l[l.length - 1] instanceof Bundle)) return; // no es un mensaje
        Bundle m = (Bundle) l[l.length - 1];
        CharSequence texto = m.getCharSequence("text"), quien = m.getCharSequence("sender"), titulo = x.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE);
        if (quien == null) return; // lo escribio Axel
        if (texto == null) return;
        boolean grupo = x.getBoolean("android.isGroupConversation", false) && titulo != null;
        String de = quien.toString().trim(), g = grupo ? titulo.toString().replaceAll(" \\(\\d+ .*\\)$", "").trim() : "";
        String clave = app + de + g + m.getLong("time") + texto;
        if (vistos.contains(clave)) return;
        vistos.add(clave);
        if (vistos.size() > 40) vistos.removeFirst();
        sendBroadcast(new Intent().setClassName("com.axel.alexia", "com.axel.alexia.Mensajes").putExtra("de", de).putExtra("grupo", g).putExtra("texto", texto.toString()).putExtra("app", app));
    }
}

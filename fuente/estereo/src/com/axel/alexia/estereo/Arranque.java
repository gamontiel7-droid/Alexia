package com.axel.alexia.estereo;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Al prender el estereo deja lista la conexion y, si hay permiso, muestra el menu. */
public final class Arranque extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        String a = i == null ? null : i.getAction();
        if (!Intent.ACTION_BOOT_COMPLETED.equals(a) && !Intent.ACTION_MY_PACKAGE_REPLACED.equals(a)) return;
        try { Enlazado.encender(c); } catch (RuntimeException e) { return; }
        if (Enlazado.puede(c)) try { c.startActivity(new Intent(c, Principal.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (RuntimeException e) { /* lo abre el */ }
    }
}

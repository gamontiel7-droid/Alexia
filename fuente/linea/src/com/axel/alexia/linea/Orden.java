package com.axel.alexia.linea;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.DisplayMetrics;

/** Solo la app Alexia Estereo, con la misma firma, puede mandarla. */
public final class Orden extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        Dedo d = Dedo.actual;
        DisplayMetrics m = c.getResources().getDisplayMetrics();
        int a = i.getIntExtra("x1", -1), b = i.getIntExtra("x2", -1), y = i.getIntExtra("y", -1), w = Math.max(m.widthPixels, m.heightPixels);
        // Solo por el centro de la pantalla: nunca llega a las orillas.
        if (d == null || a < w * .1f || a > w * .9f || b < w * .1f || b > w * .9f || y <= 0) return;
        d.arrastrar(a, b, y);
    }
}

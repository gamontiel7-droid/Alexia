package com.axel.alexia;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.widget.RemoteViews;

/** La barra de Alexia para la pantalla de inicio: escribir, hablar o usar la camara. */
public final class Barra extends AppWidgetProvider {
    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        for (int id : ids) {
            RemoteViews r = new RemoteViews(c.getPackageName(), R.layout.barra);
            r.setOnClickPendingIntent(R.id.texto, abrir(c, 41, "teclado"));
            r.setOnClickPendingIntent(R.id.lupa, abrir(c, 41, "teclado"));
            r.setOnClickPendingIntent(R.id.mic, abrir(c, 42, "mic"));
            r.setOnClickPendingIntent(R.id.camara, PendingIntent.getActivity(c, 43, new Intent(c, Camara.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE));
            r.setOnClickPendingIntent(R.id.circulo, PendingIntent.getActivity(c, 44, new Intent(c, Pantalla.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE));
            // Chica: solo buscar, voz y foto. Si la estiran a lo ancho, aparecen el circulo y el espacio para escribir.
            int v = m.getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0) >= 270 ? android.view.View.VISIBLE : android.view.View.GONE;
            r.setViewVisibility(R.id.circulo, v); r.setViewVisibility(R.id.texto, v);
            m.updateAppWidget(id, r);
        }
    }
    @Override public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, android.os.Bundle o) { onUpdate(c, m, new int[]{id}); }
    private static PendingIntent abrir(Context c, int n, String k) { return PendingIntent.getActivity(c, n, new Intent(c, Buscador.class).setData(Uri.parse("alexia-barra:" + k)).putExtra(k, true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE); }
}

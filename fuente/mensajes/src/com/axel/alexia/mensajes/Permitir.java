package com.axel.alexia.mensajes;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

public final class Permitir extends Activity {
    private TextView estado;
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        int m = Math.round(22 * getResources().getDisplayMetrics().density);
        l.setPadding(m, m * 2, m, m);
        ScrollView s = new ScrollView(this);
        s.addView(l);
        setContentView(s);
        texto(l, "Alexia Mensajes", 28);
        estado = texto(l, "", 20);
        texto(l, "Pasa tus WhatsApp a Alexia para que te los lea, y le avisa cuando te llega un depósito de Mercado Pago. Android da acceso a todos los avisos, pero esta app solo usa esos dos. No tiene internet y no guarda nada.", 17);
        boton(l, "1. Dar permiso", new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
        texto(l, "Busca Alexia Mensajes en la lista y actívala. Si Android dice “Ajuste restringido”, solo continúa si tú bajaste esta app: abre el paso 2, toca los tres puntos de arriba, “Permitir ajustes restringidos”, y regresa al paso 1.", 17);
        boton(l, "2. Datos de esta app", new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName())));
    }
    @Override protected void onResume() {
        super.onResume();
        String x = Settings.Secure.getString(getContentResolver(), "enabled_notification_listeners");
        estado.setText(x != null && x.contains(getPackageName() + "/") ? "✔ Lista. Ya puedes cerrar esta pantalla." : "Falta dar el permiso.");
    }
    private TextView texto(LinearLayout l, String s, int t) { TextView v = new TextView(this); v.setText(s); v.setTextSize(t); v.setTextColor(0xFFEEF4FF); v.setPadding(0, 16, 0, 16); l.addView(v); return v; }
    private void boton(LinearLayout l, String s, final Intent i) { Button b = new Button(this); b.setText(s); b.setAllCaps(false); b.setTextSize(20); b.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { try { startActivity(i); } catch (RuntimeException e) { estado.setText("Tu teléfono no abrió esa pantalla"); } } }); l.addView(b); }
}

package com.axel.alexia;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;

/** Se entra con huella o el bloqueo del telefono. Aqui se configura la emergencia y es el unico lugar donde se apaga. */
public final class Seguridad extends Piezas {
    private final Handler h = new Handler(Looper.getMainLooper());
    private TextView auxFalta, auxContactos, auxLog;
    private boolean dentro, quedate;
    private int vista = -1;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
        getWindow().getDecorView().setBackgroundColor(FONDO);
        entrar();
    }
    private interface Bien { void es(String c); }
    private final class Desactiva implements Bien { @Override public void es(String c) { if (Voz.actual != null && Voz.actual.aux.desactivar(c)) aviso("Emergencia desactivada. Se avisó a tus contactos."); } }
    private void entrar() {
        android.app.KeyguardManager k = (android.app.KeyguardManager) getSystemService(KEYGUARD_SERVICE);
        Intent i = k != null && k.isDeviceSecure() ? k.createConfirmDeviceCredentialIntent("Seguridad de Alexia", "Confirma que eres tú") : null;
        if (i != null) { quedate = true; try { startActivityForResult(i, 31); return; } catch (RuntimeException e) { quedate = false; } }
        if (Datos.p(this).getString("aux_codigo", "").isEmpty()) { dentro = true; return; }
        pedirCodigo("Escribe tu código", new Bien() { @Override public void es(String c) { dentro = true; } }, true);
    }
    private void pedirCodigo(String t, final Bien bien, final boolean salir) {
        final EditText e = campo("Código");
        e.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        final AlertDialog d = new AlertDialog.Builder(this).setTitle(t).setView(e).setCancelable(false).setPositiveButton("Aceptar", null)
                .setNegativeButton("Cancelar", new android.content.DialogInterface.OnClickListener() { @Override public void onClick(android.content.DialogInterface x, int w) { if (salir) finish(); } }).create();
        d.show();
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener() { int mal = 0; @Override public void onClick(View v) {
            if (Alarma.bueno(e.getText().toString(), Datos.p(Seguridad.this).getString("aux_codigo", ""))) { d.dismiss(); bien.es(e.getText().toString()); return; }
            e.setText("");
            aviso("Código incorrecto");
            if (++mal >= 5) { d.dismiss(); finish(); }
        } });
    }
    @Override protected void onActivityResult(int c, int r, Intent d) {
        super.onActivityResult(c, r, d);
        if (c == 31) { if (r == RESULT_OK) dentro = true; else finish(); }
        else if (c == 21 && r == RESULT_OK && d != null && d.getData() != null) agregarContacto(d);
    }
    @Override public void onRequestPermissionsResult(int c, String[] p, int[] r) {
        super.onRequestPermissionsResult(c, p, r);
        if (c != 12) return;
        if (Voz.actual != null) try { Voz.encender(this); } catch (RuntimeException e) { /* se toma al volver a encender */ } // para que el servicio pueda usar GPS y camara
        if (!tiene(Manifest.permission.SEND_SMS)) aviso("Falta SMS. Si sale bloqueado: Datos de la app, tres puntos, Permitir ajustes restringidos.");
    }
    @Override protected void onResume() { super.onResume(); quedate = false; h.post(refresco); }
    @Override protected void onPause() { super.onPause(); h.removeCallbacks(refresco); }
    /** Al salir se vuelve a cerrar con llave. */
    @Override protected void onStop() { super.onStop(); if (!quedate && dentro) finish(); }

    private final Runnable refresco = new Runnable() { @Override public void run() {
        if (dentro) {
            int v = Voz.actual != null && Voz.actual.aux.activa() ? 1 : 0;
            if (v != vista) { vista = v; armar(v == 1); }
            if (v == 0) pintarAuxilio();
        }
        h.postDelayed(this, 500);
    } };

    private void armar(boolean activa) {
        ScrollView sc = new ScrollView(this);
        sc.setBackgroundColor(FONDO);
        final LinearLayout l = columna();
        l.setPadding(dp(20), dp(20), dp(20), dp(32));
        sc.addView(l);
        sc.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() { @Override public WindowInsets onApplyWindowInsets(View v, WindowInsets i) { l.setPadding(dp(20), dp(20) + i.getSystemWindowInsetTop(), dp(20), dp(32) + i.getSystemWindowInsetBottom()); return i; } });
        setContentView(sc);
        TextView t = texto("Seguridad", 28, TEXTO);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        l.addView(t);
        if (!activa) { l.addView(boton("Regresar", new Runnable() { @Override public void run() { finish(); } }), alto()); claves(l); emergencia(l); recibir(l); return; }
        LinearLayout c = tarjeta(l, "Emergencia activa");
        c.addView(texto("Desde las " + new java.text.SimpleDateFormat("HH:mm", java.util.Locale.US).format(new java.util.Date(Voz.actual.aux.desde())) + ". Tus contactos pueden seguirte en vivo.", 18, AMBAR));
        c.addView(boton("Desactivar", new Runnable() { @Override public void run() {
            pedirCodigo("Código para desactivar", new Desactiva(), false);
        } }), alto());
        c.addView(boton("Ver mi mapa", new Runnable() { @Override public void run() { if (Voz.actual != null) { quedate = true; ir(new Intent(Intent.ACTION_VIEW, Uri.parse(Voz.actual.aux.liga()))); } } }), alto());
        c.addView(boton("Regresar", new Runnable() { @Override public void run() { finish(); } }), alto());
    }

    // ---------- Contraseñas ----------
    private void claves(LinearLayout l) {
        LinearLayout c = tarjeta(l, "Contraseñas");
        c.addView(texto("PIN para el botón Llamadas del estéreo. Con el PIN correcto salen los números de tus contactos. Con otro PIN salen números inventados, y no se puede llamar. El 911 siempre funciona.", 16, SUAVE));
        final TextView e = texto("", 17, TEXTO);
        final EditText a = campo("PIN nuevo, de 4 a 8 números"), b = campo("Repite el PIN");
        final Runnable ver = new Runnable() { @Override public void run() { e.setText(Datos.p(Seguridad.this).getString("pin_llamadas", "").isEmpty() ? "Llamadas: sin PIN" : "Llamadas: con PIN ✔"); a.setText(""); b.setText(""); } };
        c.addView(e);
        for (EditText x : new EditText[]{a, b}) { x.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD); c.addView(x); }
        ver.run();
        c.addView(boton("Guardar PIN", new Runnable() { @Override public void run() {
            String p = a.getText().toString();
            if (!p.matches("\\d{4,8}")) { aviso("El PIN lleva de 4 a 8 números"); return; }
            if (!p.equals(b.getText().toString())) { aviso("Los dos PIN no son iguales"); return; }
            try { Datos.p(Seguridad.this).edit().putString("pin_llamadas", Alarma.sellar(p)).commit(); } catch (Exception x) { aviso("No pude guardar el PIN"); return; }
            ver.run();
            aviso("PIN guardado solo en este teléfono");
        } }), alto());
        c.addView(boton("Quitar PIN", new Runnable() { @Override public void run() { Datos.p(Seguridad.this).edit().remove("pin_llamadas").commit(); ver.run(); aviso("Llamadas quedó sin PIN"); } }), alto());
    }

    // ---------- Ajustes del sistema ----------
    private void emergencia(LinearLayout l) {
        LinearLayout c = tarjeta(l, "Cómo funciona");
        c.addView(texto("Di tu frase, sin decir “Alexa”. Tendrás 20 segundos para poner tu código. Si no lo pones, o pones otro, se avisa por SMS a tus contactos con una liga para seguirte en vivo, con fotos. No para hasta que entres aquí y la desactives. La pantalla siempre dice “desactivado”.", 16, SUAVE));
        c.addView(interruptor("Activado", "aux_si", false));
        auxFalta = texto("", 17, AMBAR);
        c.addView(auxFalta);
        final EditText f = campo("Tu frase, por ejemplo: pon la rola de mi abuela"), k = campo("Código, de 4 a 12 números"), k2 = campo("Repite el código"), n = campo("Tu nombre en el mensaje"), x = campo("Liga y clave de tu GPS, si quieres mandarlas");
        f.setText(Datos.p(this).getString("aux_frase", "")); n.setText(Datos.p(this).getString("aux_nombre", "")); x.setText(Datos.p(this).getString("aux_extra", ""));
        k.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD); k2.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        x.setSingleLine(false);
        for (EditText e : new EditText[]{f, n, x, k, k2}) c.addView(e);
        c.addView(boton("Guardar", new Runnable() { @Override public void run() {
            String fr = f.getText().toString().trim(), a = k.getText().toString(), b = k2.getText().toString();
            if (!Alarma.esFrase(fr, fr) || !fr.contains(" ")) { aviso("La frase debe tener dos palabras o más"); return; }
            if ((!a.isEmpty() || !b.isEmpty()) && (!a.equals(b) || !a.matches("\\d{4,12}"))) { aviso("Los códigos no son iguales o les faltan números"); return; }
            android.content.SharedPreferences.Editor e = Datos.p(Seguridad.this).edit().putString("aux_frase", fr).putString("aux_nombre", n.getText().toString().trim()).putString("aux_extra", x.getText().toString().trim());
            try { if (!a.isEmpty()) e.putString("aux_codigo", Alarma.sellar(a)); } catch (Exception z) { aviso("No pude guardar el código"); return; }
            if (!fr.equals(Datos.p(Seguridad.this).getString("aux_frase", ""))) { Auxilio.archivo(Seguridad.this).delete(); if (Voz.actual != null) Voz.actual.aux.cargarFrase(); }
            e.commit(); k.setText(""); k2.setText("");
            aviso("Guardado solo en este teléfono");
        } }), alto());
        c.addView(boton("Grabar mi frase con mi voz", new Runnable() { @Override public void run() {
            String fr = f.getText().toString().trim();
            if (!fr.equals(Datos.p(Seguridad.this).getString("aux_frase", "")) || fr.isEmpty()) { aviso("Primero escribe tu frase y toca Guardar"); return; }
            grabarFrase(fr);
        } }), alto());
        c.addView(gira("aux_sens", new String[]{"Oído para la frase: normal", "Oído para la frase: poco sensible", "Oído para la frase: muy sensible"}), alto());
        c.addView(boton("Probar si me oye", new Runnable() { @Override public void run() {
            if (Voz.actual == null) aviso("Primero enciende a Alexia"); else if (Voz.actual.aux.frase == null) aviso("Primero graba tu frase"); else { Voz.actual.aux.probarFrase(); aviso("Di tu frase"); }
        } }), alto());
        auxContactos = texto("", 17, TEXTO);
        c.addView(auxContactos);
        c.addView(boton("Agregar contacto", new Runnable() { @Override public void run() {
            if (Auxilio.contactos(Seguridad.this).size() >= 5) { aviso("Son 5 como máximo"); return; }
            try { quedate = true; startActivityForResult(new Intent(Intent.ACTION_PICK, android.provider.ContactsContract.CommonDataKinds.Phone.CONTENT_URI), 21); } catch (RuntimeException e) { aviso("Tu teléfono no abrió los contactos"); }
        } }), alto());
        c.addView(boton("Quitar contactos", new Runnable() { @Override public void run() { Datos.p(Seguridad.this).edit().remove("aux_contactos").apply(); } }), alto());
        c.addView(boton("Permitir mensajes, ubicación y cámara", new Runnable() { @Override public void run() {
            boolean ya = Datos.p(Seguridad.this).getBoolean("pidioAux", false);
            boolean falta = !tiene(Manifest.permission.SEND_SMS) || !tiene(Manifest.permission.ACCESS_FINE_LOCATION) || !tiene(Manifest.permission.CAMERA);
            if (!falta) { aviso("Ya están permitidos"); return; }
            if (ya && !shouldShowRequestPermissionRationale(Manifest.permission.SEND_SMS) && !shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_FINE_LOCATION) && !shouldShowRequestPermissionRationale(Manifest.permission.CAMERA)) { aviso("Entra a Permisos y activa SMS, Ubicación y Cámara"); quedate = true; ir(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()))); }
            else { Datos.p(Seguridad.this).edit().putBoolean("pidioAux", true).apply(); requestPermissions(new String[]{Manifest.permission.SEND_SMS, Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.CAMERA}, 12); }
        } }), alto());
        c.addView(gira("aux_fotos", new String[]{"Fotos: cámara de adelante", "Fotos: cámara de atrás", "Fotos: las dos, una y una", "Fotos: no mandar"}), alto());
        c.addView(gira("aux_911", new String[]{"911: que llamen mis contactos", "911: dejarlo puesto en la pantalla"}), alto());
        c.addView(texto("Android no deja que una app marque sola al 911. Si lo dejas puesto en la pantalla, quien esté contigo lo puede ver.", 16, SUAVE));
        c.addView(boton("Probar sin mandar nada", new Runnable() { @Override public void run() { if (Voz.actual == null) aviso("Primero enciende a Alexia"); else if (Datos.p(Seguridad.this).getString("aux_codigo", "").isEmpty()) aviso("Primero guarda tu código"); else { quedate = true; Voz.actual.aux.pedir(true); } } }), alto());
        c.addView(boton("Ver el mapa que verían", new Runnable() { @Override public void run() {
            if (Voz.actual == null) { aviso("Primero enciende a Alexia"); return; }
            Voz.actual.aux.iniciarPrueba();
            String g = Voz.actual.aux.liga();
            if (!g.isEmpty()) { quedate = true; ir(new Intent(Intent.ACTION_VIEW, Uri.parse(g))); }
        } }), alto());
        c.addView(texto("Es una prueba real de 5 minutos. Nadie la ve si no le pasas la liga.", 16, SUAVE));
        c.addView(boton("Mandar un SMS de prueba", new Runnable() { @Override public void run() {
            if (Voz.actual == null) { aviso("Primero enciende a Alexia"); return; }
            if (Auxilio.contactos(Seguridad.this).isEmpty() || !tiene(Manifest.permission.SEND_SMS)) { aviso("Falta un contacto o el permiso de mensajes"); return; }
            StringBuilder q = new StringBuilder("Les llegará un SMS que dice que es prueba, con tu ubicación. Puede costar según tu plan.\n");
            for (String[] z : Auxilio.contactos(Seguridad.this)) q.append("\n• ").append(z[0]);
            new AlertDialog.Builder(Seguridad.this).setTitle("¿Mandar prueba?").setMessage(q).setPositiveButton("Mandar", new android.content.DialogInterface.OnClickListener() { @Override public void onClick(android.content.DialogInterface d, int w) { if (Voz.actual != null) Voz.actual.aux.probarEnvio(); } }).setNegativeButton("No", null).show();
        } }), alto());
        auxLog = texto("", 16, SUAVE);
        c.addView(auxLog);
    }
    /** Recibir las emergencias de la familia por SMS (sin internet) y verlas en grande con su mapa. */
    private void recibir(LinearLayout l) {
        LinearLayout c = tarjeta(l, "Recibir emergencias de mi familia");
        c.addView(texto("Si alguien de tu familia que también tenga Alexia manda una emergencia por SMS, aquí te salta en grande con su ubicación y su recorrido, aunque no haya internet. Para eso Alexia necesita permiso de leer los mensajes que llegan: solo actúa con los de emergencia, no guarda ni lee los demás.", 16, SUAVE));
        c.addView(boton(tiene(Manifest.permission.RECEIVE_SMS) ? "Permiso concedido ✓ (tócalo para quitarlo en Ajustes)" : "Permitir recibir emergencias", new Runnable() { @Override public void run() {
            if (tiene(Manifest.permission.RECEIVE_SMS)) { aviso("Ya está activado. Para quitarlo, ve a los permisos de Alexia en Ajustes de Android."); return; }
            requestPermissions(new String[]{Manifest.permission.RECEIVE_SMS}, 24);
        } }), alto());
        c.addView(boton("Ver el último aviso recibido", new Runnable() { @Override public void run() { ir(new Intent(Seguridad.this, AlertaSos.class)); } }), alto());
    }
    /** 5 grabaciones, como el nombre. El audio no se guarda, solo lo que aprendio. */
    private void grabarFrase(final String n) {
        final TextView t = texto("Prepárate…", 24, TEXTO);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(20), dp(24), dp(20), dp(24));
        final AlertDialog d = new AlertDialog.Builder(this).setTitle("Tu frase").setView(t).setNegativeButton("Cancelar", null).setCancelable(false).create();
        d.setOnDismissListener(new android.content.DialogInterface.OnDismissListener() { @Override public void onDismiss(android.content.DialogInterface x) { grabador = null; if (Voz.actual != null) Voz.actual.grabarNombre(false); } });
        d.show();
        if (Voz.actual != null) Voz.actual.grabarNombre(true);
        Thread h1 = new Thread(new Runnable() { @Override public void run() {
            final Thread yo = Thread.currentThread();
            String mal = null;
            try {
                List<short[]> l = grabar5(n, t, yo, true);
                if (grabador != yo) return;
                decirEn(t, "Aprendiendo tu voz…\nPuede tardar un minuto.");
                Oido o = new Oido(getAssets().open("oido.bin"));
                Frase f = Frase.aprender(new Frase.Banco() { @Override public java.io.InputStream abrir() throws java.io.IOException { return getAssets().open("nombre.bin"); } }, o, l);
                if (f.prueba(o, l, Frase.LIMITES[2]) < 4) throw new IllegalStateException("No te salió parecida las 5 veces. Intenta otra vez, sin ruido.");
                if (grabador != yo) return;
                java.io.File a = Auxilio.archivo(Seguridad.this), b = new java.io.File(a.getPath() + ".nueva");
                java.io.DataOutputStream s = new java.io.DataOutputStream(new java.io.BufferedOutputStream(new java.io.FileOutputStream(b)));
                try { f.guardar(s); } finally { s.close(); }
                if (!b.renameTo(a)) throw new java.io.IOException("guardar");
            } catch (IllegalStateException e) { mal = e.getMessage(); }
            catch (Exception e) { mal = "No pude grabar. Cierra otras apps que usen el micrófono."; }
            final String r = mal;
            h.post(new Runnable() { @Override public void run() {
                if (grabador != yo) return;
                if (d.isShowing()) d.dismiss();
                aviso(r == null ? "Listo. Toca “Probar si me oye”" : r);
            } });
        } }, "frase");
        grabador = h1;
        h1.start();
    }
    private void pintarAuxilio() {
        String s = Auxilio.falta(this);
        if (s.isEmpty()) s = Datos.p(this).getBoolean("aux_si", false) ? "" : "Todo listo. Falta encender “Activado”.";
        if (!s.contentEquals(auxFalta.getText())) auxFalta.setText(s);
        StringBuilder b = new StringBuilder("Se avisa a: ");
        List<String[]> l = Auxilio.contactos(this);
        for (int i = 0; i < l.size(); i++) b.append(i > 0 ? ", " : "").append(l.get(i)[0]);
        if (l.isEmpty()) b.append("nadie todavía");
        if (!b.toString().contentEquals(auxContactos.getText())) auxContactos.setText(b);
        String g = Datos.p(this).getString("aux_log", "");
        if (!g.contentEquals(auxLog.getText())) auxLog.setText(g);
    }
    private void agregarContacto(Intent d) {
        android.database.Cursor q = null;
        try {
            q = getContentResolver().query(d.getData(), new String[]{android.provider.ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, android.provider.ContactsContract.CommonDataKinds.Phone.NUMBER}, null, null, null);
            if (q == null || !q.moveToFirst()) { aviso("No pude leer ese contacto"); return; }
            String n = String.valueOf(q.getString(0)).replaceAll("[|\\n]", " "), u = Agenda.digitos(String.valueOf(q.getString(1)));
            if (u.replaceAll("[^0-9]", "").length() < 10) { aviso("Ese número no tiene 10 dígitos"); return; }
            String a = Datos.p(this).getString("aux_contactos", "");
            if (!a.contains("|" + u)) Datos.p(this).edit().putString("aux_contactos", a.isEmpty() ? n + "|" + u : a + "\n" + n + "|" + u).apply();
        } catch (RuntimeException e) { aviso("No pude leer ese contacto"); }
        finally { if (q != null) q.close(); }
    }

}

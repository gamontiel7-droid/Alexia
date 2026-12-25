package com.axel.alexia;

import android.app.Activity;
import android.app.AlertDialog;
import android.bluetooth.BluetoothDevice;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

/** Recibe una direccion compartida (Waze, Maps o un archivo de Bluetooth) y la abre o la manda al otro telefono. */
public final class Recibir extends Activity {
    private final Handler h = new Handler(Looper.getMainLooper());
    private String destino;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        final Intent i = getIntent();
        String voz = i.getStringExtra(Intent.EXTRA_TEXT), paquete = Dalevoz.paquete(voz);
        if (paquete != null) { // un enlace de voz, no una direccion
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("alexia-axel://voz?c=" + Uri.encode(Dalevoz.CASA + "/paquete/" + paquete)), this, Pantalla.class));
            finish();
            return;
        }
        new Thread(new Runnable() { @Override public void run() {
            String d = null;
            try {
                d = Destino.waze(texto(i));
                if (d != null && d.startsWith("RESOLVER:")) d = resolver(d.substring(9));
            } catch (Exception e) { /* se avisa abajo */ }
            final String z = d;
            h.post(new Runnable() { @Override public void run() {
                if (isFinishing()) return;
                if (z == null) { fin("No encontré una dirección ahí"); return; }
                destino = z;
                String a = Datos.p(Recibir.this).getString("mandar_a", "");
                if (Intent.ACTION_VIEW.equals(i.getAction())) a = "aqui";
                if (a.isEmpty()) {
                    if (Voz.hayApp()) a = "estereo";
                    else if (!(a = Enlace.central(Recibir.this)).isEmpty()) { /* al telefono que se llama Alexia Bluetooth */ }
                    else if (Enlace.NOMBRE.equals(Enlace.miNombre(Recibir.this)) && !Voz.hayEstereo()) a = "aqui";
                    else {
                        String u = Datos.p(Recibir.this).getString("mandar_ultimo", "");
                        for (BluetoothDevice t : Enlace.telefonos(Recibir.this)) if (t.getAddress().equals(u)) a = u;
                    }
                }
                if (a.isEmpty() || (a.equals("estereo") && !Voz.hayEstereo())) preguntar(); else enviar(a);
            } });
        } }).start();
    }

    /** Pregunta a donde mandar la direccion: aqui, al estereo o a otro telefono emparejado. */
    private void preguntar() {
        final List<String> clave = new ArrayList<String>(), nombre = new ArrayList<String>();
        if (Voz.hayEstereo()) { clave.add("estereo"); nombre.add("Al estéreo"); }
        for (BluetoothDevice d : Enlace.telefonos(this)) { clave.add(d.getAddress()); nombre.add("A " + Enlace.nombre(d)); }
        clave.add("aqui"); nombre.add("Abrir en este teléfono");
        if (!Enlace.permiso(this)) { clave.add("permiso"); nombre.add("Buscar mi otro teléfono"); }
        else if (Enlace.telefonos(this).isEmpty()) { clave.add("bluetooth"); nombre.add("Emparejar mi otro teléfono"); }
        new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert).setTitle("¿A dónde mando la dirección?")
            .setItems(nombre.toArray(new String[0]), new DialogInterface.OnClickListener() { @Override public void onClick(DialogInterface x, int w) {
                String c = clave.get(w);
                if (c.equals("permiso")) requestPermissions(new String[]{android.Manifest.permission.BLUETOOTH_CONNECT}, 8);
                else if (c.equals("bluetooth")) {
                    try { startActivity(new Intent(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS)); } catch (RuntimeException e) { /* sin esa pantalla */ }
                    fin("Empareja con “Alexia Bluetooth” y comparte otra vez");
                } else enviar(c);
            } }).setOnCancelListener(new DialogInterface.OnCancelListener() { @Override public void onCancel(DialogInterface x) { finish(); } }).show();
    }

    @Override public void onRequestPermissionsResult(int c, String[] p, int[] r) {
        super.onRequestPermissionsResult(c, p, r);
        if (destino == null) return;
        if (Enlace.permiso(this)) preguntar(); else fin("Sin el permiso de Bluetooth no puedo mandarla");
    }

    private void enviar(final String a) {
        if (a.equals("aqui")) {
            String z = Mapas.preferido(destino, Datos.p(this).getInt("mapa", 0) == 1);
            try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(Mapas.paraAbrir(z))).setPackage(Mapas.esGoogle(z) ? Mapas.MAPS : Voz.WAZE)); finish(); }
            catch (RuntimeException e) { fin("No pude abrir el mapa"); }
            return;
        }
        if (a.equals("estereo")) { Voz v = Voz.actual; if (v != null) v.alEstereo(Mapas.preferido(destino, v.prefiereGoogle())); fin("Enviada al estéreo"); return; }
        Toast.makeText(this, "Enviando…", Toast.LENGTH_SHORT).show();
        final Context app = getApplicationContext();
        final String d = destino;
        new Thread(new Runnable() { @Override public void run() {
            final String f = Enlace.mandar(app, a, d);
            if (f == null) Datos.p(app).edit().putString("mandar_ultimo", a).apply();
            h.post(new Runnable() { @Override public void run() { fin(f == null ? "Dirección enviada a Alexia" : f); } });
        } }).start();
    }

    private void fin(String m) { Toast.makeText(getApplicationContext(), m, Toast.LENGTH_LONG).show(); finish(); }

    private String texto(Intent i) throws Exception {
        Uri u = i.getData();
        if (u != null && "geo".equals(u.getScheme())) return u.toString();
        CharSequence t = i.getCharSequenceExtra(Intent.EXTRA_TEXT);
        if (t != null && t.length() > 0) return t.toString();
        if (u == null) u = i.getParcelableExtra(Intent.EXTRA_STREAM);
        if (u == null || !"content".equals(u.getScheme()) || (getPackageName() + "").equals(u.getAuthority())) return null;
        InputStream in = getContentResolver().openInputStream(u);
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        byte[] x = new byte[4096];
        int n;
        while ((n = in.read(x)) > 0 && b.size() < 60000) b.write(x, 0, n);
        in.close();
        return b.toString("UTF-8");
    }

    /** Sigue el enlace corto de Google Maps, sin salir de Google. */
    private static String resolver(String u) throws Exception {
        for (int k = 0; k < 5; k++) {
            URL x = new URL(u.replaceFirst("(?i)^http://", "https://"));
            if (!x.getHost().toLowerCase().matches("(.+\\.)?(goo\\.gl|google\\.com|google\\.com\\.mx)")) return null;
            HttpURLConnection c = (HttpURLConnection) x.openConnection();
            c.setInstanceFollowRedirects(false);
            c.setConnectTimeout(8000);
            c.setReadTimeout(8000);
            String l = c.getHeaderField("Location");
            c.disconnect();
            if (l == null) return null;
            u = new URL(x, l).toString();
            String d = Destino.waze(u);
            if (d != null && !d.startsWith("RESOLVER:")) return d;
        }
        return null;
    }
}

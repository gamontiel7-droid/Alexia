package com.axel.alexia;

import android.Manifest;
import android.annotation.SuppressLint;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.bluetooth.BluetoothServerSocket;
import android.bluetooth.BluetoothSocket;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Pasa direcciones entre los telefonos de Axel por Bluetooth. Solo entre telefonos ya emparejados. */
@SuppressLint("MissingPermission")
final class Enlace {
    interface Oyente { void llego(String destino, String deQuien, String nombre); void turno(Turno.Aviso a, String deQuien); }
    private static final UUID ID = UUID.fromString("6f0c1f0e-7f5b-4c0a-9d53-a1e81a2d7c11");
    private final Context c;
    private final Oyente oyente;
    private volatile boolean vivo = true;
    private volatile BluetoothServerSocket ss;

    static boolean permiso(Context c) {
        return Build.VERSION.SDK_INT < 31 || c.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED;
    }
    private static BluetoothAdapter radio(Context c) {
        BluetoothManager m = (BluetoothManager) c.getSystemService(Context.BLUETOOTH_SERVICE);
        BluetoothAdapter a = m == null ? null : m.getAdapter();
        return a != null && permiso(c) && a.isEnabled() ? a : null;
    }
    static List<BluetoothDevice> emparejados(Context c) {
        BluetoothAdapter a = radio(c);
        return a == null ? new ArrayList<BluetoothDevice>() : new ArrayList<BluetoothDevice>(a.getBondedDevices());
    }

    static final String NOMBRE = "Alexia Bluetooth";

    static boolean permisoAnuncio(Context c) {
        return permiso(c) && (Build.VERSION.SDK_INT < 31 || c.checkSelfPermission(Manifest.permission.BLUETOOTH_ADVERTISE) == PackageManager.PERMISSION_GRANTED);
    }
    static boolean encendido(Context c) { return radio(c) != null; }
    /** Nombre con el que los demas ven este telefono por Bluetooth. */
    static String miNombre(Context c) { BluetoothAdapter a = radio(c); String n = a == null ? null : a.getName(); return n == null ? "" : n; }
    static boolean ponerNombre(Context c, String n) { BluetoothAdapter a = radio(c); return a != null && a.setName(n); }

    /** El telefono que se llama Alexia Bluetooth, si hay uno solo emparejado. */
    static String central(Context c) {
        String r = "";
        for (BluetoothDevice d : telefonos(c)) if (NOMBRE.equals(d.getName())) { if (!r.isEmpty()) return ""; r = d.getAddress(); }
        return r;
    }

    /** Solo telefonos emparejados: ni el estereo ni audifonos. */
    static List<BluetoothDevice> telefonos(Context c) {
        List<BluetoothDevice> r = new ArrayList<BluetoothDevice>();
        for (BluetoothDevice d : emparejados(c)) {
            android.bluetooth.BluetoothClass k = d.getBluetoothClass();
            if (k == null || k.getMajorDeviceClass() == android.bluetooth.BluetoothClass.Device.Major.PHONE || k.getMajorDeviceClass() == android.bluetooth.BluetoothClass.Device.Major.UNCATEGORIZED) r.add(d);
        }
        return r;
    }
    static String nombre(BluetoothDevice d) { String n = d.getName(); return n == null || n.isEmpty() ? d.getAddress() : n; }

    Enlace(Context c, Oyente o) {
        this.c = c.getApplicationContext();
        oyente = o;
        Thread t = new Thread(new Runnable() { @Override public void run() { recibir(); } }, "enlace");
        t.setDaemon(true);
        t.start();
    }

    void cerrar() {
        vivo = false;
        try { if (ss != null) ss.close(); } catch (IOException e) { /* cerrado */ }
    }

    private void recibir() {
        while (vivo) {
            try {
                BluetoothAdapter a = radio(c);
                if (a == null) { Thread.sleep(5000); continue; }
                ss = a.listenUsingRfcommWithServiceRecord("Alexia", ID);
                while (vivo) {
                    final BluetoothSocket s = ss.accept();
                    Thread corte = cortar(s, 10000);
                    try {
                        if (s.getRemoteDevice().getBondState() != BluetoothDevice.BOND_BONDED) continue;
                        String t = leer(s.getInputStream());
                        if (t.equals(Tunel.CLAVE)) { // el estereo, por su segunda linea: se le pasa a la misma puerta de siempre, que revisa su llave
                            java.net.Socket k = new java.net.Socket();
                            try {
                                k.connect(new java.net.InetSocketAddress(java.net.InetAddress.getByName("127.0.0.1"), Datos.PUERTO), 2000);
                                k.setSoTimeout(6000);
                                k.getOutputStream().write(Tunel.peticion(s.getInputStream())); k.getOutputStream().flush();
                                Tunel.copiar(k.getInputStream(), s.getOutputStream());
                                Thread.sleep(150);
                            } finally { k.close(); }
                            continue;
                        }
                        Turno.Aviso v = Turno.leer(t);
                        if (v != null) { s.getOutputStream().write('S'); s.getOutputStream().flush(); oyente.turno(v, s.getRemoteDevice().getAddress()); Thread.sleep(300); continue; }
                        // Se vuelve a revisar aqui: solo se abre Waze, nunca otro enlace.
                        String d = Destino.waze(t);
                        boolean ok = d != null && d.startsWith("https://");
                        s.getOutputStream().write(ok ? 'S' : 'N');
                        s.getOutputStream().flush();
                        if (ok) oyente.llego(d, s.getRemoteDevice().getAddress(), nombre(s.getRemoteDevice()));
                        Thread.sleep(300);
                    } catch (IOException e) { /* se corto: sigue esperando */ }
                    finally { corte.interrupt(); s.close(); }
                }
            } catch (InterruptedException e) { return; }
            catch (IOException e) { pausa(); }
            catch (RuntimeException e) { pausa(); }
            finally { try { if (ss != null) ss.close(); } catch (IOException e) { /* cerrado */ } }
        }
    }

    private void pausa() { try { Thread.sleep(vivo ? 4000 : 0); } catch (InterruptedException e) { vivo = false; } }

    private static Thread cortar(final BluetoothSocket s, final long ms) {
        Thread t = new Thread(new Runnable() { @Override public void run() {
            try { Thread.sleep(ms); s.close(); } catch (InterruptedException e) { /* termino bien */ } catch (IOException e) { /* cerrado */ }
        } });
        t.setDaemon(true);
        t.start();
        return t;
    }

    private static String leer(InputStream in) throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        int k;
        while ((k = in.read()) >= 0 && k != '\n') { b.write(k); if (b.size() > 2000) throw new IOException("largo"); }
        return b.toString("UTF-8");
    }

    /** Devuelve null si llego bien, o el motivo si no. */
    static String mandar(Context c, String direccionBt, String destino) {
        BluetoothAdapter a = radio(c);
        if (a == null) return "Enciende el Bluetooth y da el permiso en Alexia";
        Exception ultimo = null;
        for (int i = 0; i < 2; i++) {
            BluetoothSocket s = null;
            Thread corte = null;
            try {
                s = a.getRemoteDevice(direccionBt).createRfcommSocketToServiceRecord(ID);
                corte = cortar(s, 15000);
                s.connect();
                s.getOutputStream().write((destino + "\n").getBytes("UTF-8"));
                s.getOutputStream().flush();
                return s.getInputStream().read() == 'S' ? null : "El otro teléfono no reconoció la dirección";
            } catch (Exception e) { ultimo = e; }
            finally {
                if (corte != null) corte.interrupt();
                if (s != null) try { s.close(); } catch (IOException e) { /* cerrado */ }
            }
        }
        return "No pude conectar. Abre Alexia en el otro teléfono y revisa que esté cerca.";
    }
}

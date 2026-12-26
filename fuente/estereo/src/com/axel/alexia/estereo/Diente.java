package com.axel.alexia.estereo;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothClass;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothSocket;

import com.axel.alexia.Tunel;

import org.json.JSONObject;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Habla con el telefono por Bluetooth cuando se cae la red WiFi entre los dos. Solo con telefonos ya emparejados. */
final class Diente {
    private static final UUID ID = UUID.fromString("6f0c1f0e-7f5b-4c0a-9d53-a1e81a2d7c11");
    static final String BT = "bt:";
    static boolean es(String direccion) { return direccion.startsWith(BT); }

    static Map<String, Red.Telefono> buscar() {
        Map<String, Red.Telefono> r = new LinkedHashMap<String, Red.Telefono>();
        try {
            BluetoothAdapter a = BluetoothAdapter.getDefaultAdapter();
            if (a == null || !a.isEnabled()) return r;
            int n = 0;
            for (BluetoothDevice d : a.getBondedDevices()) {
                BluetoothClass k = d.getBluetoothClass();
                if (k != null && k.getMajorDeviceClass() != BluetoothClass.Device.Major.PHONE && k.getMajorDeviceClass() != BluetoothClass.Device.Major.UNCATEGORIZED) continue;
                if (++n > 4) break;
                try {
                    JSONObject j = new JSONObject(pedir("GET", BT + d.getAddress(), "/hola", null).cuerpo);
                    if (j.getString("id").matches("[0-9a-f]{8,32}")) Red.poner(r, j.getString("id"), j.getString("nombre"), BT + d.getAddress());
                } catch (Exception e) { /* ese no tiene Alexia o no esta cerca */ }
            }
        } catch (RuntimeException e) { /* este estereo no deja usar su Bluetooth */ }
        return r;
    }

    static Red.Resultado pedir(String metodo, String direccion, String ruta, String llave) throws Exception {
        BluetoothAdapter a = BluetoothAdapter.getDefaultAdapter();
        if (a == null || !a.isEnabled()) throw new IOException("sin bluetooth");
        final BluetoothSocket s = a.getRemoteDevice(direccion.substring(BT.length())).createRfcommSocketToServiceRecord(ID);
        Thread corte = new Thread(new Runnable() { @Override public void run() { try { Thread.sleep(9000); s.close(); } catch (InterruptedException e) { /* termino bien */ } catch (IOException e) { /* cerrado */ } } });
        corte.setDaemon(true); corte.start();
        try {
            s.connect();
            s.getOutputStream().write(Tunel.armar(metodo, ruta, llave));
            s.getOutputStream().flush();
            Object[] o = Tunel.respuesta(s.getInputStream());
            Red.Resultado r = new Red.Resultado();
            r.codigo = (Integer) o[0];
            r.cuerpo = new String((byte[]) o[1], "UTF-8");
            return r;
        } finally { corte.interrupt(); try { s.close(); } catch (IOException e) { /* cerrado */ } }
    }
    private Diente() { }
}

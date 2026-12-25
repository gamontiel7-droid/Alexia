package com.axel.alexia;

import java.util.LinkedHashMap;
import java.util.Map;

/** Lleva la cuenta de lo mandado a Productividad: una orden a la vez y un solo aviso por orden. */
final class Entregas {
    static final long ESPERA = 60000;
    private final Map<String, Boolean> avisadas = new LinkedHashMap<String, Boolean>();
    private String pendiente = "";

    synchronized boolean ocupada() { return !pendiente.isEmpty(); }
    synchronized void mandada(String id) {
        pendiente = id;
        avisadas.put(id, false);
        while (avisadas.size() > 30) avisadas.remove(avisadas.keySet().iterator().next());
    }
    /** -1: no es nuestra; 0: ya se aviso (se contesta bien, sin hablar); 1: hay que avisar. */
    synchronized int llega(String id, String clave, String buena) {
        Boolean a = avisadas.get(id);
        if (a == null || !java.security.MessageDigest.isEqual(clave.getBytes(), buena.getBytes())) return -1;
        if (id.equals(pendiente)) pendiente = "";
        if (a) return 0;
        avisadas.put(id, true);
        return 1;
    }
    /** true si se acabo el tiempo sin respuesta y toca avisar. */
    synchronized boolean vencio(String id) {
        Boolean a = avisadas.get(id);
        if (a == null || a) return false;
        avisadas.put(id, true);
        if (id.equals(pendiente)) pendiente = "";
        return true;
    }
    static String frase(String estado) {
        return estado.equals("guardado") ? "Listo, quedó guardado" : estado.equals("repetido") ? "Eso ya estaba guardado" : "No se pudo guardar, revisa la pantalla";
    }
}

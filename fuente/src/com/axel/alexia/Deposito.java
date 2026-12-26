package com.axel.alexia;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Reconoce el aviso de dinero recibido de la app de Mercado Pago. No guarda ni dice quien lo mando. */
public final class Deposito {
    /** La cantidad, "" si no la trae, o null si no es un deposito. */
    public static String de(String titulo, String texto) {
        String t = java.text.Normalizer.normalize((titulo + " . " + texto).toLowerCase(java.util.Locale.ROOT), java.text.Normalizer.Form.NFD).replaceAll("\\p{M}+", "");
        // Avisos que hablan de dinero pero no son un deposito.
        if (t.matches("(?s).*\\b(solicit\\w*|te pide\\w*|te pidio|pidiendo|cupon\\w*|descuento\\w*|prestamo\\w*|credito aprobado|puntos|invita\\w*|promocion\\w*|sorteo|recibiras|podrias|puedes recibir|recibe|gana|ganaste|rechaz\\w*|cancel\\w*|pendiente|no se pudo|devol\\w*|enviaste|pagaste|transferiste|vence)\\b.*")) return null;
        if (!t.matches("(?s).*\\b(recibiste|te (transfirieron|transfirio|enviaron|envio|depositaron|deposito|pagaron|pago)|(transferencia|deposito|pago|dinero) recibid[oa]|ingreso (de )?dinero|cobraste|acreditamos|se acredit\\w+)\\b.*")) return null;
        Matcher m = Pattern.compile("\\$\\s*(\\d{1,3}(?:,\\d{3})+|\\d+)(?:\\.(\\d{1,2}))?").matcher(t);
        if (!m.find()) return t.matches("(?s).*\\b(dinero|transferencia|deposito|pago|cobraste)\\b.*") ? "" : null;
        String c = m.group(2) == null || m.group(2).matches("0+") ? "" : "." + m.group(2);
        return m.group(1).replace(",", "") + c;
    }
    /** Asi pidio Axel que lo diga. */
    static String frase(String monto) { return "Depósito " + (monto.isEmpty() ? "" : "de " + monto + " pesos ") + "en Mercado Pago confirmado, muchas gracias."; }
    private Deposito() { }
}

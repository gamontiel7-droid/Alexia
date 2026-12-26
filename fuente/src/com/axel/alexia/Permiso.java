package com.axel.alexia;

/** Una direccion que manda otro telefono: se pregunta las primeras 2 veces y despues se abre sola. */
final class Permiso {
    static final int VECES = 2;
    final String destino, quien, nombre;
    final long hora;
    /** De un codigo escaneado: siempre se pregunta, nunca se vuelve automatico. */
    boolean suelta;
    /** Calle y colonia, para decirlo en letras. */
    String donde = "";
    Permiso(String destino, String quien, String nombre, long hora) {
        this.destino = destino; this.quien = quien; this.hora = hora;
        String n = nombre == null ? "" : nombre.replaceAll("[^\\p{L}\\p{N} ._-]", "").trim();
        this.nombre = n.isEmpty() ? "Otro teléfono" : n.length() > 30 ? n.substring(0, 30) : n;
    }
    static boolean automatico(int permitidas) { return permitidas >= VECES; }
    /** El "no" vuelve a empezar la cuenta de ese telefono. */
    static int cuenta(int antes, boolean si) { return si ? Math.min(VECES, antes + 1) : 0; }
    /** 1 si, 0 no, -1 no contesto eso. */
    static int respuesta(String dicho) {
        String t = Comandos.limpiar(dicho);
        if (t.matches("(no|nel)( .*)?|(cancela|cancelar|cancelala|rechaza|rechazala|dejala|ignorala)( .*)?")) return 0;
        if (t.matches("(si|sip|claro|dale|ok|okay|va|bueno|adelante|permitir|permite|permitela|acepta|aceptala|aceptar|abre|abrela|abrelo|abrir)( (si|claro|por favor|abrela|abrelo|la direccion|esa|dale|permitir|permitela|adelante))*")) return 1;
        return -1;
    }
    /** El lugar en letras, para revisarlo antes de aceptar. */
    String lugar() {
        if (!donde.isEmpty()) return donde;
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("[?&](?:q|ll)=([^&#]+)").matcher(destino);
        try { return m.find() ? java.net.URLDecoder.decode(m.group(1), "UTF-8") : "un lugar guardado en Waze"; } catch (Exception e) { return "un lugar"; }
    }
}

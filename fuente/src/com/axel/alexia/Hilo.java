package com.axel.alexia;

/** De que se esta hablando: distingue una pregunta que sigue el tema de una nueva. */
final class Hilo {
    static final long DURA = 15 * 60000L;
    /** "¿Y cuanto cuesta?", "busca mas de eso", "¿cual es mejor?": no se entiende sin lo anterior. */
    static boolean depende(String dicho) {
        String t = Comandos.limpiar(dicho).replaceFirst("^(?:busca|buscar|buscame|dime|investiga|encuentra|averigua|checa) ", "");
        if (t.matches("(?:y|pero|entonces|o sea|tambien|ademas|por que|como asi|cual|cuales|cuando|cuanto|cuantos|cuantas|quien|donde|a que hora|mas|otra|otro|otros|otras)\\b.*") && t.split(" ").length <= 7 && !t.matches("(?:cual|cuales|cuanto|cuantos|cuantas|quien|cuando|donde|por que) .*\\b(?:de|del|en|a|al|los|las|el|la|un|una) [a-zñ0-9]{4,}.*")) return true;
        return t.matches(".*\\b(?:eso|esa|ese|esos|esas|esto|esta|este|estos|estas|ahi|alla|aquel|aquella|el mismo|la misma|lo mismo|los dos|las dos|el primero|la primera|el segundo|la segunda|el ultimo|la ultima|lo que (?:dijiste|me dijiste|encontraste)|lo anterior|del tema|al respecto|mas informacion|mas datos|mas detalles)\\b.*")
            && !t.matches(".*\\best[ea] (?:noche|tarde|semana|mes|año|fin|domingo|lunes|martes|miercoles|jueves|viernes|sabado|cancion|rola)\\b.*");
    }
    /** Para buscar una pregunta que sigue el tema: se le agrega de que venian hablando. */
    static String une(String antes, String dicho) {
        if (antes.isEmpty() || !depende(dicho)) return dicho;
        String a = antes.length() > 120 ? antes.substring(0, 120) : antes;
        return a + ": " + dicho;
    }
    /** "Abrelo en Google", "enseñame los resultados". */
    static boolean pideGoogle(String dicho) { return Comandos.limpiar(dicho).matches("(?:(?:abre|abreme|abrelo|abremelo|muestra|muestrame|muestramelo|enseñame|enseña|enseñamelo|ver|verlo|quiero ver|pon|ponlo|buscalo|busca)(?: (?:eso|esto|la busqueda))? (?:en google|los resultados|las paginas|las fuentes|los enlaces|las ligas))"); }
    private Hilo() { }
}

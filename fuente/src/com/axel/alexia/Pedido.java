package com.axel.alexia;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Distingue cuando Axel pide buscar en internet, investigar a fondo, ver lugares cercanos o revisar una marca. */
final class Pedido {
    static final String WEB = "web", HONDO = "hondo", LUGARES = "lugares", MARCA = "marca", LEER = "leer", LIBRO = "libro", SEGUIR_LIBRO = "seguir_libro", MIS_LIBROS = "mis_libros";
    final String tipo, que;
    private Pedido(String t, String q) { tipo = t; que = q.trim(); }
    @Override public String toString() { return tipo + "|" + que; }
    private static Matcher m(String r, String t) { Matcher m = Pattern.compile(r).matcher(t); return m.matches() ? m : null; }

    static Pedido de(String dicho) {
        String t = Comandos.limpiar(dicho).replaceAll("^(?:(?:puedes|podrias|quiero que|necesito que|me|ayudame a|ponte a|a) )+(?=(?:busc|investig|averig|check|chec|encuentr|consult|revis))", "")
                .replaceAll("^busques\\b|^buscar(?:me)?\\b", "busca").replaceAll("^investigues\\b|^investigar(?:me)?\\b", "investiga").replaceAll("^averigues\\b|^averiguar(?:me)?\\b", "averigua");
        if (t.matches("(?:abre|muestra|muestrame|ver|que|cuales)(?: son)?(?: mis| los)? (?:audio ?libros|libros)(?: tengo)?")) return new Pedido(MIS_LIBROS, "");
        if (t.matches("(?:sigue|siguele|continua|continuale|pon|ponme|reanuda|regresa a|vuelve a)(?: (?:con|a|leyendo|leyendome))?(?: el| mi)? (?:audio ?libro|libro)(?: que (?:estaba|iba) (?:oyendo|escuchando))?")) return new Pedido(SEGUIR_LIBRO, "");
        Matcher li = m("(?:busca|buscame|encuentra|encuentrame|pon|ponme|reproduce|reproduceme|dame|damelo|haz|hazme|crea|creame|arma|armame|prepara|preparame|descarga|descargame|lee|leeme|recomienda|recomiendame|quiero(?: (?:oir|escuchar))?|necesito|activa|activame|toca)(?: (?:un|una|el|unos|algun|otro|buen))* audio ?libros?(?: gratis| en español)*(?: (?:que (?:sea|este|hable|trate|ensene|enseñe)(?: hecho| enfocado)?|hecho|enfocado|llamado|que se llame|titulado))?(?: (?:sobre|acerca de|de|del|para|en|a))*(?: (.+))?", t);
        if (li != null) return new Pedido(LIBRO, li.group(1) == null ? "" : li.group(1).replaceAll(" (?:y )?(?:que )?(?:me lo |lo )?(?:reproduzcas|pongas|leas|reproduce|ponlo|leemelo)(?: .*)?$", ""));
        String INT = "(?:en|por) (?:el )?(?:internet|google|gogle|la web|la red|las redes|linea)", CERCA = "(?:mas )?(?:cerca|cercan[oa]s?|por aqui|por aca|alrededor|a la redonda|en mi zona|por mi zona)(?: (?:de )?(?:mi|aqui|donde estoy|mi ubicacion|a mi|a mi ubicacion|de aqui))*";
        if (m("(?:lee|leeme|dime|di|cuentame|platicame|a ver)(?: ya)?(?: (?:el|los|lo) (?:resultados?|resumen|que (?:encontraste|investigaste|hallaste|averiguaste)))(?: .*)?|que (?:encontraste|investigaste|averiguaste|hallaste)", t) != null) return new Pedido(LEER, "");
        if (t.matches(".*\\b(?:waze|spotify|youtube|contactos|agenda|telefono|celular|cancion|canciones|playlist)\\b.*") && !t.matches(".*" + INT + ".*|investiga .*")) return null;
        Matcher a = m("(?:busca|buscame|checa|checame|revisa|ve|investiga|dime|averigua|consulta)(?: (?:en|si|con) (?:el )?(?:impi|inpi))?(?: si)?(?: (?:esta|sigue) (?:libre|disponible|registrada|ocupada))? (?:la|una|mi|el nombre de la) marca (.+?)(?: (?:esta|sigue) (?:libre|disponible|registrada|ocupada).*| (?:en|ante) el (?:impi|inpi))?", t);
        if (a == null) a = m("(?:esta|estara) (?:libre|disponible|registrada) (?:la|el nombre de|el) (?:marca )?(.+)", t);
        if (a != null && !a.group(1).matches("(?:de|del|mas|que) .*")) return new Pedido(MARCA, a.group(1));
        a = m("(?:investiga|investigame|averigua a fondo|busca a fondo|haz una investigacion|hazme una investigacion|estudia|analizame)(?: " + INT + ")?(?: (?:a fondo|bien))?(?: (?:sobre|acerca de|de))? (.+)", t);
        if (a != null) return new Pedido(HONDO, a.group(1).replaceAll(" " + INT + "$", ""));
        String LUG = "(?:busca|buscame|encuentra|encuentrame|dime|muestra|muestrame|enseñame|recomiendame|recomienda|dame|donde hay|donde venden|donde encuentro|donde puedo (?:comer|comprar|encontrar)|donde queda|donde esta|que|cuales son|cual es|hay|quiero|necesito|se me antojan?|conoces)";
        a = m(LUG + " (.+?) (?:que (?:este|esten|quede|queden) )?" + CERCA + "(?: (.+))?", t);
        if (a != null) return new Pedido(LUGARES, (a.group(1) + (a.group(2) == null ? "" : " " + a.group(2))).replaceAll("^(?:(?:que|hay|un|una|unos|unas|el|la|los|las|algun|alguna|lugares|lugar|donde|para|comer|son) )+(?=.)", "").replaceAll(" (?:hay|que|tengo)$", ""));
        a = m("(?:cual es |donde esta |busca |buscame |encuentra )?(?:el|la|un|una) (.+?) mas (?:cercan[oa]|cerca)", t);
        if (a != null) return new Pedido(LUGARES, a.group(1));
        a = m("(?:busca|buscame|checa|checame|averigua|averiguame|consulta|consultame|revisa|ve|fijate|encuentra) " + INT + "(?: (?:sobre|acerca de|si))? (.+)", t);
        if (a == null) a = m("(?:busca|buscame|checa|checame|averigua|consulta|revisa|fijate)(?: (?:sobre|acerca de))? (.+?) " + INT, t);
        if (a == null) a = m("(?:googlea|googleame|averigua|averiguame|buscame informacion|busca informacion|busca noticias|buscame noticias)(?: (?:sobre|acerca de|de))? (.+)", t);
        if (a != null) return new Pedido(WEB, (t.contains("noticias") && !a.group(1).contains("noticias") ? "noticias de " : "") + a.group(1));
        return null;
    }
}

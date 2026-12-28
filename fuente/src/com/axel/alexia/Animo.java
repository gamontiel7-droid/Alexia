package com.axel.alexia;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Distingue "musica alegre" o "algo para concentrarme" (un animo) de un titulo o un artista. Tambien entiende las listas de Axel. */
final class Animo {
    static final String CREAR = "crear", PONER = "poner", AGREGAR = "agregar", MAS = "mas", CUALES = "cuales", BORRAR = "borrar", QUITAR = "quitar";
    String tipo = "", nombre = "", tema = "";
    private static final String COSA = "(?:musica|musiquita|canciones|cancion|rolas|rolitas|temas|algo|unas? (?:canciones|rolas)|una musica|musica de fondo|un ambiente|ambiente)";
    private static final String SIENTE = "alegres?|felices|feliz|tristes?|tristeza|triston(?:a|as)?|animad[oa]s?|animos[oa]s?|movid[oa]s?|movidit[oa]s?|prendid[oa]s?|energia|energic[oa]s?|energetic[oa]s?|enérgica|motivador(?:a|as|es)?|motivacional(?:es)?|motivante|motivacion|inspirador(?:a|as|es)?|inspiracion|relajad[oa]s?|relajantes?|relajacion|tranquil[oa]s?|tranquilit[oa]s?|calmad[oa]s?|calma|suaves?|suavecit[oa]s?|chill|lofi|lo fi|romantic[oa]s?|romance|amor|desamor|despecho|dolid[oa]s?|cortavenas|melancolic[oa]s?|nostalgic[oa]s?|nostalgia|sensual(?:es)?|sexys?|bailables?|fiesta|fiester[oa]s?|parrander[oa]s?|concentracion|concentrarme|enfoque|estudio|estudiar|trabajo|trabajar|dormir|sueño|descansar|descanso|meditar|meditacion|yoga|ejercicio|entrenar|entrenamiento|gym|gimnasio|correr|manejar|carretera|viaje|viajar|cocinar|limpiar|limpieza|comer|cenar|cena|despertar|mañaner[oa]s?|mañanas?|manana|tardes?|noches?|nocturn[oa]s?|lluvia|lluvios[oa]|domingo|fin de semana|buena vibra|vibra|positiv[oa]s?|optimistas?|fuertes?|intens[oa]s?|epic[oa]s?|agresiv[oa]s?|cool|elegantes?|instrumental(?:es)?|ambiental(?:es)?";
    private static final String UNE = "de|del|la|las|el|los|en|y|con|para|por|a|un|una|muy|mas|bien|algo|poco|tipo|como|que|me|sea|sean|este|estos|esta|hoy|ahorita|al";
    private static final Pattern PALABRA = Pattern.compile("(?:" + SIENTE + "|" + UNE + ")");

    /** El animo o momento pedido, con sus palabras; "" si pide un titulo, artista o genero. */
    static String momento(String dicho) {
        String t = Comandos.limpiar(dicho).replaceAll("^(?:(?:puedes|quiero que|me|necesito|quiero|quisiera|ahora|mejor|a ver) )*", "");
        Matcher m = Pattern.compile("(?:(?:pon|ponme|ponte|poner|pongas|toca|tocame|toques|dame|echa|echame|oir|escuchar|reproduce|busca|buscame|cambia a|cambiale a) )?(?:(?:pura|puras|un poco de|la|las|otra|otras|mas) )?" + COSA + " (?:de |mas |muy |bien |como |tipo )*(.+)").matcher(t);
        if (!m.matches()) return "";
        String r = m.group(1).trim().replaceAll(" (?:en|con|por) (?:spotify|el estereo|la bocina|el telefono)$", "");
        if (r.matches("(?:que )?(?:a mi )?(?:me|nos) (?:gustan?|guste|gusten|encantan?)(?: .*)?|mis gustos|siempre|(?:para|por) favor")) return "";
        // "para algo" o "que me algo" siempre es un proposito, menos si es un artista conocido por su nombre.
        if (r.matches("(?:para|pa|que (?:me |te |nos |sea |suba |de |levante|anime|motive|relaje|ayude|suene)) ?.+")) return r;
        boolean siente = false;
        String x = r.replaceAll("\\b(?:fin de semana|buena vibra|lo fi)\\b", "vibra");
        for (String p : x.split(" ")) { if (!PALABRA.matcher(p).matches()) return ""; if (p.matches(SIENTE)) siente = true; }
        return siente && !r.matches("amor|noche|tarde|domingo|lluvia|calma") ? r : "";
    }

    /** De una petición larga y con relleno ("música alegre para el tráfico y busca rock"), saca lo importante: el género y el ánimo.
     *  Así Alexia confirma corto y busca eso, en vez de repetir toda la frase. Vacío si no encuentra nada útil. */
    static String nucleo(String dicho) {
        String t = Comandos.limpiar(dicho), genero = Comandos.genero(t), animo = "";
        Matcher a = Pattern.compile("\\b(" + SIENTE + ")\\b").matcher(t);
        if (a.find()) animo = a.group(1);
        String r = (genero + " " + animo).trim().replaceAll("\\s+", " ");
        return r;
    }

    /** Lo mismo dicho de otra forma cae en la misma lista: "que me suba la energia" y "energetica" son "energia". */
    static String clave(String momento) {
        String t = " " + Comandos.limpiar(momento) + " ";
        String[][] g = {{"concentración", "concentr|enfoque|enfocar|estudi|trabajar|trabajo|leer"}, {"dormir", "dormir|sueño|arrullo|descans"}, {"ejercicio", "ejercicio|entren|gym|gimnasio|correr|pesas"}, {"mañana", "mañana|despert|amanecer|levantarme"}, {"energía", "energ|motiv|anim[oea]|prendid|activ|ganas|echarle|intens|epic"},
                {"romántica", "romantic|romance|amor|enamorad|sensual|sexy|pareja"}, {"despecho", "desamor|despecho|dolid|cortavenas"}, {"triste", "trist|melancol|llorar|nostalg"}, {"fiesta", "fiest|bail|parrand|peda|reunion|movid"}, {"relajada", "relaj|tranquil|calma|chill|lofi|lo fi|suave|medita|yoga"}, {"alegre", "alegr|feliz|felices|buena vibra|positiv|optimis|buen humor"}, {"noche", "noche|nocturn|cena"}, {"carretera", "manej|carretera|viaj"}};
        for (String[] a : g) if (Pattern.compile("(?:^| )(?:" + a[1] + ")").matcher(t).find()) return a[0];
        return t.trim().replaceAll("^(?:para|que|pa) ", "");
    }

    /** Lo que se le pide a la DJ. */
    static String pedir(String momento) {
        return "Pon música " + momento + ". OJO: eso es un ánimo, momento o propósito, NO un título. No elijas canciones porque su nombre lleve esa palabra. Piensa primero qué ritmo, energía, instrumentos y letra le quedan a ese momento "
                + "(por ejemplo: para concentrarse, instrumental o casi sin letra; para la energía, ritmo rápido y coros fuertes; para la mañana, optimista y que vaya subiendo; para la noche o dormir, lenta y suave). "
                + "Mézclalo con mis gustos si le quedan al momento, y si no, no los fuerces. Usa accion poner, valor con el estilo en pocas palabras, 10 canciones reales y conocidas, y en decir una frase corta de por qué le queda.";
    }

    /** null si no habla de sus listas. */
    static Animo lista(String dicho) {
        String t = Comandos.limpiar(dicho);
        String L = "(?:playlist|play list|pleilist|playlists|lista|listas)", N = "(?: (?:llamada|que se llame|con el nombre(?: de)?|de nombre|nombrada))";
        Animo a = new Animo();
        Matcher m = Pattern.compile("(?:que|cuales|cuantas|dime|muestrame|lee|leeme)(?: son)?(?: mis| las)? " + L + "(?: de (?:musica|canciones))?(?: (?:tengo|hay|tienes|de musica|has juntado))*").matcher(t);
        if (m.matches()) { a.tipo = CUALES; return a; }
        m = Pattern.compile("(?:borra|elimina|quita)(?: (?:la|mi))? " + L + "(?: (?:de(?: la)?|del))?" + N + "? (.+)").matcher(t);
        if (m.matches()) { a.tipo = BORRAR; a.nombre = m.group(1); return a; }
        m = Pattern.compile("(?:quita|borra|saca|elimina) (?:esta|esa)(?: cancion| rola)? de(?: (?:la|mi|esta|esa))? " + L + "(?: .*)?").matcher(t);
        if (m.matches()) { a.tipo = QUITAR; return a; }
        m = Pattern.compile("(?:guarda|guardame|agrega|agregame|añade|mete|pon|suma|anota) (?:esta|esa)(?: cancion| rola| musica)? (?:a|en|para)(?: (?:la|mi|una))? (?:nueva )?" + L + "(?: (?:de(?: la)?|del))?" + N + "?(?: (.+))?").matcher(t);
        if (m.matches()) { a.tipo = AGREGAR; a.nombre = m.group(1) == null ? "" : m.group(1); return a; }
        m = Pattern.compile("(?:agrega|agregale|mete|metele|añade|añadele|pon|ponle|suma|busca)(?: (?:mas|otras|nuevas))+(?: canciones| rolas| musica)?(?: (?:a|en|para|de))?(?: (?:la|mi))? " + L + "(?: (?:de(?: la)?|del))?" + N + "?(?: (.+))?").matcher(t);
        if (m.matches()) { a.tipo = MAS; a.nombre = m.group(1) == null ? "" : m.group(1); return a; }
        m = Pattern.compile("(?:hazme|haz|haga|hagas|arma|armame|crea|creame|genera|generame|prepara|preparame|junta|juntame|quiero que (?:me )?hagas|quiero|necesito)(?: (?:un|una|mi|otra|la))?(?: nueva)? " + L + "(?: (?:de|con|para))?(?: (?:musica|canciones|rolas))?(?: (.+?))?(?:" + N + " (.+))?").matcher(t);
        if (m.matches()) {
            a.tipo = CREAR;
            a.tema = m.group(1) == null ? "" : m.group(1).replaceAll("^(?:de|con) ", "");
            a.nombre = m.group(2) != null ? m.group(2) : a.tema.replaceAll("^(?:para (?:el |la |los |las )?|que me |puras? |puros? )", "");
            if (t.contains("para " + a.tema)) a.tema = "para " + a.tema;
            return a;
        }
        m = Pattern.compile("(?:pon|ponme|toca|tocame|reproduce|abre|quiero|quiero oir)(?: (?:la|mi|el|una))? " + L + "(?: (?:de(?: la)?|del|para))?" + N + "?(?: (.+))?").matcher(t);
        if (m.matches() && m.group(1) != null) { a.tipo = PONER; a.nombre = m.group(1); return a; }
        return null;
    }
}

package com.axel.alexia;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Convierte lo que dice Axel en una orden. No usa internet. */
public final class Comandos {
    public static final String PONER = "PONER", BUSCAR = "BUSCAR", SIGUIENTE = "SIGUIENTE", ANTERIOR = "ANTERIOR", PAUSA = "PAUSA",
            SEGUIR = "SEGUIR", SUBE = "SUBE", BAJA = "BAJA", VOLUMEN = "VOLUMEN", WAZE = "WAZE", MAPS = "MAPS", MENU = "MENU", ABRIR = "ABRIR",
            VIDEO = "VIDEO", DOCUMENTOS = "DOCUMENTOS", DJ_SI = "DJ_SI", DJ_NO = "DJ_NO", DJ_SPOTIFY = "DJ_SPOTIFY", REMIX = "REMIX",
            CANCELAR = "CANCELAR", QUE_SUENA = "QUE_SUENA", PARECIDAS = "PARECIDAS", HORA = "HORA", CHARLA = "CHARLA",
            GUSTA = "GUSTA", NO_GUSTA = "NO_GUSTA", MIS_GUSTOS = "MIS_GUSTOS", QUE_GUSTA = "QUE_GUSTA", OLVIDA = "OLVIDA",
            GRABA = "GRABA", FOTO = "FOTO", CAMARA = "CAMARA", MIRA = "MIRA", TRADUCE = "TRADUCE", LLAMAR = "LLAMAR", TRABAJO_SI = "TRABAJO_SI", TRABAJO_NO = "TRABAJO_NO", QUE_FALLO = "QUE_FALLO", BUSCAME = "BUSCAME", ENCONTRADO = "ENCONTRADO", BUSCA_OTRO = "BUSCA_OTRO", PLATICA = "PLATICA", EMERGENCIA = "EMERGENCIA", COLGAR = "COLGAR", CONTESTAR = "CONTESTAR", LLAMADAS = "LLAMADAS", LEER = "LEER", RESPONDER = "RESPONDER", MENSAJE = "MENSAJE";

    public static final class Orden {
        public final String tipo, valor;
        Orden(String t, String v) { tipo = t; valor = v == null ? "" : v.trim(); }
        @Override public String toString() { return tipo + (valor.isEmpty() ? "" : ":" + valor); }
    }

    public static String limpiar(String s) {
        String t = s.toLowerCase(Locale.ROOT).replace('ñ', '\u0001');
        t = Normalizer.normalize(t, Normalizer.Form.NFD).replaceAll("\\p{M}+", "").replace('\u0001', 'ñ');
        t = t.replaceAll("[^a-z0-9ñ&' ]+", " ").replaceAll("\\s+", " ").trim();
        t = t.replaceAll("^((oye|hey|ey|a ver|bueno|ok|okay) )*(alexa|alexia|alexis|alexias)( |$)", "").trim();
        t = t.replaceAll("^((oye|a ver|bueno|ok|no|sabes que|mejor|ahora|y|este) )+(?=(quita|pon|abre|toca|cambia|para|busca|llevame|siguiente|otra|reproduce))", "");
        t = t.replaceAll("\\b(por favor|porfavor|porfa|porfis)\\b", " ").replaceAll("\\s+", " ").trim();
        return t;
    }

    private static boolean es(String t, String r) { return Pattern.matches(r, t); }
    private static String saca(String t, String r) {
        Matcher m = Pattern.compile(r).matcher(t);
        if (!m.matches()) return null;
        String g = m.group(m.groupCount());
        return g == null ? "" : g;
    }

    /** Lo que sigue a "que diga", "diciendo" o "dile que", tal como se dijo. */
    static String cuerpo(String dicho) {
        Matcher m = Pattern.compile("(?iu)^.*?\\b(?:diciendo(?:le)?|que diga|y dile|dile|contesta(?:le)?|cont[eé]stale|responde(?:le)?|resp[oó]ndele)(?: que)?[,:]?\\s+(.+)$").matcher(dicho.trim());
        return m.matches() ? m.group(1).trim() : "";
    }

    /** Cierra una platica seguida. */
    static boolean despide(String dicho) { return es(limpiar(dicho), "(ok |okay |bueno |no |ya |si |va |listo |sale )*(gracias|muchas gracias|eso es todo|seria todo|es todo|adios|bye|hasta luego|nos vemos|luego platicamos|luego hablamos|ya no|ya estuvo|terminamos|fin de la platica|termina la platica|ya terminamos|pon la musica|regresa la musica|que siga la musica)( gracias| alexa| alexia| por hoy)*"); }

    /** Habla de musica con todas sus letras. */
    private static final String RITMOS = "cumbias?|cumbion|salsas?|bachatas?|merengues?|reggaeton|regueton|rock|pop|banda|norteñas?|corridos?|rancheras?|mariachi|boleros?|baladas?|electronica|rap|jazz|huapangos?|vallenatos?|villancicos?|sonideras?|quebraditas?|musiquita";
    private static final String BUSCA = "(?:busca|buscar|buscame|buscarme|busques|encuentra|encuentrame)";
    /** "Busca una cumbia", "busca el tono de Nokia", "busca y pon Querida", "busca Querida y ponla": es para que suene. */
    static boolean quiereOirlo(String t) {
        t = " " + limpiar(t) + " ";
        if (t.matches(".* " + BUSCA + "(?:me)? .* y (?:ponla|ponlo|ponmela|ponmelo|ponlas|ponme|pon|reproducela|reproducelo|reproduce|tocala|tocalo|que suene) .*") || t.matches(".* " + BUSCA + " y (?:pon|ponme|reproduce|reproduceme|toca|tocame) .*")) return true;
        if (t.matches(".* (?:receta|tacos?|picante|verde|roja|comida|cocinar|piel|voz|pelo|cabello|uñas|pintura|color|restaurantes?|clases?|bailar) .*")) return false;
        return t.matches(".* (?:una|unas|un|unos|algo de|pura|puras|puro|puros|otra|buena) (?:buenas? )?(?:" + RITMOS + ") .*") || t.matches(".* (?:tonos?|tonadas?|melodias?|pista) .*");
    }
    static boolean musical(String t) { return quiereOirlo(t) || limpiar(t).matches(".*\\b(musica|musical(?:es)?|cancion(?:es)?|rolas?|rolitas?|playlists?|disco|album|albumes|spotify|spotifai|espotifai|artista|cantante|genero|remix|dj)\\b.*"); }
    /** Pidio que suene algo: solo asi se pone musica. */
    static boolean pideMusica(String dicho) { return musical(dicho) || limpiar(dicho).matches(".*\\b(pon|pone|ponme|ponle|ponte|poner|pongas|toca|tocame|tocar|toques|reproduce|reproduceme|reproducir|escuchar|oir|echate|cambiale|cambia|otra|suena|suene)\\b.*"); }
    /** El género que nombró, si lo nombró: rock, cumbia, pop… Vacío si no. */
    public static String genero(String dicho) { Matcher m = Pattern.compile("\\b(" + RITMOS + ")\\b").matcher(limpiar(dicho)); return m.find() ? m.group(1) : ""; }

    private static Orden telefono(String t) {
        String llama = "(?:llama|llamale|llamar|marca|marcale|marcar|hablale|comunicame|quiero llamar|necesito llamar|puedes llamar|haz(?:me)? una llamada|has una llamada|telefonea)(?: por telefono)?";
        if (es(t, "(?:" + llama + "|habla|pide|abre|es una)?(?: (?:a|al|con))?(?: (?:la|las|los|el|una|un))?(?: numero de)? ?(?:emergencias?|911|9 1 1|9 11|nueve once|nueve uno uno|policia|ambulancia|bomberos)(?: urgente| ya| rapido)?")) return new Orden(EMERGENCIA, "");
        if (es(t, "(cuelga|cuelgale|colgar|cuelgalo|(cuelga|corta|termina|finaliza|rechaza) (la |esa |esta )?llamada|cuelga (el )?telefono)")) return new Orden(COLGAR, "");
        if (es(t, "(contesta|responde|acepta|toma) (la |esa |esta )?llamada|contesta (el )?telefono")) return new Orden(CONTESTAR, "");
        if (es(t, "(abre|abreme|muestra|muestrame|pon|ver|ve a)?( el| la| las| los| mi| mis)? ?(llamadas|telefono|contactos|agenda|teclado|marcador)|llama|marca")) return new Orden(LLAMADAS, "");
        if (es(t, "(lee|leeme|leelo|leela|leemelo|leelos|leemelos)( .*(mensajes?|whatsapps?|whats|wasaps?|guasaps?).*)?|(que|quien) (me )?(dice|dicen|escribio|mando|mandaron|escribieron)( .*(mensaje|whatsapp|whats).*)?|(tengo|hay|abre|muestra|muestrame)( mis| los| el)?( mensajes?)( nuevos?| sin leer| de whatsapp)*")) return new Orden(LEER, "");
        String v = saca(t, "(?:contesta|contestale|responde|respondele)(?: (?:el |ese |al |su )?(?:mensaje|whatsapp|whats))?(?: (?:que |diciendo |y dile )?(.*))?");
        if (v != null) return new Orden(RESPONDER, v);
        String msj = "(?:mensajes?|whatsapps?|whats|wasaps?|guasaps?)";
        Matcher m = Pattern.compile("(?:manda|mandale|mandar|envia|enviale|enviar|escribe|escribele|escribir|redacta|redactale|redactar|haz|hazle|quiero mandar(?:le)?)(?: (?:un|el))? " + msj + "(?: de " + msj + ")?(?: por " + msj + ")?(?: (?:a la|a el|al|a|para))?(?: (.+?))?(?: (?:diciendo|diciendole|que diga|y dile|dile)(?: que)? (.+))?").matcher(t);
        if (m.matches()) return new Orden(MENSAJE, m.group(1));
        v = saca(t, "(?:escribele|mandale|enviale) (?:a la|al|a) (.+?)(?: (?:un )?" + msj + ")");
        if (v != null) return new Orden(MENSAJE, v);
        v = saca(t, llama + "(?: (?:a la|a el|al|a|con|para))?(?: (?:numero|telefono))? (.+)");
        if (v == null) return null;
        String n = v.replaceAll("[^0-9]", "");
        return new Orden(LLAMAR, n.length() >= 3 && v.matches("[0-9 ]+") ? n : v);
    }

    public static Orden entender(String dicho) {
        String t = limpiar(dicho);
        String v;
        if (t.isEmpty()) return new Orden(CANCELAR, "");
        if (es(t, "(cancela|cancelar|cancelalo|olvidalo|nada|ya nada|callate|silencio|dejalo|no gracias)( eso| todo)?")) return new Orden(CANCELAR, "");

        if (es(t, "(ya )?(vamos|vamonos|voy|me voy|ya me voy|hay que ir|es hora de)( a)? (trabajar|chambear|manejar|dar vueltas|dar la vuelta|ruletear|darle)( .*)?|(activa|pon|entra a|entra en|prende)?( el| en)? ?modo (trabajo|manejo|auto|carro|chamba)|(ya )?(estoy|voy) (manejando|trabajando|en el carro|en el auto)")) return new Orden(TRABAJO_SI, "");
        if (es(t, "(ya )?(termine|acabe|terminamos|acabamos)( de)? (trabajar|manejar|chambear|dar vueltas|el trabajo|la chamba|mi turno)( .*)?|(quita|apaga|desactiva|sal del?|termina)( el)? modo (trabajo|manejo|auto|carro|chamba)|(ya )?no (estoy|voy) (manejando|trabajando|en el carro|en el auto)|ya (llegue|estoy en|llegamos)( a)?( mi| la)? casa")) return new Orden(TRABAJO_NO, "");
        if (es(t, "(que|cual)( es| fue| significa| paso con| quiere decir)? (ese|este|el|la|esa)? ?(error|falla)( .*)?|(que|por que) (fallo|fallaste|dio error|salio error|no (la )?(pusiste|puso|contestaste|funciono))( .*)?|que paso( ahi| con (eso|la musica|la cancion|spotify|gemini))?|que (error|falla) (es|fue|salio|dio)( .*)?")) return new Orden(QUE_FALLO, "");

        if (es(t, "(vamos a|quiero|ponte a|hay que|podemos|puedes|activa( el)?|pon( el)?)? ?(modo platica|modo conversacion|platicar|platiquemos|platica|conversar|hablar|hablemos)( un rato| tantito| un poco)?( conmigo| contigo)?( un rato| tantito)?")) return new Orden(PLATICA, "");
        if (es(t, "(en |a |y |pero |oye )*donde (estas|andas|te metiste|te quedaste|quedaste|te deje|te escondiste)( metida| metido| ahorita| tu| alexa| alexia)*")) return new Orden(BUSCAME, "");
        if (es(t, "(ya )?(te (encontre|halle|vi|tengo)|estas aqui)( ya)?( gracias)?|ya aqui estas|aqui estas")) return new Orden(ENCONTRADO, "");
        Matcher bo = Pattern.compile("(?:donde (?:esta|quedo|deje|anda)|busca(?:me)?|encuentra(?:me)?|(?:haz|has|pon a) sonar|localiza(?:me)?|suena)(?: a)? (?:mi |el |al )(?:otro )?(?:telefono|celular|cel|movil)(?: (.+))?|(?:haz|has|pon a) sonar (?:a |mi |el |al )*(.+)").matcher(t);
        if (bo.matches()) return new Orden(BUSCA_OTRO, bo.group(1) != null ? bo.group(1) : bo.group(2));
        if (es(t, "(empieza a |ponte a |puedes )?(graba|grabar|grabame|grabalo|grabe)( un| el)?( video| videito| clip)?( corto| rapido| ya| ahora| esto)?|(toma|tomame|haz|hazme) (un )?video")) return new Orden(GRABA, "");
        if (es(t, "(toma|tomame|tomale|saca|sacame|haz|hazme)( una| la| otra)? (foto|fotografia|selfie)( .*)?")) return new Orden(FOTO, "");
        if (es(t, "(abre|abreme|activa|prende|pon)( la| mi)? camara|camara")) return new Orden(CAMARA, "");
        if (es(t, "(dime )?(que|quien|cual) (es|son) (esto|estos|estas|lo que (estoy viendo|ves|tengo enfrente))( que (ves|tengo|estoy|esta) .*| de aqui| de aca| en la foto| en la imagen)?|(mira|ve|checa|analiza|identifica|reconoce) (esto|esta imagen|esta foto|la imagen|la foto)|que (ves|estas viendo|hay aqui)|busca (esto|esta imagen|esta foto)( en google)?")) return new Orden(MIRA, "");
        String tr = saca(t, "(?:(?:abre|abreme|activa|pon|ponme|prende|inicia|usa|quiero)(?: el| un| la)? ?)?(?:modo )?(?:traductor|traduccion)(?: en el estereo)?(?: (?:a|al|en|de|para))*(?: (?!el\\b)([a-z]+))?(?: en el estereo)?");
        if (tr == null) tr = saca(t, "(?:empieza a |ponte a |puedes )?(?:traduce|traduceme|traducir|traducirme)(?: esto| lo que (?:digan|diga|dice|dicen|oigas))?(?: (?:a|al|en|del) ([a-z]+))?");
        if (tr != null) return new Orden(TRADUCE, tr);
        Orden tel = telefono(t);
        if (tel != null) return tel;

        if (es(t, "(olvida|borra) (todos )?mis gustos")) return new Orden(OLVIDA, "");
        if (es(t, "(que (musica )?me gusta|cuales son mis gustos|que sabes de mis gustos|dime mis gustos)")) return new Orden(QUE_GUSTA, "");
        if (es(t, "sorprendeme|(pon|ponme|toca)( algo| musica| canciones| lo| rolas)?( de| con)? ?(que me gustan?|que me guste|que me gusten|mis gustos|mi musica|mis favoritas|mis canciones favoritas|a mi gusto)")) return new Orden(MIS_GUSTOS, "");
        if (es(t, "(si )?me (gusta|encanta|gusto|fascina)( mucho)?( esa| esta| eso)?( cancion| rola)?")) return new Orden(GUSTA, "");
        v = saca(t, "(?:(?:recuerda|acuerdate|anota|guarda)(?: de)? que )?no me gustan? (?!esa$|esta$|eso$|esa cancion$|esta cancion$|esa rola$|esta rola$)(?:mucho )?(?:la musica de |las canciones de |el |la |los |las )?(.+)");
        if (v != null) return new Orden(NO_GUSTA, v);
        v = saca(t, "(?:(?:recuerda|acuerdate|anota|guarda)(?: de)? que )?me (?:gustan?|encantan?) (?:mucho )?(?:la musica de |las canciones de |el |la |los |las )?(.+)");
        if (v != null) return new Orden(GUSTA, v);

        if (es(t, "(quita|apaga|desactiva|termina|sal|salte|salir|cierra)( ya)?( del?| el)?( modo)? (dj|dije|diyei|di jey|disyoquei|remix|rimix|remis|remixes)( .*)?")) return new Orden(DJ_NO, "");
        if (es(t, ".*\\b(dj|diyei|di jey) de spotify\\b.*")) return new Orden(DJ_SPOTIFY, "");
        // "Pon un remix de cumbias" son canciones seguidas; "pon Gasolina remix" es una cancion y sigue de largo.
        v = saca(t, "(?:(?:pon|ponme|ponte|haz|hazme|echa|echate|activa|arma|armame|quiero|toca|tocame|dame|inicia|prende|empieza|reproduce)(?: con)? )?(?:(?:un|el|mi|otro|unos|en|al) )?(?:modo )?(?:remix|rimix|remis|remixes|mix)(?: como dj)?(?: (?:de|del|con|en|para))*(?: (?:musica|canciones|rolas|puras?|puros?|la|las|los|el)(?: de)?)*(?: (.+))?");
        if (v == null) v = saca(t, "(?:mezcla|mezclame|entrelaza|entrelazame)(?: (?:canciones|musica|rolas|puras?|puros?))*(?: (?:de|con))?(?: (.+))?");
        if (v != null) return new Orden(REMIX, v);
        v = saca(t, "(activa|pon|ponte|prende|enciende|inicia|abre|se|quiero|entra)?( ?en| ?el| ?al| ?mi| ?un)*( ?modo)? ?(dj|diyei|di jey|disyoquei)( de| con| y pon)?( musica)?( de)?( .*)?");
        if (v != null) v = v.trim().replaceAll("^(en vivo|vivo)( de| con)?", "").trim();
        String actua = saca(t, "(?:actua|comportate|se|haz|hazla|funciona|trabaja|quiero que seas|quiero que actues|ahora eres)(?: como| de)?(?: un| mi| el)? (?:dj|dije|diyei|di jey|disyoquei)(?: en vivo)?(?: de| con| y pon)?(?: musica)?(?: de)?( .*)?");
        if (actua != null) return new Orden(DJ_SI, actua);
        if (v != null || es(t, "(modo )?(dj|diyei|di jey)") || es(t, ".*\\bmodo (dj|diyei|di jey)")) return new Orden(DJ_SI, v);

        if (es(t, "(.* )?(quita|quite|quitale|cambia|cambiale|salta|saltate|pasa|pasale)( a)? ?(eso|esa|ese|esta|este|la|cancion|esa cancion|esta cancion|la cancion|la siguiente|la que sigue)?")
                && !t.contains("musica") && !t.contains("volumen")) return new Orden(SIGUIENTE, "");
        if (es(t, "((pon|ponme|dame) )?(la |una |el )?(siguiente|otra|proxima|que sigue)( cancion| rola| pista)?|no me gusta( esa| esta| eso)?( cancion| rola)?|cambiala|saltala|pasala|quitala|adelantala"))
            return new Orden(SIGUIENTE, "");
        if (es(t, "((pon|ponme|regresa a|regresame) )?(la )?(anterior|de antes|cancion anterior|cancion de antes|pasada)|regresala|regresa la cancion|la anterior cancion")) return new Orden(ANTERIOR, "");

        if (es(t, "(pausa|pausala|ponle pausa|pon pausa|para|parale|parala|detente|deten|stop|alto|(ya )?(quita|apaga|para|parale|deten|detiene|pausa|calla|cierra|corta|termina|silencia)(le)?( a)?( ya)? ?(la |el |esta |este )?(musica|cancion|rola|spotify|audio|reproduccion|reproductor|sonido)( ya| por completo)?|(ya )?(apaga|deten|detiene|para|pausa|cierra|calla)( ya)? (esto|eso|todo)|(deja|dejale) de (tocar|sonar|reproducir|poner musica)( .*)?|ya no (pongas|quiero|toques)( mas)?( la)? musica)")) return new Orden(PAUSA, "");
        if (es(t, "(continua|sigue|siguele|reanuda|play|ponle play|dale play|quita la pausa|quitale la pausa|(pon|continua|sigue|reanuda|prende|dale play a) (con )?(la )?musica|continua la cancion)")) return new Orden(SEGUIR, "");

        v = saca(t, "(?:pon|ponle|sube|baja|subele|bajale|deja)?(?: el| la| al)?(?: ?volumen| musica)?(?: a| al)? ?(\\d{1,3})(?: por ciento)?");
        if (v != null && (t.contains("volumen") || t.contains("por ciento") || t.contains("sube") || t.contains("baja"))) return new Orden(VOLUMEN, v);
        if (es(t, "(sube|subele|mas fuerte|mas volumen|mas alto|aumenta)( .*(volumen|musica|poco|poquito|mas))?")) return new Orden(SUBE, "");
        if (es(t, "(baja|bajale|mas bajo|menos volumen|mas quedito|mas bajito)( .*(volumen|musica|poco|poquito|mas))?")) return new Orden(BAJA, "");

        if (es(t, "(que|cual|como|quien|dime|sabes).*(suena|sonando|se llama (esta|esa|la)( cancion| rola)?|canta( esta| esa| eso| esto)?( cancion| rola)?|cancion es( esta| esa)?|nombre de (la|esta) cancion)")) return new Orden(QUE_SUENA, "");
        if (es(t, "(que hora es|dime la hora|que horas son|la hora|me dices la hora)")) return new Orden(HORA, "");

        if (es(t, "(?:abre|muestra|ponme|pon|regresa(?: a)?l?|vuelve(?: a)?l?|ve al)(?: el| al)? ?(?:menu|asistente|pantalla principal|circulo)(?: principal)?(?: en el estereo)?|(?:cierra|quita|oculta|minimiza)(?: el| los)? (?:waze|mapas?|maps|google maps|spotify)")) return new Orden(MENU, "");
        // Google Maps: "abre Google Maps", "llevame a X en Google Maps", "en Google Maps llevame a X"
        String g = "(?:google ?maps?|gugol maps?|maps|mapas?(?: de google)?)";
        v = saca(t, "(?:abre|pon|usa|busca en|en) (?:el |los )?" + g + "(?: (?:y|para))?(?: (?:llevame|navega|busca|pon|ve|vamos|ir))?(?: (?:a la|a el|al|a|con destino al?|hacia|hasta|la direccion|en))? ?(.*)");
        if (v == null) v = saca(t, "(?:llevame|navega|navegar|vamos|vamonos|quiero ir|necesito ir|tengo que ir|como llego|como me voy|pon (?:la )?ruta|dame (?:la )?ruta|traza (?:la )?ruta|ruta|pon (?:el )?destino|busca la direccion|direccion)(?: (?:a|al|hacia|hasta|para|en|de))? (.+?) (?:en|con|por|usando) (?:el |los )?" + g);
        if (v != null) return new Orden(MAPS, v);
        v = saca(t, "(?:abre|pon|usa|busca en|en) (?:el )?(?:waze|weis|ways|waes|wei)(?: (?:y|para))?(?: (?:llevame|navega|busca|pon|ve|vamos|ir))?(?: (?:a la|a el|al|a|con destino al?|hacia|hasta|la direccion|en))? ?(.*)");
        if (v != null) return new Orden(WAZE, v);
        v = saca(t, "(?:llevame|navega|navegar|vamos|vamonos|quiero ir|necesito ir|tengo que ir|como llego|como me voy|pon (?:la )?ruta|dame (?:la )?ruta|traza (?:la )?ruta|ruta|pon (?:el )?destino|busca la direccion|direccion)(?: (?:a|al|hacia|hasta|para|en|de))? (.+?)(?: (?:en|con|por) waze)?");
        if (v != null) return new Orden(WAZE, v);

        v = saca(t, "(?:abre|pon|ponme|busca|buscame|reproduce|quiero ver)(?: un| el| los| unos)? videos?(?: (?:de|del|sobre|que se llama|llamado))?(?: (.+?))?(?: en youtube)?");
        if (v != null || es(t, "(abre|pon|busca) (un |el |unos )?videos?")) return new Orden(VIDEO, v);
        v = saca(t, "(?:abre|pon|ponme|busca|buscame|reproduce) (.+) en youtube");
        if (v != null) return new Orden(VIDEO, v);
        v = saca(t, "(?:abre|busca) youtube y (?:busca|pon) (.+)");
        if (v != null) return new Orden(VIDEO, v);

        v = saca(t, "(?:abre|abreme|busca|buscame|muestra|enseñame)(?: mi| mis| el| los| un| unos)? (?:documentos?|archivos?|pdf)(?: (?:de|del|que se llama|llamado))?(?: (.+))?");
        if (v != null || es(t, "(abre|abreme|busca|muestra)( mi| mis| el| los| un)? (documentos?|archivos?|pdf)")) return new Orden(DOCUMENTOS, v);

        if (es(t, "(pon|ponme|quiero|busca|dame|toca)( mas| otras| unas)?( canciones| musica| rolas| algo)?( mas)? (asi|parecidas?|parecido|similar|similares|como esa|como esta|como esas|como estas|de ese estilo|del mismo genero|del mismo estilo|de esas|mas de estas|mas de esas)( a esta| a esa| a esa cancion| a esta cancion)?|mas (como esta|como esa|de estas|de esas)")) return new Orden(PARECIDAS, "");

        // "Pon" es musica. "Busca" es buscar, menos si dice que es musica: "busca la cancion Querida".
        if (es(t, "(abre |abreme |ve a |entra a |abrir )?(el |la |tu |una )?(busqueda|buscador|buscar|busca|busquedas)")) return new Orden(BUSCAR, "");
        if (es(t, "(reproduce|reproducir|reproduceme|dale play|ponle play|play|ponle reproducir)( algo| la musica| musica)?")) return new Orden(SEGUIR, "");
        if (quiereOirlo(t)) {
            v = saca(t, BUSCA + " (.+?) y (?:ponla|ponlo|ponmela|ponmelo|ponlas|reproducela|reproducelo|reproduce|tocala|tocalo|que suene|pon|ponme)");
            if (v == null) v = saca(t, BUSCA + " y (?:pon|ponme|reproduce|reproduceme|toca|tocame) (.+)");
            if (v != null) t = "pon " + v;
        }
        if (!musical(t)) {
            v = saca(t, "(?:(?:quiero|necesito|puedes|ayudame a|vamos a|hay que|me puedes) )*(?:que )?(?:busca|buscar|buscame|buscarme|busques|me busques|encuentra|encuentrame|encontrar|googlea|googlear|busqueda de|haz una busqueda de|hazme una busqueda de)(?: (?:informacion|info))?(?: (?:sobre|acerca de|de|en google|en internet))* (.+)");
            if (v == null) v = saca(t, "(?:dame|dime|quiero|necesito)(?: la| mas)? (?:informacion|info)(?: (?:sobre|acerca de|de|del))? (.+)");
            if (v != null) return new Orden(BUSCAR, v);
        }
        v = saca(t, "(?:abre |abreme |en )?(?:el )?(?:spotify|spotifai|espotifai)(?: y)? (?:pon|pone|ponme|toca|busca|reproduce)(?: (?:esta cancion|la cancion|la rola|canciones|musica|la musica|algo|el disco|el album|la lista|la playlist|una cancion|unas canciones|unas rolas|rolas))?(?: (?:de|del|que se llama|llamada))? (.+)");
        if (v == null) v = saca(t, "(?:pon|pone|ponme|toca|tocame|reproduce|reproduceme|quiero oir|quiero escuchar|escuchar|busca|buscame|echate|dame)(?: (?:esta cancion|la cancion|la rola|canciones|musica|la musica|algo|el disco|el album|la lista|la playlist|una cancion|unas canciones|unas rolas|rolas))?(?: (?:de|del|que se llama|llamada))? (.+)");
        if (v != null) {
            v = v.replaceAll("(^| )(en|de|con) (spotify|spotifai|espotifai)$", "").trim();
            v = v.replaceAll("^(genero|tipo) ", "").replaceAll("^(?:esa |la |una )(?:de|que dice|que se llama) (?=.)", "").replaceAll("^(?:una|un|unas|unos) (?=(?:" + RITMOS + ")\\b)", "");
            if (v.isEmpty() || v.equals("musica")) return new Orden(SEGUIR, "");
            return new Orden(PONER, v);
        }
        v = saca(t, "(?:abre|abreme|abrir|entra a|ve a|muestra|muestrame)(?: la| el| mi| a)?(?: aplicacion| app)?(?: de)? (.+)");
        if (v != null) return new Orden(ABRIR, v);
        // Ultimo recurso: si se perdio el "pon" en el dictado pero lo dicho es claramente una coleccion de musica (exitos, clasicos, decadas), que suene, no que lo mande al buscador. Un genero suelto ("cumbias") NO: puede ser charla.
        if (t.split(" ").length <= 12
                && t.matches("(?:.* )?(?:exitos|exitazos|clasic[oa]s|clasicazos|grandes exitos|del recuerdo|del ayer|viejit[oa]s|ochentas?|noventas?|setentas?|los (?:80|90|70|2000))(?: .*)?")
                && !t.matches("(?:.* )?(?:receta|comida|clima|noticias?|significa|que es|que son|quien|cuanto|cuando|donde|por que|como se|dime)(?: .*)?"))
            return new Orden(PONER, t);
        return new Orden(CHARLA, dicho.trim());
    }
}

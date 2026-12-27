package com.axel.alexia;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Los personajes: los que vienen de cajon, los que diseña Axel, y como se los pide. Todos originales. */
final class Traje {
    static final String FORMAS = "gomi|robot|gato|perro|conejo|oso|ajolote|buho|radio|casete|estrella|nube|planeta|gota|fantasma|cactus|taza|foco|bola", OJOS = "redondos|grandes|felices|pestanas|pixel", LENTES = "redondos|sol|estrella", BOCAS = "sonrisa|risa|linea",
            CABEZAS = "gorra|sombrero|vaquero|corona|mono|flor|audifonos|antena|copete|mohicana|fedora|vueltiao|gorro", CUELLOS = "corbata|mono|bufanda|collar|cadena|paliacate", MANOS = "microfono|maracas|guitarra|trompeta|flor|rosa|saxofon|luces", ESPALDAS = "capa|alas|mochila";
    static final String GOMI = "{\"nombre\":\"Gomi\",\"forma\":\"gomi\",\"c1\":\"#FF4FA3\",\"c2\":\"#38E1D6\",\"c3\":\"#FFE45C\"}";
    /** De donde se parte para crear uno: una bolita sin nada puesto. */
    static final String BASE = "{\"nombre\":\"Mi personaje\",\"forma\":\"bola\",\"c1\":\"#5B8DEF\",\"c2\":\"#FFC2D1\",\"c3\":\"#FFC93C\"}";
    static final String[] CAJON = {GOMI,
        "{\"nombre\":\"Tuercas\",\"forma\":\"robot\",\"c1\":\"#5B8DEF\",\"c2\":\"#5CFFE0\",\"c3\":\"#FFB703\",\"cabeza\":\"audifonos\"}",
        "{\"nombre\":\"Michi\",\"forma\":\"gato\",\"c1\":\"#F59E5B\",\"c2\":\"#FFC2D1\",\"c3\":\"#E63E6D\",\"lentes\":\"sol\"}",
        "{\"nombre\":\"Nopalito\",\"forma\":\"cactus\",\"c1\":\"#2FA866\",\"c2\":\"#FF5C8A\",\"c3\":\"#E8B04B\",\"cabeza\":\"sombrero\",\"mano\":\"maracas\"}",
        "{\"nombre\":\"Ajolín\",\"forma\":\"ajolote\",\"c1\":\"#FF9EC4\",\"c2\":\"#E0457B\",\"c3\":\"#6C4BD8\",\"cuello\":\"bufanda\",\"cabeza\":\"audifonos\"}",
        "{\"nombre\":\"Casi\",\"forma\":\"casete\",\"c1\":\"#7B4BD8\",\"c2\":\"#FF5C8A\",\"c3\":\"#38C6E1\"}",
        "{\"nombre\":\"Radiola\",\"forma\":\"radio\",\"c1\":\"#D8452E\",\"c2\":\"#F7D9A8\",\"c3\":\"#FFC93C\"}",
        "{\"nombre\":\"Lucero\",\"forma\":\"estrella\",\"c1\":\"#FFC93C\",\"c2\":\"#FF8A3D\",\"c3\":\"#E63E6D\",\"ojos\":\"felices\",\"cabeza\":\"corona\"}",
        "{\"nombre\":\"Saturnina\",\"forma\":\"planeta\",\"c1\":\"#4B7BE8\",\"c2\":\"#38C6A1\",\"c3\":\"#FFB86B\",\"lentes\":\"redondos\"}",
        "{\"nombre\":\"Cafecito\",\"forma\":\"taza\",\"c1\":\"#F26B5B\",\"c2\":\"#FFF1D6\",\"c3\":\"#38C6A1\",\"ojos\":\"pestanas\"}"};

    /** Solo deja lo que el dibujo conoce; vacio si no sirve. */
    static String limpio(String s) {
        try {
            JSONObject j = new JSONObject(s.substring(s.indexOf('{'), s.lastIndexOf('}') + 1)), r = new JSONObject();
            String f = Comandos.limpiar(j.optString("forma"));
            if (!f.matches(FORMAS)) return "";
            r.put("nombre", nombre(j.optString("nombre"))).put("forma", f);
            for (String c : new String[]{"c1", "c2", "c3"}) if (j.optString(c).matches("#[0-9A-Fa-f]{6}")) r.put(c, j.optString(c).toUpperCase(java.util.Locale.ROOT));
            String[][] k = {{"ojos", OJOS}, {"lentes", LENTES}, {"boca", BOCAS}, {"cabeza", CABEZAS}, {"cuello", CUELLOS}, {"mano", MANOS}, {"espalda", ESPALDAS}};
            for (String[] x : k) { String v = Comandos.limpiar(j.optString(x[0])).replace("ñ", "n"); if (v.matches(x[1])) r.put(x[0], v); }
            JSONArray a = j.optJSONArray("extras"), b = new JSONArray();
            for (int i = 0; a != null && i < a.length() && b.length() < 14; i++) {
                JSONObject e = a.optJSONObject(i);
                if (e == null || !e.optString("p").matches("cabeza|cuerpo") || !e.optString("f").matches("circulo|caja|triangulo|linea") || !e.optString("c").matches("#[0-9A-Fa-f]{6}")) continue;
                b.put(new JSONObject().put("p", e.optString("p")).put("f", e.optString("f")).put("x", n(e, "x", 0, -80, 80)).put("y", n(e, "y", 0, -80, 80)).put("w", n(e, "w", 10, 1, 90)).put("h", n(e, "h", 10, 1, 90)).put("g", n(e, "g", 0, -180, 180)).put("c", e.optString("c")));
            }
            if (b.length() > 0) r.put("extras", b);
            return r.toString();
        } catch (Exception e) { return ""; }
    }
    private static int n(JSONObject e, String k, int si, int a, int b) { double d = e.optDouble(k, si); return Double.isNaN(d) ? si : (int) Math.max(a, Math.min(b, d)); }
    private static String nombre(String s) { s = s.replaceAll("[^\\p{L}\\p{N} ]", "").trim(); return s.isEmpty() || deOtros(s) ? "Mi personaje" : s.length() > 18 ? s.substring(0, 18).trim() : s; }
    static String nombreDe(String traje) { try { return new JSONObject(traje).optString("nombre"); } catch (Exception e) { return ""; } }

    /** Personajes que ya tienen dueño: no se copian; se hace uno nuevo. */
    static boolean deOtros(String s) { return Comandos.limpiar(s).matches(".*\\b(goku|vegeta|gohan|naruto|sasuke|luffy|pikachu|pokemon|mario|luigi|sonic|mickey|minnie|miki|mimi mouse|miss minutes?|minus|loki|clippy|clipo|clip de office|bob esponja|patricio estrella|spider ?man|hombre araña|batman|superman|iron ?man|hulk|deadpool|groot|baby yoda|grogu|yoda|darth vader|stitch|elsa|olaf|minions?|shrek|garfield|snoopy|hello kitty|furby|flubber|homero|bart|simpsons?|doraemon|totoro|kirby|link|zelda|crash|cuphead|buzz lightyear|woody|barbie|labubu|bluey|peppa|popeye|bugs bunny|pato lucas|piolin|scooby|chavo del 8|chapulin colorado|memin|cantinflas|jarvis|r2 ?d2|wall ?e|optimus prime|transformers)\\b.*"); }

    /** Lo que se le pide a Gemini: devuelve el personaje completo con el cambio. */
    static String pide(String traje, String platica, String dicho) {
        return "Diseñas con Axel el personaje animado de su asistente. Se dibuja con piezas. Personaje actual: " + traje + "\nLo que han platicado: " + (platica.isEmpty() ? "nada" : platica) + "\nAxel dice: \"" + dicho.replace('"', '\'') + "\"\n"
            + "Haz el cambio y contesta SOLO un JSON {\"decir\":\"...\",\"personaje\":{...}}. personaje va COMPLETO, conservando lo que no pidió cambiar. Campos: nombre; forma (una de " + FORMAS.replace('|', ',') + "; gomi es una gelatina peluda que cambia de color entre c1, c2 y c3; bola es un círculo); c1 color principal, c2 secundario, c3 de los accesorios, en #RRGGBB; "
            + "ojos (" + OJOS.replace('|', ',') + "); lentes (vacío," + LENTES.replace('|', ',') + "); boca (" + BOCAS.replace('|', ',') + "); cabeza (vacío," + CABEZAS.replace('|', ',') + "; mono es moño, mohicana es cresta de rock, fedora sombrero elegante, vueltiao sombrero de cumbia, gorro tejido); cuello (vacío," + CUELLOS.replace('|', ',') + "); mano (vacío," + MANOS.replace('|', ',') + "); espalda (vacío," + ESPALDAS.replace('|', ',') + "); "
            + "extras: hasta 14 piezas para lo que no exista arriba (bigote, cejas, manchas, escudo, cuernos, pelo): {p: cabeza o cuerpo, f: circulo,caja,triangulo o linea, x, y (centro de esa parte es 0,0; y positivo es abajo; la cabeza mide unos 90 de ancho y 80 de alto, el cuerpo 60 por 60; los ojos están en x -16 y 16, y -6; la boca en y 18), w, h, g giro en grados, c color}. No tapes los ojos ni la boca. "
            + "Si la idea trae varias cosas, hazlas todas. "
            + "REGLA: solo personajes originales. Si pide uno conocido de una serie, película, juego, caricatura o marca, o parecido a uno, no copies ni su figura, ni su ropa, ni su peinado, ni sus colores, ni su nombre: haz uno nuevo que dé esa sensación (energía, valentía, nostalgia, ternura) con otra forma y otros colores, y dilo en una frase corta. "
            + "decir: una o dos frases amables, con educación y sin palabras de barrio: qué cambiaste y UNA pregunta corta para seguir ajustando, con dos opciones concretas. De vez en cuando pregunta si ya se quedan con ese.";
    }
    /** {lo que dice, personaje}. Vacios si no se entendio. */
    static String[] respuesta(String s) {
        try { JSONObject j = new JSONObject(s.substring(s.indexOf('{'), s.lastIndexOf('}') + 1)); JSONObject p = j.optJSONObject("personaje"); return new String[]{j.optString("decir"), p == null ? "" : limpio(p.toString())}; }
        catch (Exception e) { return new String[]{"", ""}; }
    }

    /** Sin internet o sin Gemini: los cambios sencillos. Vacio si no entendio ninguno. */
    static String ajuste(String traje, String dicho) {
        try {
            JSONObject j = new JSONObject(traje);
            String t = " " + Comandos.limpiar(dicho).replace("ñ", "n") + " ";
            boolean ya = false, quita = t.matches(".* (quita|quitale|sin|borra) .*");
            String[][] f = {{"robot", "robots?"}, {"gato", "gat[oa]|michi"}, {"perro", "perr[oa]"}, {"conejo", "conej[oa]"}, {"oso", "os[oa]"}, {"ajolote", "ajolote"}, {"buho", "buho|lechuza"}, {"radio", "radio"}, {"casete", "casete|cassette"}, {"estrella", "estrella"}, {"nube", "nube"}, {"planeta", "planeta"}, {"gota", "gota"}, {"fantasma", "fantasma"}, {"cactus", "cactus|nopal"}, {"taza", "taza|cafe"}, {"foco", "foco"}, {"gomi", "gomi|gelatina|peludo"}, {"bola", "bola|circulo"}};
            if (!quita) for (String[] x : f) if (t.matches(".* (" + x[1] + ") .*")) { j.put("forma", x[0]); ya = true; break; }
            String[][] a = {{"cabeza", "gorra", "gorra|cachucha"}, {"cabeza", "vaquero", "vaquero|tejana"}, {"cabeza", "sombrero", "sombrero|charro"}, {"cabeza", "corona", "corona"}, {"cabeza", "audifonos", "audifonos"}, {"cabeza", "antena", "antenas?"}, {"cabeza", "copete", "copete|pelo|cabello"}, {"cabeza", "flor", "flor en la cabeza"}, {"cabeza", "mono", "mono"}, {"cuello", "corbata", "corbata"}, {"cuello", "bufanda", "bufanda"}, {"cuello", "collar", "collar|cadena"}, {"mano", "microfono", "microfono"}, {"mano", "maracas", "maracas"}, {"mano", "guitarra", "guitarra"}, {"mano", "trompeta", "trompeta"}, {"espalda", "capa", "capa"}, {"espalda", "alas", "alas"}, {"espalda", "mochila", "mochila"}, {"lentes", "sol", "lentes (?:de sol|oscuros|negros)"}, {"lentes", "redondos", "lentes|anteojos"}, {"ojos", "pestanas", "pestanas"}, {"ojos", "grandes", "ojos grandes|ojotes"}};
            String puesto = "";
            for (String[] x : a) if (!puesto.contains(x[0]) && t.matches(".* (?:" + x[2] + ") .*")) { if (quita) j.remove(x[0]); else j.put(x[0], x[1]); puesto += x[0]; ya = true; }
            Matcher m = Pattern.compile(" (rojo|roja|azul|verde|amarill[oa]|morad[oa]|rosa|naranja|negr[oa]|blanc[oa]|gris|cafe|turquesa|dorad[oa]) ").matcher(t);
            if (m.find()) { String c = m.group(1); j.put(puesto.isEmpty() ? "c1" : "c3", c.startsWith("roj") ? "#E5383B" : c.equals("azul") ? "#3A86FF" : c.equals("verde") ? "#2FA866" : c.startsWith("amar") ? "#FFD23F" : c.startsWith("mora") ? "#8A4BE0" : c.equals("rosa") ? "#FF6FB1" : c.equals("naranja") ? "#FF8A3D" : c.startsWith("negr") ? "#2A3048" : c.startsWith("blan") ? "#F4F6FF" : c.equals("gris") ? "#9AA5BD" : c.equals("cafe") ? "#8A5A33" : c.equals("turquesa") ? "#2EC4B6" : "#FFC93C"); ya = true; }
            return ya ? limpio(j.toString()) : "";
        } catch (Exception e) { return ""; }
    }

    /** Lo que se dice fuera del diseñador: {disenar}, {circulo}, {poner, nombre}, {baila, genero} o null. */
    static String[] orden(String dicho) {
        String t = Comandos.limpiar(dicho), q = "(?:muneco|muneca|munequito|personaje|asistente|mono|mascota|dibujito)";
        t = t.replace("ñ", "n");
        if (t.matches("(?:abre |abreme |quiero |vamos a |ayudame a |entra a )?(?:el |la )?(?:disenar|disenador|disena|diseno|modo diseno|personalizar)(?: (?:un|una|el|a|mi|al|tu|otro|nuevo|de)*(?: ?(?:mi|nuevo|otro))? ?(?:" + q + "|personajes|circulo|ayudante))?|(?:haz|hazme|crea|creame|inventa|cambia|cambiale) (?:un |el |otro |mi |de |al )?(?:nuevo )?" + q)) return new String[]{"disenar"};
        if (t.matches("(?:quita|quitate|esconde|borra|regresa|vuelve|pon|ponme|cambia)(?: a| al| el| de)*(?: (?:" + q + "|circulo)(?: azul| de siempre| normal)?)") && (t.contains("circulo") || t.startsWith("quita") || t.startsWith("esconde"))) return new String[]{"circulo"};
        if (t.matches("(?:(?:quita|quitale|apaga|desactiva|deten)(?: la| las| tu| tus)? animaci(?:on|ones)|sin animaci(?:on|ones)|no (?:te )?anim(?:es|ar)|no bailes|ya no bailes|deja de bailar|quedate quiet[oa]|estate quiet[oa])(?: por favor| porfa)?")) return new String[]{"animar", ""};
        if (t.matches("(?:(?:activa|prende|enciende|pon|regresa)(?: la| las| tu| tus)? animaci(?:on|ones)|animate|animar|ya puedes bailar)(?: por favor| porfa)?")) return new String[]{"animar", "si"};
        if (t.matches("(?:pon|ponme|muestra|regresa)(?: el| al| mi| a)* " + q)) return new String[]{"poner", ""};
        if (t.matches("(?:ponte|bailame|baila|bailale|ponte a bailar|a bailar|quiero verte bailar)(?: a bailar)?(?: (?:una|un|la|el|algo de)*)?(?: ?(.+))?") && !t.equals("ponte")) { String g = Ritmo.genero(t.replaceAll("^(?:ponte a bailar|quiero verte bailar|a bailar|bailame|bailale|baila)", "")); return t.matches(".*\\b(conmigo|con)\\b.*") ? null : new String[]{"baila", g}; }
        Matcher m = Pattern.compile("(?:pon|ponme|cambia|cambiate|usa|quiero|llama)(?: a| al| el| por| de)* (gomi|tuercas|michi|nopalito|ajolin|casi|radiola|lucero|saturnina|cafecito)(?: en la pantalla| como asistente| de asistente)?").matcher(t);
        return m.matches() ? new String[]{"poner", m.group(1)} : null;
    }
    /** Con el diseñador abierto: solo lo que claramente es para el personaje va ahi. Todo lo demas sigue haciendo lo suyo. contesta: se le acaba de preguntar algo del diseño. */
    static boolean paraDiseno(String dicho, String tipo, boolean contesta) {
        String t = Comandos.limpiar(dicho);
        if (orden(dicho) != null) return true;
        if (tipo.equals(Comandos.CHARLA)) {
            if (Anotar.de(dicho) != null || !Anotar.suelto(dicho).isEmpty() || Pedido.de(dicho) != null || !Cercano.de(dicho).isEmpty()) return false;
            if (t.matches("(?:que|quien|cual|cuales|cuanto|cuanta|cuantos|como|cuando|donde|por que|dime|cuentame|explicame|investiga|recuerdame|recuerda|avisame|manda|mandale|llama|lee|leeme|traduce|platicame|vamos|llevame) .*") && !t.matches("(?:que (?:sea|tenga|se (?:vea|llame)|lleve|traiga)|como (?:un|una|de)) .*")) return false;
            return contesta || !ajuste(GOMI, dicho).isEmpty() || t.matches(".*\\b(?:personaje|muñeco|ponle|quitale|cambiale|hazlo|hazla|que sea|que tenga|mas (?:tierno|gordito|flaco|alto|chico|grande|serio|alegre)|tierno|chistoso)\\b.*") || t.matches("(?:ese|asi|este)(?: mero| me gusta| nos lo quedamos| me lo quedo)?|nos lo quedamos|me lo quedo|deshaz|deshacer");
        }
        if (!tipo.equals(Comandos.PONER) && !tipo.equals(Comandos.BUSCAR) && !tipo.equals(Comandos.ABRIR) || Comandos.musical(t)) return false;
        return t.matches("(?:ponle|ponla|ponlo|quitale|cambiale|hazlo|hazle|hazla|agregale|dale|vistelo|pintalo|que sea|que tenga|quiero (?:un|una|que)) .*|(?:quiero )?(?:ese|esa|este|esta)\\b.*") || t.startsWith("pon") && !ajuste(GOMI, dicho).isEmpty();
    }
    static String deCajon(String nombre) { for (String x : CAJON) if (Comandos.limpiar(nombreDe(x)).equals(Comandos.limpiar(nombre))) return x; return ""; }
    private Traje() { }
}

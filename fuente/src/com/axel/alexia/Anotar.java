package com.axel.alexia;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Entiende "guarda en gastos 200 de gasolina en efectivo" y lo prepara para Productividad. */
final class Anotar {
    String tipo = "", concepto = "", pago = "", categoria = "";
    boolean dinero() { return tipo.equals("gasto") || tipo.equals("ingreso"); }
    double monto = -1;

    private static final String VERBO = "(?:guarda(?:me|lo)?|anota(?:me)?|apunta(?:me)?|registra(?:me)?|agrega(?:me)?|añade(?:me)?|mete(?:me)?|pon(?:me)?|suma(?:me)?)";
    private static final String[] U = {"cero", "un", "dos", "tres", "cuatro", "cinco", "seis", "siete", "ocho", "nueve", "diez", "once", "doce", "trece", "catorce", "quince", "dieciseis", "diecisiete", "dieciocho", "diecinueve", "veinte", "veintiun", "veintidos", "veintitres", "veinticuatro", "veinticinco", "veintiseis", "veintisiete", "veintiocho", "veintinueve"};
    private static final String[] D = {"treinta", "cuarenta", "cincuenta", "sesenta", "setenta", "ochenta", "noventa"};
    private static final String[] C = {"cien", "doscientos", "trescientos", "cuatrocientos", "quinientos", "seiscientos", "setecientos", "ochocientos", "novecientos"};

    private static final String HACER = "comprar|llevar|pagar|ir|recoger|llamar|hacer|mandar|sacar|revisar|arreglar|cambiar|entregar|lavar|limpiar|pasar|hablar|renovar|terminar|visitar|devolver|verificar|agendar|cobrar|pedir|traer|preparar|enviar|cortar|tirar|regar|imprimir|firmar";
    /** "Guarda la direccion de mi mama": quiere guardar algo, pero no dijo donde. Vacio si no es eso. */
    static String suelto(String dicho) {
        String t = Comandos.limpiar(dicho);
        Matcher m = Pattern.compile("^(?:(?:puedes|quiero|necesito) )?(?:guarda|guardame|guardar|guardes|anota|anotame|apunta|apuntame) (?:que |esto |lo siguiente )?(.{3,})$").matcher(t);
        return !m.matches() || de(dicho) != null || Comandos.musical(t) || t.matches(".*\\b(silencio|eso|esta|esa|este|ese|lista|audio|grabacion|ubicacion|lugar|foto|contraseña|clave|pin|tarjeta|me gustan?)\\b.*") || m.group(1).matches("(?:lo|los|las|la|todo|en productividad)(?: .{0,12})?") ? "" : m.group(1);
    }
    /** null si no es algo para anotar. */
    static Anotar de(String dicho) {
        dicho = dicho.replaceAll("(?iu)\\s+en\\s+(?:la\\s+app\\s+(?:de\\s+)?|mi\\s+)?productividad\\b", "");
        String crudo = dicho.toLowerCase(Locale.ROOT).replaceAll("(?<=\\d)[, ](?=\\d{3}(?!\\d))", "").replaceAll("\\$\\s*", "");
        Matcher num = Pattern.compile("(\\d{1,7}(?:[.,]\\d{1,2})?)(?=\\s|$|[^\\d:.,]|[.,](?:\\s|$))").matcher(crudo);
        String t = Comandos.limpiar(dicho);
        Anotar a = new Anotar();
        String ini = "^" + VERBO + "( .*)?";
        // "Necesito comprar leche", "se acabo el papel", "que no se me olvide la verificacion".
        Matcher f = Pattern.compile("^(?:(?:necesito|necesitamos|hay que|tengo que|tenemos que|falta|me falta|nos falta|faltan) comprar|compra(?:me)?|comprar|se (?:me |nos )?(?:acabo|acabaron|termino|terminaron|esta acabando))(?: ya)? (?!como\\b|que\\b|esa?\\b|esto\\b)(.+)").matcher(t);
        if (f.matches() && !t.matches(".*\\b(tiempo|pila|bateria|cancion|fiesta|datos|saldo de|pesos|vuelos?)\\b.*")) { a.tipo = "compra"; a.concepto = pelar(f.group(1)); return a.concepto.isEmpty() ? null : a; }
        f = Pattern.compile("^(?:(?:nueva|otra|una) )?(?:tarea|pendiente)(?: nueva| pendiente)? (?!de hoy|de mañana$|para hoy|pendiente)(.+)|^(?:que )?no se me (?:olvide|vaya a olvidar) (.+)|^(?:tengo )(?:un |de )?pendiente (.+)").matcher(t);
        if (f.matches()) { a.tipo = "tarea"; a.concepto = pelar(f.group(1) != null ? f.group(1) : f.group(2) != null ? f.group(2) : f.group(3)); return a.concepto.isEmpty() ? null : a; }
        // "Guarda que tengo que ir al banco", "guarda llevar el carro al taller": es una tarea.
        f = Pattern.compile("^(?:guarda|anota|apunta|agrega|registra)(?:me)? (?:que )?((?:mañana |hoy |el \\w+ )?)(?:(?:tengo que|hay que|debo|debemos|tenemos que|necesito|me falta|me toca) (\\p{L}*(?:ar|er|ir)(?:l[eoa]s?|me|se)?\\b.*)|((?:" + HACER + ")(?:l[eoa]s?|me|se)?\\b.*))").matcher(t);
        if (f.matches() && !t.matches(".*\\b(gastos?|ingresos?|compras)\\b.*")) {
            String q = f.group(2) != null ? f.group(2) : f.group(3);
            if (q.startsWith("comprar ") && f.group(1).isEmpty() && !q.matches(".*\\b(mañana|hoy|lunes|martes|miercoles|jueves|viernes|sabado|domingo|a las|el dia)\\b.*")) { a.tipo = "compra"; a.concepto = pelar(q.substring(8)); return a.concepto.isEmpty() ? null : a; }
            a.tipo = "tarea"; a.concepto = pelar(q + " " + f.group(1)).trim(); return a;
        }
        if (t.matches("^(gaste|pague|me gaste) .+") || t.matches("^(un )?gasto( nuevo)? (de|por) .+") || t.matches(ini + "\\bgastos?\\b.*")) a.tipo = "gasto";
        else if (t.matches("^(gane|cobre|me pagaron|recibi) .+") || t.matches(ini + "\\b(ingresos?|ganancias?|propinas?|cobros?|pago de cliente)\\b.*") || t.matches("^(un |el )?(ingreso|cobro)( nuevo)? (de|por) .+")) a.tipo = "ingreso";
        else if (t.matches(ini + "\\b(compras|lista (?:del |de |de la |de el |para el )?(?:super|mandado|compras|despensa|mercado|tienda))\\b.*")) a.tipo = "compra";
        else if (t.matches(ini + "\\b(tareas?|pendientes?|recordatorios?)\\b.*")) a.tipo = "tarea";
        else if (t.matches("^(?:guarda|anota|apunta|registra|agrega|añade|mete|suma)(?:me|lo|le)? (?:que )?(?:me )?(gaste|pague|compre)\\b.*")) a.tipo = "gasto";
        else if (t.matches("^(?:guarda|anota|apunta|registra|agrega|añade|mete|suma)(?:me|lo|le)? (?:que )?(?:me )?(gane|cobre|pagaron|dieron|depositaron|recibi)\\b.*")) a.tipo = "ingreso";
        // "Anota 200 de gasolina": trae cantidad pero no dijo si es gasto o ingreso.
        else if (t.matches("^(?:guarda|anota|apunta|registra|agrega|añade|mete|suma)(?:me|lo|le)? (?!que\\b).*") && !t.matches(".*\\b(a las?|al|mas|menos|por|entre|volumen|playlist|cancion|canciones|lista|minutos?|horas?|numero|telefono|gusta|gustan)\\b.*") && cantidad(crudo, t))
            a.tipo = t.matches(".*\\b(gane|cobre|me pagaron|me dieron|me depositaron|recibi|vendi)$") ? "ingreso" : t.matches(".*\\b(gaste|pague|compre)$") ? "gasto" : t.matches(".*\\b(gasolina|magna|premium|diesel|gas|comida|desayuno|almuerzo|cena|tacos?|tortas?|cafe|refrescos?|agua|estacionamiento|casetas?|peaje|lavado|llantas?|aceite|refacciones|taller|mecanico|renta|luz|internet|recarga|saldo|super|mandado|despensa|farmacia|medicinas?|ropa|zapatos|multa|verificacion|seguro|tenencia|propina para|colegiatura|escuela)\\b.*") ? "gasto" : t.matches(".*\\b(propinas?|viajes?|ventas?|vendi|sueldo|cliente|clientes)\\b.*") ? "ingreso" : "";
        else return null;
        boolean dinero = a.tipo.isEmpty() || a.tipo.equals("gasto") || a.tipo.equals("ingreso");
        String c = t;
        if (dinero) {
            if (num.find()) {
                a.monto = Double.parseDouble(num.group(1).replace(',', '.'));
                c = Comandos.limpiar(crudo.substring(0, num.start()) + " " + crudo.substring(num.end()));
            } else {
                String[] p = t.split(" ");
                for (int i = 0; i < p.length && a.monto < 0; i++) {
                    if (valor(p[i]) < 0 || p[i].equals("un") || p[i].equals("y")) continue;
                    int j = i;
                    double v = 0, parte = 0;
                    for (; j < p.length; j++) {
                        if (p[j].equals("y")) continue;
                        if (p[j].equals("mil")) { v += (parte == 0 ? 1 : parte) * 1000; parte = 0; continue; }
                        double x = valor(p[j]);
                        if (x < 0) break;
                        parte += x;
                    }
                    a.monto = v + parte;
                    StringBuilder s = new StringBuilder();
                    for (int k = 0; k < p.length; k++) if (k < i || k >= j) s.append(p[k]).append(' ');
                    c = s.toString().trim();
                }
            }
            if (a.monto == 0 || a.monto > 9999999) a.monto = -1;
            Matcher m = Pattern.compile("(?:^| )(?:en|con|por|de|a)?(?: la| mi)? ?(efectivo|tarjeta(?: de (?:credito|debito))?|transferencia(?: bancaria)?|spei|deposito|credito|debito|terminal|clip|(?:qr de )?mercado ?pago|cash)\\b").matcher(c);
            if (m.find()) {
                String g = m.group(1);
                a.pago = g.startsWith("tarjeta") || g.matches("credito|debito|terminal|clip") ? "tarjeta" : g.startsWith("transferencia") || g.matches("spei|deposito") ? "transferencia" : g.contains("mercado") ? "mercado pago" : "efectivo";
                c = (c.substring(0, m.start()) + " " + c.substring(m.end())).trim();
            }
        }
        c = " " + c + " ";
        c = c.replaceAll("^ (" + VERBO + "|gaste|me gaste|pague|gane|cobre|me pagaron|recibi) ", " ");
        c = c.replaceAll("^ ?(que )?(me )?(gaste|pague|gane|cobre|compre|pagaron|dieron|depositaron|recibi) ", " ");
        c = c.replaceFirst(" (?:en |a |como |de |mi |mis |la |las |los |un |una |el |otro |otra |lista de |lista del |lista para el )*(gastos?|ingresos?|cobros?|ganancias?|compras|super|mandado|despensa|mercado|tareas?|pendientes?|recordatorios?) ", " ");
        if (dinero) c = c.replaceAll(" (?:que )?(?:me )?(?:gane|cobre|pagaron|dieron|depositaron|recibi|gaste|pague|compre)(?= (?:en |de |por |$)|$)", " ");
        if (dinero) c = c.replaceAll(" (pesos|varos|mxn|peso)(?= )", " ");
        String antes;
        do { antes = c; c = c.replaceAll("\\s+", " ").replaceAll("^ (de|en|por|para|a|que|del|la|el|los|las|un|una|como|mi) ", " ").replaceAll(" (de|en|por|para|a|que|del|la|el|con|y) $", " "); } while (!c.equals(antes));
        a.concepto = c.trim();
        if (a.concepto.isEmpty() && t.contains("propina")) a.concepto = "propina";
        if (a.concepto.length() > 120) a.concepto = a.concepto.substring(0, 120);
        return a;
    }

    private static String pelar(String c) { String x; do { x = c; c = c.trim().replaceAll("^(?:de|en|por|para|a|que|del|la|el|los|las|un|una|unos|unas|como|mi|mis|tambien) ", "").replaceAll(" (?:de|en|por|para|a|que|del|la|el|con|y|(?:a|en) (?:las |mis )?(?:compras|tareas|pendientes)|(?:a|en) la lista(?: .*)?)$", ""); } while (!c.equals(x)); return c.length() > 120 ? c.substring(0, 120) : c; }
    /** Las mismas palabras, pero como se dijeron: con acentos y comas. */
    static String original(String concepto, String dicho) {
        StringBuilder r = new StringBuilder();
        for (String p : Cita.plano(concepto).trim().split("\\s+")) r.append(r.length() == 0 ? "\\b" : "\\s+").append(Pattern.quote(p));
        Matcher m = Pattern.compile(r.toString()).matcher(Cita.plano(dicho));
        String s = m.find() ? dicho.substring(m.start(), m.end()).trim() : concepto;
        return s.isEmpty() ? s : s.substring(0, 1).toUpperCase(Locale.ROOT) + s.substring(1);
    }
    /** "leche, pan y huevo" son tres productos. */
    static java.util.List<String> productos(String s) {
        java.util.List<String> l = new java.util.ArrayList<String>();
        for (String x : s.split("\\s*[,;]\\s*(?:(?:y|e)\\s+)?(?:tambi[eé]n\\s+)?|\\s+y\\s+(?:tambi[eé]n\\s+)?|\\s+tambi[eé]n\\s+")) { x = x.trim().replaceAll("[.]+$", "").replaceAll("(?i)^(?:una?s?|el|la|los|las)\\s+(?=\\S)", ""); if (!x.isEmpty()) l.add(x.substring(0, 1).toUpperCase(Locale.ROOT) + (x.length() > 60 ? x.substring(1, 60) : x.substring(1))); }
        return l.size() > 12 ? l.subList(0, 12) : l;
    }

    private static boolean cantidad(String crudo, String t) {
        if (Pattern.compile("(^|\\s)\\d{1,7}([.,]\\d{1,2})?(\\s|$|[.,])").matcher(crudo).find()) return true;
        for (String p : t.split(" ")) if (!p.equals("un") && !p.equals("y") && (p.equals("mil") || valor(p) > 0)) return true;
        return false;
    }
    /** Gasto o ingreso, cuando se pregunto. */
    static String cual(String dicho) {
        String t = Comandos.limpiar(dicho);
        return t.matches(".*\\b(gastos?|gaste|salio|pague|salida)\\b.*") ? "gasto" : t.matches(".*\\b(ingresos?|gane|entrada|entro|cobre|ganancia)\\b.*") ? "ingreso" : "";
    }
    /** Lo que Gemini entendio en sus palabras: "gasto 200 gasolina efectivo". La cantidad debe venir en lo que dijo Axel. */
    static Anotar deGemini(String valor) { return valor.trim().toLowerCase(Locale.ROOT).matches("(gasto|ingreso|compras?|tarea)\\b.*") ? de("anota " + valor.trim().replaceFirst("(?i)^compra\\b", "compras")) : null; }
    /** Dice que guardo algo. Solo se le cree a Productividad. */
    static boolean presume(String s) { return Comandos.limpiar(s).matches(".*\\b(guarde|guardado|guardada|guardo|anote|anotado|anotada|anoto|registre|registrado|registrada|registro|apunte|apuntado|apuntada|agregue|agregado|agregada|ya quedo|queda)\\b.*"); }
    static boolean suena(String s) { String t = Comandos.limpiar(s); return t.matches(".*\\b(guard|anot|apunt|registr|agreg|gast|pag|cobr|gan|ingres)\\w*.*") && cantidad(s.toLowerCase(Locale.ROOT), t); }

    static double valor(String s) {
        if (s.equals("ciento")) return 100;
        if (s.equals("mil")) return 0;
        if (s.equals("uno") || s.equals("una")) return -1;
        for (int i = 1; i < U.length; i++) if (U[i].equals(s)) return i;
        for (int i = 0; i < D.length; i++) if (D[i].equals(s)) return 30 + i * 10;
        for (int i = 0; i < C.length; i++) if (C[i].equals(s)) return (i + 1) * 100;
        return -1;
    }

    /** Que falta para poder guardarlo; vacio si esta completo. */
    String falta() {
        if (tipo.isEmpty()) return montoTexto() + " pesos" + (concepto.isEmpty() ? "" : " de " + concepto) + ". ¿Es gasto o ingreso?";
        if ((tipo.equals("gasto") || tipo.equals("ingreso")) && monto <= 0) return "¿De cuánto fue?";
        if (dinero() && !categoria.isEmpty()) return "";
        if (concepto.isEmpty()) return tipo.equals("gasto") ? "¿En qué fue?" : tipo.equals("ingreso") ? "" : "¿Qué anoto?";
        return "";
    }
    String montoTexto() { return monto == Math.rint(monto) ? String.valueOf((long) monto) : String.format(Locale.ROOT, "%.2f", monto); }
    String resumen() {
        if (tipo.equals("compra")) return "Compras: " + concepto;
        if (tipo.equals("tarea")) return "Tarea: " + concepto;
        if (tipo.equals("nota")) return "Nota: " + (concepto.length() > 50 ? concepto.substring(0, 50).replace('\n', ' ') + "…" : concepto);
        return (tipo.equals("gasto") ? "Gasto" : "Ingreso") + " de " + montoTexto() + " pesos" + (categoria.isEmpty() ? "" : ", en " + categoria) + (concepto.isEmpty() || concepto.equals(categoria) ? "" : ", " + concepto) + (pago.isEmpty() ? "" : ", " + pago);
    }
}

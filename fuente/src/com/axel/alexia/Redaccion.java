package com.axel.alexia;

/** Un WhatsApp que se va dictando. Nunca se envia solo: al decir listo queda escrito y Axel toca enviar. */
public final class Redaccion {
    static final int DICTAR = 0, REVISAR = 1;
    static final String LISTO = "\u0001listo", CANCELADO = "\u0001cancelado";
    final String para, numero, app;
    String texto = "";
    int fase = DICTAR;
    Redaccion(String p, String n, String a) { para = p; numero = n; app = a; }

    private static String frase(String s) { s = s.trim(); return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1); }
    void sumar(String x) { x = x.trim(); texto = texto.isEmpty() ? frase(x) : texto + " " + x; fase = REVISAR; }
    String leer() { return "Escribí: " + texto + ". ¿Lo dejo listo, le agrego o lo cambio?"; }

    /** Lo que se contesta, LISTO, CANCELADO, o null si era otra orden. */
    String oye(String dicho) {
        String t = Comandos.limpiar(dicho);
        if (t.matches("(cancela|cancelar|cancelalo|olvidalo|ya no)( eso| todo| el mensaje| mensaje)?")) return CANCELADO;
        if (fase == DICTAR) { sumar(dicho); return leer(); }
        if (t.matches("(si |ya |asi )*(listo|si|ya|ya esta|esta bien|asi|asi esta bien|asi dejalo|dejalo|dejalo listo|dejalo asi|correcto|perfecto|va|sale|okay|ok|envialo|mandalo|envia|manda|enviar)")) return LISTO;
        if (t.matches("(no|cambialo|cambia|cambia el mensaje|borralo|borra|otra vez|de nuevo|repitelo|corrigelo|corrige|no asi no|esta mal)")) { texto = ""; fase = DICTAR; return "Dime el mensaje de nuevo."; }
        if (t.matches("(lee|leelo|leemelo|leer|como quedo|que dice)")) return leer();
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(?iu)^\\s*(?:alexa,?|alexia,?)?\\s*(?:agr[eé]ga(?:le)?|a[nñ]ade(?:le)?|p[oó]nle|s[uú]male)(?: tambi[eé]n)?(?: que)?(?:[,:]?\\s+(.+))?$").matcher(dicho);
        if (m.matches()) {
            if (m.group(1) == null) { fase = DICTAR; return "¿Qué le agrego?"; }
            sumar(m.group(1));
            return leer();
        }
        if (!Comandos.entender(dicho).tipo.equals(Comandos.CHARLA)) return null;
        return "No le agregué eso. Di: listo, agrega, o cámbialo.";
    }
}

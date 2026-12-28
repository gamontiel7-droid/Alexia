package com.axel.alexia;

import java.util.ArrayList;
import java.util.List;

/** Orientación: unas preguntas sobre lo que te gusta y se te facilita, y con eso te sugiere áreas, aptitudes y trabajos para explorar.
 *  Es una guía para darte ideas, no un diagnóstico. */
final class Orienta {
    // Las seis áreas, en palabras sencillas.
    static final String[] AREA = {"manos", "ideas", "arte", "gente", "negocio", "orden"};
    static final String[] TITULO = {"Manos y oficios", "Ideas y análisis", "Arte y creación", "Gente y trato", "Negocio y ventas", "Orden y organización"};
    static final String[] QUE = {
        "armar, reparar o trabajar con herramientas, máquinas o al aire libre",
        "entender por qué pasan las cosas, resolver problemas, números y datos",
        "dibujar, la música, el diseño, crear y expresarte de forma original",
        "ayudar, enseñar, cuidar y escuchar a la gente",
        "vender, convencer, emprender y tomar la iniciativa",
        "organizar, ordenar, planear y que todo esté claro y en su lugar"};
    static final String[] APTITUD = {
        "habilidad manual, buena coordinación, te fijas en los detalles prácticos",
        "lógica, análisis, curiosidad y paciencia para resolver",
        "creatividad, buen gusto, imaginación",
        "empatía, comunicación, paciencia con la gente",
        "iniciativa, labia, no te da miedo arriesgar",
        "orden, responsabilidad, buena memoria para los detalles"};
    static final String[] TRABAJOS = {
        "mecánico, electricista, técnico, chef, construcción, logística, chofer, mantenimiento",
        "programación, análisis de datos, soporte técnico, finanzas, laboratorio, investigación",
        "diseño gráfico, edición de video, fotografía, música, publicidad, creador de contenido",
        "maestro, enfermería, atención a clientes, recursos humanos, trabajo social, guía",
        "ventas, emprender tu negocio, bienes raíces, marketing, representante, gerencia",
        "administración, contabilidad, inventarios, coordinación, control de calidad, recepción"};
    static final String[] HOBBIES = {
        "bricolaje, mecánica, carpintería, andar en bici o moto, deporte, cocinar, jardín",
        "videojuegos de estrategia, rompecabezas, armar cosas, ajedrez, documentales, ciencia",
        "tocar un instrumento, dibujar o pintar, foto y video, bailar, escribir, manualidades",
        "deportes en equipo, voluntariado, organizar reuniones, juegos de mesa con amigos",
        "emprender un negocito, invertir, coleccionar para vender, retos, conocer gente",
        "coleccionar, planear y optimizar, modelismo, presupuestos, armar rompecabezas"};
    static final String[] VIAJES = {
        "destinos de aventura y naturaleza, rutas en moto o bici, pueblos con artesanías y oficios",
        "museos de ciencia, planetarios, ciudades con historia, lugares de tecnología",
        "ciudades con arte y música, festivales, murales, conciertos y galerías",
        "lugares con mucha vida y convivencia, ferias, pueblos mágicos con gente cálida",
        "ciudades grandes, ferias y mercados, lugares de negocios y emprendimiento",
        "viajes bien planeados, tours organizados, destinos tranquilos y ordenados"};

    // Las preguntas: cada una suma a un área. valor 0..2 (no / más o menos / sí).
    static final int[] DE = {0, 0, 1, 1, 2, 2, 3, 3, 4, 4, 5, 5};
    static final String[] PREGUNTA = {
        "¿Te late armar, reparar o trabajar con tus manos y herramientas?",
        "¿Disfrutas trabajar al aire libre o con máquinas?",
        "¿Te gusta investigar por qué pasan las cosas y resolver problemas?",
        "¿Te llevas bien con los números, los datos y analizar?",
        "¿Te gusta dibujar, la música, diseñar o crear cosas?",
        "¿Te sale expresarte de forma original y creativa?",
        "¿Disfrutas ayudar, enseñar o cuidar a la gente?",
        "¿Se te da escuchar y apoyar a los demás?",
        "¿Te late vender, convencer o llevar un negocio?",
        "¿Tomas la iniciativa y no te da miedo arriesgarte?",
        "¿Te gusta ordenar, organizar y seguir un plan?",
        "¿Te sientes bien cuando todo está claro y en su lugar?"};

    /** Suma los puntos por área. respuestas: 0,1,2 por cada pregunta. */
    static int[] puntos(int[] r) {
        int[] s = new int[AREA.length];
        for (int i = 0; i < PREGUNTA.length && i < r.length; i++) s[DE[i]] += Math.max(0, Math.min(2, r[i]));
        return s;
    }
    /** Las áreas de mayor a menor, solo las que tienen algo. */
    static List<Integer> orden(int[] s) {
        List<Integer> l = new ArrayList<Integer>();
        for (int i = 0; i < s.length; i++) l.add(i);
        for (int i = 0; i < l.size(); i++) for (int j = i + 1; j < l.size(); j++) if (s[l.get(j)] > s[l.get(i)]) { int t = l.get(i); l.set(i, l.get(j)); l.set(j, t); }
        return l;
    }
    /** El texto del resultado: tus áreas fuertes, aptitudes y trabajos para explorar. gustos: tu música, para el toque personal. */
    static String resultado(int[] s, List<String> gustos) {
        List<Integer> o = orden(s);
        if (s[o.get(0)] == 0) return "Contesta las preguntas y te digo por dónde van tus aptitudes.";
        StringBuilder t = new StringBuilder("Esto busca tu POTENCIAL (lo que de verdad va contigo), no solo lo que haces hoy. Es una guía, no algo definitivo.\n\nTu área y tu potencial:\n");
        int fuertes = s[o.get(1)] >= s[o.get(0)] - 2 ? 3 : 2; // si están parejas, muestra 3
        for (int k = 0; k < fuertes && k < o.size() && s[o.get(k)] > 0; k++) {
            int a = o.get(k);
            t.append("\n").append(k + 1).append(") ").append(TITULO[a]).append("\n");
            t.append("   Te mueve: ").append(QUE[a]).append(".\n");
            t.append("   Aptitudes: ").append(APTITUD[a]).append(".\n");
            t.append("   Trabajos para explorar: ").append(TRABAJOS[a]).append(".\n");
            t.append("   Hobbies que te latirían: ").append(HOBBIES[a]).append(".\n");
            t.append("   Viajes y lugares: ").append(VIAJES[a]).append(".\n");
        }
        if (gustos != null && !gustos.isEmpty()) t.append("\nTu música (").append(Gustos.unir(gustos.subList(0, Math.min(3, gustos.size())))).append(") es parte de tus hábitos de hoy; dice qué te hace sentir, pero no manda sobre tu potencial.");
        t.append("\n\nOjo: muchas veces hacemos lo que hacemos por el ambiente en el que nacimos o estamos, no por lo que de verdad va con nosotros. Esto apunta a tu POTENCIAL, aunque todavía no lo hayas desarrollado. Si algo de aquí te movió, vale la pena explorarlo, aunque hoy hagas otra cosa.");
        return t.toString();
    }
    private Orienta() { }
}

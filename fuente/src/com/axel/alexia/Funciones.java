package com.axel.alexia;

import java.util.Arrays;
import java.util.List;

/** Las funciones divididas, para activarle a cada familiar solo lo que ocupa. El telefono del dueño las tiene todas. */
final class Funciones {
    static final String[][] TODAS = {
        {"musica", "Música", "Poner canciones, pausar y cambiar"}, {"dj", "DJ", "Mezcla, toma peticiones y presenta canciones"}, {"mapas", "Mapas y rutas", "Llevarte a un lugar o al más cercano"}, {"buscar", "Buscar y platicar", "Preguntas, búsquedas en internet y plática"},
        {"avatar", "Personaje", "Elegirlo, diseñarlo y verlo bailar"}, {"traductor", "Traductor", "Traducir pláticas"}, {"alarmas", "Alarmas y recordatorios", "Con aviso antes de la hora"}, {"notas", "Notas", "De voz, escritas y tickets"}, {"calendario", "Calendario y pendientes", "Fechas, tareas, compras y cuentas, dentro de la app"},
        {"datos", "Medidor de datos", "Mide el consumo, avisa si no hay WiFi y conecta redes conocidas"}, {"agua", "Agua y caminar", "Recuerda tomar agua y moverse, con meta de vasos y de pasos"}, {"orienta", "Orientación", "Preguntas para descubrir aptitudes y trabajos que podrían gustarle"}, {"camara", "Cámara", "Fotos, video y “¿qué es esto?”"}, {"libros", "Audiolibros", "Oír libros gratis"}, {"mensajes", "Llamadas y WhatsApp", "Marcar y dictar mensajes"}, {"telefonos", "Encontrar teléfonos", "Hacerlo sonar o ver dónde quedó"},
        {"ubicacion", "Recibir direcciones", "Con código, enlace o Bluetooth"}, {"emergencia", "Emergencia", "Frase y botón de auxilio"}, {"estereo", "Estéreo del auto", "Controlar desde Alexia Estéreo"}, {"productividad", "Productividad", "Mandar gastos y tareas a esa app"}};
    static final List<String> BASE = Arrays.asList("musica", "mapas", "buscar", "avatar", "traductor", "alarmas", "notas", "calendario");
    static String nombre(String id) { for (String[] x : TODAS) if (x[0].equals(id)) return x[1]; return id; }
    static String que(String id) { for (String[] x : TODAS) if (x[0].equals(id)) return x[2]; return ""; }

    /** De que funcion es lo que pidio; vacio si es de lo comun (volumen, hora, cancelar). */
    static String de(String dicho, Comandos.Orden o) {
        String t = Comandos.limpiar(dicho), k = o.tipo;
        if (k.matches("LLAMAR|MENSAJE|LEER|RESPONDER|LLAMADAS")) return "mensajes";
        if (k.equals("EMERGENCIA")) return "emergencia";
        if (k.equals(Comandos.BUSCAME) || k.equals(Comandos.BUSCA_OTRO)) return "telefonos";
        if (k.equals(Comandos.TRADUCE)) return "traductor";
        if (k.equals(Comandos.GRABA) || k.equals(Comandos.FOTO) || k.equals(Comandos.CAMARA) || k.equals(Comandos.MIRA)) return "camara";
        if (t.matches(".*\\b(?:cuantos? datos|mis datos|consumo de datos|datos (?:llevo|gaste|me quedan)|wifi)\\b.*")) return "datos";
        if (!Bienestar.orden(dicho).isEmpty()) return "agua";
        if (t.matches(".*\\b(?:test de orientacion|orientacion vocacional|que (?:trabajo|empleo|carrera) me conviene|para que soy bueno|que se me da|que aptitudes tengo)\\b.*")) return "orienta";
        if (t.matches(".*\\bproductividad\\b.*")) return "productividad";
        if (Traje.orden(dicho) != null) return "avatar";
        if (!Cercano.de(dicho).isEmpty()) return "mapas";
        if (Pendientes.pregunta(dicho) != null) return "calendario";
        Pedido p = Pedido.de(dicho);
        if (p != null) return p.tipo.matches("libro|seguir_libro|mis_libros") ? "libros" : p.tipo.matches("grabar|nota|mis_notas") ? "notas" : p.tipo.matches("ticket|comprar") ? "camara" : p.tipo.equals("lugares") ? "mapas" : "buscar";
        if (Cita.de(dicho, java.util.Calendar.getInstance(), false) != null) return "alarmas";
        if (Anotar.de(dicho) != null) return "calendario";
        if (k.equals(Comandos.DJ_SI) || k.equals(Comandos.REMIX) || k.equals(Comandos.DJ_SPOTIFY)) return "dj";
        if (k.equals(Comandos.WAZE) || k.equals(Comandos.MAPS)) return "mapas";
        if (k.equals(Comandos.PONER) || k.equals(Comandos.MIS_GUSTOS) || k.equals(Comandos.PARECIDAS)) return "musica";
        if (k.equals(Comandos.BUSCAR) || k.equals(Comandos.PLATICA) || k.equals(Comandos.CHARLA)) return "buscar";
        return "";
    }
    /** Que tarjeta de los ajustes es de que funcion. Las que no estan aqui son de todos. */
    static String deTarjeta(String t) {
        String[][] x = {{"Diseñar mi asistente", "avatar"}, {"Seguridad", "emergencia"}, {"Encontrar mis teléfonos", "telefonos"}, {"Buscador", "buscar"}, {"Notas de voz y tickets", "notas"}, {"Audiolibros gratis", "libros"}, {"Alarmas y recordatorios", "alarmas"}, {"Conectar Spotify", "musica"}, {"Con qué app oigo música", "musica"}, {"Anotar en Productividad", "productividad"},
            {"Recibir una dirección con un código", "ubicacion"}, {"Direcciones entre teléfonos", "ubicacion"}, {"Llamadas y WhatsApp", "mensajes"}, {"Control en el estéreo", "estereo"}, {"Que el DJ una las canciones", "dj"}, {"Cámara y traductor", "traductor"}, {"Datos y WiFi", "datos"}, {"Agua y caminar", "agua"}, {"¿Qué se me da?", "orienta"}, {"Calendario y pendientes", "calendario"}};
        for (String[] y : x) if (y[0].equals(t)) return y[1];
        return "";
    }
    private Funciones() { }
}

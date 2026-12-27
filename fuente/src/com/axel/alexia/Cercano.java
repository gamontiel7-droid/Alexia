package com.axel.alexia;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** "Vamos al BBVA mas cercano": saca que lugar, y de los que hay escoge el que queda mas cerca. */
final class Cercano {
    private static final String IR = "(?:llevame|llevanos|navega|vamos|vamonos|vayamos|quiero ir|necesito ir|tengo que ir|hay que ir|como llego|como me voy|(?:pon|ponme|dame|traza|trazame|marca) (?:la |una )?ruta|ruta|abre (?:el )?waze (?:y |para )?(?:llevame|vamos|ir)?)", MAS = "mas (?:cercan[oa]s?|cerca|proxim[oa]|cerquita)(?: (?:de aqui|a mi|de mi|que haya|que encuentres|que este))?", AQUI = "(?:cerca|cercan[oa]|cerquita|aqui cerca|por aqui|que este cerca|que quede cerca)(?: de (?:aqui|mi))?";
    /** De estos hay en todos lados: si no dice cual, va al mas cercano. */
    private static final String MUCHOS = "bbva|bancomer|banamex|citibanamex|santander|banorte|hsbc|scotiabank|banco azteca|inbursa|cajero(?: automatico)?|banco|oxxo|seven(?: eleven)?|7 ?eleven|circulo k|farmacias?|farmacia (?:del ahorro|guadalajara|similares|san pablo|benavides)|gasolinera|gasolineria|gas|pemex|walmart|bodega aurrera|aurrera|soriana|chedraui|costco|sams|la comer|coppel|elektra|telcel|mcdonald ?s|burger king|starbucks|little caesars|dominos|autozone|hospital|clinica|baño|bano|estacionamiento|vulcanizadora|llantera|taller mecanico|taller|super|supermercado|tienda|panaderia|tortilleria|tintoreria|papeleria|metro|estacion del metro|parque|iglesia|gimnasio|correos|verificentro|autolavado|car ?wash";

    static String de(String dicho) {
        String t = Comandos.limpiar(dicho).replaceAll(" (?:en|con|por) (?:el )?(?:waze|maps|google maps)$", "");
        String a = "(?: (?:a|al|hacia|hasta|para))?(?: (?:el|la|los|las|un|una|algun|alguna))? ";
        String[] r = {IR + a + "(.+?) (?:que (?:este|quede) )?" + MAS, IR + a + "(.+?) " + AQUI, IR + " (?:a |al )?(?:la |el |lo )?" + MAS + " (?:de )?(.+)", IR + a + "(" + MUCHOS + ")", "(?:quiero|necesito) (?:el|la|un|una) (.+?) " + MAS + " (?:y )?(?:llevame|vamos|abre waze|en waze)"};
        for (String x : r) { Matcher m = Pattern.compile(x).matcher(t); if (m.matches()) { String q = m.group(1).replaceAll("^(?:(?:el|la|los|las|un|una|algun|alguna|lugar(?: de| donde| para)?) )+(?=.)", "").replaceAll(" (?:que|que este|que quede)$", "").trim(); if (q.length() > 1 && !q.matches("lugar|sitio|algo|mi casa|casa|mi trabajo|trabajo")) return q; } }
        return "";
    }

    static double km(double la, double lo, double a, double o) { double r = Math.PI / 180, y = (a - la) * r, x = (o - lo) * r, s = Math.pow(Math.sin(y / 2), 2) + Math.cos(la * r) * Math.cos(a * r) * Math.pow(Math.sin(x / 2), 2); return 12742 * Math.asin(Math.sqrt(s)); }
    /** De la lista de Google [[nombre, lat, lon]...], el mas cercano que si sea lo que pidio. null si no hay. */
    static Lugar elegir(String lista, String que, String punto) {
        try {
            String[] p = punto.split(",");
            double la = Double.parseDouble(p[0]), lo = Double.parseDouble(p[1]);
            JSONArray l = new JSONArray(lista);
            Lugar mejor = null, suyo = null; double d1 = 1e9, d2 = 1e9;
            for (int i = 0; i < l.length(); i++) {
                JSONArray x = l.getJSONArray(i);
                double a = x.getDouble(1), o = x.getDouble(2), d = km(la, lo, a, o);
                if (d > 60) continue;
                Lugar u = new Lugar(); u.nombre = x.getString(0); u.punto = String.format(java.util.Locale.US, "%.6f,%.6f", a, o); u.km = d;
                if (d < d1) { d1 = d; mejor = u; }
                if (parecido(u.nombre, que) && d < d2) { d2 = d; suyo = u; }
            }
            return suyo != null ? suyo : mejor;
        } catch (Exception e) { return null; }
    }
    /** El nombre trae lo que pidio: asi un anuncio de otra marca no gana por estar mas cerca. */
    static boolean parecido(String nombre, String que) {
        String n = " " + Comandos.limpiar(nombre) + " ";
        for (String w : Comandos.limpiar(que).split(" ")) if (w.length() > 2 && !w.matches("del|las|los|para|con") && !n.contains(w.length() > 5 ? w.substring(0, w.length() - 1) : " " + w)) return false;
        return true;
    }
    static String distancia(double km) { return km < 1 ? Math.max(1, Math.round(km * 10)) * 100 + " metros" : String.format(java.util.Locale.US, "%.1f", km).replaceAll("\\.0$", "") + " kilómetros"; }
    /** Lee los lugares que Google ya puso en la lista. */
    static final String LISTA = "(function(){try{var r=[],l=document.querySelectorAll('[role=feed] a[href*=\"/maps/place/\"]');for(var i=0;i<l.length;i++){var h=/!3d(-?\\d+\\.\\d+)!4d(-?\\d+\\.\\d+)/.exec(l[i].href);if(h)r.push([l[i].getAttribute('aria-label')||'',+h[1],+h[2]])}return r}catch(e){return []}})()";
    private Cercano() { }
}

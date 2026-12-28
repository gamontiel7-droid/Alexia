package com.axel.alexia;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Lugares con su punto exacto, del mapa libre OpenStreetMap: asi la ruta sale sola, sin elegir en la pantalla. */
final class Sitios {
    static String CASA = "https://nominatim.openstreetmap.org/search";
    /** "Una farmacia" no es un nombre, es una clase de lugar. */
    static String clase(String q) {
        String t = Comandos.limpiar(q).replaceAll("^(?:un|una|el|la|los|las|algun|alguna) ", "");
        String[][] c = {{"gasolineras?|gasolinerias?|gas", "[amenity=fuel]"}, {"farmacias?", "[amenity=pharmacy]"}, {"cajeros?(?: automaticos?)?", "[amenity=atm]"}, {"bancos?", "[amenity=bank]"}, {"hospital(?:es)?|urgencias", "[amenity=hospital]"}, {"restaurantes?|comida|lugar para comer", "[amenity=restaurant]"}, {"cafes?|cafeterias?", "[amenity=cafe]"}, {"estacionamientos?", "[amenity=parking]"}, {"hotel(?:es)?", "[tourism=hotel]"}, {"supermercados?|super", "[shop=supermarket]"}, {"tiendas?|tienda de conveniencia", "[shop=convenience]"}, {"gimnasios?|gym", "[leisure=fitness_centre]"}, {"escuelas?", "[amenity=school]"}, {"parques?", "[leisure=park]"}, {"baños?(?: publicos?)?", "[amenity=toilets]"}, {"taller(?:es)?(?: mecanicos?)?|mecanicos?", "[shop=car_repair]"}, {"iglesias?", "[amenity=place_of_worship]"}, {"cines?", "[amenity=cinema]"}, {"tortillerias?", "[shop=tortilla]"}, {"panaderias?", "[shop=bakery]"}, {"lavanderias?", "[shop=laundry]"}, {"papelerias?", "[shop=stationery]"}, {"ferreterias?", "[shop=hardware]"}, {"veterinarias?|veterinarios?", "[amenity=veterinary]"}};
        for (String[] x : c) if (t.matches(x[0])) return x[1];
        return "";
    }
    /** Del mas cercano al mas lejano. km: hasta donde buscar. */
    static List<Lugar> cerca(String que, double la, double lo, double[] km) throws Exception {
        String cl = clase(que), q = cl.isEmpty() ? que : cl;
        List<Lugar> r = new ArrayList<Lugar>();
        for (int i = 0; i < km.length && r.isEmpty(); i++) {
            if (i > 0) Thread.sleep(1100); // una por segundo, como lo piden
            double dy = km[i] / 111, dx = km[i] / (111 * Math.cos(Math.toRadians(la)));
            String u = CASA + "?format=jsonv2&limit=25&accept-language=es&countrycodes=mx&bounded=1&viewbox=" + String.format(Locale.US, "%.5f,%.5f,%.5f,%.5f", lo - dx, la + dy, lo + dx, la - dy) + "&q=" + URLEncoder.encode(q, "UTF-8");
            r = leer(pedir(u), cl.isEmpty() ? que : "", la, lo);
        }
        return r;
    }
    static List<Lugar> leer(String json, String que, double la, double lo) throws Exception {
        JSONArray l = new JSONArray(json); List<Lugar> r = new ArrayList<Lugar>();
        for (int i = 0; i < l.length(); i++) {
            JSONObject x = l.getJSONObject(i); double a = x.optDouble("lat"), o = x.optDouble("lon"); String n = x.optString("name"), d = x.optString("display_name");
            if (Double.isNaN(a) || Double.isNaN(o)) continue;
            if (!que.isEmpty() && !Cercano.parecido(n + " " + d, que)) continue;
            Lugar u = new Lugar(); String[] p = d.split(", ");
            u.nombre = !n.isEmpty() ? n : p[0]; u.calle = calle(d, u.nombre); u.punto = String.format(Locale.US, "%.6f,%.6f", a, o); u.km = Cercano.km(la, lo, a, o);
            boolean ya = false; for (Lugar z : r) if (z.nombre.equals(u.nombre) && Math.abs(z.km - u.km) < .06) ya = true; // el cajero y el banco del mismo lugar
            if (!ya) r.add(u);
        }
        Collections.sort(r, new Comparator<Lugar>() { @Override public int compare(Lugar x, Lugar y) { return Double.compare(x.km, y.km); } });
        return r;
    }
    /** "BBVA, 49, Calle República de Brasil, Centro, …": se dice la calle, para saber cual es. */
    private static String calle(String d, String nombre) { for (String p : d.split(", ")) if (!p.equals(nombre) && !p.matches("[\\d\\s-]+[A-Za-z]?") && p.length() > 3) return p; return ""; }
    /** "La segunda", "dos", "otro": cual de las que se dijeron. -1 no es eso, -2 la que sigue. */
    static int cual(String dicho, int cuantos) {
        String t = Comandos.limpiar(dicho).replaceAll("^(?:a |al |vamos a |llevame a |quiero |mejor |pues )+", "").replaceAll(" (?:por favor|porfa|opcion)$", "");
        String[] n = {"(?:el |la |numero |opcion )*(?:uno|1|primer[oa]?)", "(?:el |la |numero |opcion )*(?:dos|2|segund[oa])", "(?:el |la |numero |opcion )*(?:tres|3|tercer[oa]?)", "(?:el |la |numero |opcion )*(?:cuatro|4|cuart[oa])"};
        for (int i = 0; i < Math.min(cuantos, n.length); i++) if (t.matches(n[i])) return i;
        return t.matches("(?:otr[oa]|es[ea] no|no es[ea]|es[ea] no es|el siguiente|la siguiente|busca otr[oa]|dame otr[oa]|otr[oa] (?:sucursal|lugar|opcion|mas))(?: .{0,12})?") ? -2 : -1;
    }
    private static String pedir(String u) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(u).openConnection();
        try {
            c.setConnectTimeout(6000); c.setReadTimeout(9000); c.setRequestProperty("User-Agent", "Alexia/2 (asistente personal; github.com/gamontiel7-droid/Alexia)");
            if (c.getResponseCode() != 200) throw new java.io.IOException("codigo " + c.getResponseCode());
            InputStream in = c.getInputStream(); ByteArrayOutputStream b = new ByteArrayOutputStream(); byte[] x = new byte[8192]; int n; while ((n = in.read(x)) > 0 && b.size() < 400000) b.write(x, 0, n); return b.toString("UTF-8");
        } finally { c.disconnect(); }
    }
    private Sitios() { }
}

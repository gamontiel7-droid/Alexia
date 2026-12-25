package com.axel.alexia;
import java.lang.reflect.Method;
/** Lo que arma el telefono contra lo que entiende la app del estereo. */
public class PruebaMapas { static int b, t;
  static void ver(String n, Object a, Object e) { t++; if (e.equals(a)) b++; else System.out.println("MAL " + n + "\n  dio  " + a + "\n  debe " + e); }
  static String alla(String d) throws Exception { Method m = Class.forName("com.axel.alexia.estereo.Mapas").getDeclaredMethod("leer", String.class); m.setAccessible(true); String[] r = (String[]) m.invoke(null, d); return r == null ? "null" : r[0] + " " + r[1]; }
  static String otra(String d) throws Exception { Class<?> c = Class.forName("com.axel.alexia.estereo.Mapas"); Method m = c.getDeclaredMethod("leer", String.class), o = c.getDeclaredMethod("otra", String[].class); m.setAccessible(true); o.setAccessible(true); String[] r = (String[]) o.invoke(null, (Object) m.invoke(null, d)); return r == null ? "null" : r[0] + " " + r[1]; }
  public static void main(String[] a) throws Exception {
    double[] p = {19.432608, -99.133209};
    ver("waze con punto", alla(Mapas.enlace(false, "zocalo", p)), "com.waze https://waze.com/ul?ll=19.432608,-99.133209&navigate=yes");
    ver("waze sin punto", alla(Mapas.enlace(false, "taquería el güero", null)), "com.waze https://waze.com/ul?q=taquer%C3%ADa%20el%20g%C3%BCero&navigate=yes");
    ver("waze casa", alla(Mapas.enlace(false, "mi casa", null)), "com.waze https://waze.com/ul?favorite=home&navigate=yes");
    ver("google", alla(Mapas.enlace(true, "Reforma 222, CDMX", null)), "com.google.android.apps.maps google.navigation:q=Reforma%20222%2C%20CDMX");
    ver("google aqui", Mapas.paraAbrir(Mapas.enlace(true, "zocalo", null)), "google.navigation:q=zocalo");
    ver("compartida a google", alla(Mapas.preferido("https://waze.com/ul?ll=19.4,-99.1&navigate=yes", true)), "com.google.android.apps.maps google.navigation:q=19.4%2C-99.1");
    ver("sin waze usa google", otra(Mapas.enlace(false, "zocalo", p)), "com.google.android.apps.maps google.navigation:q=19.432608,-99.133209");
    ver("sin google usa waze", otra(Mapas.preferido("https://waze.com/ul?ll=19.4,-99.1&navigate=yes", true)), "com.waze https://waze.com/ul?ll=19.4%2C-99.1&navigate=yes");
    ver("otra pagina", alla("https://malo.example/ul?ll=1,2"), "null");
    ver("google raro", alla("https://www.google.com/maps/dir/?api=1&destination=a;b"), "null");
    System.out.println(b + " de " + t + " bien"); } }

package com.axel.alexia.estereo;
import com.axel.alexia.Comandos;
public class PruebaSolo { static int b, t; static void ver(String n, Object a, Object e) { t++; if (e.equals(a)) b++; else System.out.println("MAL " + n + ": " + a); }
 static String va(String l, boolean g) { String[] r = Mapas.leer(Mapas.enlace(l, g)); return r[0] + " " + r[1]; }
 public static void main(String[] a) throws Exception {
  ver("maps", va("Reforma 222, CDMX", true), "com.google.android.apps.maps google.navigation:q=Reforma%20222%2C%20CDMX"); ver("waze", va("Zócalo", false), "com.waze https://waze.com/ul?q=Z%C3%B3calo&navigate=yes");
  ver("rapida", Senal.calificar(204, 200), Senal.BUENA); ver("lenta", Senal.calificar(204, 3000), Senal.LENTA); ver("portal que pide entrar", Senal.calificar(200, 100), Senal.SIN); ver("rojo", Senal.color(Senal.SIN), 0xFFFF4D4D); ver("verde", Senal.color(Senal.BUENA), 0xFF2ED573);
  String[][] c = {{"pon cumbias", "PONER:cumbias"}, {"llévame al Zócalo", "WAZE:zocalo"}, {"siguiente", "SIGUIENTE"}, {"abre Spotify", "ABRIR:spotify"}, {"abre productividad", "ABRIR:productividad"}, {"pausa", "PAUSA"}}; for (String[] x : c) ver(x[0], Comandos.entender(x[0]).toString(), x[1]);
  Senal.medir(false, 1); ver("sin red", Senal.estado, Senal.SIN);
  System.out.println(b + " de " + t + " bien"); } }

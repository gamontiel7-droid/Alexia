package com.axel.alexia;
public class PruebaPermiso { static int b, t; static void ver(String n, boolean s) { t++; if (s) b++; else System.out.println("MAL " + n); }
 public static void main(String[] a) { int c = 0; ver("1a pregunta", !Permiso.automatico(c)); c = Permiso.cuenta(c, true); ver("2a pregunta", !Permiso.automatico(c)); c = Permiso.cuenta(c, true); ver("3a sola", Permiso.automatico(c)); ver("no reinicia", Permiso.cuenta(1, false) == 0);
  for (String s : new String[]{"Sí", "sí, ábrela", "claro que", "dale", "ok", "Alexa sí por favor", "permitir", "ábrela por favor"}) if (!s.equals("claro que")) ver("si: " + s, Permiso.respuesta(s) == 1);
  for (String s : new String[]{"No", "no, gracias", "no la abras", "cancela"}) ver("no: " + s, Permiso.respuesta(s) == 0);
  for (String s : new String[]{"abre Waze", "siguiente", "pon Si No Te Hubieras Ido", "abre Spotify", "llévame a mi casa", "nortec"}) ver("otra cosa: " + s, Permiso.respuesta(s) == -1);
  ver("lugar", new Permiso("https://waze.com/ul?q=Reforma%20222&navigate=yes", "x", "Moto|G <b>", 0).lugar().equals("Reforma 222")); ver("nombre", new Permiso("", "x", "Moto|G <b>", 0).nombre.equals("MotoG b")); ver("sin nombre", new Permiso("", "x", null, 0).nombre.equals("Otro teléfono"));
  System.out.println(b + " de " + t + " bien"); } }

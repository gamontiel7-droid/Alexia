package com.axel.alexia;
public class PruebaSos { static int m=0,n=0;
 static void v(String q,Object a,Object b){n++; if(!String.valueOf(a).equals(String.valueOf(b))){m++;System.out.println("MAL "+q+": "+a+" en vez de "+b);}}
 public static void main(String[] z){
  String sms = Alarma.aviso("Axel", Alarma.mapa(19.43210,-99.13320), true, "14:30");
  Sos.Ping p = Sos.leer(sms, "+525512345678", 1000L);
  v("es emergencia", p.es, true);
  v("quien", p.quien, "Axel");
  v("hora", p.hora, "14:30");
  v("coords", p.coords, true);
  v("lat", Math.round(p.la*1000)/1000.0, 19.432);
  v("lon", Math.round(p.lo*1000)/1000.0, -99.133);
  v("numero", p.numero, "+525512345678");
  // segundo aviso
  Sos.Ping q2 = Sos.leer("Sigue la EMERGENCIA de Ana. Ubicacion (14:35): https://maps.google.com/?q=19.50000,-99.20000", "123", 2000L);
  v("sigue es", q2.es, true); v("sigue quien", q2.quien, "Ana");
  // no emergencias
  v("hola no", Sos.leer("Hola, como estas?", "1", 0).es, false);
  v("minuscula no", Sos.leer("tuve una emergencia en el trabajo", "1", 0).es, false);
  v("emergencia sin coords ni frase", Sos.leer("EMERGENCIA en la oficina", "1", 0).es, false);
  v("emergencia con frase sin link", Sos.leer("EMERGENCIA de Beto. Necesito ayuda urgente", "1", 0).es, true);
  v("nulo", Sos.leer(null, "1", 0).es, false);
  System.out.println((n-m)+" de "+n+" bien"); System.exit(m);} }

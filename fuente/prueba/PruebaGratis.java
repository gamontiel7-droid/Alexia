package com.axel.alexia;
import java.util.*;
public class PruebaGratis { static int m=0,n=0;
 static void v(String q,Object a,Object b){n++; if(!String.valueOf(a).equals(String.valueOf(b))){m++;System.out.println("MAL "+q+": "+a+" en vez de "+b);}}
 static Gratis.Red r(String s,int nv){return new Gratis.Red(s,nv);}
 public static void main(String[] z){
  // Abiertas vs con candado
  v("abierta simple",Gratis.abierta("[ESS]"),true);
  v("abierta wps",Gratis.abierta("[ESS][WPS]"),true);
  v("owe abierta",Gratis.abierta("[OWE][ESS]"),true);
  v("wpa2 cerrada",Gratis.abierta("[WPA2-PSK-CCMP][ESS]"),false);
  v("wpa3 cerrada",Gratis.abierta("[WPA3-SAE][ESS]"),false);
  v("wep cerrada",Gratis.abierta("[WEP][ESS]"),false);
  v("eap cerrada",Gratis.abierta("[WPA2-EAP-CCMP][ESS]"),false);
  v("nulo abierta",Gratis.abierta(null),true);
  // Mejores: por señal, sin repetir ni vacias, tope
  List<Gratis.Red> l=new ArrayList<Gratis.Red>();
  l.add(r("Lejos",-85)); l.add(r("Cerca",-40)); l.add(r("Media",-60)); l.add(r("Cerca",-42)); l.add(r("",-30)); l.add(r("<unknown ssid>",-20));
  List<String> mej=Gratis.mejores(l,5);
  v("mejor primero",mej.get(0),"Cerca");
  v("orden",mej.toString(),"[Cerca, Media, Lejos]");
  v("sin repetir",mej.size(),3);
  List<Gratis.Red> muchas=new ArrayList<Gratis.Red>();
  for(int i=0;i<9;i++) muchas.add(r("Red"+i,-i));
  v("tope 5",Gratis.mejores(muchas,5).size(),5);
  v("comillas fuera",Gratis.mejores(Arrays.asList(r("\"MiRed\"",-50)),5).get(0),"MiRed");
  System.out.println((n-m)+" de "+n+" bien"); System.exit(m);} }

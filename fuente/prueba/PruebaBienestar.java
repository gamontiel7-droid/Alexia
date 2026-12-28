package com.axel.alexia;
public class PruebaBienestar { static int m=0,n=0;
 static void v(String q,Object a,Object b){n++; if(!String.valueOf(a).equals(String.valueOf(b))){m++;System.out.println("MAL "+q+": "+a+" en vez de "+b);}}
 public static void main(String[] z){
  v("ya tome agua",Bienestar.orden("ya tomé agua"),"tomar|1");
  v("me tome un vaso",Bienestar.orden("me tomé un vaso de agua"),"tomar|1");
  v("tome dos vasos",Bienestar.orden("tomé dos vasos"),"tomar|2");
  v("apunta un vaso",Bienestar.orden("apúntame un vaso"),"tomar|1");
  v("ya me hidrate",Bienestar.orden("ya me hidraté"),"tomar|1");
  v("cuanta agua",Bienestar.orden("cuánta agua llevo"),"cuanta");
  v("cuantos vasos",Bienestar.orden("cuántos vasos llevo"),"cuanta");
  v("cuantos pasos",Bienestar.orden("cuántos pasos llevo"),"pasos");
  v("como voy de pasos",Bienestar.orden("cómo voy de pasos"),"pasos");
  v("nada musica",Bienestar.orden("pon música alegre"),"");
  v("nada hora",Bienestar.orden("qué hora es"),"");
  v("litros 250",Bienestar.litros(250),"250 ml");
  v("litros 2000",Bienestar.litros(2000),"2 litros");
  v("litros 1500",Bienestar.litros(1500),"1.5 litros");
  System.out.println((n-m)+" de "+n+" bien"); System.exit(m);} }

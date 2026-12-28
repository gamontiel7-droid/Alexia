package com.axel.alexia;
import java.util.*;
public class PruebaOrienta { static int m=0,n=0;
 static void v(String q,Object a,Object b){n++; if(!String.valueOf(a).equals(String.valueOf(b))){m++;System.out.println("MAL "+q+": "+a+" en vez de "+b);}}
 public static void main(String[] z){
  int[] r=new int[12];
  // todo "gente" (preguntas 6 y 7, área 3) al máximo
  r[6]=2; r[7]=2;
  int[] s=Orienta.puntos(r);
  v("gente suma", s[3], 4);
  v("manos cero", s[0], 0);
  List<Integer> o=Orienta.orden(s);
  v("primero gente", o.get(0), 3);
  String res=Orienta.resultado(s, new ArrayList<String>());
  v("menciona gente", res.contains("Gente y trato"), true);
  // vacío
  v("vacio pide contestar", Orienta.resultado(new int[6], null).startsWith("Contesta"), true);
  // arte fuerte + música
  int[] r2=new int[12]; r2[4]=2; r2[5]=2; int[] s2=Orienta.puntos(r2);
  v("arte primero", Orienta.orden(s2).get(0), 2);
  v("menciona musica", Orienta.resultado(s2, Arrays.asList("rock","cumbia")).contains("música"), true);
  System.out.println((n-m)+" de "+n+" bien"); System.exit(m);} }

package com.axel.alexia;
import java.util.*;
public class PruebaOrden { static int m=0; static void v(String q,Object a,Object b){ if(!a.equals(b)){m++;System.out.println("MAL "+q+" -> "+a);} }
 public static void main(String[] z){ List<String> t=Arrays.asList("A","B","C","D");
 v("sin guardar",Orden.aplicar(t,""),t); v("nulo",Orden.aplicar(t,null),t); v("guardado",Orden.aplicar(t,"D\nB\nA\nC"),Arrays.asList("D","B","A","C"));
 v("nuevo junto a su vecino",Orden.aplicar(t,"D\nA\nC"),Arrays.asList("D","A","B","C")); v("nuevo primero",Orden.aplicar(t,"D\nC\nB"),Arrays.asList("A","D","C","B")); v("uno quitado",Orden.aplicar(t,"X\nD\nC\nB\nA"),Arrays.asList("D","C","B","A")); v("repetido",Orden.aplicar(t,"B\nB\nA\nC\nD").size(),4);
 List<String> l=new ArrayList<>(t); Orden.mover(l,2,0); v("arriba",l,Arrays.asList("C","A","B","D")); Orden.mover(l,0,1); v("bajar",l,Arrays.asList("A","C","B","D")); Orden.mover(l,3,4); Orden.mover(l,0,-1); v("orillas",l,Arrays.asList("A","C","B","D")); v("ida y vuelta",Orden.aplicar(t,Orden.guardar(l)),l);
 System.out.println(m==0?"BIEN PruebaOrden 11/11":"FALLAS "+m); } }

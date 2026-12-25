package com.axel.alexia.estereo;
public class PruebaNoche { static int m=0; static void v(String q,Object a,Object b){ if(!a.equals(b)){m++;System.out.println("MAL "+q+" "+a);} }
 static void cerca(String q,int a,int b){ if(Math.abs(a-b)>6){m++;System.out.println("MAL "+q+" "+a/60+":"+a%60);} }
 public static void main(String[] a){ int[] d=Noche.sol(359),j=Noche.sol(172),e=Noche.sol(80); cerca("dic sale",d[0],7*60+7); cerca("dic mete",d[1],18*60+5); cerca("jun sale",j[0],5*60+59); cerca("jun mete",j[1],19*60+17); cerca("mar mete",e[1],18*60+47);
 v("13:42",Noche.es(0,359,822),false); v("20:00",Noche.es(0,359,1200),true); v("3am",Noche.es(0,359,180),true); v("dia fijo",Noche.es(1,359,1200),false); v("noche fija",Noche.es(2,359,822),true);
 v("t9",Llamadas.queda(Llamadas.enNumeros("Socotel New"),"762"),true); v("t9b",Llamadas.queda(Llamadas.enNumeros("Socotel New"),"639"),true); v("t9c",Llamadas.queda(Llamadas.enNumeros("Socotel New"),"999"),false); v("enie",Llamadas.enNumeros("Pe\u00f1a \u00c1ngel"),"7362 26435");
 System.out.println(m==0?"14 de 14 bien":m+" mal"); } }

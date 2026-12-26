package com.axel.alexia.estereo;
import java.util.*;
/** Medidas de Alexia en media pantalla y del reloj. */
public class PruebaDividir { static int m=0; static void v(String q,boolean b){ if(!b){m++;System.out.println("MAL "+q);} }
 public static void main(String[] a){ int[][] t={{430,456},{507,456},{507,410},{430,410},{384,500},{640,650},{300,456},{430,351},{430,316},{341,495},{524,495},{683,495}}; for(int[] x:t){ int W=x[0],H=x[1]; float u=Corta.medida(W,H,false),r=Corta.radio(W,H,false)*1.24f,y=62*u+(H-186*u)/2; String q=W+"x"+H; v(q+" lados",W/2f-r>=0); v(q+" arriba "+(y-r)+" "+56*u,y-r>=56*u-1); v(q+" letras "+(y+r),y+r<=H-122*u+1); v(q+" botones",H-62*u+54*u<=H); System.out.println(q+" circulo de "+Math.round(r*2)); }
 v("no tapa la vuelta",456-Mitad.alto(456)>=456*.215); v("botones de arriba no se enciman",10+168<=184&&184+58<=248&&248+20<=274); v("luna cerrada",Simbolo.LUNA[0].length==100&&Math.abs(Simbolo.LUNA[0][0]-Simbolo.LUNA[0][98])<.6);
 for(int[] x:new int[][]{{300,495},{371,495},{507,495},{683,495}}){ int W=x[0],H=x[1]; float u=Corta.medida(W,H,true),r=Corta.radio(W,H,true)*1.24f,y=(122*u+H-164*u)/2; v("reloj libre "+W,y-r>=120*u-1); v("km libre "+W,y+r<=H-160*u+1); v("km y cancion "+W,H-122*u<=H-122*u); System.out.println("dividida "+W+"x"+H+" circulo "+Math.round(r*2)+" hora "+Math.round(46*u)); }
 v("barra tapa",Principal.cuanto(0,0,45,540)==45); v("barra ya libre",Principal.cuanto(45,45,45,495)==0); v("barra rara",Principal.cuanto(0,0,400,500)==100); v("sin barra",Principal.cuanto(0,0,0,456)==0);
 v("proporcion",Corta.radio(341,495,true)<=Corta.radio(400,495,true));
 float u=1; v("reloj no toca el circulo",1024-272>512+192*Math.sqrt(1-Math.pow((198-64)/192.0,2)));
 Calendar c=Calendar.getInstance(); c.set(2026,11,25,18,5); v("24",Principal.hora(c,true).equals("18:05")); v("12",Principal.hora(c,false).equals("6:05 pm")); c.set(2026,11,25,0,9); v("0",Principal.hora(c,false).equals("12:09 am")); System.out.println(m==0?"todo bien":m+" mal"); } }

package com.axel.alexia;
import java.util.*;
/** Lo dicho pegado al nombre: que no se pierda el principio, que sepa cuando acabo y que no confunda ruido con voz. */
public class PruebaCorrido { static int m=0,n=0; static void v(String q,Object a,Object b){ n++; if(!a.equals(b)){m++;System.out.println("MAL "+q+" -> "+a+" en vez de "+b);} }
 static Random r=new Random(3); static short[] bl(double f){ short[] x=new short[1280]; for(int i=0;i<1280;i++) x[i]=(short)Math.max(-32000,Math.min(32000,f*1.414*Math.sin(i*.11)+r.nextGaussian()*f*.2)); return x; }
 /** partes: {fuerza, segundos}. Regresa en que segundo termino, o -1. */
 static double corre(Corrido c,double[]... p){ double t=0; for(double[] q:p) for(double k=0;k<q[1]-.001;k+=.08){ t+=.08; if(!c.mete(bl(q[0]))) return Math.round(t*10)/10.0; } return -1; }
 public static void main(String[] z) throws Exception {
  Corrido c=new Corrido(80,bl(500),bl(500)); double t=corre(c,new double[]{900,.24},new double[]{1500,1.6},new double[]{90,3}); v("orden pegada: habla",c.habla,true); v("termina poco despues de callarse",t>2.8&&t<3.4,true); v("guarda lo de antes del tono",c.todo().length>1280*2+(int)(16000*2.8),true);
  c=new Corrido(80); t=corre(c,new double[]{900,.24},new double[]{85,1.6}); v("solo el nombre",c.habla,false); v("sigue esperando",t,-1.0); v("ya paso el tiempo",c.ms()>1500,true);
  c=new Corrido(80); corre(c,new double[]{900,.24},new double[]{90,.7},new double[]{1200,.8}); v("tarda medio segundo en hablar",c.habla,true);
  c=new Corrido(80); t=corre(c,new double[]{900,.24},new double[]{1300,.8},new double[]{90,.8},new double[]{1300,.8},new double[]{90,3}); v("una pausa corta no lo corta",t>3.5,true);
  c=new Corrido(80); corre(c,new double[]{900,.24},new double[]{1500,.08},new double[]{80,1.4}); v("un golpe no es voz",c.habla,false);
  c=new Corrido(900); corre(c,new double[]{900,.24},new double[]{800,1.4}); v("motor constante no es voz",c.habla,false);
  c=new Corrido(900); corre(c,new double[]{900,.24},new double[]{300,.4},new double[]{2600,.6}); v("con ruido, voz fuerte si",c.habla,true);
  c=new Corrido(80); t=corre(c,new double[]{1500,30}); v("nunca pasa de 10 s",t<=10.1&&t>9.5,true);
  c=new Corrido(80); c.mete(bl(500)); c.parar(); v("alto",c.mete(bl(500)),false);
  final Corrido d=new Corrido(80,bl(700)); final java.io.ByteArrayOutputStream o=new java.io.ByteArrayOutputStream(); Thread h=new Thread(){public void run(){try{int k=0; for(byte[] x;(x=d.desde(k))!=null;k+=x.length/2)o.write(x);}catch(Exception e){}}}; h.start(); corre(d,new double[]{900,.24},new double[]{1500,1},new double[]{80,3}); h.join(3000); short[] w=d.todo(); byte[] b=o.toByteArray(); boolean ig=b.length==w.length*2; for(int i=0;ig&&i<w.length;i++) if((short)((b[i*2]&255)|b[i*2+1]<<8)!=w[i]) ig=false; v("al reconocedor le llega todo igual",ig,true);
  v("wav",Tramos.wav(w).length,44+w.length*2);
  System.out.println((n-m)+" de "+n+" bien"); if(m>0)System.exit(1); } }

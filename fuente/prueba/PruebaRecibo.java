package com.axel.alexia;
public class PruebaRecibo { public static void main(String[] a) throws Exception { final Entregas e=new Entregas(); final String k="1".repeat(32); String x="0".repeat(32), y="a".repeat(32), z="b".repeat(32);
 e.mandada(x); System.out.println("ocupada "+e.ocupada());
 new Recibo("http://127.0.0.1:9100",new Recibo.Oyente(){public byte[] audio(String i,String c){return null;} public boolean confirmo(String i,String c,String s){int r=e.llega(i,c,k); if(r==1)System.out.println("DICE: "+Entregas.frase(s)); return r>=0;}}); Thread.sleep(12000);
 System.out.println("libre "+!e.ocupada()+" vence ya avisada "+e.vencio(x)); e.mandada(y); System.out.println("vence "+e.vencio(y)+" otra vez "+e.vencio(y)+" tarde "+e.llega(y,k,k)+" ajena "+e.llega(z,k,k)); System.exit(0);} }

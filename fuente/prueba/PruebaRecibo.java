package com.axel.alexia;
public class PruebaRecibo { public static void main(String[] a) throws Exception { new Recibo("http://127.0.0.1:9100",new Recibo.Oyente(){public boolean confirmo(String i,String c,String e){boolean ok=c.equals("1".repeat(32));System.out.println("llego "+e+" "+ok);return ok;}}); Thread.sleep(25000);} }

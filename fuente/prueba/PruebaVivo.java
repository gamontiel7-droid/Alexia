package com.axel.alexia;
public class PruebaVivo { public static void main(String[] a) throws Exception { Vivo v=Vivo.nueva(a[0]); byte[] f=java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(a[1])); StringBuilder s=new StringBuilder();
 for(int i=0;i<12;i++) s.append(v.ubicacion(19.4326+i*.0006,-99.1332+i*.0004,12,9.5f,System.currentTimeMillis(),63)).append(' ');
 s.append("foto ").append(v.foto(f)).append(" foto ").append(v.foto(f)); Vivo malo=new Vivo(v.id,v.llave,Vivo.nueva("").escribir,a[0]); s.append(" otro telefono ").append(malo.ubicacion(1,1,1,1,1,1)).append(" grande ").append(v.foto(new byte[500000]));
 System.out.println(s); System.out.println("LIGA "+v.liga()); if(a.length>2){ System.out.println("fin "+v.fin()+" despues "+v.ubicacion(1,1,1,1,1,1)); } System.out.println("sin red "+Vivo.nueva("http://127.0.0.1:1").ubicacion(1,1,1,1,1,1)); } }

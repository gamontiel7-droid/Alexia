package com.axel.alexia;
public class PruebaAlarma { static int b=0,m=0; static void v(String q,Object a,Object e){ if(a.equals(e))b++; else{m++;System.out.println("MAL "+q+" -> "+a+" esperaba "+e);} }
 public static void main(String[] z) throws Exception { long t=1000000000000L; Alarma a=new Alarma();
 a.pedir(t); v("pide",a.estado,1); v("19s",a.tiempo(t+19900),0); v("bien",a.codigo(true,t+19950),Alarma.APAGA); v("apagada",a.estado,0); v("nada despues",a.tiempo(t+99999),0); v("no manda",a.toca(t+99999),false);
 a.pedir(t); v("mal",a.codigo(false,t+3000),Alarma.INICIA); v("activa",a.estado,2); v("dos veces",a.codigo(false,t+3100),0); v("manda",a.toca(t+3000),true); v("una vez",a.toca(t+3500),false); v("2min",a.toca(t+3000+120000),true);
 a=Alarma.leer(a.guardar()); v("sigue tras reiniciar",a.estado+","+a.paso,"2,2"); a.pedir(t+200000); v("mal en alerta",a.codigo(false,t+201000),0); v("sigue activa",a.estado,2); a.pedir(t+210000); v("tiempo en alerta",a.tiempo(t+231000),0); v("sigue activa2",a.estado,2); a.pedir(t+240000); v("detiene",a.codigo(true,t+241000),Alarma.DETIENE); v("fin",a.estado,0);
 a=new Alarma(); a.pedir(t); v("sin codigo",a.tiempo(t+20000),Alarma.INICIA); int n=0; for(long s=0;s<4000;s++) if(a.toca(t+20000+s*1000))n++; v("8 avisos en 1 hora",n,8); v("se acaba sola",a.estado,0);
 a=new Alarma(); a.pedir(t); a=Alarma.leer(a.guardar()); v("reinicio a medias",a.tiempo(t+25000),Alarma.INICIA); a=new Alarma(); a.pedir(t); v("reloj atrasado",a.tiempo(t-3600000),Alarma.INICIA); v("basura",Alarma.leer("x,y").estado,0);
 String s=Alarma.sellar("4821"); v("cod",Alarma.bueno("4821",s),true); v("cod2",Alarma.bueno("4822",s),false); v("cod3",Alarma.bueno("",s),false); v("no se ve",s.contains("4821"),false);
 String f="pon la rola de mi abuela"; v("f1",Alarma.esFrase("Alexa, pon la rola de mi abuela",f),true); v("f2",Alarma.esFrase("Pon la rola de mi abuelo.",f),true); v("f3",Alarma.esFrase("pon la rola de la chona",f),false); v("f4",Alarma.esFrase("pon una rola",f),false); v("f5",Alarma.esFrase("pon la rola de mi abuela en spotify",f),false); v("f6",Alarma.esFrase("",""),false);
 v("txt",Alarma.aviso("Axel",Alarma.mapa(19.4326,-99.1332),true,"21:05"),"EMERGENCIA de Axel. Necesito ayuda. Llama al 911 y dales mi ubicacion (21:05): https://maps.google.com/?q=19.43260,-99.13320");
 System.out.println(b+" bien, "+m+" mal"); } }

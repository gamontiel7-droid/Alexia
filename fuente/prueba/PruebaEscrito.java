package com.axel.alexia;
import java.util.*;
/** Lo escrito hace lo mismo que lo dictado, y responde al nombre que tenga puesto. */
public class PruebaEscrito { static int m=0,n=0; static void v(String q,Object a,Object b){n++; if(!String.valueOf(a).equals(String.valueOf(b))){m++;System.out.println("MAL "+q+": "+a+" en vez de "+b);}}
 static String e(String s){return Escrito.emparejar(s,"Jarvis",false);}
 static String c(String s){Calendar k=Calendar.getInstance();k.set(2026,11,26,17,0,0);k.set(Calendar.MILLISECOND,0);Cita x=Cita.de(e(s),k,false);if(x==null)return "null";Calendar r=Calendar.getInstance();r.setTimeInMillis(x.hora);return x.tipo+" "+(x.hora==0?"-":r.get(Calendar.DAY_OF_MONTH)+" "+r.get(Calendar.HOUR_OF_DAY)+":"+r.get(Calendar.MINUTE))+(x.musica.isEmpty()?"":" "+x.musica);}
 public static void main(String[] z){
 v("nombre",e("Jarvis, pon cumbias"),"pon cumbias"); v("oye",e("oye jarvis pon cumbias"),"pon cumbias"); v("final",e("¿Dónde estás, Jarvis?"),"¿Dónde estás?"); v("solo",e("Jarvis"),"Jarvis"); v("parte",e("jarvison pon"),"jarvison pon");
 v("nombre con acento",Escrito.sinNombre("Sofía pon rock","Sofia"),"pon rock"); v("sin acento",Escrito.sinNombre("sofia pon rock","Sofía"),"pon rock"); v("alexa",Escrito.sinNombre("Alexa, siguiente","Alexa"),"siguiente"); v("alexia",Escrito.sinNombre("Alexia siguiente",""),"siguiente"); v("dos palabras",Escrito.sinNombre("Mi Reina, pon rock","mi reina"),"pon rock"); v("nombre que es orden",Escrito.sinNombre("música relajante","Música"),"música relajante");
 for(String x:new String[]{"Jarvis, dónde estás","donde estas jarvis?","dnd estas"})v(x,Comandos.entender(e(x)).tipo,Comandos.BUSCAME);
 v("cambio de nombre",Comandos.entender(Escrito.sinNombre("Luna dónde estás","Luna")).tipo,Comandos.BUSCAME);
 String[][] t={{"pon cumbias x favor",Comandos.PONER},{"siguiente",Comandos.SIGUIENTE},{"Pausa.",Comandos.PAUSA},{"sube el volumen",Comandos.SUBE},{"llévame al Zócalo",Comandos.WAZE},{"abre waze",Comandos.WAZE},{"llama a mamá",Comandos.LLAMAR},{"manda un wsp a Juan",Comandos.MENSAJE},{"toma una foto",Comandos.FOTO},{"haz sonar mi otro tel",Comandos.BUSCA_OTRO},{"q canción es?",Comandos.QUE_SUENA},{"abre la camara",Comandos.CAMARA}};
 for(String[] x:t)v(x[0],Comandos.entender(e(x[0])).tipo,x[1]);
 v("a1",c("alarma 7am manana"),"alarma 27 7:0"); v("a2",c("pon alarma mañana 6:30am con la canción Querida"),"alarma 27 6:30 Querida"); v("a3",c("despiertame a las 5"),"alarma 27 5:0"); v("a4",c("alarma hoy 9pm"),"alarma 26 21:0"); v("a5",c("recuerdame en 20 min sacar la ropa").startsWith("recordatorio 26 17:20"),true); v("a6",c("pon la alarma a las 19 hrs"),"alarma 26 19:0"); v("a7",c("Alarma 7 pm"),"alarma 26 19:0");
 Anotar a=Anotar.de(e("gasto 200 gasolina efectivo")); v("gasto",a==null?"null":a.tipo+a.monto,"gasto200.0"); a=Anotar.de(e("necesito comprar:\nleche\nhuevos\npan")); v("compra",a==null?"null":Anotar.productos(Anotar.original(a.concepto,e("necesito comprar:\nleche\nhuevos\npan"))).size(),3);
 v("ubi",Buzon.orden(e("recibe una ubi")),1); v("qr",Buzon.orden(e("muestra mi codigo qr")),1);
 v("mensaje intacto",Escrito.emparejar("Jarvis, manda un wsp a Juan diciendo q ya voy x ti 😀","Jarvis",true),"manda un wsp a Juan diciendo q ya voy x ti 😀");
 v("correo",e("busca x@y.com"),"busca x@y.com"); v("emoji",e("pon salsa 💃"),"pon salsa");
 System.out.println((n-m)+" de "+n+" bien"); System.exit(m);} }

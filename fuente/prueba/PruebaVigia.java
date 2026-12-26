package com.axel.alexia;
import org.json.JSONObject;
/** Encontrar un telefono en pausa o apagado: que orden se cumple y cual ya no vale, y como se pide por voz. */
public class PruebaVigia { static int m=0,n=0; static void v(String q,Object a,Object b){n++; if(!String.valueOf(a).equals(String.valueOf(b))){m++;System.out.println("MAL "+q+": "+a+" en vez de "+b);}}
 static JSONObject o(String a,long t) throws Exception {return new JSONObject().put("a",a).put("t",t);}
 public static void main(String[] z) throws Exception { long y=1800000000000L, M=60000;
 v("suena",Vigia.que(o("suena",y-20000),y,0),"suena"); v("vieja",Vigia.que(o("suena",y-16*M),y,0),""); v("reloj adelantado",Vigia.que(o("suena",y+3*M),y,0),"suena"); v("calla",Vigia.que(o("calla",y-60*M),y,0),"calla");
 v("robado",Vigia.que(o("robado",y-300*M),y,0),"robado"); v("repetido",Vigia.que(o("robado",y),y,y),""); v("normal",Vigia.que(o("normal",y),y,y-1),"normal"); v("nada",Vigia.que(null,y,0),""); v("rara",Vigia.que(o("borra todo",y),y,0),"");
 for(String s:new String[]{"Alexa, ¿dónde está mi otro teléfono?","haz sonar mi otro teléfono","busca mi teléfono","encuentra mi celular"})v(s,Comandos.entender(s).tipo,Comandos.BUSCA_OTRO);
 v("nombre",Comandos.entender("haz sonar el poco").valor,"poco"); v("aqui",Comandos.entender("Alexa dónde estás").tipo,Comandos.BUSCAME);
 String g="Redmi Note\nLuna\nPOCO X5\nAlexa\n"; for(String s:new String[]{"¿dónde está Luna?","busca a Luna","Luna, dónde estás","dónde estás Luna","encuentra el POCO X5"})v(s,Buscar.nombrado(s,g,"Alexa").isEmpty(),false);
 for(String s:new String[]{"busca a Laura","dónde está el Zócalo","busca tacos","dónde estás"})v(s,Buscar.nombrado(s,g,"Alexa"),""); v("el mio",Buscar.nombrado("dónde está Luna",g,"Luna"),"");
 System.out.println((n-m)+" de "+n+" bien"); System.exit(m);} }

package com.axel.alexia;
import org.json.*; import java.util.*;
/** Dos telefonos y un extraño contra el servidor real, corriendo en esta maquina. */
public class PruebaGrupo { static int b=0,m=0; static void v(String q,Object a,Object e){ if(a.equals(e))b++; else{m++;System.out.println("MAL "+q+" -> "+a+" esperaba "+e);} }
 public static void main(String[] a) throws Exception { String c=Grupo.nuevoCodigo(); v("forma",c.matches("[A-Z2-9]{4}-[A-Z2-9]{4}-[A-Z2-9]{4}"),true); v("limpia",Grupo.limpiar(" "+c.toLowerCase().replace("-"," ")),c); v("corto",Grupo.limpiar("ABCD"),""); 
 Grupo g1=new Grupo(c,a[0]),g2=new Grupo(Grupo.limpiar(c.toLowerCase()),a[0]); String A="aaaaaaaa11111111",B="bbbbbbbb22222222"; long t=System.currentTimeMillis();
 v("nuevo",Arrays.toString(g1.reportar(A,new JSONObject().put("nombre","Redmi").put("b",80))),"[0, ]"); g2.reportar(B,new JSONObject().put("nombre","Armor 30").put("b",41).put("la",19.4326).put("lo",-99.1332).put("p",12).put("lt",t));
 List<Grupo.Equipo> l=g1.lista(); v("dos",l.size(),2); v("nombre",l.get(1).nombre+l.get(1).bateria+l.get(1).hayLugar+l.get(1).la,"Armor 3041true19.4326"); v("sin lugar",l.get(0).hayLugar,false); v("visto",Math.abs(l.get(1).visto-System.currentTimeMillis())<5000,true);
 v("sin orden",g2.reportar(B,null)[1],""); g1.mandar(B,"suena","Redmi","",t); String[] o=g2.reportar(B,null); v("numero",o[0],"1"); JSONObject j=g2.orden(o[1],B); v("orden",j.getString("a")+j.getString("de"),"suenaRedmi"); String mal="no"; try{ g2.orden(o[1],A); mal="si"; }catch(Exception e){} v("orden de otro",mal,"no"); v("al otro no",g1.reportar(A,null)[1],"");
 g1.mandar(B,"robado","Redmi","",t); v("numero 2",g2.reportar(B,null)[0],"2");
 Grupo x=new Grupo(Grupo.nuevoCodigo(),a[0]); int k=0; try{x.lista();}catch(Grupo.Falla e){k=e.codigo;} v("extraño",k,404); k=0; try{g1.mandar("cccccccc","suena","x","",t);}catch(Grupo.Falla e){k=e.codigo;} v("no existe",k,404);
 java.net.HttpURLConnection h=(java.net.HttpURLConnection)new java.net.URL(a[0]+"/g/"+campo(g1)).openConnection(); h.setRequestProperty("X-Llave","aaaaaaaaaaaaaaaaaaaaaa"); v("llave falsa",h.getResponseCode(),403);
 for(int i=0;i<4;i++) g1.reportar("dddddddd"+i,new JSONObject().put("nombre","T"+i)); k=0; try{g1.reportar("eeeeeeee",new JSONObject());}catch(Grupo.Falla e){k=e.codigo;} v("maximo 6",k,429); g1.quitar("dddddddd0"); v("quitar",g1.lista().size(),5);
 System.out.println(b+" bien, "+m+" mal"); } static String campo(Grupo g) throws Exception { java.lang.reflect.Field f=Grupo.class.getDeclaredField("id"); f.setAccessible(true); return (String)f.get(g); } }

package com.axel.alexia.estereo;
import com.axel.alexia.*; import org.json.*; import java.security.KeyPair;
/** Telefono y estereo hablando de verdad por la red: contactos cifrados, llave mala y version vieja. */
public class PruebaPrivado { public static void main(String[] a) throws Exception { final KeyPair t=Cifra.nueva(); final String L="0123456789abcdef0123456789abcdef";
 Control c=new Control(new Control.Dueno(){ public String codigo(){return "123456";} public boolean llaveValida(String k){return k.equals(L);} public String hola(){return "{}";} public String emparejar(String x,String y){return "";} public String estadoJson(){return "{}";} public boolean orden(String o){return true;}
  public String privado(String k,String d,String l) throws Exception { byte[] q=Cifra.comun(t,k,l); JSONObject j=new JSONObject(Cifra.abrir(q,d)); if(!j.getString("a").equals("agenda"))return null; JSONArray r=new JSONArray(); for(int i=0;i<3000;i++)r.put(new JSONArray().put("Contacto Ñ "+i).put("Móvil")); return Cifra.cerrar(q,new JSONObject().put("l",r).toString()); }},new byte[0]); c.iniciar(8797);
 KeyPair m=Cifra.nueva(); byte[] q=Cifra.comun(m,Cifra.publica(t),L); String ruta="/privado?k="+Cifra.publica(m)+"&d="+Cifra.cerrar(q,"{\"a\":\"agenda\"}"); long z=System.nanoTime();
 Red.Resultado r=Red.pedir("POST","127.0.0.1:8797",ruta,L); JSONArray l=new JSONObject(Cifra.abrir(q,new JSONObject(r.cuerpo).getString("d"))).getJSONArray("l");
 System.out.println("contactos "+l.length()+" "+l.getJSONArray(2999)+" bytes "+r.cuerpo.length()+" ms "+(System.nanoTime()-z)/1000000+" legible:"+r.cuerpo.contains("Contacto"));
 System.out.println("llave mala "+Red.pedir("POST","127.0.0.1:8797",ruta,"ffffffffffffffffffffffffffffffff").codigo+", basura "+Red.pedir("POST","127.0.0.1:8797","/privado?k=00&d=zz",L).codigo); System.exit(0);} }

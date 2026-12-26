package com.axel.alexia;
import com.sun.net.httpserver.*; import java.net.*; import java.util.*;
public class PruebaListaSpotify { public static void main(String[] z) throws Exception { final List<String> log=new ArrayList<>(); final boolean[] no={true};
 HttpServer s=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0); s.createContext("/",h->{ String b=new String(h.getRequestBody().readAllBytes(),"UTF-8"); log.add(h.getRequestMethod()+" "+h.getRequestURI()+" "+b.length()); byte[] o=(no[0]?"{\"error\":{\"message\":\"Insufficient client scope\"}}":"{\"id\":\"L1\"}").getBytes(); h.sendResponseHeaders(no[0]?403:201,o.length); h.getResponseBody().write(o); h.close();}); s.start();
 final Map<String,String> m=new HashMap<>(); m.put("sp_acceso","A"); m.put("sp_vence",""+(System.currentTimeMillis()+999999)); m.put("sp_renovar","R");
 SpotifyWeb w=new SpotifyWeb(new SpotifyWeb.Almacen(){public String leer(String k){return m.getOrDefault(k,"");}public void guardar(String k,String v){m.put(k,v);}}); w.api=w.cuentas="http://127.0.0.1:"+s.getAddress().getPort();
 List<String[]> l=new ArrayList<>(); for(int i=0;i<130;i++) l.add(new String[]{"spotify:track:"+i,"T"+i,"A"});
 try{w.enCuenta("","gym",l);System.out.println("MAL");}catch(SpotifyWeb.Falla f){System.out.println("sin permiso: "+f.codigo+", sigue conectado "+w.conectado());}
 no[0]=false; System.out.println("id "+w.enCuenta("","gym",l)); w.enCuenta("L1","gym",l.subList(0,1)); for(String x:log)System.out.println(x);
 SpotifyWeb.Eleccion e=SpotifyWeb.conocidas(l,14); System.out.println(e.cuerpo.getJSONArray("uris").length()+" "+new HashSet<Object>(Arrays.asList(e.cuerpo.getJSONArray("uris").toString().split(","))).size()); s.stop(0);} }

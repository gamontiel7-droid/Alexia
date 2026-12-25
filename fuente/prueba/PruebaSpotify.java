package com.axel.alexia;
import com.sun.net.httpserver.*; import java.net.*; import java.util.*; import java.io.*;
public class PruebaSpotify { static List<String> log=new ArrayList<>(); static int dev=0; static boolean vencido=true;
 static String tr(String n,String a,String id){return "{\"name\":\""+n+"\",\"uri\":\"spotify:track:"+id+"\",\"artists\":[{\"name\":\""+a+"\"}]}";}
 public static void main(String[] z) throws Exception { HttpServer s=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
 s.createContext("/",h->{ String q=h.getRequestURI().toString(); String b=new String(h.getRequestBody().readAllBytes(),"UTF-8"); log.add(h.getRequestMethod()+" "+q+" "+b); int c=200; String r="{}";
  if(q.startsWith("/api/token")) r="{\"access_token\":\""+(b.contains("refresh_token=")?"A2":"A1")+"\",\"expires_in\":3600,\"refresh_token\":\"R1\"}";
  else if(vencido&&"Bearer A1".equals(h.getRequestHeaders().getFirst("Authorization"))) c=401;
  else if(q.contains("artist%3A")) r="{\"tracks\":{\"items\":["+tr("Querida","Juan Gabriel","1")+","+tr("Amor Eterno","Juan Gabriel","2")+"]}}";
  else if(q.startsWith("/search")) r="{\"artists\":{\"items\":[{\"name\":\"Los Ángeles Azules\",\"uri\":\"spotify:artist:9\"},{\"name\":\"Cumbia\",\"uri\":\"spotify:artist:8\"}]},\"tracks\":{\"items\":["+tr("Otra","X","7")+","+tr("Querida (Remasterizado)","Juan Gabriel","1")+"]},\"playlists\":{\"items\":[null,{\"name\":\"Puro Rock\",\"uri\":\"spotify:playlist:5\"}]}}";
  else if(q.startsWith("/me/player/devices")) r="{\"devices\":["+(dev==0?"":"{\"id\":\"tv\",\"type\":\"TV\",\"name\":\"Sala\",\"is_active\":true},{\"id\":\"b\",\"type\":\"Smartphone\",\"name\":\"Otro\"},{\"id\":\"mio\",\"type\":\"Smartphone\",\"name\":\"Axel\"}")+"]}";
  else if(q.startsWith("/me/player/play")) {c=204;r="";} else if(q.contains("currently")) r="{\"is_playing\":true,\"item\":{\"id\":\"1\",\"name\":\"Querida\",\"artists\":[{\"name\":\"JG\"}]}}";
  byte[] o=r.getBytes("UTF-8"); h.sendResponseHeaders(c,o.length==0?-1:o.length); if(o.length>0)h.getResponseBody().write(o); h.close();}); s.start();
 final Map<String,String> m=new HashMap<>(); SpotifyWeb w=new SpotifyWeb(new SpotifyWeb.Almacen(){public String leer(String k){return m.getOrDefault(k,"");}public void guardar(String k,String v){m.put(k,v);}});
 w.api=w.cuentas="http://127.0.0.1:"+s.getAddress().getPort(); String u=w.direccionEntrar("abc"); System.out.println(u.contains("code_challenge=")&&u.contains("alexia-axel%3A%2F%2Fspotify"));
 try{w.terminarEntrada("C","malo");System.out.println("MAL estado");}catch(SpotifyWeb.Falla f){System.out.println("estado falso rechazado");}
 w.terminarEntrada("C",m.get("sp_estado")); System.out.println("conectado "+w.conectado());
 for(String q:new String[]{"querida de juan gabriel","los angeles azules","rock en español","querida","algo raro"}){SpotifyWeb.Eleccion e=w.elegir(q,false);System.out.println(q+" => "+e.nombre+" "+e.cuerpo);}
 System.out.println("varias: "+w.elegir("musica tranquila",true).nombre+" bloque: "+w.bloque(Arrays.asList("Querida - Juan Gabriel","No Existe - Nadie","Otra - X","Querida - Juan Gabriel")).cuerpo); System.out.println("sin aparato: "+w.aparato("Axel","M")); dev=1; System.out.println("aparato: "+w.aparato("Axel","M")+" / desconocido: "+w.aparato("?","?")); w.tocar(w.elegir("querida",false),"mio"); System.out.println(log.get(log.size()-1)); System.out.println(Arrays.toString(w.suena())); s.stop(0);}}

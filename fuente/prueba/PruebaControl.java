import com.axel.alexia.Control; import java.nio.file.*;
public class PruebaControl { public static void main(String[] a) throws Exception { final boolean[] dj={false}; final String[] ult={"Di \u201cAlexa\u201d"};
 Control c=new Control(new Control.Dueno(){ public String codigo(){return "123456";} public String estadoJson(){return "{\"destino\":\""+(dj[0]?"https://waze.com/ul?ll=19.43,-99.13&navigate=yes":"")+"\",\"estado\":\""+ult[0]+"\",\"texto\":\"\",\"cancion\":\"Una canci\u00f3n de prueba, Artista\",\"oyendo\":"+ult[0].equals("Te escucho")+",\"dj\":"+dj[0]+"}";}
 public boolean orden(String o){ if(!"hablar dj cancelar visto".contains(o)||o.isEmpty())return false; if(o.equals("visto"))dj[0]=false; if(o.equals("dj"))dj[0]=!dj[0]; if(o.equals("hablar"))ult[0]="Te escucho"; if(o.equals("cancelar"))ult[0]="Di \u201cAlexa\u201d"; return true;}}, Files.readAllBytes(Paths.get("assets/estereo.html")));
 c.iniciar(8787); Thread.sleep(600000);} }

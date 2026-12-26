package com.axel.alexia.estereo;
import com.axel.alexia.*; import org.json.*; import java.lang.reflect.*; import java.util.*; import java.security.KeyPair;
/** Cuando se cambia a WiFi, y la voz viajando en pedazos cifrados por la red de verdad. */
public class PruebaSalida { static int m=0,n=0; static void v(String q,Object a,Object b){ n++; if(!a.equals(b)){m++;System.out.println("MAL "+q+" -> "+a);} }
 static Class<?> S; static Object s; static Method vu;
 static void nuevo() throws Exception { Constructor<?> c=S.getDeclaredConstructor(); c.setAccessible(true); s=c.newInstance(); }
 static boolean da(int g,boolean app,boolean bt,long t) throws Exception { return (Boolean)vu.invoke(s,g,app,bt,t); }
 static boolean wifi() throws Exception { Field f=S.getDeclaredField("porWifi"); f.setAccessible(true); return f.getBoolean(s); }
 static Object est(String q,Object... a) throws Exception { for(Method x:S.getDeclaredMethods()) if(x.getName().equals(q)){x.setAccessible(true);return x.invoke(null,a);} return null; }
 public static void main(String[] z) throws Exception { S=Class.forName("com.axel.alexia.Salida"); vu=S.getDeclaredMethod("vuelta",int.class,boolean.class,boolean.class,long.class); vu.setAccessible(true);
 nuevo(); da(0,true,true,1000); v("con bluetooth",wifi(),false); da(0,true,false,2000); da(0,true,false,5000); v("se cayo hace 3 s",wifi(),false); v("cambia",da(0,true,false,6100),true); v("avisa una vez",da(0,true,false,7600),false);
 da(0,true,true,9000); v("regresa el bluetooth: no brinca",wifi(),true); da(0,false,true,20000); v("se fue el estereo",wifi(),false);
 nuevo(); da(0,true,true,1000); da(0,true,false,2000); da(0,true,true,3500); da(0,true,false,5000); da(0,true,false,6500); v("corte corto no cambia",wifi(),false);
 nuevo(); da(0,true,false,1000); da(0,true,false,12000); v("al subirse espera",wifi(),false); da(0,true,false,16100); v("sin bluetooth",wifi(),true);
 nuevo(); v("siempre estereo",da(1,true,true,1),true); da(2,true,false,2); v("solo telefono",wifi(),false); nuevo(); da(0,false,false,1); da(0,false,false,99999); v("en casa",wifi(),false);
 v("a2dp",est("esPropia",8),true); v("bocina",est("esPropia",2),false); v("auricular",est("esPropia",1),false);
 v("callar",Sonido.cual(true,1,false)+""+Sonido.cual(true,3,true)+Sonido.cual(true,0,false)+Sonido.cual(false,1,false),"1200");
 final byte[] voz=new byte[700001]; new Random(4).nextBytes(voz); final KeyPair t=Cifra.nueva(); final String L="0123456789abcdef0123456789abcdef"; final String[] oi={"",""};
 Control c=new Control(new Control.Dueno(){ public String codigo(){return "123456";} public boolean llaveValida(String k){return k.equals(L);} public String hola(){return "{}";} public String emparejar(String x,String y){return "";} public String estadoJson(){return "{}";}
  public boolean orden(String o){oi[0]+=o+";";return true;} public void estereo(boolean x,String y){oi[1]=x+" "+y;}
  public String privado(String k,String d,String l) throws Exception { byte[] q=Cifra.comun(t,k,l); JSONObject j=new JSONObject(Cifra.abrir(q,d)); try{ return Cifra.cerrar(q,new JSONObject().put("n",est("pedazos",voz.length)).put("d",Base64.getEncoder().encodeToString((byte[])est("pedazo",voz,j.getInt("p")))).toString()); }catch(Exception e){throw e;} } },new byte[0]); c.iniciar(8796);
 java.io.ByteArrayOutputStream o=new java.io.ByteArrayOutputStream(); int de=1; long a=System.nanoTime(); boolean claro=false; for(int k=0;k<de;k++){ KeyPair mi=Cifra.nueva(); byte[] q=Cifra.comun(mi,Cifra.publica(t),L); Red.Resultado r=Red.pedir("POST","127.0.0.1:8796","/privado?k="+Cifra.publica(mi)+"&d="+Cifra.cerrar(q,new JSONObject().put("a","voz").put("p",k).toString()),L); JSONObject j=new JSONObject(Cifra.abrir(q,new JSONObject(r.cuerpo).getString("d"))); de=j.getInt("n"); o.write(Base64.getDecoder().decode(j.getString("d"))); }
 v("voz completa",Arrays.equals(o.toByteArray(),voz),true); v("pedazos",de,3); System.out.println("voz de 16 s en "+(System.nanoTime()-a)/1000000+" ms");
 v("estado nuevo",Red.pedir("GET","127.0.0.1:8796","/estado?app=2&w=1&s=1&n=F9212B%7CMi+Est%C3%A9reo",L).codigo,200); v("cuenta",oi[1],"true F9212B|Mi Estéreo"); v("app",oi[0],"app;"); oi[1]=""; Red.pedir("GET","127.0.0.1:8796","/estado?app=2",L); v("estereo viejo",oi[0]+oi[1],"app;app;"); v("sin llave",Red.pedir("GET","127.0.0.1:8796","/estado?app=2&w=1&s=1&n=x","00000000000000000000000000000000").codigo+oi[1],"401");
 System.out.println((n-m)+" de "+n+" bien"); System.exit(m); } }

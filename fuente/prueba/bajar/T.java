package com.axel.alexia;
import java.io.*; import java.net.*; import java.lang.reflect.*; import java.util.*;
public class T { static byte[] D; static List<String> log=Collections.synchronizedList(new ArrayList<String>()); static volatile String modo="";
 static Object g(String n)throws Exception{Field f=Actualizador.class.getDeclaredField(n);f.setAccessible(true);return f.get(null);} static void s(String n,Object v)throws Exception{Field f=Actualizador.class.getDeclaredField(n);f.setAccessible(true);f.set(null,v);}
 static Object c(String n,Object...a)throws Exception{for(Method m:Actualizador.class.getDeclaredMethods())if(m.getName().equals(n)&&m.getParameterTypes().length==a.length&&(!n.equals("bajar")||a.length==3)){m.setAccessible(true);try{return m.invoke(null,a);}catch(InvocationTargetException e){throw (Exception)e.getCause();}}throw new Exception(n);}
 static void ok(String q,boolean b){System.out.println((b?"bien ":"MAL ")+q);}
 public static void main(String[] z)throws Exception{
  D=new byte[3000000]; new Random(1).nextBytes(D); final ServerSocket ss=new ServerSocket(8991);
  Thread h=new Thread(){public void run(){while(true)try{final Socket k=ss.accept();new Thread(){public void run(){try{BufferedReader r=new BufferedReader(new InputStreamReader(k.getInputStream()));String l;int d=0;while(!(l=r.readLine()).isEmpty())if(l.toLowerCase().startsWith("range:"))d=Integer.parseInt(l.replaceAll("[^0-9]",""));log.add(modo+d);OutputStream o=k.getOutputStream();
    if(d>=D.length){o.write("HTTP/1.1 416 X\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".getBytes());k.close();return;}
    if(modo.equals("sinrango"))d=0; o.write(((d>0?"HTTP/1.1 206 P":"HTTP/1.1 200 OK")+"\r\nContent-Length: "+(D.length-d)+"\r\nConnection: close\r\n\r\n").getBytes());
    int n=modo.equals("corte")?900000:modo.equals("congela")?500000:modo.equals("lento")?0:D.length-d; n=Math.min(n,D.length-d); o.write(D,d,n);o.flush(); if(modo.equals("congela")){Thread.sleep(16500);} if(modo.equals("lento"))for(int i=d;i<D.length;i+=20000){o.write(D,i,Math.min(20000,D.length-i));o.flush();Thread.sleep(50);} k.close();}catch(Exception e){try{k.close();}catch(Exception x){}}}}.start();}catch(Exception e){return;}}};h.setDaemon(true);h.start();
  File f=new File("/tmp/ta/n.apk"),src=new File("/tmp/ta/src"); FileOutputStream o=new FileOutputStream(src);o.write(D);o.close(); String hu=(String)c("huellaDe",src); s("huella",hu);
  int t=(Integer)c("empezar"); modo="corte"; c("bajar","a.apk",f,t); ok("cortes: sigue donde iba "+log,c("huellaDe",f).equals(hu)&&log.size()==4&&log.get(1).equals("corte900000"));
  log.clear(); c("bajar","a.apk",f,t); ok("ya completo: no baja otra vez "+log,log.size()==1&&c("huellaDe",f).equals(hu));
  f.delete(); log.clear(); modo="congela"; long a=System.currentTimeMillis(); try{final Thread yo=Thread.currentThread(); new Thread(){public void run(){try{Thread.sleep(16000);modo="normal";}catch(Exception e){}}}.start(); c("bajar","a.apk",f,t);}catch(Exception e){System.out.println(e);} ok("se congela y se repone en "+(System.currentTimeMillis()-a)/1000+" s "+log,c("huellaDe",f).equals(hu));
  s("huella","otra"); log.clear(); c("bajar","a.apk",f,t); ok("version nueva: empieza de cero "+log,log.get(0).equals("normal0")); s("huella",hu); new File("/tmp/ta/n.apk.de").delete();
  FileOutputStream q=new FileOutputStream("/tmp/ta/n.apk.de"); q.write(hu.getBytes()); q.close(); q=new FileOutputStream(f); q.write(D,0,1000); q.close(); modo="sinrango"; c("bajar","a.apk",f,t); ok("servidor que no sabe seguir",c("huellaDe",f).equals(hu));
  f.delete(); modo="lento"; final int tt=t; final String[] r={""}; Thread b=new Thread(){public void run(){try{c("bajar","a.apk",new File("/tmp/ta/n.apk"),tt);}catch(Exception e){r[0]=e.getMessage();}}}; b.start(); Thread.sleep(2000); int van=(Integer)g("van"); ok("se ve el avance "+van+"%",van>5&&van<90&&Actualizador.bajando()); Actualizador.cancelar(); b.join(3000); ok("detener: "+r[0],!b.isAlive()&&r[0].equals("cancelada")&&(Boolean)c("libre"));
  c("empezar"); s("avance",System.currentTimeMillis()-41000); ok("pegado 41 s se suelta",(Boolean)c("libre")); c("empezar"); ok("trabajando no se suelta",!(Boolean)c("libre"));
  System.exit(0);
 }}

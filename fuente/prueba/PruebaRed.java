package com.axel.alexia.estereo;
import com.axel.alexia.*; import java.net.*; import java.util.*;
public class PruebaRed { public static void main(String[] z) throws Exception { final String[] pend={""}; final Set<String> ll=new HashSet<>();
 Control c=new Control(new Control.Dueno(){ public String codigo(){return "123456";} public boolean llaveValida(String k){return ll.contains(k);} public String hola(){return "{\"id\":\"0123456789abcdef\",\"nombre\":\"Axel\"}";}
  public String emparejar(String id,String n){ if(pend[0].equals("si"+id)){String k="a".repeat(32);ll.add(k);return k;} if(pend[0].equals("no"))return ""; System.out.println("pide: "+n); return null;}
  public String estadoJson(){return "{\"estado\":\"ok\"}";} public boolean orden(String o){return o.equals("pausa");}},new byte[]{'x'}); c.iniciar(8787);
 com.axel.alexia.FaroPrueba.prender("0123456789abcdef","Axel|raro",8787); Thread.sleep(300);
 List<InetAddress> av=Arrays.asList(InetAddress.getByName("127.0.0.1")); System.out.println("por aviso "+Red.buscar(av,new ArrayList<String>(),1000,8788)); System.out.println("directo "+Red.buscar(new ArrayList<InetAddress>(),Arrays.asList("127.0.0.1:8787","127.0.0.1:9"),300,8788));
 String s="0a1b2c3d"+"0".repeat(24), d="127.0.0.1:8787"; System.out.println("numero "+Red.numero(s)); System.out.println("esperando "+Red.emparejar(d,s,"Estéreo & <b>")); pend[0]="si"+s; String k=Red.emparejar(d,s,"E"); System.out.println("llave "+k.length());
 System.out.println("con llave "+Red.pedir("GET",d,"/estado",k).codigo+" sin "+Red.pedir("GET",d,"/estado",null).codigo+" falsa "+Red.pedir("GET",d,"/estado","b".repeat(32)).codigo+" orden "+Red.pedir("POST",d,"/orden?o=pausa",k).codigo+" mala "+Red.pedir("POST",d,"/orden?o=x",k).codigo); pend[0]="no"; System.out.println("negado ["+Red.emparejar(d,"f".repeat(32),"E")+"]"); System.exit(0);}}

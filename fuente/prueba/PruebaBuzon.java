package com.axel.alexia;
import java.util.Base64; import javax.crypto.Cipher; import javax.crypto.spec.*;
/** Recibir una direccion de un telefono cualquiera: frases, lo que mandan, el cifrado y el codigo QR. */
public class PruebaBuzon { static int m=0,n=0; static void v(String q,Object a,Object b){n++; if(!String.valueOf(a).equals(String.valueOf(b))){m++;System.out.println("MAL "+q+": "+a+" en vez de "+b);}}
 static String d(String j){String[] x=Buzon.destino(j);return x==null?"null":x[0];}
 public static void main(String[] z) throws Exception {
 for(String s:new String[]{"Alexa, recibe una ubicación","recibe ubicación","quiero recibir una dirección","muestra mi código","muéstrame el código QR","pide la ubicación del pasajero","me van a mandar una ubicación","saca el código para recibir ubicaciones","genera un QR","recibe la dirección de otro teléfono","que me manden la ubicación","dame el código"})v(s,Buzon.orden(s),1);
 for(String s:new String[]{"quita el código","cierra el QR","ya no recibas ubicaciones"})v(s,Buzon.orden(s),0);
 for(String s:new String[]{"manda mi ubicación a Juan","llévame a la dirección","cuál es mi ubicación","código postal de Coyoacán","pon música","busca una dirección","recuérdame pedir la dirección a Luis mañana","dame el código de la caja","dónde estoy"})v(s,Buzon.orden(s),-1);
 v("punto",d("{\"la\":19.432608,\"lo\":-99.133209,\"p\":12}"),"https://waze.com/ul?ll=19.432608,-99.133209&navigate=yes");
 v("cero",d("{\"la\":0,\"lo\":0}"),"null"); v("fuera",d("{\"la\":219.4,\"lo\":-99}"),"null"); v("basura",d("hola"),"null"); v("vacio",d("{\"d\":\"\"}"),"null");
 v("calle",d("{\"d\":\"Insurgentes Sur 1602, Benito Juárez\"}").startsWith("https://waze.com/ul?q=Insurgentes"),true);
 v("maps",d("{\"d\":\"https://www.google.com/maps?q=19.4326,-99.1332\"}"),"https://waze.com/ul?ll=19.4326,-99.1332&navigate=yes");
 v("corto",d("{\"d\":\"Mira https://maps.app.goo.gl/AbC123\"}"),"RESOLVER:https://maps.app.goo.gl/AbC123");
 v("otro enlace",d("{\"d\":\"entra a https://malo.com/x\"}"),"null"); v("esquema",d("{\"d\":\"intent://algo#Intent;end\"}"),"null"); v("largo",Buzon.destino("{\"d\":\""+new String(new char[390]).replace('\0','a')+"\"}")[1].length(),160);
 Buzon b=Buzon.nuevo(); v("liga",b.liga().matches("https://alexia-ir\\.gamontiel7\\.workers\\.dev/#[\\w-]{38}"),true);
 byte[] iv=new byte[12]; Cipher c=Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.ENCRYPT_MODE,new SecretKeySpec(Base64.getUrlDecoder().decode(b.llave),"AES"),new GCMParameterSpec(128,iv)); byte[] x=c.doFinal("{\"d\":\"ñu\"}".getBytes("UTF-8")),t=new byte[12+x.length]; System.arraycopy(x,0,t,12,x.length); v("cifrado",b.descifrar(Base64.getUrlEncoder().withoutPadding().encodeToString(t)),"{\"d\":\"ñu\"}");
 boolean cayo=false; t[14]^=1; try{b.descifrar(Base64.getUrlEncoder().withoutPadding().encodeToString(t));}catch(Exception e){cayo=true;} v("alterado",cayo,true);
 // El dibujo del QR ya se leyo con un lector de verdad; aqui se vigila que no cambie.
 boolean[][] q=Qr.de("https://alexia-ir.gamontiel7.workers.dev/#AAAAAAAAAAAAAAAABBBBBBBBBBBBBBBBBBBBBB"); StringBuilder s=new StringBuilder(); for(boolean[] f:q)for(boolean k:f)s.append(k?1:0); v("qr",q.length+" "+s.toString().hashCode(),"37 503390590");
 if(z.length>0){System.out.println(s);} v("qr largo",Qr.de(new String(new char[400]))==null,true);
 System.out.println((n-m)+" de "+n+" bien"); System.exit(m);} }

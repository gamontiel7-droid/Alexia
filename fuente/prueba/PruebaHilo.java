package com.axel.alexia;
/** Seguir la platica: que pregunta depende de lo anterior y cual es tema nuevo. */
public class PruebaHilo { static int m=0,n=0; static void v(String q,Object a,Object b){n++; if(!String.valueOf(a).equals(String.valueOf(b))){m++;System.out.println("MAL "+q+": "+a+" en vez de "+b);}}
 public static void main(String[] z){
 for(String s:new String[]{"¿y cuánto cuesta?","cuánto cuesta","cuál es mejor","¿por qué?","busca más de eso","y dónde lo venden","quién lo inventó","dime más","busca más información","y esa para qué sirve","cuándo abren","y en Puebla?","explícame eso","qué opinas de eso","otra opción","a qué hora cierran","busca cuánto cuesta ese"})v(s,Hilo.depende(s),true);
 for(String s:new String[]{"busca tacos","precio del dólar","quién ganó el mundial de 2022","cuánto cuesta un Toledo 2017","qué clima hay esta tarde","busca hoteles en Puebla","cuándo empieza la primavera en México","zapatos nike","qué es un agujero negro","dónde nació Benito Juárez en Oaxaca"})v(s,Hilo.depende(s),false);
 v("une",Hilo.une("Toyota Corolla 2020","y cuánto gasta"),"Toyota Corolla 2020: y cuánto gasta"); v("no une",Hilo.une("Toyota Corolla 2020","busca tacos"),"busca tacos"); v("vacio",Hilo.une("","y cuánto"),"y cuánto");
 for(String s:new String[]{"ábrelo en Google","enséñame los resultados","abre los resultados","muéstrame las fuentes"})v(s,Hilo.pideGoogle(s),true); for(String s:new String[]{"abre google","busca tacos en google","ver"})v(s,Hilo.pideGoogle(s),false);
 System.out.println((n-m)+" de "+n+" bien"); System.exit(m);} }

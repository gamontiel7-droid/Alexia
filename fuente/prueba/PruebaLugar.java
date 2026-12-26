package com.axel.alexia;
public class PruebaLugar { static int m=0,n=0; static void v(String q,Object a,Object b){ n++; if(!a.equals(b)){m++;System.out.println("MAL "+q+" -> "+a);} }
 public static void main(String[] z) throws Exception { if(z.length>0){ System.out.write(Lugar.ordenar(z[0],z.length>1).getBytes("UTF-8")); System.out.flush(); return; }
 v("cerca",Lugar.cerca("tacos","19.4,-99.1"),"https://www.google.com/maps/search/tacos/@19.4,-99.1,15z?hl=es-419"); v("sin punto",Lugar.cerca("tacos","").contains("/@"),false);
 v("mejores",Lugar.porCalificacion("los mejores tacos"),true); v("calif",Lugar.porCalificacion("tacos mejor calificados"),true); v("normal",Lugar.porCalificacion("farmacia"),false); v("mejoral",Lugar.porCalificacion("mejoralito"),false);
 Lugar l=Lugar.boton("https://alexia.invalid/ir?p=19.4283994,-99.1371241&n=Taquer%C3%ADa%20El%20%26%20Torito%2B"); v("nombre",l.nombre,"Taquería El & Torito+"); v("punto",l.punto,"19.4283994,-99.1371241");
 for(String x:new String[]{null,"https://alexia.invalid/ir?p=1,2&n=x","https://otra.com/ir?p=19.4,-99.1&n=x","https://alexia.invalid/ir?p=19.4,-99.1;x&n=a"}) v("no "+x,Lugar.boton(x)==null,true);
 v("waze",Mapas.enlace(false,"",new double[]{19.4283994,-99.1371241}),"https://waze.com/ul?ll=19.428399,-99.137124&navigate=yes"); v("maps",Mapas.paraAbrir(Mapas.enlace(true,"",new double[]{19.4283994,-99.1371241})),"google.navigation:q=19.428399%2C-99.137124");
 System.out.println((n-m)+" de "+n+" bien"); } }

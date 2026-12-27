package com.axel.alexia;
import java.util.*; import org.json.*;
/** El audio del DJ: separar las frases por sus silencios, que no se pierda ninguna, y las novedades juntas de varias versiones. */
public class PruebaLocutor { static int m=0,n=0; static void v(String q,Object a,Object b){ n++; if(!a.equals(b)){m++;System.out.println("MAL "+q+" -> "+a+" en vez de "+b);} }
 static Random r=new Random(5); static short[] arma(double... p){ int hz=24000; int t=0; for(double x:p) t+=(int)(Math.abs(x)*hz); short[] s=new short[t]; int i=0; for(double x:p){ int k=(int)(Math.abs(x)*hz); for(int j=0;j<k;j++,i++) s[i]=(short)(x>0?7000*Math.sin(i*.05)*(.6+.4*Math.sin(i*.0009))+r.nextGaussian()*200:r.nextGaussian()*12); } return s; }
 public static void main(String[] z) throws Exception {
  List<short[]> l=Locutor.separar(arma(-.4,3,-.25,1.5,-2,2.5,-1.8,1,-.3,2,-2.1,3,-.6),24000,4); v("cuatro frases con comas",l==null?0:l.size(),4); v("la primera completa",l!=null&&Math.abs(l.get(0).length/24000.0-4.9)<.3,true); v("la tercera completa",l!=null&&Math.abs(l.get(2).length/24000.0-3.45)<.3,true);
  v("vienen menos de las pedidas",Locutor.separar(arma(3,-2,3),24000,4)==null,true); v("sin silencios claros",Locutor.separar(arma(3,-.3,3,-.3,3),24000,3)==null,true); v("no se distingue",Locutor.separar(arma(3,-1,3,-1,3,-1,3),24000,3)==null,true); v("una sola",Locutor.separar(arma(-.5,4,-.5),24000,1).size(),1); v("mudo",Locutor.separar(new short[48000],24000,2)==null,true);
  int p=0; for(short x:l.get(0)) p=Math.max(p,Math.abs(x)); v("fuerte sin tronar",p>22000&&p<=31000,true);
  byte[] w=Locutor.wav(l.get(0),24000); v("ida y vuelta",Arrays.equals(Locutor.sonido(w),l.get(0)),true); v("sin encabezado",Locutor.sonido(new byte[]{1,0,2,0}).length,2);
  v("titulo",Locutor.corto("Querida - Remasterizado 2018 (feat. X)"),"Querida"); v("misma clave",Locutor.clave("Querida (En Vivo)","Juan Gabriel"),Locutor.clave("QUERIDA","juan gabriel"));
  Set<String> s=new HashSet<>(); String an=""; boolean rep=false; for(int i=0;i<60;i++){ String t=Locutor.presenta("La Chona","Los Tucanes"); if(t.equals(an))rep=true; an=t; s.add(t); if(!t.contains("La Chona")||!t.contains("Los Tucanes")||t.contains("{")) v("frase "+t,1,0);} v("no repite seguido",rep,false); v("variadas",s.size()>=14,true);
  JSONArray h=new JSONArray("[{codigo:70,nombre:'2.59',cambios:'DJ'},{codigo:69,nombre:'2.58',cambios:'Audio'},{codigo:68,nombre:'2.57',cambios:'Animar'}]"); v("se salto dos",Actualizador.Novedades.juntas(h,68,"DJ"),"• 2.59: DJ\n• 2.58: Audio"); v("al corriente",Actualizador.Novedades.juntas(h,70,"DJ"),"DJ"); v("sin historia",Actualizador.Novedades.juntas(null,3,"DJ"),"DJ");
  System.out.println((n-m)+" de "+n+" bien"); if(m>0)System.exit(1); } }

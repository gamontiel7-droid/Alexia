package com.axel.alexia;
import java.io.*; import java.nio.*; import java.nio.file.*; import java.util.*;
/** Simula grabar un nombre 5 veces y luego llamarla, con voces y ruidos que no se usaron para aprender. */
public class PruebaNombre {
  static short[] lee(String f) throws Exception { ShortBuffer s=ByteBuffer.wrap(Files.readAllBytes(Paths.get(f))).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer(); short[] x=new short[s.remaining()]; s.get(x); return x; }
  static List<float[]> rasgos(Oido o, short[] x) { List<float[]> l=new ArrayList<>(); o.reiniciar(); short[] b=new short[1280]; for(int i=0;(i+1)*1280<=x.length;i++){System.arraycopy(x,i*1280,b,0,1280); o.mirar(b); if(i>=16) l.add(o.memoria());} return l; }
  static float max(List<float[]> l, float[] m){ float r=0; for(float[] f:l){float s=m[1536]; for(int i=0;i<1536;i++)s+=f[i]*m[i]; r=Math.max(r,(float)(1/(1+Math.exp(-s))));} return r; }
  public static void main(String[] a) throws Exception {
    Oido o=new Oido(new FileInputStream("assets/oido.bin")); String d=a[0]+"/"; List<List<float[]>> neg=new ArrayList<>(); for(int i=0;i<190;i++) neg.add(rasgos(o,lee(d+"n"+i+".raw")));
    float[] u={.95f,.975f,.99f}; int[] s=new int[3],r=new int[3],p=new int[3],c=new int[3]; int ns=0,nn=0,ok=0,casos=0,acepta=0; long t=0;
    for(String l:Files.readAllLines(Paths.get(d+"casos.txt"))){ String i=l.split(";")[0]; short[] g=lee(d+i+"_g.raw"); Escucha e=new Escucha(); List<short[]> w=new ArrayList<>();
      for(int k=0;(k+1)*320<=g.length;k++){ short[] q=e.oir(Arrays.copyOfRange(g,k*320,k*320+320)); if(q!=null&&(q=Nombre.recortar(q))!=null) w.add(q); }
      casos++; if(w.size()==5) ok++; else System.out.println(l+" oyo "+w.size()); if(w.size()<4) continue;
      long x=System.nanoTime(); float[] m=Nombre.aprender(new FileInputStream("assets/nombre.bin"),o,w); t+=System.nanoTime()-x; if(Nombre.prueba(o,m,w,.95f)>=4) acepta++;
      for(int j=0;j<4;j++){ float v=max(rasgos(o,lee(d+i+"_s"+j+".raw")),m),z=max(rasgos(o,lee(d+i+"_r"+j+".raw")),m); ns++; for(int k=0;k<3;k++){if(v>=u[k])s[k]++; if(z>=u[k])r[k]++;} }
      for(int j=0;j<190;j++){ float v=max(neg.get(j),m); for(int k=0;k<3;k++) if(v>=u[k]){ if(j<150)p[k]++; else c[k]++; } } nn++; }
    System.out.println("grabo las 5: "+ok+" de "+casos+"; aceptados "+acepta+"; segundos por nombre "+t/1e9/nn);
    for(int k=0;k<3;k++) System.out.printf("limite %.3f: responde en silencio %d%%, con mucho ruido %d%%; falsas en frases %.2f%%, en canto %.2f%%%n",u[k],100*s[k]/ns,100*r[k]/ns,100.0*p[k]/nn/150,100.0*c[k]/nn/40);
  } }

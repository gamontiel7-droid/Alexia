package com.axel.alexia;
import java.io.*; import java.util.*;
/** Nombres nuevos: callado, con ruido y con la orden de corrido. */
public class PruebaNombre2 {
  static boolean juez(List<float[]> l,float[] m,float[] r){ Nombre.Juez z=new Nombre.Juez(); for(float[] f:l){ float s=m[1536]; for(int i=0;i<1536;i++) s+=f[i]*m[i]; if(z.oye((float)(1/(1+Math.exp(-s))),r[0],r[1])) return true; } return false; }
  public static void main(String[] a) throws Exception {
    Oido o=new Oido(new FileInputStream("assets/oido.bin")); String d="/tmp/jv/"; List<List<float[]>> neg=new ArrayList<>(); for(int i=0;i<190;i++) neg.add(PruebaNombre.rasgos(o,PruebaNombre.lee("/tmp/nm/n"+i+".raw")));
    float[] u={.8f,.9f,.95f,.975f,.99f}; int[][] hh=new int[4][5]; int[] ff=new int[5]; float[][] R={{.99f,.95f},{.985f,.9f},{.975f,.85f},{.975f,.8f},{.995f,.97f}}; char[] T={'s','r','c','d'}; int[][] h=new int[4][5]; int[] f=new int[5]; int n=0; long t=0; Map<String,int[]> por=new TreeMap<>();
    for(String l:java.nio.file.Files.readAllLines(new File(d+"casos.txt").toPath())){ String[] q=l.split(";"); short[] g=PruebaNombre.lee(d+q[0]+"_g.raw"); Escucha e=new Escucha(); List<short[]> w=new ArrayList<>();
      for(int k=0;(k+1)*320<=g.length;k++){ short[] z=e.oir(Arrays.copyOfRange(g,k*320,k*320+320)); if(z!=null&&(z=Nombre.recortar(z))!=null) w.add(z); }
      if(w.size()<4){System.out.println(l+" "+w.size()); continue;} long x=System.nanoTime(); float[] m=Nombre.aprender(new FileInputStream("assets/nombre.bin"),o,w); t+=System.nanoTime()-x; n++;
      int[] p=por.computeIfAbsent(q[1],k->new int[3]);
      for(int y=0;y<4;y++) for(int j=0;j<2;j++){ List<float[]> rr=PruebaNombre.rasgos(o,PruebaNombre.lee(d+q[0]+"_"+T[y]+j+".raw")); float v=PruebaNombre.max(rr,m); for(int k=0;k<5;k++) if(juez(rr,m,R[k])) hh[y][k]++; for(int k=0;k<5;k++) if(v>=u[k]) h[y][k]++; if(v>=.95f) p[0]++; p[1]++; }
      for(int j=0;j<190;j++){ float v=PruebaNombre.max(neg.get(j),m); for(int k=0;k<5;k++) if(juez(neg.get(j),m,R[k])) ff[k]++; for(int k=0;k<5;k++) if(v>=u[k]) f[k]++; if(v>=.95f) p[2]++; } }
    System.out.println("limite  solo ruido corrido corrido+ruido falsas(de "+n*190+")  seg/nombre "+t/1e9/n);
    for(int k=0;k<5;k++) System.out.printf("%.3f   %d%%  %d%%  %d%%  %d%%   %d%n",u[k],100*h[0][k]/n/2,100*h[1][k]/n/2,100*h[2][k]/n/2,100*h[3][k]/n/2,f[k]);
    for(int k=0;k<5;k++) System.out.printf("juez %.3f/%.3f   %d%%  %d%%  %d%%  %d%%   %d%n",R[k][0],R[k][1],100*hh[0][k]/n/2,100*hh[1][k]/n/2,100*hh[2][k]/n/2,100*hh[3][k]/n/2,ff[k]);
    for(String k:por.keySet()) System.out.print(k+" "+100*por.get(k)[0]/por.get(k)[1]+"% falsas "+por.get(k)[2]+"; "); System.out.println(); } }

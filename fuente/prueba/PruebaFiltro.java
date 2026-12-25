import java.nio.*; import java.nio.file.*; import java.io.*; import java.util.*;
import com.axel.alexia.Oido;
/** Compara el detector de la app con el del entrenamiento, clip por clip. */
public class PruebaFiltro { public static void main(String[] a) throws Exception {
  Oido o=new Oido(new FileInputStream("assets/oido.bin")); Map<String,int[]> r=new TreeMap<>(); int igual=0,n=0; long t=0,bl=0;
  for (String l: Files.readAllLines(Paths.get(a[0],"lista.txt"))) { String[] p=l.split(";"); ShortBuffer s=ByteBuffer.wrap(Files.readAllBytes(Paths.get(a[0],p[0]+".raw"))).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer();
    o.reiniciar(); short[] b=new short[1280]; boolean si=false; long x=System.nanoTime(); while(s.remaining()>=1280){s.get(b); si|=o.oye(b,.1f,.5f); bl++;} t+=System.nanoTime()-x;
    int[] c=r.computeIfAbsent(p[1],q->new int[2]); c[1]++; if(si)c[0]++; n++; if(si==p[2].equals("1"))igual++; }
  r.forEach((k,v)->System.out.println(k+": se activa "+v[0]+" de "+v[1])); System.out.println("igual al entrenamiento: "+igual+" de "+n+", ms por bloque "+t/1e6/bl); } }

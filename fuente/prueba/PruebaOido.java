import com.axel.alexia.Oido;
import java.io.*; import java.nio.file.*;
public class PruebaOido { public static void main(String[] a) throws Exception {
  Oido o=new Oido(new FileInputStream("assets/oido.bin"));
  for(String f:a){ byte[] b=Files.readAllBytes(Paths.get(f)); o.reiniciar(); float max=0; short[] s=new short[1280]; int n=(b.length-44)/2; int act=0; float prev=0; StringBuilder sb=new StringBuilder();
   long t=System.nanoTime(); int bl=0;
   for(int k=-25;k*1280+1280<=n+8*1280;k++){ for(int i=0;i<1280;i++){int p=k*1280+i; s[i]=(p<0||p>=n)?0:(short)((b[44+2*p]&255)|(b[45+2*p]<<8));} float v=o.escuchar(s); if(k>=0)sb.append(String.format("%.4f ",v)); if(v>=.5&&prev<.5)act++; prev=v; if(v>max)max=v; bl++; }
   System.out.printf("%s max=%.4f activaciones=%d ms/bloque=%.2f%n",new File(f).getName(),max,act,(System.nanoTime()-t)/1e6/bl); if(System.getenv("V")!=null)System.out.println(sb);
 }}}

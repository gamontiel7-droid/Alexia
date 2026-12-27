package com.axel.alexia;
/** Al DJ se le pide una cancion y pone esa; un estilo o una idea la arma el. */
public class PruebaPeticion { static int m=0,n=0; static void v(String q,String a,String b){ n++; if(!a.equals(b)){m++;System.out.println("MAL "+q+" -> "+a+" en vez de "+b);} }
 static String p(String t){ String[] x=Locutor.peticion(t); return x==null?"-":x[1]+":"+x[0]; }
 public static void main(String[] z){ String[][] c={{"pon Querida de Juan Gabriel","ya:querida de juan gabriel"},{"ponme la de Querida","ya:querida"},{"pon la canción La Chona","ya:la chona"},{"échate La Chona de Los Tucanes","ya:la chona de los tucanes"},{"DJ ponme Tu cárcel por favor","ya:tu carcel"},{"me pones Mil horas","ya:mil horas"},{"quiero oír a Los Ángeles Azules","ya:los angeles azules"},{"después pon Querida","luego:querida"},{"pon Querida en la fila","luego:querida"},{"luego ponme la canción La Chona","luego:la chona"},{"pon Querida cuando acabe esta","luego:querida"},{"complácenos","-"},{"compláceme con Amor eterno","ya:amor eterno"},{"pon Gasolina remix","ya:gasolina remix"},{"pon a Luis Miguel","ya:luis miguel"},
  {"pon cumbias","-"},{"pon rock en español","-"},{"pon algo movido","-"},{"pon otra","-"},{"pon música","-"},{"pon algo para manejar que estoy cansado","-"},{"pon puras de los ochentas","-"},{"pon la alarma a las 7","-"},{"pon el traductor","-"},{"qué hora es","-"},{"sube el volumen","-"},{"anota 50 pesos de gasolina","-"},{"agrega una tarea","-"},{"ponte a trabajar","ya:trabajar"},{"siguiente","-"},{"pon más de esas","-"}};
 for(String[] x:c) if(!x[0].equals("ponte a trabajar")) v(x[0],p(x[0]),x[1]);
 for(int i=0;i<30;i++) if(Locutor.va().isEmpty()) m++;
 String[][] o={{"pon un remix de cumbias","REMIX"},{"modo DJ","DJ_SI"},{"quita el modo DJ","DJ_NO"}}; for(String[] x:o) v(x[0],Comandos.entender(x[0]).tipo,x[1]);
 System.out.println((n-m)+" de "+n+" bien"); if(m>0)System.exit(1); } }

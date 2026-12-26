package com.axel.alexia;
/** PIN de llamadas: bueno, malo y numeros inventados. */
public class PruebaPin { static int m=0,n=0; static void v(String q,boolean b){n++; if(!b){m++;System.out.println("MAL "+q);}}
 public static void main(String[] a) throws Exception { String s=Alarma.sellar("4827"); v("bueno",Alarma.bueno("4827",s)); v("malo",!Alarma.bueno("4828",s)); v("vacio",!Alarma.bueno("",s)); v("no se guarda el pin",!s.contains("4827"));
 String r=Agenda.revuelto("5512345678","Ana",s,"1111"); v("largo",r.matches("[2-9][0-9]{9}")); v("no es el real",!r.equals("5512345678")); v("mismo pin, mismo numero",r.equals(Agenda.revuelto("5512345678","Ana",s,"1111"))); v("otro pin, otro numero",!r.equals(Agenda.revuelto("5512345678","Ana",s,"1112"))); v("cada quien el suyo",!r.equals(Agenda.revuelto("5512345678","Beto",s,"1111")));
 int igual=0; for(int i=0;i<5000;i++){ String x=String.format("55%08d",i*7919%100000000); if(Agenda.revuelto(x,"C"+i,s,"9999").equals(x))igual++; } v("5000 contactos, ninguno real",igual==0);
 v("con mas",Agenda.revuelto("+525512345678","Ana",s,"1").matches("[0-9]{12}")); v("corto",Agenda.revuelto("070","B",s,"1").length()==8); v("bonito",Agenda.bonito("5512345678").equals("55 1234 5678")); v("911",Agenda.emergencia("911"));
 System.out.println((n-m)+" de "+n+" bien"); } }
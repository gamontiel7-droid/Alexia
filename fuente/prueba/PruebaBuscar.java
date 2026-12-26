package com.axel.alexia;
/** "Pon" es musica; lo demas se busca o se analiza. */
public class PruebaBuscar { static int m=0,n=0;
 static String d(String s){String t=Escrito.emparejar(s,"Alexa",false);Pedido p=Pedido.de(t);if(p!=null)return p.tipo+":"+p.que;Comandos.Orden o=Comandos.entender(t);return o.tipo.equals(Comandos.PONER)&&!Comandos.pideMusica(t)?"BUSCAR:"+o.valor:o.tipo.equals(Comandos.CHARLA)?"CHARLA":o.tipo+":"+o.valor;}
 public static void main(String[] z){ String[][] t={
 {"busca tacos","BUSCAR:tacos"},{"buscar tacos","BUSCAR:tacos"},{"Alexa, busca zapatos nike","BUSCAR:zapatos nike"},{"busca qué es la inflación","BUSCAR:que es la inflacion"},{"busca imágenes de gatos","BUSCAR:imagenes de gatos"},{"busca el clima","BUSCAR:el clima"},{"búscame un mecánico","BUSCAR:un mecanico"},{"quiero buscar un hotel","BUSCAR:un hotel"},{"ayúdame a buscar un mecánico","BUSCAR:un mecanico"},{"dame información de seguros","BUSCAR:seguros"},{"encuentra un taller","BUSCAR:un taller"},{"busca Querida de Juan Gabriel","BUSCAR:querida de juan gabriel"},{"abre la búsqueda","BUSCAR:"},{"buscador","BUSCAR:"},{"busca","BUSCAR:"},{"abre el buscador","BUSCAR:"},{"dame tacos","BUSCAR:tacos"},
 {"busca en google tacos al pastor","web:tacos al pastor"},{"busca restaurantes cerca","lugares:restaurantes"},{"busca videos de gatos","VIDEO:gatos"},{"busca mi otro teléfono","BUSCA_OTRO:"},
 {"pon cumbias","PONER:cumbias"},{"pon Querida de Juan Gabriel","PONER:querida de juan gabriel"},{"toca salsa","PONER:salsa"},{"busca la canción Querida","PONER:querida"},{"busca música de Luis Miguel","PONER:luis miguel"},{"busca a Bad Bunny en Spotify","PONER:a bad bunny"},{"quiero escuchar rock","PONER:rock"},{"dame música de Maná","PONER:mana"},
 {"tacos al pastor","CHARLA"},{"precio del dólar","CHARLA"},{"qué es un agujero negro","CHARLA"},{"cumbias","CHARLA"}};
 for(String[] x:t){n++;String r=d(x[0]);if(!r.equals(x[1])){m++;System.out.println("MAL "+x[0]+": "+r+" en vez de "+x[1]);}}
 for(String s:new String[]{"tacos al pastor","cumbias","precio del dolar","zapatos"}){n++;if(Comandos.pideMusica(s)){m++;System.out.println("MAL musica "+s);}}
 System.out.println((n-m)+" de "+n+" bien"); System.exit(m);} }

package com.axel.alexia;
public class PruebaPedido { public static void main(String[] z){ int m=0; String[][] c={
 {"busca en internet cuánto cuesta un Toledo 2017","web|cuanto cuesta un toledo 2017"},{"busca los requisitos de la verificación en Google","web|los requisitos de la verificacion"},{"averigua quién ganó anoche","web|quien gano anoche"},{"googlea clima en Toluca","web|clima en toluca"},{"busca noticias de Uber México","web|noticias de uber mexico"},
 {"investiga cómo registrar una marca","hondo|como registrar una marca"},{"Alexa, quiero que me investigues sobre seguros de auto para plataforma","hondo|seguros de auto para plataforma"},
 {"busca tacos cerca","lugares|tacos"},{"dónde hay una farmacia cerca de aquí","lugares|farmacia"},{"recomiéndame restaurantes de mariscos cerca de mí","lugares|restaurantes de mariscos"},{"la gasolinera más cercana","lugares|gasolinera"},{"dime qué talleres mecánicos hay cerca","lugares|talleres mecanicos"},{"busca un lugar para comer pozole cerca","lugares|pozole"},
 {"busca si la marca Daleviral está libre","marca|daleviral"},{"está disponible la marca Dalevoz","marca|dalevoz"},{"revisa la marca Alexia en el IMPI","marca|alexia"},
 {"léeme el resultado","leer|"},{"qué encontraste","leer|"},{"dime lo que investigaste","leer|"},
 {"busca Querida de Juan Gabriel","null"},{"busca a Bad Bunny en Spotify","null"},{"busca mi teléfono","null"},{"pon cumbia","null"},{"qué hora es","null"},{"llévame a la farmacia","null"},{"checa mis mensajes","null"},{"quiero música para dormir","null"}};
 for(String[] x:c){Pedido p=Pedido.de(x[0]); String r=p==null?"null":p.toString(); if(!r.equals(x[1])){m++;System.out.println("MAL "+x[0]+" -> "+r+" / "+x[1]);}} System.out.println((c.length-m)+" de "+c.length+" bien"); }}

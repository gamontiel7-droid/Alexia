package com.axel.alexia;
public class PruebaDestino { public static void main(String[] a){ String[][] c={
{"Usa Waze para manejar a Reforma 222: https://waze.com/ul/h9g3qrkju2","https://waze.com/ul/h9g3qrkju2?navigate=yes"},
{"https://www.waze.com/ul?ll=19.432608%2C-99.133209&navigate=yes&zoom=17","https://waze.com/ul?ll=19.432608,-99.133209&navigate=yes"},
{"<html><body><a href=\"https://ul.waze.com/ul?ll=19.43260,-99.13320&amp;navigate=no\">x</a></body></html>","https://waze.com/ul?ll=19.43260,-99.13320&navigate=yes"},
{"https://www.waze.com/live-map/directions?to=ll.19.4326%2C-99.1332","https://waze.com/ul?ll=19.4326,-99.1332&navigate=yes"},
{"https://maps.google.com/?q=19.4270,-99.1677","https://waze.com/ul?ll=19.4270,-99.1677&navigate=yes"},
{"https://www.google.com/maps/place/Angel/@19.42,-99.16,17z/data=!3d19.4270245!4d-99.1676647","https://waze.com/ul?ll=19.4270245,-99.1676647&navigate=yes"},
{"Mira https://maps.app.goo.gl/AbC123","RESOLVER:https://maps.app.goo.gl/AbC123"},
{"geo:0,0?q=Zocalo+CDMX","https://waze.com/ul?q=Zocalo%20CDMX&navigate=yes"},{"geo:19.4326,-99.1332?q=19.4327,-99.1333(Casa)","https://waze.com/ul?ll=19.4327,-99.1333&navigate=yes"},
{"Insurgentes Sur 1602, CDMX","https://waze.com/ul?q=Insurgentes%20Sur%201602%2C%20CDMX&navigate=yes"},
{"https://malo.com/ul?ll=19.4326,-99.1332","null"},{"https://waze.com@malo.com/ul/h1","null"},{"https://waze.com.malo.com/ul/h1","null"},{"http://google.com/url?q=http://malo.com","null"},{"hola","null"},
{"https://www.google.com/maps/place/Mollafenari,+Elizi,+Bab-%C4%B1+Ali+Cd.+No:27,+34120+Fatih/data=!4m2!3m1!1s0x14cab996a54299cb:0x40acb197d028d115?utm_source=mstt_1&entry=gps","https://waze.com/ul?q=Mollafenari%2C%20Elizi%2C%20Bab-%C4%B1%20Ali%20Cd.%20No%3A27%2C%2034120%20Fatih&navigate=yes"},
{"https://www.google.com/maps/dir//Plaza+Sat%C3%A9lite,+Naucalpan/@19.51,-99.23,15z/data=!4m8","https://waze.com/ul?q=Plaza%20Sat%C3%A9lite%2C%20Naucalpan&navigate=yes"},
{"https://www.google.com/maps/dir/19.4,-99.1/19.5101,-99.2332/data=!3m1","https://waze.com/ul?ll=19.5101,-99.2332&navigate=yes"},
{"https://www.google.com/maps/dir/Mi+casa/Reforma+222","https://waze.com/ul?q=Reforma%20222&navigate=yes"},
{"https://www.google.com/maps/search/19.4326,+-99.1332?entry=tts","https://waze.com/ul?ll=19.4326,-99.1332&navigate=yes"},
{"https://share.google/AbC123","RESOLVER:https://share.google/AbC123"},{"https://g.co/kgs/Ab1","RESOLVER:https://g.co/kgs/Ab1"},
{"https://maps.app.goo.gl/?link=https%3A%2F%2Fwww.google.com%2Fmaps%2Fplace%2FAngel%2F%4019.42%2C-99.16%2C17z","https://waze.com/ul?q=Angel&navigate=yes"},
{"https://consent.google.com/m?continue=https%3A%2F%2Fwww.google.com%2Fmaps%3Fq%3D19.4270%2C-99.1677&gl=MX","https://waze.com/ul?ll=19.4270,-99.1677&navigate=yes"},
{"P:<script>x=\"https://www.google.com/maps/preview/place/Angel/data\\u003d!3d19.4270!4d-99.1676\"","https://waze.com/ul?ll=19.4270,-99.1676&navigate=yes"},{"P:<meta content='https://maps.google.com/maps/api/staticmap?center=19.4270%2C-99.1676&amp;zoom=1'>","https://waze.com/ul?ll=19.4270,-99.1676&navigate=yes"},{"P:<p>nada</p>","null"},
{"N:Plaza Satélite\nhttps://maps.app.goo.gl/x","https://waze.com/ul?q=Plaza%20Sat%C3%A9lite&navigate=yes"},{"N:https://maps.app.goo.gl/x","null"}};
int m=0; for(String[] x:c){String r=String.valueOf(x[0].startsWith("P:")?Destino.enPagina(x[0].substring(2)):x[0].startsWith("N:")?Destino.porNombre(x[0].substring(2),null):Destino.waze(x[0])); if(!r.equals(x[1])){m++;System.out.println("MAL "+x[0]+"\n -> "+r);}} System.out.println((c.length-m)+" de "+c.length+" bien");}}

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
{"https://malo.com/ul?ll=19.4326,-99.1332","null"},{"https://waze.com@malo.com/ul/h1","null"},{"https://waze.com.malo.com/ul/h1","null"},{"http://google.com/url?q=http://malo.com","null"},{"hola","null"}};
int m=0; for(String[] x:c){String r=String.valueOf(Destino.waze(x[0])); if(!r.equals(x[1])){m++;System.out.println("MAL "+x[0]+"\n -> "+r);}} System.out.println((c.length-m)+" de "+c.length+" bien");}}

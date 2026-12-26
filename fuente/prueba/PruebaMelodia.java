package com.axel.alexia;
public class PruebaMelodia { public static void main(String[] a) throws Exception { short[] m=Melodia.tocar(); int mx=0; double e=0; for(short s:m){mx=Math.max(mx,Math.abs(s)); e+=s*(double)s;} int salto=Math.abs(m[0]-m[m.length-1]); System.out.println(m.length/22050+" s, pico "+mx+", rms "+(int)Math.sqrt(e/m.length)+", salto en la union "+salto); } }

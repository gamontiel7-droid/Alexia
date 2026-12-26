package com.axel.alexia;

import java.net.URLDecoder;
import java.net.URLEncoder;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Lee de la direccion de Google Maps que lugar esta abierto, y arma las direcciones. */
final class Lugar {
    String nombre = "", punto = "";
    static Lugar de(String u) {
        if (u == null) return null;
        Matcher m = Pattern.compile("^https://(?:www|maps)\\.google\\.[a-z.]+/maps/place/([^/@?]+)").matcher(u);
        if (!m.find()) return null;
        Lugar l = new Lugar();
        try { l.nombre = URLDecoder.decode(m.group(1), "UTF-8").trim(); } catch (Exception e) { return null; }
        String todo = u;
        try { if (!u.contains("!3d")) todo = URLDecoder.decode(u, "UTF-8"); } catch (Exception e) { /* tal cual */ }
        Matcher p = Pattern.compile("!3d(-?\\d{1,2}\\.\\d+)!4d(-?\\d{1,3}\\.\\d+)").matcher(todo);
        while (p.find()) l.punto = p.group(1) + "," + p.group(2);
        if (l.punto.isEmpty()) { p = Pattern.compile("/@(-?\\d{1,2}\\.\\d+),(-?\\d{1,3}\\.\\d+)").matcher(todo); if (p.find()) l.punto = p.group(1) + "," + p.group(2); }
        return l.nombre.isEmpty() || l.punto.isEmpty() ? null : l;
    }
    /** punto: "19.43,-99.13" o vacio si no se sabe donde esta. */
    static String cerca(String que, String punto) {
        String q = c(que.matches("(?i).*\\bmejor(es)?\\b.*") ? que : "mejores " + que);
        return "https://www.google.com/maps/search/" + (punto.isEmpty() ? c(que + " cerca de mí") + "/" : q + "/@" + punto + ",15z") + "?hl=es-419";
    }
    static String google(String que) { return "https://www.google.com/search?hl=es-419&gl=mx&q=" + c(que); }
    private static String c(String s) { try { return URLEncoder.encode(s, "UTF-8"); } catch (Exception e) { return ""; } }

    /** Pone primero los de mejor calificacion, tomando en cuenta cuanta gente opino. Solo cambia el orden en que se ven. */
    static final String ORDENAR = "(function(){try{var f=document.querySelector('[role=feed]');if(!f)return 0;var n=0,k=[],c=f.children,i;"
            + "for(i=0;i<c.length;i++){var a=c[i].getAttribute('role')=='article'?c[i]:c[i].querySelector('[role=article]');var s=-1;"
            + "if(a){var g=a.querySelector('[role=img][aria-label*=estrella]'),m=g&&/([0-5])[.,](\\d)\\s*estrellas?\\s*([\\d.,]*)/.exec(g.getAttribute('aria-label'));"
            + "s=0;if(m){var r=parseFloat(m[1]+'.'+m[2]),q=parseInt((m[3]||'0').replace(/[.,]/g,''),10)||0;s=(r*q+4.0*60)/(q+60);n++}}k.push([!!a,s])}"
            + "if(n<2)return n;var ini=-1,fin=-1;for(i=0;i<k.length;i++)if(k[i][0]){if(ini<0)ini=i;fin=i}"
            + "f.style.display='flex';f.style.flexDirection='column';"
            + "for(i=0;i<k.length;i++){c[i].style.flexShrink='0';c[i].style.order=k[i][0]?String(100000-Math.round(k[i][1]*10000)):i<ini?'0':i>fin?'200000':'150000'}return n}catch(e){return -1}})()";
}

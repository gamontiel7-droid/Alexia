package com.axel.alexia;

import java.net.URLDecoder;
import java.net.URLEncoder;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Lee de la direccion de Google Maps que lugar esta abierto, y arma las direcciones. */
final class Lugar {
    String nombre = "", punto = "", calle = "";
    double km;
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
        return "https://www.google.com/maps/search/" + (punto.isEmpty() ? c(que + " cerca de mí") + "/" : c(que) + "/@" + punto + ",15z") + "?hl=es-419";
    }
    /** Solo si pide "los mejores" va primero la calificacion; si no, siempre lo mas cercano. */
    static boolean porCalificacion(String que) { return que.matches("(?i).*\\b(mejor(es)?|calificad[oa]s?)\\b.*"); }
    /** Lo que manda el boton Ir de cada lugar; null si no es eso. */
    static Lugar boton(String u) {
        Matcher m = Pattern.compile("^https://alexia\\.invalid/ir\\?p=(-?\\d{1,2}\\.\\d+),(-?\\d{1,3}\\.\\d+)&n=(.*)$").matcher(u == null ? "" : u);
        if (!m.find()) return null;
        Lugar l = new Lugar();
        l.punto = m.group(1) + "," + m.group(2);
        try { l.nombre = URLDecoder.decode(m.group(3).replace("+", "%2B"), "UTF-8").trim(); } catch (Exception e) { l.nombre = ""; }
        return l;
    }
    /** Las pestañas de Google: 0 todo, 1 imagenes, 2 videos, 3 noticias, 4 compras. */
    static String google(String que, int cual) { return google(que) + (cual == 1 ? "&udm=2" : cual == 2 ? "&udm=7" : cual == 3 ? "&tbm=nws" : cual == 4 ? "&udm=28" : ""); }
    static String google(String que) { return "https://www.google.com/search?hl=es-419&gl=mx&q=" + c(que); }
    private static String c(String s) { try { return URLEncoder.encode(s, "UTF-8"); } catch (Exception e) { return ""; } }

    /**
     * Acomoda la lista de Google: primero lo mas cercano (o lo mejor calificado, si asi lo pidio), y a cada lugar le pone
     * en grande su calificacion, la distancia en linea recta y el boton Ir. Se puede repetir sin que se enciman.
     */
    static String ordenar(String punto, boolean calificacion) {
        String[] p = punto.split(",");
        return "(function(){try{var LA=" + (p.length == 2 ? Double.parseDouble(p[0]) + ",LO=" + Double.parseDouble(p[1]) : "null,LO=null") + ",CAL=" + calificacion + ";" + ORDENAR;
    }
    private static final String ORDENAR = "var f=document.querySelector('[role=feed]');if(!f)return 0;var n=0,k=[],c=f.children,i,R=Math.PI/180;"
            + "for(i=0;i<c.length;i++){var a=c[i].getAttribute('role')=='article'?c[i]:c[i].querySelector('[role=article]');if(!a){k.push(null);continue}"
            + "var g=a.querySelector('[role=img][aria-label*=estrella]'),m=g&&/([0-5])(?:[.,](\\d))?\\s*estrellas?\\s*([\\d.,]*)/.exec(g.getAttribute('aria-label')),r=m?parseFloat(m[1]+'.'+(m[2]||'0')):0,q=m?parseInt((m[3]||'0').replace(/[.,]/g,''),10)||0:0;"
            + "var l=a.querySelector('a[href*=\"/maps/place/\"]'),h=l&&/!3d(-?\\d+\\.\\d+)!4d(-?\\d+\\.\\d+)/.exec(l.href),d=-1;"
            + "if(h&&LA!==null){var y=(h[1]-LA)*R,x=(h[2]-LO)*R,s=Math.pow(Math.sin(y/2),2)+Math.cos(LA*R)*Math.cos(h[1]*R)*Math.pow(Math.sin(x/2),2);d=12742*Math.asin(Math.sqrt(s))}"
            + "n++;k.push(CAL||LA===null?100000-Math.round((r*q+240)/(q+60)*10000):d<0?90000:Math.round(d*100)+1000);"
            + "var t=(r?'\u2605 '+r.toFixed(1):'Sin calificaci\u00f3n'),w=(q?q.toLocaleString('es-MX')+(q==1?' opini\u00f3n':' opiniones'):'')+(d>=0?(q?' \u00b7 ':'')+'a '+(d<1?Math.max(10,Math.round(d*100)*10)+' m':d.toFixed(1)+' km'):'');"
            + "var b=a.querySelector('.alexia-c');if(!b){b=document.createElement('div');b.className='alexia-c';b.style.cssText='position:relative;z-index:9;display:flex;align-items:center;gap:10px;margin:10px 14px 4px 24px;font-family:sans-serif;pointer-events:none';"
            + "var e=document.createElement('div');e.style.cssText='font-size:26px;font-weight:700;color:#8a5a00;background:#fff1cc;border-radius:12px;padding:5px 12px;white-space:nowrap';var o=document.createElement('div');o.style.cssText='flex:1;font-size:16px;font-weight:600;color:#333;line-height:1.25';b.appendChild(e);b.appendChild(o);"
            + "if(h){var z=document.createElement('button');z.textContent='Ir';z.style.cssText='pointer-events:auto;font-size:22px;font-weight:700;color:#fff;background:#1b8a4b;border:0;border-radius:14px;min-width:78px;height:50px';"
            + "(function(H,N){z.addEventListener('click',function(v){v.preventDefault();v.stopPropagation();location.href='https://alexia.invalid/ir?p='+H[1]+','+H[2]+'&n='+encodeURIComponent(N)},true)})(h,l.getAttribute('aria-label')||'');b.appendChild(z)}"
            + "a.insertBefore(b,a.firstChild)}"
            + "if(b.children[0].textContent!=t){b.children[0].textContent=t;b.children[0].style.fontSize=r?'26px':'15px'}if(b.children[1].textContent!=w)b.children[1].textContent=w}"
            + "if(n<2)return n;var ini=-1,fin=-1;for(i=0;i<k.length;i++)if(k[i]!==null){if(ini<0)ini=i;fin=i}"
            + "f.style.display='flex';f.style.flexDirection='column';"
            + "for(i=0;i<k.length;i++){c[i].style.flexShrink='0';c[i].style.order=k[i]!==null?String(k[i]):i<ini?'0':i>fin?'900000':'800000'}return n}catch(e){return -1}})()";
}

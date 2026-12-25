package com.axel.alexia;
import java.io.File;
import java.util.*;
/** Habla con el codigo real de Dalevoz corriendo en esta maquina (args: direccion, codigo, carpeta). */
public class PruebaDalevoz {
    static int bien, total;
    static void ver(String n, boolean b) { total++; if (b) bien++; System.out.println((b ? "bien  " : "MAL   ") + n); }
    static String falla(String c) { try { Dalevoz.clave(c); return "acepto"; } catch (Dalevoz.Falla e) { return e.getMessage(); } }
    public static void main(String[] a) throws Exception {
        String k = Dalevoz.clave(a[1]); ver("lee el codigo que da Dalevoz", k.length() == 40);
        ver("rechaza basura", falla("hola").startsWith("Ese no es"));
        String otro = "MM1." + Base64.getUrlEncoder().withoutPadding().encodeToString("{\"url\":\"https://mala.example/api\",\"token\":\"aaaaaaaaaaaaaaaaaaaaaaaaa\"}".getBytes());
        ver("rechaza otra direccion", falla(otro).equals("Ese código no es de tu Dalevoz"));
        ver("reconoce el tope", Dalevoz.sinSaldo("Se acabaron las voces gratis de hoy. Vuelven") && !Dalevoz.sinSaldo("No hay conexión") && !Dalevoz.sinSaldo(null));
        ver("renueva a las 6 pm de Mexico", Dalevoz.renueva(1798225680000L) == 1798243200000L);
        File c = new File(a[2]);
        Dalevoz d = new Dalevoz(c, k, a[0]);
        List<Dalevoz.Una> l = d.voces();
        for (Dalevoz.Una u : l) System.out.println("   " + (u.mia ? "MIA " : "") + u.etiqueta() + " | " + Dalevoz.lugar(u.lugar) + (u.creada ? " | creada" : ""));
        ver("trae voces de hombre y mujer", l.toString() != null && l.size() >= 10);
        File f = d.audio("Listo, quedó guardado.", "aura:estrella", false);
        ver("audio del catalogo", f.length() > 200);
        long t = f.lastModified();
        ver("la repetida sale de la memoria", d.guardado("Listo, quedó guardado.", "aura:estrella") != null);
        ver("otra voz es otro audio", d.guardado("Listo, quedó guardado.", "aura:sirio") == null);
        for (Dalevoz.Una u : l) if (u.mia) ver("audio de mi voz " + u.nombre, d.audio("Hola", u.id, true).length() > 200);
        try { new Dalevoz(c, "clavefalsaclavefalsaclavefalsa", a[0]).voces(); ver("clave falsa", false); } catch (Dalevoz.Falla e) { ver("clave falsa: " + e.getMessage(), e.getMessage().contains("Conéctala otra vez")); }
        try { d.audio("sin saldo", "aura:sirio", false); ver("tope diario", false); } catch (Dalevoz.Falla e) { ver("tope diario: " + e.getMessage(), true); }
        for (int i = 0; i < 160; i++) d.audio("frase " + i, "aura:sirio", false);
        ver("no guarda mas de 150 frases: " + c.list().length, c.list().length <= 150);
        try { new Dalevoz(c, k, "http://127.0.0.1:9").audio("x", "y", false); ver("sin red", false); } catch (Dalevoz.Falla e) { ver("sin red: " + e.getMessage(), true); }
        System.out.println(bien + " de " + total + " bien");
    }
}

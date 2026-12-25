package com.axel.alexia;
import java.net.*; import java.util.*;
/** Un solo telefono activo, avisos por la red y enlaces de voz (args: direccion de un Dalevoz de mentira). */
public class PruebaTurno { static int b, t;
  static void ver(String n, boolean si) { t++; if (si) b++; else System.out.println("MAL " + n); }
  static String falla(String c, String casa) { try { Dalevoz.recetas(c, casa); return ""; } catch (Dalevoz.Falla e) { return e.getMessage(); } }
  public static void main(String[] z) throws Exception {
    Turno.Aviso a = Turno.leer(Turno.texto("0123456789abcdef", 50, "Redmi|de\nAxel <b>"));
    ver("aviso ida y vuelta", a != null && a.desde == 50 && a.nombre.equals("Redmi de Axel b"));
    ver("no se confunde con direccion en versiones viejas", Destino.waze(Turno.texto("0123456789abcdef", 50, "Redmi")) == null);
    ver("basura", Turno.leer("ALEXIA!|x|1|n") == null && Turno.leer("hola") == null && Turno.leer(null) == null);
    // mil juegos al azar: 3 telefonos, el ultimo que toca gana y los avisos llegan en desorden o se pierden
    Random r = new Random(4); int mal = 0;
    for (int j = 0; j < 1000; j++) { String[] id = {"aaaaaaaa", "bbbbbbbb", "cccccccc"}; long[] d = {1, 1, 1}; boolean[] ac = {true, true, true}; long reloj = 10; int ultimo = -1;
      for (int k = 0; k < 6; k++) { ultimo = r.nextInt(3); reloj += r.nextInt(2) + 1; d[ultimo] = reloj; ac[ultimo] = true; if (r.nextBoolean()) for (int o = 0; o < 3; o++) if (o != ultimo && r.nextInt(3) > 0) { Turno.Aviso v = Turno.leer(Turno.texto(id[ultimo], d[ultimo], "x")); if (Turno.decidir(ac[o], id[o], d[o], v) == Turno.PAUSAR) ac[o] = false; } }
      for (int vuelta = 0; vuelta < 2; vuelta++) for (int s = 0; s < 3; s++) if (ac[s]) for (int o = 0; o < 3; o++) if (o != s && Turno.decidir(ac[o], id[o], d[o], Turno.leer(Turno.texto(id[s], d[s], "x"))) == Turno.PAUSAR) ac[o] = false;
      int n = 0; for (boolean q : ac) if (q) n++; if (n != 1 || !ac[ultimo]) mal++; }
    ver("queda activo solo el ultimo (fallas " + mal + ")", mal == 0);
    final List<String> oidos = Collections.synchronizedList(new ArrayList<String>());
    new Faro("bbbbbbbb", "B", 8787, new Faro.Oyente() { @Override public void aviso(Turno.Aviso x) { oidos.add(x.id + x.desde); } }); Thread.sleep(300);
    DatagramSocket s = new DatagramSocket(); for (String m : new String[]{Turno.texto("aaaaaaaa", 7, "A"), Turno.texto("bbbbbbbb", 8, "yo"), "ALEXIA!basura"}) { byte[] q = m.getBytes("UTF-8"); s.send(new DatagramPacket(q, q.length, InetAddress.getByName("127.0.0.1"), 8788)); } Thread.sleep(400);
    ver("por la red " + oidos, oidos.toString().equals("[aaaaaaaa7]"));
    s.setSoTimeout(1000); byte[] q = "ALEXIA?".getBytes(); s.send(new DatagramPacket(q, q.length, InetAddress.getByName("127.0.0.1"), 8788)); DatagramPacket p = new DatagramPacket(new byte[300], 300); s.receive(p); ver("el estereo lo sigue encontrando", new String(p.getData(), 0, p.getLength()).startsWith("ALEXIA1|bbbbbbbb|8787"));
    String k = "0a1b2c3d4e5f60718293";
    ver("lee enlace", k.equals(Dalevoz.paquete("Mira mi voz: https://dalevoz.gamontiel7.workers.dev/paquete/" + k + " Escúchala")));
    ver("otro sitio no", Dalevoz.paquete("https://dalevoz.malo.dev/paquete/" + k) == null && Dalevoz.paquete(null) == null);
    List<Dalevoz.Receta> l = Dalevoz.recetas(k, z[0]); Dalevoz.Receta x = l.get(0);
    ver("tono y velocidad", l.size() == 2 && x.nombre.equals("Norteño") && x.hombre && x.tono == -3 && x.ritmo == 140 && x.graves == 6 && x.agudos == -2 && x.parecida().equals("aura:sirio"));
    ver("muestra", l.get(1).tipo.equals("muestra"));
    ver("enlace apagado: " + falla("ffffffffffffffffffff", z[0]), falla("ffffffffffffffffffff", z[0]).equals("Ese enlace ya no está activo en Dalevoz"));
    System.out.println(b + " de " + t + " bien"); System.exit(0); } }

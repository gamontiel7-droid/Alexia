package com.axel.alexia;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** El orden que el le da a los cuadros de Ajustes. */
final class Orden {
    private Orden() { }
    /** Primero lo guardado; lo que sea nuevo entra junto a su vecino de siempre, para que nada se pierda. */
    static List<String> aplicar(List<String> todos, String guardado) {
        List<String> r = new ArrayList<String>();
        if (guardado != null) for (String x : Arrays.asList(guardado.split("\n"))) if (todos.contains(x) && !r.contains(x)) r.add(x);
        if (r.isEmpty()) return new ArrayList<String>(todos);
        for (int i = 0; i < todos.size(); i++) {
            String x = todos.get(i);
            if (r.contains(x)) continue;
            r.add(i == 0 ? 0 : r.indexOf(todos.get(i - 1)) + 1, x);
        }
        return r;
    }
    static void mover(List<String> l, int de, int a) { if (de < 0 || de >= l.size() || a < 0 || a >= l.size()) return; l.add(a, l.remove(de)); }
    static String guardar(List<String> l) { StringBuilder s = new StringBuilder(); for (String x : l) { if (s.length() > 0) s.append('\n'); s.append(x); } return s.toString(); }
}

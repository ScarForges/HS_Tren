package com.hubsocial.tren.gancho;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.ToIntFunction;

final class Taller {
    record Coste(String item, String nombre, int tiene, int pide) {
        boolean llega() {
            return tiene >= pide;
        }
    }

    enum Estado { LISTA, FALTA, CERRADA, MAXIMA }

    record Ficha(String id, String nombre, int rango, int rangos, int paso, int pasos, String ahora, String luego, Estado estado, String cierre, List<Coste> coste, int compras, double completa, boolean recomendada) {
        Ficha recomendar() {
            return new Ficha(id, nombre, rango, rangos, paso, pasos, ahora, luego, estado, cierre, coste, compras, completa, true);
        }
    }

    record Resultado(String id, int pasos, boolean rango, boolean hito, String titulo, String texto) {
    }

    private Taller() {
    }

    private static MejorasTren.Rama rama(String id) {
        for (MejorasTren.Rama r : MejorasTren.RAMAS) {
            if (r.id().equals(id)) {
                return r;
            }
        }
        return null;
    }

    static List<Ficha> fichas(ToIntFunction<String> bolsa, boolean maximo) {
        List<Ficha> l = new ArrayList<>();
        for (MejorasTren.Rama r : MejorasTren.RAMAS) {
            l.add(ficha(r, bolsa, maximo));
        }
        int mejor = -1;
        double nota = 0;
        for (int i = 0; i < l.size(); i++) {
            Ficha f = l.get(i);
            if (f.estado() != Estado.LISTA && f.estado() != Estado.FALTA) {
                continue;
            }
            double q = (f.estado() == Estado.LISTA ? 100 : 20 * f.completa()) + PESO[i] + 4 * f.paso() - 5 * f.rango();
            if (mejor < 0 || q > nota) {
                nota = q;
                mejor = i;
            }
        }
        if (mejor >= 0) {
            Ficha f = l.get(mejor);
            l.set(mejor, new Ficha(f.id(), f.nombre(), f.rango(), f.rangos(), f.paso(), f.pasos(), f.ahora(), f.luego(),
                    f.estado(), f.cierre(), f.coste(), f.compras(), f.completa(), true));
        }
        return l;
    }

    private static final double[] PESO = {9, 7, 5, 8, 2, 4, 11};

    static Ficha ficha(MejorasTren.Rama r, ToIntFunction<String> bolsa) {
        return ficha(r, bolsa, true);
    }

    private static Ficha ficha(MejorasTren.Rama r, ToIntFunction<String> bolsa, boolean maximo) {
        int n = MejorasTren.nivel(r), p = MejorasTren.paso(r);
        boolean tope = MejorasTren.siguiente(r) == null, abierta = !tope && r.activa() && MejorasTren.abierta(r);
        List<Mejoras.Material> pide = List.of();
        for (int k = p; k < MejorasTren.PASOS && !tope; k++) {
            pide = sumar(pide, MejorasTren.costePaso(r, n, k));
        }
        int compras = abierta && llega(pide, bolsa) ? MejorasTren.PASOS - p : 0;
        List<Coste> coste = new ArrayList<>();
        double hay = 0, total = 0;
        for (Mejoras.Material m : pide) {
            int t = bolsa.applyAsInt(m.item());
            coste.add(new Coste(m.item(), Pulido.corto(m.item()), t, m.cantidad()));
            hay += Math.min(1, t / (double) m.cantidad());
            total++;
        }
        Estado e = tope ? Estado.MAXIMA : !abierta ? Estado.CERRADA : compras > 0 ? Estado.LISTA : Estado.FALTA;
        String cierre = e != Estado.CERRADA ? "" : MejorasTren.cuando(r);
        return new Ficha(r.id(), MejorasTren.ramaT(r), n, r.maximo(), p, MejorasTren.PASOS, efecto(r, n, p),
                tope ? "" : efecto(r, n + 1, 0),
                e, cierre, coste, compras, total == 0 ? 1 : hay / total, false);
    }

    private static List<Mejoras.Material> sumar(List<Mejoras.Material> a, List<Mejoras.Material> b) {
        List<Mejoras.Material> l = new ArrayList<>(a);
        for (Mejoras.Material m : b) {
            int i = 0;
            while (i < l.size() && !l.get(i).item().equals(m.item())) {
                i++;
            }
            if (i < l.size()) {
                l.set(i, new Mejoras.Material(m.item(), l.get(i).cantidad() + m.cantidad(), m.modelo()));
            } else {
                l.add(m);
            }
        }
        return l;
    }

    private static boolean llega(List<Mejoras.Material> c, ToIntFunction<String> bolsa) {
        for (Mejoras.Material m : c) {
            if (bolsa.applyAsInt(m.item()) < m.cantidad()) {
                return false;
            }
        }
        return true;
    }

    static Resultado comprar(String id, boolean maximo, Mesa.Inventario inv, boolean guardar) {
        MejorasTren.Rama r = rama(id);
        if (r == null) {
            return new Resultado(id, 0, false, false, "", "");
        }
        int antes = MejorasTren.nivelTren(), n0 = MejorasTren.nivel(r), dados = 0;
        String aviso = "";
        if (maximo && MejorasTren.siguiente(r) != null) {
            List<Mejoras.Material> total = List.of();
            for (int k = MejorasTren.paso(r); k < MejorasTren.PASOS; k++) {
                total = sumar(total, MejorasTren.costePaso(r, n0, k));
            }
            if (inv == null || !inv.tiene(total)) {
                return new Resultado(id, 0, false, false, Pulido.conTilde(r.nombre()), Pulido.conTilde(r.nombre()) + ": aún te falta material");
            }
        }
        while (dados < (maximo ? MejorasTren.PASOS : 1) && MejorasTren.nivel(r) == n0) {
            int c = MesaTren.compras;
            aviso = MesaTren.comprar(r, inv, guardar).replace("[Tren] ", "");
            if (MesaTren.compras == c) {
                break;
            }
            dados++;
        }
        int ahora = MejorasTren.nivelTren(), n = MejorasTren.nivel(r), p = MejorasTren.paso(r);
        boolean rango = n > n0, hito = ahora / MejorasTren.HITO > antes / MejorasTren.HITO;
        String nombre = Pulido.conTilde(r.nombre());
        if (dados == 0) {
            return new Resultado(id, 0, false, false, nombre, aviso);
        }
        String titulo = rango ? "¡" + nombre + " " + n + "!" : nombre + " +" + dados;
        String texto = rango ? mayuscula(r.niveles().get(n).nombre()) : T.es(efecto(r, n, p));
        if (hito) {
            texto += " · ¡Nivel " + ahora / MejorasTren.HITO * MejorasTren.HITO + " del tren! Botín x" + Yunque.dec(MejorasTren.multBotin(ahora));
        }
        return new Resultado(id, dados, rango, hito, titulo, texto);
    }

    private static String pct(double d) {
        return "+" + Math.round(d * 100) + " %";
    }

    static String mayuscula(String s) {
        return s.isEmpty() ? s : s.substring(0, 1).toUpperCase(Locale.ROOT) + s.substring(1);
    }

    static String efecto(MejorasTren.Rama r, int n, int p) {
        double a = n + p / (double) MejorasTren.PASOS;
        return switch (r.id()) {
            case "motor" -> T.r("hsgancho.efecto.motor", "n", Math.round(a * 10));
            case "blindaje" -> T.r("hsgancho.efecto.blindaje", "n", Math.round(a * 10));
            case "caldera" -> {
                double dep = 1 + 0.25 * Math.min(1, a) + 0.25 * Math.max(0, Math.min(1, a - 2));
                double gas = 1 - 0.1 * Math.max(0, Math.min(1, a - 1)) - 0.1 * Math.max(0, Math.min(1, a - 3));
                yield T.r("hsgancho.efecto.caldera", "n", Math.round((dep / gas - 1) * 100));
            }
            case "grua" -> n == 0 ? obra(p) : T.r("hsgancho.efecto.grua", "s",
                    T.dec(String.format(Locale.ROOT, "%.1f", n >= 3 ? 6 : n == 2 ? 8 - 2 * (a - 2) : 12 - 4 * (a - 1)).replace(".0", "")));
            case "carga" -> p > 0 ? obra(p) : T.r(n == 0 ? "hsgancho.efecto.carga0" : n == 1 ? "hsgancho.efecto.carga1"
                    : n == 2 ? "hsgancho.efecto.carga2" : "hsgancho.efecto.carga3");
            case "mirador" -> p > 0 ? obra(p) : n == 0 ? T.r("hsgancho.efecto.mirador0") : T.r("hsgancho.efecto.mirador", "n", n, "max", 3);
            default -> p > 0 ? obra(p) : T.r("hsgancho.efecto.vagones", "n", n + 1);
        };
    }

    private static String obra(int p) {
        return p == 0 ? T.r("hsgancho.efecto.sinMontar") : T.r("hsgancho.efecto.obras", "p", p, "total", MejorasTren.PASOS);
    }
}

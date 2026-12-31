package com.hubsocial.tren;

import java.util.concurrent.ThreadLocalRandom;

final class Tramos {
    record Botin(String item, int min, int max, int peso, String nombre) {
    }

    record Pedido(String item, int cantidad, String nombre) {
    }

    record Tramo(String nombre, String mundo, String pista, double velocidad, String[] bloqueNodo, int sepMin, int sepMax, Botin[] botin,
                 Pedido[] encargo, String roca) {
        Botin tirar() {
            int total = 0;
            for (Botin b : botin) {
                total += b.peso();
            }
            int r = ThreadLocalRandom.current().nextInt(total);
            for (Botin b : botin) {
                r -= b.peso();
                if (r < 0) {
                    return b;
                }
            }
            return botin[0];
        }

        String encargoTexto() {
            java.util.List<String> l = new java.util.ArrayList<>();
            for (Pedido p : encargo) {
                l.add(T.r("hstren.encargo.linea", "n", p.cantidad(), "item", Tramos.item(p.item())));
            }
            return String.join(", ", l);
        }
    }

    static final Tramo[] TRAMOS = {
            new Tramo("Pradera", "HS_Tren_Pradera",
                    "Engancha montones y échalos a la caldera.", 4.5,
                    new String[]{"Furniture_Village_Crate", "Wood_Oak_Trunk"}, 8, 13, new Botin[]{
                    new Botin("Ingredient_Fibre", 2, 4, 24, "Fibra"),
                    new Botin("Ingredient_Stick", 2, 4, 22, "Palos"),
                    new Botin("Rubble_Stone", 2, 5, 22, "Piedra"),
                    new Botin("Ingredient_Bar_Copper", 1, 2, 22, "Lingote de cobre"),
                    new Botin("Ingredient_Leather_Light", 1, 1, 16, "Cuero ligero"),
                    new Botin("Plant_Fruit_Apple", 1, 2, 3, "Manzana")},
                    new Pedido[]{new Pedido("Ingredient_Fibre", 4, "Fibra"), new Pedido("Rubble_Stone", 3, "Piedra")}, "Rock_Stone"),
            new Tramo("Bosque", "HS_Tren_Bosque",
                    "El bosque da carbón y cuero ya hechos: engánchalos de los montones.", 5.2,
                    new String[]{"Wood_Oak_Trunk", "Furniture_Village_Crate"}, 8, 13, new Botin[]{
                    new Botin("Wood_Oak_Trunk", 2, 4, 32, "Tronco de roble"),
                    new Botin("Ingredient_Charcoal", 1, 2, 22, "Carbón"),
                    new Botin("Ingredient_Leather_Light", 1, 1, 22, "Cuero ligero"),
                    new Botin("Food_Wildmeat_Cooked", 1, 2, 6, "Carne asada"),
                    new Botin("Ingredient_Stick", 2, 3, 12, "Palos"),
                    new Botin("Rubble_Stone", 2, 4, 6, "Piedra")},
                    new Pedido[]{new Pedido("Wood_Oak_Trunk", 4, "Tronco de roble"), new Pedido("Ingredient_Charcoal", 2, "Carbón")}, "Rock_Stone_Mossy"),
            new Tramo("Cañón de cobre", "HS_Tren_Canon",
                    "Aquí hay cobre: engánchalo de los montones y a la caldera.", 6.0,
                    new String[]{"Ore_Copper_Stone", "Furniture_Ancient_Crate"}, 8, 12, new Botin[]{
                    new Botin("Ingredient_Bar_Copper", 1, 2, 42, "Lingote de cobre"),
                    new Botin("Ingredient_Stick", 2, 3, 14, "Palos"),
                    new Botin("Rubble_Stone", 2, 4, 10, "Piedra"),
                    new Botin("Ingredient_Leather_Light", 1, 1, 20, "Cuero ligero"),
                    new Botin("Ingredient_Leather_Medium", 1, 1, 14, "Cuero medio")},
                    new Pedido[]{new Pedido("Ingredient_Bar_Copper", 3, "Lingote de cobre"),
                            new Pedido("Ingredient_Leather_Light", 1, "Cuero ligero")}, "Rock_Sandstone_Red"),
            new Tramo("Tundra de hierro", "HS_Tren_Tundra",
                    "Hierro y cobre para la caldera: último tramo en tierra firme.", 6.5,
                    new String[]{"Ore_Iron_Stone", "Furniture_Ancient_Crate"}, 7, 12, new Botin[]{
                    new Botin("Ingredient_Bar_Iron", 1, 2, 28, "Lingote de hierro"),
                    new Botin("Ingredient_Bar_Copper", 1, 2, 30, "Lingote de cobre"),
                    new Botin("Ingredient_Leather_Medium", 1, 1, 14, "Cuero medio"),
                    new Botin("Ingredient_Leather_Light", 1, 1, 14, "Cuero ligero"),
                    new Botin("Ingredient_Bar_Silver", 1, 1, 14, "Lingote de plata")},
                    new Pedido[]{new Pedido("Ingredient_Bar_Iron", 3, "Lingote de hierro"),
                            new Pedido("Ingredient_Bar_Copper", 2, "Lingote de cobre")}, "Rock_Slate"),

            new Tramo("Mar de sal", "HS_Tren_Desierto",
                    "Zona 2 · Vía aérea sobre la sal: solo voladores y pesca aérea con el gancho.", 7.0,
                    new String[]{"Ore_Copper_Stone", "Furniture_Ancient_Crate"}, 8, 12, new Botin[]{
                    new Botin("Ingredient_Bar_Iron", 1, 3, 30, "Lingote de hierro"),
                    new Botin("Ingredient_Bar_Silver", 1, 2, 28, "Lingote de plata"),
                    new Botin("Ingredient_Bar_Gold", 1, 1, 16, "Lingote de oro"),
                    new Botin("Ingredient_Leather_Medium", 1, 1, 14, "Cuero medio"),
                    new Botin("Ingredient_Leather_Heavy", 1, 1, 12, "Cuero pesado")},
                    new Pedido[]{new Pedido("Ingredient_Bar_Iron", 3, "Lingote de hierro"),
                            new Pedido("Ingredient_Bar_Silver", 1, "Lingote de plata")}, "Rock_Salt"),
            new Tramo("Abismo rojo", "HS_Tren_Volcan",
                    "Viaducto sobre la lava: cumple el encargo para activar la rampa al Espacio.", 7.5,
                    new String[]{"Ore_Gold_Volcanic", "Ore_Adamantite_Magma"}, 7, 12, new Botin[]{
                    new Botin("Ingredient_Bar_Adamantite", 1, 2, 38, "Lingote de adamantita"),
                    new Botin("Ingredient_Bar_Gold", 1, 1, 24, "Lingote de oro"),
                    new Botin("Ingredient_Bar_Cobalt", 1, 1, 18, "Lingote de cobalto"),
                    new Botin("Ingredient_Leather_Heavy", 1, 1, 20, "Cuero pesado")},
                    new Pedido[]{new Pedido("Ingredient_Bar_Adamantite", 3, "Lingote de adamantita"),
                            new Pedido("Ingredient_Bar_Gold", 1, "Lingote de oro")}, "Rock_Basalt"),

            new Tramo("El Espacio", "HS_Tren_Ceniza",
                    "Zona 3 · Sin vías entre estrellas y asteroides: ¡equípate para el Gobliterator!", 8.0,
                    new String[]{"Ore_Cobalt_Shale", "Ore_Adamantite_Magma"}, 7, 12, new Botin[]{
                    new Botin("Ingredient_Bar_Adamantite", 1, 2, 35, "Lingote de adamantita"),
                    new Botin("Ingredient_Bar_Cobalt", 1, 2, 30, "Lingote de cobalto"),
                    new Botin("Ingredient_Leather_Heavy", 1, 1, 20, "Cuero pesado"),
                    new Botin("Ingredient_Bar_Gold", 1, 1, 15, "Lingote de oro")},
                    new Pedido[]{new Pedido("Ingredient_Bar_Adamantite", 4, "Lingote de adamantita"),
                            new Pedido("Ingredient_Bar_Cobalt", 2, "Lingote de cobalto")}, "Rock_Volcanic"),
    };

    static final int CAJA_ANTERIOR = 25, CAJA_ENCARGO = 50;
    static final java.util.Set<String> COMUNES = java.util.Set.of("Ingredient_Fibre", "Ingredient_Stick", "Rubble_Stone");

    static Object[] botinCaja() {
        int t = Math.max(0, Math.min(TRAMOS.length - 1, Partida.P.tramo));
        ThreadLocalRandom r = ThreadLocalRandom.current();
        Juego j = Partida.P.activo;
        if (j != null && t < TUNELES && (j.vueltas > 0 || r.nextInt(100) < CAJA_ENCARGO)) {
            for (Pedido p : TRAMOS[t].encargo()) {
                int f = p.cantidad() - Partida.P.entregado.getOrDefault(p.item(), 0);
                if (f > 0) {
                    return new Object[]{p.item(), Math.min(3, f)};
                }
            }
        }
        Tramo tr = TRAMOS[t > 0 && zona(t) == 1 && r.nextInt(100) < CAJA_ANTERIOR ? t - 1 : t];
        Botin b = tr.tirar();
        for (int i = 0; i < 6 && COMUNES.contains(b.item()); i++) {
            b = tr.tirar();
        }
        return new Object[]{b.item(), b.max() + 1};
    }

    static final String RUTA = "HS_Tren_Ruta";

    static final int[] FV = {750, 1550, 2450, 3400, 4500, 5600, 6800};
    static final int[] FRONTERA = FV.clone();
    static final int TUNEL_MEDIO = 95;
    static final int TUNELES = FRONTERA.length - 1;
    static final int SIERRAS = 5;

    static int zona(int tramo) {
        return tramo < 4 ? 1 : tramo < 6 ? 2 : 3;
    }

    static String nombreZona(int z) {
        return T.r(z == 1 ? "hstren.zona.1" : z == 2 ? "hstren.zona.2" : "hstren.zona.3");
    }

    static int indice(Tramo t) {
        for (int i = 0; i < TRAMOS.length; i++) {
            if (TRAMOS[i] == t) {
                return i;
            }
        }
        return 0;
    }

    static String nombreT(int i) {
        return T.r("hstren.tramo." + i);
    }

    static String nombreT(Tramo t) {
        return nombreT(indice(t));
    }

    static String pistaT(Tramo t) {
        return T.r("hstren.tramo." + indice(t) + ".pista");
    }

    static String delT(Tramo t) {
        return T.r("hstren.tramo." + indice(t) + ".del");
    }

    static String item(String id) {
        return T.r("hstren.item." + id);
    }

    static int primerTramo(int z) {
        return z <= 1 ? 0 : z == 2 ? 4 : 6;
    }

    static double virt(double x) {
        return Frontera.actual.virt(x);
    }

    static int aMundo(int v) {
        return (int) Math.floor(Frontera.actual.aMundo(v));
    }

    static boolean enRepeticion(double x) {
        return Frontera.actual.enRepeticion(x);
    }

    static void refrescar() {
        Frontera f = Frontera.actual;
        for (int k = 0; k < FV.length; k++) {
            FRONTERA[k] = (int) Math.floor(f.aMundo(FV[k]));
        }
    }

    static int nivelV(double v) {
        int n = 0;
        while (n < TUNELES && v >= FV[n]) {
            n++;
        }
        return n;
    }

    static int nivel(double x) {
        return nivelV(virt(x));
    }

    static boolean enAbismo(double x) {
        int n = nivel(x);
        return n == 4 || n == 5;
    }

    static boolean enEspacio(double x) {
        return nivel(x) >= 6;
    }

    static boolean tieneTunel(int k) {
        return k >= 0 && k < SIERRAS;
    }

    static int tunelDeV(int v) {
        for (int k = 0; k < SIERRAS; k++) {
            if (v >= FV[k] - TUNEL_MEDIO && v <= FV[k] + TUNEL_MEDIO) {
                return k;
            }
        }
        return -1;
    }

    static int tunelDe(int x) {
        return tunelDeV((int) Math.floor(virt(x)));
    }

    static int bocaEntradaV(int k) {
        return tieneTunel(k) ? FV[k] - TUNEL_MEDIO : FV[Math.min(k, FV.length - 1)] - 32;
    }

    static int bocaSalidaV(int k) {
        return tieneTunel(k) ? FV[k] + TUNEL_MEDIO : FV[Math.min(k, FV.length - 1)];
    }

    static int bocaEntrada(int k) {
        return aMundo(bocaEntradaV(k));
    }

    static int bocaSalida(int k) {
        return aMundo(bocaSalidaV(k));
    }

    static String ruta() {
        return RUTA;
    }

    static String del(Tramo t) {
        String n = t.nombre();
        if (n.startsWith("Tierras")) {
            return "de las " + n;
        }
        if (n.startsWith("Tundra") || n.startsWith("Montaña") || n.startsWith("Costa") || n.startsWith("Pradera")) {
            return "de la " + n;
        }
        if (n.startsWith("El ")) {
            return "hacia " + n;
        }
        return "del " + n;
    }

    private Tramos() {
    }
}

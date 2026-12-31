package com.hubsocial.tren.gancho;

import java.util.LinkedHashMap;
import java.util.Map;

final class Materiales {
    record Material(String clave, String item, String bloque, boolean mena, String pieza, float escala, boolean madera) {
    }

    private static final String PIEZA = "HS_Gancho_Pieza_";
    static final Map<String, Material> POR_ITEM = new LinkedHashMap<>();

    static {
        monte("palos", "Ingredient_Stick", "Palos", Mejoras.PALO, 3f, true);
        monte("rocas", "Rubble_Stone", "Rocas", Mejoras.ROCA, 3f, false);
        mena("cobre", "Copper", "Ore_Copper_Stone");
        mena("hierro", "Iron", "Ore_Iron_Stone");
        mena("plata", "Silver", "Ore_Silver_Stone");
        mena("oro", "Gold", "Ore_Gold_Volcanic");
        mena("cobalto", "Cobalt", "Ore_Cobalt_Shale");
        mena("adamantita", "Adamantite", "Ore_Adamantite_Magma");
        monte("roble", "Wood_Oak_Trunk", "Roble", PIEZA + "Tronco_Roble", 1.6f, true);
        monte("palmera", "Wood_Palm_Trunk", "Palmera", PIEZA + "Tronco_Palmera", 1.6f, true);
        monte("fibra", "Ingredient_Fibre", "Fibra", PIEZA + "Fibra", 1.2f, true);
        monte("manzana", "Plant_Fruit_Apple", "Manzana", PIEZA + "Manzana", 2.0f, true);
        monte("savia", "Ingredient_Tree_Sap", "Savia", PIEZA + "Savia", 3.5f, true);
        monte("piel_ligera", "Ingredient_Hide_Light", "Piel_Ligera", PIEZA + "Piel_Ligera", 2.0f, true);
        monte("piel_media", "Ingredient_Hide_Medium", "Piel_Media", PIEZA + "Piel_Media", 2.0f, true);
        monte("piel_pesada", "Ingredient_Hide_Heavy", "Piel_Pesada", PIEZA + "Piel_Pesada", 2.0f, true);
        monte("carne", "Food_Wildmeat_Raw", "Carne", PIEZA + "Carne", 1.2f, false);
        monte("pescado", "Food_Fish_Raw", "Pescado", PIEZA + "Pescado", 1.2f, true);
        monte("carbon", "Ingredient_Charcoal", "Carbon", PIEZA + "Carbon", 2.0f, true);
        monte("esencia", "Ingredient_Fire_Essence", "Esencia", PIEZA + "Esencia", 2.2f, false);
        lingote("lingote_cobre", "Copper", "Ore_Copper_Stone");
        lingote("lingote_hierro", "Iron", "Ore_Iron_Stone");
        lingote("lingote_plata", "Silver", "Ore_Silver_Stone");
        lingote("lingote_oro", "Gold", "Ore_Gold_Volcanic");
        lingote("lingote_cobalto", "Cobalt", "Ore_Cobalt_Shale");
        lingote("lingote_adamantita", "Adamantite", "Ore_Adamantite_Magma");
        monte("cuero_ligero", "Ingredient_Leather_Light", "Piel_Ligera", PIEZA + "Piel_Ligera", 2.0f, true);
        monte("cuero_medio", "Ingredient_Leather_Medium", "Piel_Media", PIEZA + "Piel_Media", 2.0f, true);
        monte("cuero_pesado", "Ingredient_Leather_Heavy", "Piel_Pesada", PIEZA + "Piel_Pesada", 2.0f, true);
        monte("railes", "Rail", "Palos", Mejoras.PALO, 3f, true);
        monte("carne_asada", "Food_Wildmeat_Cooked", "Carne", PIEZA + "Carne", 1.2f, false);
    }

    private static void lingote(String clave, String metal, String bloque) {
        poner(new Material(clave, "Ingredient_Bar_" + metal, bloque, true, PIEZA + "Mena_" + metal, 1.2f, false));
    }

    private Materiales() {
    }

    private static void poner(Material m) {
        POR_ITEM.put(m.item(), m);
    }

    private static void mena(String clave, String metal, String bloque) {
        poner(new Material(clave, "Ore_" + metal, bloque, true, PIEZA + "Mena_" + metal, 1.2f, false));
    }

    private static void monte(String clave, String item, String nombre, String pieza, float escala, boolean madera) {
        poner(new Material(clave, item, "HS_Gancho_Monte_" + nombre + "_", false, pieza, escala, madera));
    }

    static Material de(String item) {
        return item == null ? null : POR_ITEM.get(item);
    }

    static Material porClave(String clave) {
        for (Material m : POR_ITEM.values()) {
            if (m.clave().equalsIgnoreCase(clave)) {
                return m;
            }
        }
        return null;
    }
}

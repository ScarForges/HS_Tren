package com.hubsocial.tren;

import java.util.Map;

record EstiloVia(
        String balasto, String borde, String traviesa, String carril,
        boolean caballete, String tablero, String pilar, String barandilla,
        String anden, String tejado, String madera, String poste, String portal) {
    static final EstiloVia PRADERA = new EstiloVia(
            "Soil_Gravel", "Soil_Gravel_Mossy", "Wood_Darkwood_Planks", "Metal_Iron_Half",
            true, "Wood_Darkwood_Planks", "Wood_Darkwood_Beam", "Wood_Darkwood_Fence",
            "Rock_Stone_Brick", "Wood_Redwood_Planks_Half", "Wood_Lightwood_Planks", "Wood_Darkwood_Beam", "Rock_Stone_Brick");

    static final EstiloVia BOSQUE = new EstiloVia(
            "Soil_Gravel_Mossy", "Soil_Needles", "Wood_Hardwood_Planks", "Metal_Iron_Half",
            true, "Wood_Hardwood_Planks", "Wood_Hardwood_Beam", "Wood_Hardwood_Fence",
            "Wood_Hardwood_Planks", "Wood_Greenwood_Planks_Half", "Wood_Softwood_Planks", "Wood_Hardwood_Beam", "Rock_Stone_Brick");

    static final EstiloVia CANON = new EstiloVia(
            "Soil_Gravel_Sand_Red", "Soil_Gravel_Sand", "Wood_Darkwood_Planks", "Metal_Iron_Half",
            false, "Rock_Sandstone_Red_Brick", "Rock_Sandstone_Red_Brick", "Rock_Sandstone_Red_Brick_Half",
            "Rock_Sandstone_Red_Brick_Smooth", "Soil_Clay_Smooth_Red_Half", "Wood_Drywood_Planks", "Wood_Drywood_Beam", "Rock_Sandstone_Brick");

    static final EstiloVia TUNDRA = new EstiloVia(
            "Soil_Slate_Gravel", "Soil_Gravel", "Wood_Softwood_Planks", "Metal_Iron_Half",
            false, "Rock_Slate_Brick", "Rock_Slate_Brick", "Metal_Copper_Fence",
            "Soil_Snow_Brick", "Wood_Darkwood_Planks_Half", "Wood_Softwood_Planks", "Wood_Softwood_Beam", "Rock_Calcite_Brick");

    static final EstiloVia VOLCAN = new EstiloVia(
            "Soil_Calcite_Gravel", "Soil_Magma_Cooled_Gravel", "Wood_Blackwood_Planks", "Metal_Iron_Half",
            false, "Rock_Basalt_Brick", "Rock_Basalt_Brick", "Rock_Basalt_Brick_Half",
            "Rock_Volcanic_Brick", "Wood_Redwood_Planks_Half", "Rock_Basalt_Brick", "Wood_Blackwood_Beam", "Rock_Sandstone_Red_Brick");

    static final EstiloVia COSTA = new EstiloVia(
            "Soil_Gravel", "Soil_Gravel_Sand_White", "Wood_Darkwood_Planks", "Metal_Iron_Half",
            true, "Wood_Tropicalwood_Planks", "Wood_Tropicalwood_Beam", "Wood_Tropicalwood_Fence",
            "Rock_Sandstone_White_Brick", "Soil_Clay_Smooth_Blue_Half", "Wood_Lightwood_Planks", "Wood_Tropicalwood_Beam", "Rock_Stone_Brick");

    static final EstiloVia PANTANO = new EstiloVia(
            "Soil_Gravel_Mossy", "Soil_Mud", "Wood_Deadwood_Planks", "Metal_Iron_Half",
            true, "Wood_Deadwood_Planks", "Wood_Deadwood_Beam", "Wood_Deadwood_Fence",
            "Rock_Shale_Brick", "Wood_Greenwood_Planks_Half", "Wood_Deadwood_Planks", "Wood_Deadwood_Beam", "Rock_Stone_Brick");

    static final EstiloVia DESIERTO = new EstiloVia(
            "Soil_Quartzite_Gravel", "Soil_Gravel_Sand_White", "Wood_Darkwood_Planks", "Metal_Iron_Half",
            false, "Rock_Sandstone_White_Brick", "Rock_Sandstone_White_Brick", "Rock_Sandstone_Brick_Half",
            "Rock_Sandstone_White_Brick", "Soil_Clay_Smooth_Orange_Half", "Rock_Sandstone_White_Brick", "Wood_Goldenwood_Beam", "Rock_Sandstone_Red_Brick");

    static final EstiloVia MONTANA = new EstiloVia(
            "Soil_Slate_Gravel", "Soil_Gravel", "Wood_Softwood_Planks", "Metal_Iron_Half",
            false, "Rock_Slate_Brick", "Rock_Slate_Brick", "Rock_Slate_Brick_Half",
            "Rock_Calcite_Brick", "Wood_Redwood_Planks_Half", "Wood_Softwood_Planks", "Wood_Softwood_Beam", "Rock_Slate_Brick");

    static final EstiloVia CENIZA = new EstiloVia(
            "Soil_Pebbles", "Soil_Magma_Cooled_Gravel", "Wood_Blackwood_Planks", "Metal_Iron_Half",
            true, "Wood_Blackwood_Planks", "Wood_Blackwood_Beam", "Wood_Blackwood_Fence",
            "Rock_Volcanic_Brick", "Wood_Darkwood_Planks_Half", "Rock_Stone_Brick", "Wood_Blackwood_Beam", "Rock_Stone_Brick");

    private static final Map<String, EstiloVia> POR_MUNDO = Map.of(
            "HS_Tren_Pradera", PRADERA,
            "HS_Tren_Bosque", BOSQUE,
            "HS_Tren_Canon", CANON,
            "HS_Tren_Tundra", TUNDRA,
            "HS_Tren_Volcan", VOLCAN,
            "HS_Tren_Costa", COSTA,
            "HS_Tren_Pantano", PANTANO,
            "HS_Tren_Desierto", DESIERTO,
            "HS_Tren_Montana", MONTANA,
            "HS_Tren_Ceniza", CENIZA);

    String tejadoLleno() {
        return tejado.endsWith("_Half") ? tejado.substring(0, tejado.length() - 5) : tejado;
    }

    enum Puente { TORNAPUNTAS, CABALLETE, ARCOS, CELOSIA, ACUEDUCTO, OJIVAL }

    Puente puente() {
        return this == PRADERA ? Puente.TORNAPUNTAS : caballete ? Puente.CABALLETE : this == TUNDRA ? Puente.CELOSIA
                : this == DESIERTO ? Puente.ACUEDUCTO : this == VOLCAN ? Puente.OJIVAL : Puente.ARCOS;
    }

    String realce() {
        return this == CANON ? "Rock_Sandstone_White_Brick" : this == DESIERTO ? "Rock_Aqua_Brick" : this == TUNDRA ? "Metal_Copper_Decorative"
                : this == VOLCAN ? "Rock_Volcanic_Cracked_Lava" : this == PRADERA ? "Rock_Stone_Brick" : pilar;
    }

    void adornarPuente(com.hypixel.hytale.server.core.universe.world.World w, int fy, int cz, int x) {
        for (int s = -1; s <= 1; s += 2) {
            int z5 = cz + s * 5, z6 = cz + s * 6, tela = s > 0 ? 0 : 2, h = Via.azar(x, s, 11) % 100;
            switch (puente()) {
                case TORNAPUNTAS -> {
                    int m = Math.floorMod(x, 12);
                    if (m == 0) {
                        farola(w, x, fy, z6, tablero);
                    } else if (m >= 5 && m <= 9 && m % 2 == 1) {
                        aire(w, x, fy - 5, z6, "Furniture_Tavern_Planter", 0);
                        aire(w, x, fy - 4, z6, h < 40 ? "Plant_Flower_Common_Red" : h < 70 ? "Plant_Flower_Common_Yellow" : "Plant_Flower_Common_White", 0);
                    } else if (m == 2 || m == 3 || m >= 10) {
                        aire(w, x, fy - 6, z5, "Cloth_Modern_Yellow_Roof_Vertical_Flap", tela);
                    }
                }
                case CABALLETE -> {
                    int m = Math.floorMod(x, 12);
                    if (this == CENIZA || this == COSTA) {
                        break;
                    }
                    if (m == 0) {
                        farola(w, x, fy, z6, tablero);
                    } else if (m == 6) {
                        aire(w, x, fy - 5, z6, tablero, 0);
                        aire(w, x, fy - 4, z6, h < 50 ? "Plant_Crop_Mushroom_Glowing_Blue" : "Plant_Crop_Mushroom_Glowing_Orange", 0);
                    } else if (h < 45) {
                        int largo = 1 + h % 4;
                        for (int n = 0; n < largo; n++) {
                            if (!aire(w, x, fy - 6 - n, z5, n == largo - 1 ? "Plant_Vine_Liana_End" : "Plant_Vine_Liana", 0)) {
                                break;
                            }
                        }
                    }
                }
                case CELOSIA -> {
                    if (h < 45) {
                        aire(w, x, fy - 6, z5, "Rock_Ice_Icicles", 8);
                    }
                    if (h > 60) {
                        aire(w, x, fy - 14, cz + s * 4, "Rock_Ice_Icicles", 8);
                    }
                }
                case OJIVAL -> {
                    int m = Math.floorMod(x, Via.VANO);
                    if (m == 0 || m == 2) {
                        for (int n = 0, largo = 2 + h % 3; n < largo; n++) {
                            boolean punta = n == largo - 1;
                            aire(w, x, fy - 7 - n, z5, n == 0 ? "Rock_Volcanic_Cracked_Lava" : punta ? "Rock_Crystal_Red_Large" : "Rock_Crystal_Red_Block",
                                    punta ? 8 + h % 4 : 0);
                        }
                    } else if (m == 6 || m == 14) {
                        for (int n = 0; n < 3; n++) {
                            aire(w, x, fy - 7 - n, z5, "Deco_Iron_Chains_Vertical", 1);
                        }
                        aire(w, x, fy - 10, z5, "Deco_Lantern_Ceiling", 0);
                    }
                }
                default -> {
                    int m = Math.floorMod(x, Via.VANO);
                    boolean sal = puente() == Puente.ACUEDUCTO;
                    if (m == 1) {
                        String t = sal ? "Cloth_Modern_Blue_Roof_Vertical" : "Cloth_Modern_Orange_Roof_Vertical";
                        for (int n = 0; n < 4; n++) {
                            aire(w, x, fy - 6 - n, z6, n == 3 ? t + "_Flap" : t, tela);
                        }
                    } else if (m == 10) {
                        aire(w, x, fy - 7, z5, sal ? "Rock_Gold_Brick_Ornate" : realce(), 0);
                        aire(w, x, fy - 8, z5, sal ? "Rock_Crystal_Cyan_Block" : "Rock_Sandstone_White_Stalactite_Small", sal ? 0 : 8);
                    } else if (m > 2 && m % 2 == 0) {
                        aire(w, x, fy - 7, z5, sal ? "Rock_Calcite_Stalactite_Small" : "Rock_Sandstone_White_Brick_Half", 8);
                    }
                }
            }
        }
    }

    private static void farola(com.hypixel.hytale.server.core.universe.world.World w, int x, int fy, int z, String madera) {
        aire(w, x, fy - 5, z, madera, 0);
        aire(w, x, fy - 4, z, "Deco_Lantern", 0);
    }

    private static boolean aire(com.hypixel.hytale.server.core.universe.world.World w, int x, int y, int z, String id, int rot) {
        if (Bloques.get(w, x, y, z) != 0) {
            return false;
        }
        Bloques.set(w, x, y, z, Bloques.id(id), rot, 0);
        return true;
    }

    static EstiloVia de(Tramos.Tramo t) {
        return POR_MUNDO.getOrDefault(t.mundo(), PRADERA);
    }

    String[] familiaEstacion() {
        if (this == BOSQUE) {
            return new String[]{"Rock_Stone", "Wood_Greenwood", "Wood_Hardwood", "Wood_Softwood"};
        }
        if (this == CANON) {
            return new String[]{"Rock_Sandstone_Red", "Wood_Goldenwood", "Wood_Drywood", "Wood_Softwood"};
        }
        if (this == TUNDRA) {
            return new String[]{"Rock_Calcite", "Wood_Darkwood", "Wood_Softwood", "Wood_Lightwood"};
        }
        if (this == VOLCAN) {
            return new String[]{"Rock_Basalt", "Wood_Redwood", "Wood_Blackwood", "Wood_Darkwood"};
        }
        if (this == COSTA) {
            return new String[]{"Rock_Sandstone_White", "Wood_Tropicalwood", "Wood_Tropicalwood", "Wood_Lightwood"};
        }
        if (this == PANTANO) {
            return new String[]{"Rock_Shale", "Wood_Greenwood", "Wood_Deadwood", "Wood_Deadwood"};
        }
        if (this == DESIERTO) {
            return new String[]{"Rock_Sandstone_White", "Wood_Goldenwood", "Wood_Drywood", "Wood_Lightwood"};
        }
        if (this == MONTANA) {
            return new String[]{"Rock_Slate", "Wood_Redwood", "Wood_Softwood", "Wood_Lightwood"};
        }
        if (this == CENIZA) {
            return new String[]{"Rock_Basalt", "Wood_Darkwood", "Wood_Blackwood", "Wood_Darkwood"};
        }
        return new String[]{"Rock_Stone", "Wood_Redwood", "Wood_Darkwood", "Wood_Lightwood"};
    }

    static java.util.List<String> ids() {
        java.util.List<String> l = new java.util.ArrayList<>();
        for (EstiloVia e : POR_MUNDO.values()) {
            l.addAll(java.util.List.of(e.balasto, e.borde, e.traviesa, e.carril, e.tablero, e.pilar, e.barandilla, e.anden, e.tejado,
                    e.madera, e.poste, e.portal, e.tejadoLleno(), e.realce()));
        }
        return l;
    }
}

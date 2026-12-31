package com.hubsocial.tren.gancho;

import java.util.Map;

final class MedidasMesa {
    private static final Map<String, double[]> M = Map.ofEntries(
            Map.entry("HS_Gancho_Pieza_Gancho_B", new double[]{0.622, 0.355, 1.172, -0.022, 0.182, 0.023}),
            Map.entry("HS_Gancho_Pieza_Gancho", new double[]{0.622, 0.385, 1.126, -0.022, 0.183, 0.000}),
            Map.entry("HS_Gancho_Grua", new double[]{2.936, 7.615, 7.127, 0.468, 3.790, 1.386}),
            Map.entry("HS_Gancho_Canon", new double[]{0.897, 1.578, 1.808, 0.095, 0.789, 0.361}),
            Map.entry("HS_Gancho_Yunque_Motor", new double[]{0.335, 0.634, 0.357, -0.000, 0.317, 0.000}),
            Map.entry("HS_Gancho_Yunque_Caldera", new double[]{1.498, 1.465, 0.500, 0.000, 0.733, 0.000}),
            Map.entry("HS_Gancho_Pieza_Palo", new double[]{0.163, 0.062, 0.312, 0.008, 0.031, -0.002}),
            Map.entry("HS_Gancho_Pieza_Roca", new double[]{0.349, 0.277, 0.395, 0.000, 0.062, 0.000}),
            Map.entry("HS_Gancho_Pieza_Rail", new double[]{0.463, 0.072, 0.500, -0.005, -0.011, -0.078}),
            Map.entry("HS_Gancho_Pieza_Lingote", new double[]{0.156, 0.094, 0.406, 0.000, 0.047, 0.000}),
            Map.entry("HS_Gancho_Chimenea_Copper", new double[]{1.281, 1.281, 1.281, 0.000, 0.641, 0.000}),
            Map.entry("HS_Gancho_Chimenea_Bronze", new double[]{1.281, 1.281, 1.281, 0.000, 0.641, 0.000}),
            Map.entry("HS_Gancho_Chimenea_Zinc", new double[]{1.281, 1.281, 1.281, 0.000, 0.641, 0.000}),
            Map.entry("HS_Gancho_Chimenea_Gold", new double[]{1.281, 1.281, 1.281, 0.000, 0.641, 0.000}),
            Map.entry("HS_Gancho_Escape_Copper", new double[]{1.129, 2.016, 0.500, -0.344, 0.928, 0.000}),
            Map.entry("HS_Gancho_Escape_Bronze", new double[]{1.129, 2.016, 0.500, -0.344, 0.928, 0.000}),
            Map.entry("HS_Gancho_Escape_Zinc", new double[]{1.129, 2.016, 0.500, -0.344, 0.928, 0.000}),
            Map.entry("HS_Gancho_Escape_Gold", new double[]{1.129, 2.016, 0.500, -0.344, 0.928, 0.000}),
            Map.entry("HS_Gancho_Pide_Armor_Adamantite_Head", new double[]{0.666, 0.817, 0.610, 0.000, -0.104, -0.039}),
            Map.entry("HS_Gancho_Pide_Armor_Copper_Head", new double[]{0.554, 0.384, 0.576, 0.000, -0.145, -0.005}),
            Map.entry("HS_Gancho_Pide_Armor_Iron_Head", new double[]{0.547, 0.469, 0.531, 0.000, 0.055, -0.031}),
            Map.entry("HS_Gancho_Pide_Armor_Wood_Head", new double[]{0.715, 0.636, 0.578, 0.064, 0.045, -0.070}),
            Map.entry("HS_Gancho_Pide_Ingredient_Bar_Adamantite", new double[]{0.156, 0.094, 0.406, 0.000, 0.047, 0.000}),
            Map.entry("HS_Gancho_Pide_Ingredient_Bar_Cobalt", new double[]{0.156, 0.094, 0.406, 0.000, 0.047, 0.000}),
            Map.entry("HS_Gancho_Pide_Ingredient_Bar_Copper", new double[]{0.156, 0.094, 0.406, 0.000, 0.047, 0.000}),
            Map.entry("HS_Gancho_Pide_Ingredient_Bar_Gold", new double[]{0.156, 0.094, 0.406, 0.000, 0.047, 0.000}),
            Map.entry("HS_Gancho_Pide_Ingredient_Bar_Iron", new double[]{0.156, 0.094, 0.406, 0.000, 0.047, 0.000}),
            Map.entry("HS_Gancho_Pide_Ingredient_Bar_Silver", new double[]{0.156, 0.094, 0.406, 0.000, 0.047, 0.000}),
            Map.entry("HS_Gancho_Pide_Ingredient_Charcoal", new double[]{0.477, 0.249, 0.414, -0.012, 0.051, -0.024}),
            Map.entry("HS_Gancho_Pide_Ingredient_Fibre", new double[]{0.287, 0.241, 0.812, 0.000, 0.047, -0.125}),
            Map.entry("HS_Gancho_Pide_Ingredient_Leather_Heavy", new double[]{0.607, 0.410, 0.375, 0.015, 0.205, 0.073}),
            Map.entry("HS_Gancho_Pide_Ingredient_Leather_Light", new double[]{0.607, 0.410, 0.375, 0.015, 0.205, 0.073}),
            Map.entry("HS_Gancho_Pide_Ingredient_Leather_Medium", new double[]{0.607, 0.410, 0.375, 0.015, 0.205, 0.073}),
            Map.entry("HS_Gancho_Pide_Ingredient_Stick", new double[]{0.163, 0.062, 0.312, 0.008, 0.031, -0.002}),
            Map.entry("HS_Gancho_Pide_Ingredient_Tree_Sap", new double[]{0.250, 0.250, 0.250, 0.000, 0.000, 0.000}),
            Map.entry("HS_Gancho_Pide_Weapon_Shortbow_Adamantite", new double[]{0.273, 1.424, 1.285, -0.066, 0.703, 0.420}),
            Map.entry("HS_Gancho_Pide_Weapon_Shortbow_Copper", new double[]{0.281, 1.553, 1.340, -0.062, 0.734, 0.392}),
            Map.entry("HS_Gancho_Pide_Weapon_Shortbow_Crude", new double[]{0.250, 1.487, 1.272, -0.070, 0.703, 0.426}),
            Map.entry("HS_Gancho_Pide_Weapon_Shortbow_Iron", new double[]{0.250, 1.604, 1.241, -0.070, 0.797, 0.442}),
            Map.entry("HS_Gancho_Pide_Weapon_Sword_Adamantite", new double[]{0.109, 1.693, 0.369, 0.000, 0.847, 0.000}),
            Map.entry("HS_Gancho_Pide_Weapon_Sword_Copper", new double[]{0.102, 1.274, 0.250, 0.001, 0.645, 0.000}),
            Map.entry("HS_Gancho_Pide_Weapon_Sword_Crude", new double[]{0.123, 1.377, 0.325, -0.006, 0.675, -0.036}),
            Map.entry("HS_Gancho_Pide_Weapon_Sword_Iron", new double[]{0.109, 1.477, 0.422, 0.000, 0.738, 0.000}));
    private static final double[] NADA = {0.6, 0.6, 0.6, 0, 0.3, 0};

    private MedidasMesa() {
    }

    static double[] de(String modelo) {
        return modelo == null ? NADA : M.getOrDefault(modelo, NADA);
    }
}

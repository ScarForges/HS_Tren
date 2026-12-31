package com.hubsocial.tren.gancho;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

final class Mejoras {
    record Material(String item, int cantidad, String modelo) {
    }

    record Nivel(String nombre, List<Material> coste, double multAlcance, double multVelocidad, int items) {
    }

    static final String PALO = "HS_Gancho_Pieza_Palo", ROCA = "HS_Gancho_Pieza_Roca", RAIL = "HS_Gancho_Pieza_Rail",
            LINGOTE = "HS_Gancho_Pieza_Lingote";
    static final String CAJA = "HS_Gancho_Caja", GANCHO = Variante.MESA_B, MIRADOR = "HS_Gancho_Pieza_Mirador";

    static final List<Nivel> NIVELES = List.of(
            new Nivel("base", List.of(), 1.0, 1.0, 1),
            new Nivel("alcance +30 %", List.of(
                    new Material("Ingredient_Stick", 4, PALO)), 1.3, 1.0, 1),
            new Nivel("trae el botín enemigo", List.of(
                    new Material("Ingredient_Stick", 6, PALO),
                    new Material("Rubble_Stone", 4, ROCA)), 1.3, 1.0, 1),
            new Nivel("velocidad +30 %", List.of(
                    new Material("Ingredient_Stick", 8, PALO),
                    new Material("Ingredient_Bar_Copper", 2, LINGOTE)), 1.3, 1.3, 1),
            new Nivel("doble gancho y 2 objetos", List.of(
                    new Material("Rubble_Stone", 8, ROCA),
                    new Material("Ingredient_Bar_Copper", 3, LINGOTE)), 1.3, 1.3, 2),
            new Nivel("alcance +60 %", List.of(
                    new Material("Rubble_Stone", 10, ROCA),
                    new Material("Ingredient_Bar_Iron", 2, LINGOTE)), 1.6, 1.3, 2),
            new Nivel("velocidad +60 %", List.of(
                    new Material("Ingredient_Bar_Iron", 2, LINGOTE),
                    new Material("Ingredient_Bar_Silver", 1, LINGOTE)), 1.6, 1.6, 2),
            new Nivel("3 objetos por tirón", List.of(
                    new Material("Ingredient_Bar_Silver", 2, LINGOTE),
                    new Material("Ingredient_Bar_Gold", 1, LINGOTE)), 1.6, 1.6, 3),
            new Nivel("arpón que engancha enemigos", List.of(
                    new Material("Ingredient_Bar_Gold", 1, LINGOTE),
                    new Material("Ingredient_Bar_Cobalt", 2, LINGOTE)), 1.6, 1.6, 3));
    static final int NV_BOTIN = 2, NV_ARPON = 8;

    static final int MAXIMO = NIVELES.size() - 1;

    private static final String[] CLAVE_NIVEL = {"", "hsgancho.gancho.nivel.1", "hsgancho.gancho.nivel.2", "hsgancho.gancho.nivel.3",
            "hsgancho.gancho.nivel.4", "hsgancho.gancho.nivel.5", "hsgancho.gancho.nivel.6", "hsgancho.gancho.nivel.7", "hsgancho.gancho.nivel.8"};

    static String nombreT(Nivel nv) {
        int i = NIVELES.indexOf(nv);
        return i > 0 && i < CLAVE_NIVEL.length ? T.r(CLAVE_NIVEL[i]) : nv.nombre();
    }

    private static final Map<UUID, Integer> NIVEL = new ConcurrentHashMap<>();
    private static volatile Path fichero;

    private Mejoras() {
    }

    static int nivel(UUID u) {
        return u == null ? 0 : Math.max(0, Math.min(MAXIMO, NIVEL.getOrDefault(u, 0)));
    }

    static Nivel de(UUID u) {
        return NIVELES.get(nivel(u));
    }

    static Nivel siguiente(UUID u) {
        int n = nivel(u);
        return n >= MAXIMO ? null : NIVELES.get(n + 1);
    }

    static void fijar(UUID u, int n) {
        if (u == null) {
            return;
        }
        NIVEL.put(u, Math.max(0, Math.min(MAXIMO, n)));
        guardar();
    }

    static void olvidar(UUID u) {
        if (u != null) {
            NIVEL.remove(u);
        }
    }

    static void reiniciarTodo() {
        NIVEL.clear();
        guardar();
    }

    static void leerPartida(Properties p) {
    }

    static void cargar(Path carpeta) {
        try {
            Files.createDirectories(carpeta);
            fichero = carpeta.resolve("mejoras.properties");
            if (!Files.exists(fichero)) {
                return;
            }
            Properties p = new Properties();
            try (InputStream in = Files.newInputStream(fichero)) {
                p.load(in);
            }
            leerPartida(p);
            for (String k : p.stringPropertyNames()) {
                if (k.equals("partida")) {
                    continue;
                }
                try {
                    NIVEL.put(UUID.fromString(k), Integer.parseInt(p.getProperty(k).trim()));
                } catch (RuntimeException ignorado) {
                }
            }
        } catch (IOException e) {
            Bloques.aviso("[HS_TrenGancho] No se pudieron leer las mejoras", e);
        }
    }

    private static synchronized void guardar() {
        Path f = fichero;
        if (f == null) {
            return;
        }
        Properties p = new Properties();
        NIVEL.forEach((k, v) -> p.setProperty(k.toString(), String.valueOf(v)));
        p.setProperty("partida", String.valueOf(ReinicioMejoras.partida));
        Path tmp = f.resolveSibling("mejoras.properties.tmp");
        try (OutputStream out = Files.newOutputStream(tmp)) {
            p.store(out, "HS_TrenGancho: nivel del gancho por jugador (UUID=nivel)");
        } catch (IOException e) {
            Bloques.aviso("[HS_TrenGancho] No se pudieron guardar las mejoras", e);
            return;
        }
        try {
            Files.move(tmp, f, java.nio.file.StandardCopyOption.REPLACE_EXISTING, java.nio.file.StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            try {
                Files.move(tmp, f, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException e2) {
                Bloques.aviso("[HS_TrenGancho] No se pudieron guardar las mejoras", e2);
            }
        }
    }
}

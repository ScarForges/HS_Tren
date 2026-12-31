package com.hubsocial.tren;

import com.hypixel.hytale.assetstore.AssetPack;
import com.hypixel.hytale.server.core.asset.AssetModule;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import org.bson.BsonArray;
import org.bson.BsonDocument;
import org.bson.BsonValue;

final class Prefabs {
    static final String TREN = "HS_Tren/Tren.prefab.json";
    static final String VIA = "HS_Tren/Via.prefab.json";
    static final String TUNEL = "HS_Tren/Tunel.prefab.json";
    static final String TUNEL_BOCA = "HS_Tren/Tunel_Boca.prefab.json";
    static final String ANTESALA = "HS_Tren/Antesala.prefab.json";
    static final String SENAL = "HS_Tren/Senal.prefab.json";
    static final String ESTACION_PASO = "HS_Tren/Estacion_Paso.prefab.json";
    static final String ESTACION_SALIDA = "HS_Tren/Estacion_Salida.prefab.json";
    static final String[] DEL_TRAMO = {"Rock_Stone", "Rock_Stone_Cobble", "Rock_Stone_Brick", "Wood_Darkwood_Beam", "Wood_Darkwood_Planks"};

    static final class Pieza {
        final int n;
        final int[] x, y, z, id, rot, fill;
        final String[] nombre;
        final int minX, maxX;
        private final Map<String, int[]> paletas = new ConcurrentHashMap<>();

        Pieza(List<int[]> filas, List<String> nombres) {
            n = filas.size();
            x = new int[n];
            y = new int[n];
            z = new int[n];
            id = new int[n];
            rot = new int[n];
            fill = new int[n];
            nombre = new String[n];
            int mn = Integer.MAX_VALUE, mx = Integer.MIN_VALUE;
            for (int i = 0; i < n; i++) {
                int[] f = filas.get(i);
                x[i] = f[0];
                y[i] = f[1];
                z[i] = f[2];
                id[i] = f[3];
                rot[i] = f[4];
                fill[i] = f[5];
                nombre[i] = nombres.get(i);
                mn = Math.min(mn, f[0]);
                mx = Math.max(mx, f[0]);
            }
            minX = n == 0 ? 0 : mn;
            maxX = n == 0 ? 0 : mx;
        }

        int largo() {
            return maxX - minX + 1;
        }

        int[] idsPara(String clave, String roca, String tejado, String marco, String tabla) {
            return paletas.computeIfAbsent(clave, k -> {
                int[] res = new int[n];
                for (int i = 0; i < n; i++) {
                    String nm = nombre[i];
                    if (nm == null || id[i] == 0) {
                        res[i] = id[i];
                        continue;
                    }
                    String alt = nm;
                    if (nm.contains("Rock_Stone")) {
                        alt = nm.replace("Rock_Stone", roca);
                    } else if (nm.contains("Wood_Redwood")) {
                        alt = nm.replace("Wood_Redwood", tejado);
                    } else if (nm.contains("Wood_Darkwood")) {
                        alt = nm.replace("Wood_Darkwood", marco);
                    } else if (nm.contains("Wood_Lightwood")) {
                        alt = nm.replace("Wood_Lightwood", tabla);
                    }
                    if (alt.equals(nm)) {
                        res[i] = id[i];
                    } else {
                        int nid = Bloques.idOpcional(alt);
                        res[i] = nid > 0 ? nid : id[i];
                    }
                }
                return res;
            });
        }
    }

    private static final Pieza NADA = new Pieza(List.of(), List.of());
    private static final Map<String, Pieza> CACHE = new ConcurrentHashMap<>();
    private static final Registro LOG = Registro.R;

    private Prefabs() {
    }

    static Pieza pieza(String clave) {
        Pieza p = CACHE.computeIfAbsent(clave, Prefabs::leer);
        return p == NADA ? null : p;
    }

    private static final Map<Integer, Boolean> SUELO = new ConcurrentHashMap<>();

    static boolean esSuelo(int id) {
        return id > 0 && SUELO.computeIfAbsent(id, i -> {
            String n = nombreDe(i);
            return n != null && (n.startsWith("Soil_") || n.startsWith("Rock_")) && !n.contains("_Stalac") && !n.contains("_Crystal")
                    && !n.contains("_Icicles");
        });
    }

    private static String nombreDe(int id) {
        BlockType t = BlockType.getAssetMap().getAsset(id);
        return t == null ? null : t.getId();
    }

    static void olvidar() {
        CACHE.clear();
        Diseno.olvidar();
        Llegada.olvidar();
    }

    private static Pieza leer(String clave) {
        Path elegido = null;
        String pack = null;
        try {
            for (AssetPack ap : AssetModule.get().getAssetPacks()) {
                Path p = ap.getRoot().resolve("Server").resolve("Prefabs").resolve(clave);
                if (!Files.isRegularFile(p)) {
                    continue;
                }
                boolean propio = ap.getManifest() != null && "Off The Rails".equals(ap.getManifest().getName());
                if (elegido == null || !propio) {
                    elegido = p;
                    pack = ap.getName();
                }
            }
            if (elegido == null) {
                return NADA;
            }
            BsonDocument doc = BsonDocument.parse(Files.readString(elegido));
            int ax = doc.getInt32("anchorX").getValue(), ay = doc.getInt32("anchorY").getValue(), az = doc.getInt32("anchorZ").getValue();
            List<int[]> filas = new ArrayList<>();
            List<String> nombres = new ArrayList<>();
            BsonValue bloques = doc.get("blocks");
            int malos = 0;
            if (bloques != null) {
                BsonArray arr = bloques.asArray();
                for (int i = 0; i < arr.size(); i++) {
                    BsonDocument b = arr.get(i).asDocument();
                    String nombre = b.getString("name").getValue();
                    if (Diseno.BARRIL.equals(nombre)) {
                        nombre = Jefe.CANON;
                    }
                    int id = "Empty".equals(nombre) ? 0 : BlockType.getAssetMap().getIndex(nombre);
                    if (id <= 0 && !"Empty".equals(nombre)) {
                        malos++;
                        continue;
                    }
                    filas.add(new int[]{b.getInt32("x").getValue() - ax, b.getInt32("y").getValue() - ay, b.getInt32("z").getValue() - az,
                            id, b.getInt32("rotation", new org.bson.BsonInt32(0)).getValue(),
                            b.getInt32("filler", new org.bson.BsonInt32(0)).getValue()});
                    nombres.add(nombre);
                }
            }
            LOG.log(Level.INFO, "[OffTheRails] Prefab " + clave + " de " + pack + ": " + filas.size() + " bloques"
                    + (malos > 0 ? " (" + malos + " con bloque que no existe, quitados)" : ""));
            return new Pieza(filas, nombres);
        } catch (Throwable fallo) {
            LOG.log(Level.WARNING, "[OffTheRails] No se pudo leer el prefab " + clave + " (" + elegido + "): se usa el diseno por codigo", fallo);
            return NADA;
        }
    }
}

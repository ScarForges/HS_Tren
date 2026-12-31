package com.hubsocial.tren;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.chunk.BlockOperations;
import com.hypixel.hytale.server.core.universe.world.chunk.section.BlockSection;
import com.hypixel.hytale.server.core.universe.world.storage.ChunkStore;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

final class Bloques {
    static final int SIN_CARGAR = -1;
    private static final int AJUSTES = 4;
    private static final int AJUSTES_PREFAB = 4 | 8 | 16 | 128 | 1024 | 2048;
    private static final Map<String, Integer> IDS = new ConcurrentHashMap<>();
    private static final Registro LOG = Registro.R;

    private Bloques() {
    }

    static int idOpcional(String nombre) {
        Integer ya = IDS.get(nombre);
        if (ya != null) {
            return ya;
        }
        int i = BlockType.getAssetMap().getIndex(nombre);
        int res = i <= 0 ? 0 : i;
        IDS.put(nombre, res);
        return res;
    }

    static int id(String nombre) {
        return IDS.computeIfAbsent(nombre, n -> {
            int i = BlockType.getAssetMap().getIndex(n);
            if (i <= 0) {
                LOG.log(Level.WARNING, "[OffTheRails] El bloque " + n + " no existe");
                return 0;
            }
            return i;
        });
    }

    static int get(World w, int x, int y, int z) {
        ChunkStore cs = w.getChunkStore();
        Ref<ChunkStore> sec = cs.getChunkSectionReferenceAtBlock(x, y, z);
        if (sec == null || !sec.isValid()) {
            return SIN_CARGAR;
        }
        BlockSection bs = cs.getStore().getComponent(sec, BlockSection.getComponentType());
        return bs == null ? SIN_CARGAR : bs.get(x, y, z);
    }

    static boolean set(World w, int x, int y, int z, int id) {
        return set(w, x, y, z, id, 0, 0);
    }

    static boolean set(World w, int x, int y, int z, int id, int rot, int fill) {
        return setConAjustes(w, x, y, z, id, rot, fill, AJUSTES);
    }

    static boolean setPrefab(World w, int x, int y, int z, int id) {
        return setConAjustes(w, x, y, z, id, 0, 0, AJUSTES_PREFAB);
    }

    static boolean setPrefab(World w, int x, int y, int z, int id, int rot, int fill) {
        return setConAjustes(w, x, y, z, id, rot, fill, AJUSTES_PREFAB);
    }

    private static boolean setConAjustes(World w, int x, int y, int z, int id, int rot, int fill, int ajustes) {
        ChunkStore cs = w.getChunkStore();
        Ref<ChunkStore> sec = cs.getChunkSectionReferenceAtBlock(x, y, z);
        if (sec == null || !sec.isValid()) {
            return false;
        }
        BlockType tipo = id == 0 ? BlockType.EMPTY : BlockType.getAssetMap().getAsset(id);
        if (tipo == null) {
            return false;
        }
        BlockOperations.setBlock(cs, sec, x, y, z, id, tipo, rot, fill, ajustes);
        return true;
    }

    private static volatile boolean sinFluidos;

    static boolean fluido(World w, int x, int y, int z, String nombre) {
        if (sinFluidos) {
            return false;
        }
        try {
            ChunkStore cs = w.getChunkStore();
            Ref<ChunkStore> sec = cs.getChunkSectionReferenceAtBlock(x, y, z);
            if (sec == null || !sec.isValid()) {
                return false;
            }
            com.hypixel.hytale.server.core.universe.world.chunk.section.FluidSection fs =
                    cs.getStore().getComponent(sec, com.hypixel.hytale.server.core.universe.world.chunk.section.FluidSection.getComponentType());
            com.hypixel.hytale.server.core.asset.type.fluid.Fluid f = com.hypixel.hytale.server.core.asset.type.fluid.Fluid.getAssetMap().getAsset(nombre);
            if (fs == null || f == null) {
                return false;
            }
            return fs.setFluid(x, y, z, f, (byte) Math.max(1, f.getMaxFluidLevel()));
        } catch (Throwable fallo) {
            sinFluidos = true;
            LOG.log(Level.WARNING, "[OffTheRails] No se pueden poner fluidos: " + fallo);
            return false;
        }
    }

    static boolean cargado(World w, int x, int y, int z) {
        Ref<ChunkStore> sec = w.getChunkStore().getChunkSectionReferenceAtBlock(x, y, z);
        return sec != null && sec.isValid();
    }
}

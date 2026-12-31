package com.hubsocial.tren.gancho;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.logger.HytaleLogger;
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
    static final HytaleLogger LOG = HytaleLogger.get("HS_TrenGancho");
    private static final Map<String, Integer> IDS = new ConcurrentHashMap<>();

    private Bloques() {
    }

    static void log(String msg) {
        LOG.at(Level.INFO).log(msg);
    }

    static void aviso(String msg, Throwable t) {
        if (t == null) {
            LOG.at(Level.WARNING).log(msg);
        } else {
            LOG.at(Level.WARNING).withCause(t).log(msg);
        }
    }

    static int id(String nombre) {
        return IDS.computeIfAbsent(nombre, n -> {
            int i = BlockType.getAssetMap().getIndex(n);
            if (i <= 0) {
                aviso("[HS_TrenGancho] El bloque " + n + " no existe", null);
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
        ChunkStore cs = w.getChunkStore();
        Ref<ChunkStore> sec = cs.getChunkSectionReferenceAtBlock(x, y, z);
        if (sec == null || !sec.isValid()) {
            return false;
        }
        BlockType tipo = id == 0 ? BlockType.EMPTY : BlockType.getAssetMap().getAsset(id);
        if (tipo == null) {
            return false;
        }
        BlockOperations.setBlock(cs, sec, x, y, z, id, tipo, 0, 0, 4);
        return true;
    }

    static boolean solido(int id) {
        BlockType t = BlockType.getAssetMap().getAsset(id);
        return t != null && t.getMaterial() == com.hypixel.hytale.protocol.BlockMaterial.Solid && t.isCubeDrawType();
    }

    static int suelo(World w, int x, int z, int y0, int y1) {
        for (int y = y0; y >= y1; y--) {
            int b = get(w, x, y, z);
            if (b == SIN_CARGAR) {
                continue;
            }
            if (b != 0 && solido(b)) {
                return y;
            }
        }
        return Integer.MIN_VALUE;
    }
}

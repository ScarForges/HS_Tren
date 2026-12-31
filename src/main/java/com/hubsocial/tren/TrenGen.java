package com.hubsocial.tren;

import com.hypixel.hytale.component.Holder;
import com.hypixel.hytale.math.vector.Transform;
import com.hypixel.hytale.server.core.universe.world.chunk.BlockChunk;
import com.hypixel.hytale.server.core.universe.world.chunk.palette.IntBytePalette;
import com.hypixel.hytale.server.core.universe.world.chunk.section.BlockSection;
import com.hypixel.hytale.server.core.universe.world.storage.ChunkStore;
import com.hypixel.hytale.server.core.universe.world.worldgen.GeneratedBlockChunk;
import com.hypixel.hytale.server.core.universe.world.worldgen.GeneratedChunk;
import com.hypixel.hytale.server.core.universe.world.worldgen.GeneratedChunkSection;
import com.hypixel.hytale.server.core.universe.world.worldgen.GeneratedEntityChunk;
import com.hypixel.hytale.server.core.universe.world.worldgen.GenerationContext;
import com.hypixel.hytale.server.core.universe.world.worldgen.IWorldGen;
import com.hypixel.hytale.server.core.universe.world.worldgen.WorldGenTimingsCollector;
import com.hypixel.hytale.server.core.work.WorkItem;
import java.util.Arrays;

final class TrenGen implements IWorldGen.Cubic {
    private final int slot;

    TrenGen(int slot) {
        this.slot = slot;
    }

    @Override
    public WorldGenTimingsCollector getTimings() {
        return null;
    }

    @Override
    public Transform[] getSpawnPoints(int seed) {
        return new Transform[]{new Transform(0.0, Diseno.SUELO, 0.0)};
    }

    @Override
    public WorkItem<GeneratedChunk> generate(int seed, long index, int cx, int cz) {
        GeneratedBlockChunk chunk = new GeneratedBlockChunk(index, cx, cz);
        Diseno.Forma f = Diseno.forma();
        int[] b = f.id();
        for (int ly = 0; ly < Diseno.LY; ly++) {
            for (int lz = 0; lz < 32; lz++) {
                for (int lx = 0; lx < 32; lx++) {
                    int id = bloque(b, cx * 32 + lx, ly, cz * 32 + lz);
                    if (id != 0) {
                        int k = Diseno.indice(cx * 32 + lx, ly, cz * 32 + lz);
                        chunk.setBlock(lx, ly, lz, id, f.rot()[k], f.fill()[k]);
                    }
                }
            }
        }
        return WorkItem.completed(new GeneratedChunk(chunk, new GeneratedEntityChunk(), GeneratedChunk.makeSections()));
    }

    @Override
    public WorkItem<Holder<ChunkStore>> generateColumn(int seed, long index, int cx, int cz) {
        Holder<ChunkStore> holder = ChunkStore.REGISTRY.newHolder();
        holder.putComponent(BlockChunk.getComponentType(), new BlockChunk(new IntBytePalette(0)));
        return WorkItem.completed(holder);
    }

    @Override
    public WorkItem<Holder<ChunkStore>> generate(int seed, int cx, int cy, int cz, GenerationContext context) {
        Diseno.Forma f = Diseno.forma();
        int[] b = f.id();
        GeneratedChunkSection section = null;
        for (int ly = 0; ly < 32; ly++) {
            for (int lz = 0; lz < 32; lz++) {
                for (int lx = 0; lx < 32; lx++) {
                    int id = bloque(b, cx * 32 + lx, cy * 32 + ly, cz * 32 + lz);
                    if (id != 0) {
                        if (section == null) {
                            section = new GeneratedChunkSection();
                        }
                        int k = Diseno.indice(cx * 32 + lx, cy * 32 + ly, cz * 32 + lz);
                        section.setBlock(lx, ly, lz, id, f.rot()[k], f.fill()[k]);
                    }
                }
            }
        }
        Holder<ChunkStore> holder = ChunkStore.REGISTRY.newHolder();
        holder.putComponent(BlockSection.getComponentType(), section == null ? new BlockSection() : section.toChunkSection());
        return WorkItem.completed(holder);
    }

    @Override
    public int[] predictSurfaceTops(int seed, int cx, int cz) {
        int[] tops = new int[1024];
        Arrays.fill(tops, Diseno.SUELO);
        return tops;
    }

    private int bloque(int[] b, int x, int y, int z) {
        if (x < 0 || y < 0 || z < 0 || x >= Diseno.LX || y >= Diseno.LY || z >= Diseno.LZ) {
            return 0;
        }
        if (x >= Serpiente.huecoX0 && x <= Serpiente.huecoX1) {
            return 0;
        }
        if (Vagones.slotGrid(x) != slot) {
            return 0;
        }
        return b[Diseno.indice(x, y, z)];
    }
}

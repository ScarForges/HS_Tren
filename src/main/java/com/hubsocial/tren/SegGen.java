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

final class SegGen implements IWorldGen.Cubic {
    static final int L = 32;
    final int[] id = new int[L * L * L], rot = new int[L * L * L], fill = new int[L * L * L];

    static int indice(int x, int y, int z) {
        return (y * L + z) * L + x;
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
        if (cx == 0 && cz == 0) {
            for (int y = 0; y < L; y++) {
                for (int z = 0; z < L; z++) {
                    for (int x = 0; x < L; x++) {
                        int k = indice(x, y, z);
                        if (id[k] != 0) {
                            chunk.setBlock(x, y, z, id[k], rot[k], fill[k]);
                        }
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
        GeneratedChunkSection section = null;
        if (cx == 0 && cy == 0 && cz == 0) {
            for (int y = 0; y < L; y++) {
                for (int z = 0; z < L; z++) {
                    for (int x = 0; x < L; x++) {
                        int k = indice(x, y, z);
                        if (id[k] != 0) {
                            if (section == null) {
                                section = new GeneratedChunkSection();
                            }
                            section.setBlock(x, y, z, id[k], rot[k], fill[k]);
                        }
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
}

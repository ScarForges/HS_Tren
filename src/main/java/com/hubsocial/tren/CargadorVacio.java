package com.hubsocial.tren;

import com.hypixel.hytale.component.Holder;
import com.hypixel.hytale.function.consumer.TriIntConsumer;
import com.hypixel.hytale.server.core.universe.world.chunk.heightmap.TreeHeightmap;
import com.hypixel.hytale.server.core.universe.world.storage.ChunkGrid;
import com.hypixel.hytale.server.core.universe.world.storage.ChunkStore;
import com.hypixel.hytale.server.core.universe.world.storage.IChunkLoader;
import it.unimi.dsi.fastutil.longs.LongList;
import it.unimi.dsi.fastutil.longs.LongLists;
import java.util.concurrent.CompletableFuture;
import java.util.function.IntConsumer;

final class CargadorVacio implements IChunkLoader.Cubic {
    @Override
    public CompletableFuture<Holder<ChunkStore>> loadHolder(int x, int z) {
        return CompletableFuture.completedFuture(null);
    }

    @Override
    public CompletableFuture<Holder<ChunkStore>> loadSectionHolder(int x, int y, int z) {
        return CompletableFuture.completedFuture(null);
    }

    @Override
    public void forEachSection(TriIntConsumer consumer) {
    }

    @Override
    public void forEachSectionY(int x, int z, IntConsumer consumer) {
    }

    @Override
    public CompletableFuture<Void> resolveTreeHeightmapColumns(ChunkGrid grid, int x, int z, TreeHeightmap heightmap) {
        return CompletableFuture.completedFuture(null);
    }

    @Override
    public LongList getIndexes() {
        return LongLists.EMPTY_LIST;
    }

    @Override
    public void close() {
    }
}

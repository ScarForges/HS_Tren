package com.hubsocial.tren;

import com.hypixel.hytale.builtin.hytalegenerator.engine.chunkgenerator.ChunkJob;
import com.hypixel.hytale.builtin.hytalegenerator.engine.chunkgenerator.ChunkRequest;
import com.hypixel.hytale.builtin.hytalegenerator.plugin.Handle;
import com.hypixel.hytale.builtin.hytalegenerator.plugin.HytaleGenerator;
import com.hypixel.hytale.math.util.ChunkUtil;
import com.hypixel.hytale.math.vector.Transform;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.spawn.ISpawnProvider;
import com.hypixel.hytale.server.core.universe.world.storage.ChunkGrid;
import com.hypixel.hytale.server.core.universe.world.storage.ChunkStore;
import com.hypixel.hytale.server.core.universe.world.worldgen.GeneratedChunk;
import com.hypixel.hytale.server.core.universe.world.worldgen.GeneratedEntityChunk;
import com.hypixel.hytale.server.core.universe.world.worldgen.IWorldGen;
import com.hypixel.hytale.server.core.universe.world.worldgen.WorldGenTimingsCollector;
import com.hypixel.hytale.server.core.work.WorkBand;
import com.hypixel.hytale.server.core.work.WorkItem;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.StampedLock;
import java.util.function.BooleanSupplier;
import java.util.logging.Level;

final class GenEstirado implements IWorldGen {
    private static final Registro LOG = Registro.R;
    private static volatile Method generar;
    private static volatile boolean probado;

    final IWorldGen dentro;
    final Frontera frontera;

    GenEstirado(IWorldGen dentro, Frontera frontera) {
        this.dentro = dentro;
        this.frontera = frontera;
    }

    private static Method generar() {
        if (!probado) {
            probado = true;
            try {
                Method m = HytaleGenerator.class.getDeclaredMethod("generateChunk", ChunkRequest.GeneratorProfile.class, int.class, long.class,
                        int.class, int.class, ChunkJob.class, WorkBand.class, BooleanSupplier.class);
                m.setAccessible(true);
                generar = m;
            } catch (Throwable t) {
                LOG.log(Level.SEVERE, "[OffTheRails] Sin HytaleGenerator.generateChunk: el tramo no podra alargar su terreno", t);
            }
        }
        return generar;
    }

    static void instalar(World w) {
        instalar(w, 0);
    }

    private static void instalar(World w, int intento) {
        try {
            ChunkStore cs = w.getChunkStore();
            IWorldGen g = cs.getGenerator();
            if (g instanceof GenEstirado) {
                return;
            }
            if (g == null) {
                if (intento < 120) {
                    CompletableFuture.delayedExecutor(250, TimeUnit.MILLISECONDS).execute(() -> instalar(w, intento + 1));
                } else {
                    LOG.log(Level.WARNING, "[OffTheRails] " + w.getName() + ": sin generador al que envolver; el tramo no alargara su terreno");
                }
                return;
            }
            if (!(g instanceof Handle) || generar() == null) {
                LOG.log(Level.WARNING, "[OffTheRails] " + w.getName() + ": generador " + g.getClass().getName() + " no estirable");
                return;
            }
            Field fg = ChunkGrid.class.getDeclaredField("generator");
            Field fl = ChunkGrid.class.getDeclaredField("generatorLock");
            fg.setAccessible(true);
            fl.setAccessible(true);
            StampedLock lock = (StampedLock) fl.get(cs);
            long st = lock.writeLock();
            try {
                Object ya = fg.get(cs);
                if (ya == g) {
                    fg.set(cs, new GenEstirado(g, Frontera.de(w)));
                }
            } finally {
                lock.unlockWrite(st);
            }
            LOG.info("[OffTheRails] " + w.getName() + ": generador con tramo estirable instalado");
        } catch (Throwable t) {
            LOG.log(Level.SEVERE, "[OffTheRails] No se pudo instalar el generador estirable en " + w.getName(), t);
        }
    }

    @Override
    public WorldGenTimingsCollector getTimings() {
        return dentro.getTimings();
    }

    @Override
    public WorkItem<GeneratedChunk> generate(int seed, long index, int cx, int cz) {
        int vx = frontera.chunkVirtual(cx);
        Method m = generar();
        if (vx == cx || m == null || !(dentro instanceof Handle h)) {
            return dentro.generate(seed, index, cx, cz);
        }
        long vi = ChunkUtil.indexChunk(vx, cz);
        dentro.generate(seed, vi, vx, cz);
        return new Movido(h, m, seed, vi, vx, cz, index, cx);
    }

    @Override
    public Transform[] getSpawnPoints(int seed) {
        return dentro.getSpawnPoints(seed);
    }

    @Override
    public ISpawnProvider getDefaultSpawnProvider(int seed) {
        return dentro.getDefaultSpawnProvider(seed);
    }

    @Override
    public void shutdown() {
        dentro.shutdown();
    }

    private static final class Movido extends WorkItem<GeneratedChunk> implements ChunkJob {
        private final Handle h;
        private final Method m;
        private final int seed, vx, cz, cx;
        private final long vi, index;

        Movido(Handle h, Method m, int seed, long vi, int vx, int cz, long index, int cx) {
            super(HytaleGenerator.get());
            this.h = h;
            this.m = m;
            this.seed = seed;
            this.vi = vi;
            this.vx = vx;
            this.cz = cz;
            this.index = index;
            this.cx = cx;
        }

        @Override
        protected GeneratedChunk run() throws Exception {
            GeneratedChunk g;
            try {
                g = (GeneratedChunk) m.invoke(HytaleGenerator.get(), h.getGeneratorProfile(), seed, vi, vx, cz, this, getBand(),
                        (BooleanSupplier) this::isCancelled);
            } catch (InvocationTargetException e) {
                Throwable c = e.getCause();
                throw c instanceof Exception ex ? ex : new RuntimeException(c);
            }
            if (g == null || g.getBlockChunk() == null) {
                return g;
            }
            g.getBlockChunk().setCoordinates(index, cx, cz);
            return new GeneratedChunk(g.getBlockChunk(), new GeneratedEntityChunk(), g.getSections());
        }

        @Override
        public void runInParallel(List<? extends Runnable> partes) {
            runParts(partes);
        }

        @Override
        public void runBuildInParallel(List<? extends Runnable> partes) {
            runParts(partes, WorkBand.URGENT);
        }
    }
}

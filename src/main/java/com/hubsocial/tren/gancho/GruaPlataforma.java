package com.hubsocial.tren.gancho;

import com.hypixel.hytale.component.AddReason;
import com.hypixel.hytale.component.Holder;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.RemoveReason;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.function.consumer.TriIntConsumer;
import com.hypixel.hytale.math.vector.Rotation3f;
import com.hypixel.hytale.math.vector.Transform;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import com.hypixel.hytale.server.core.entity.UUIDComponent;
import com.hypixel.hytale.server.core.modules.entity.chunkgrid.ChunkGridAttachment;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.modules.entity.hitboxcollision.HitboxCollision;
import com.hypixel.hytale.server.core.modules.entity.hitboxcollision.HitboxCollisionConfig;
import com.hypixel.hytale.server.core.modules.entity.tracker.NetworkId;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.chunk.BlockChunk;
import com.hypixel.hytale.server.core.universe.world.chunk.BlockOperations;
import com.hypixel.hytale.server.core.universe.world.chunk.heightmap.TreeHeightmap;
import com.hypixel.hytale.server.core.universe.world.chunk.palette.IntBytePalette;
import com.hypixel.hytale.server.core.universe.world.chunk.section.BlockSection;
import com.hypixel.hytale.server.core.universe.world.chunk.section.ChunkSection;
import com.hypixel.hytale.server.core.universe.world.storage.ChunkGrid;
import com.hypixel.hytale.server.core.universe.world.storage.ChunkGridBounds;
import com.hypixel.hytale.server.core.universe.world.storage.ChunkStore;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import com.hypixel.hytale.server.core.universe.world.storage.IChunkLoader;
import com.hypixel.hytale.server.core.universe.world.worldgen.GeneratedBlockChunk;
import com.hypixel.hytale.server.core.universe.world.worldgen.GeneratedChunk;
import com.hypixel.hytale.server.core.universe.world.worldgen.GeneratedChunkSection;
import com.hypixel.hytale.server.core.universe.world.worldgen.GeneratedEntityChunk;
import com.hypixel.hytale.server.core.universe.world.worldgen.GenerationContext;
import com.hypixel.hytale.server.core.universe.world.worldgen.IWorldGen;
import com.hypixel.hytale.server.core.universe.world.worldgen.WorldGenTimingsCollector;
import com.hypixel.hytale.server.core.work.WorkItem;
import it.unimi.dsi.fastutil.longs.LongList;
import it.unimi.dsi.fastutil.longs.LongLists;
import java.util.Arrays;
import java.util.concurrent.CompletableFuture;
import java.util.function.IntConsumer;
import org.joml.Vector3d;

final class GruaPlataforma {
    static final String SUELO = "HS_Gancho_Grua_Suelo", DEPOSITO = "HS_Gancho_Grua_Deposito";
    static final double PX = 4, PY = 2, PZ = 3.5;
    static final int LX = 8, LZ = 7, Y_SUELO = 1, Y_ENCIMA = 2;
    static final int Y_TOPE = 3;
    static final int PEANA_X0 = 1, PEANA_X1 = 2, DEP_X0 = 5, DEP_X1 = 7, Z0 = 2, Z1 = 4;

    final Ref<EntityStore> portador;
    final Ref<ChunkStore> grid;
    final ChunkGrid chunkGrid;
    private Ref<ChunkStore> seccion;
    private volatile boolean pedida;

    private GruaPlataforma(Ref<EntityStore> portador, Ref<ChunkStore> grid, ChunkGrid g) {
        this.portador = portador;
        this.grid = grid;
        this.chunkGrid = g;
    }

    static int que(int x, int y, int z) {
        if (x < 0 || x >= LX || z < 0 || z >= LZ) {
            return 0;
        }
        if (y == Y_SUELO) {
            return Bloques.id(SUELO);
        }
        if (y >= Y_ENCIMA && y <= Y_TOPE && z >= Z0 && z <= Z1) {
            if (y == Y_ENCIMA && x >= PEANA_X0 && x <= PEANA_X1) {
                return Bloques.id(SUELO);
            }
            if (x >= DEP_X0 && x <= DEP_X1) {
                return Bloques.id(DEPOSITO);
            }
        }
        return 0;
    }

    static GruaPlataforma crear(World w, Vector3d c) {
        try {
            if (Bloques.id(SUELO) == 0 || Bloques.id(DEPOSITO) == 0) {
                return null;
            }
            Store<ChunkStore> chunks = w.getChunkStore().getStore();
            Store<EntityStore> ents = w.getEntityStore().getStore();
            if (chunks.isProcessing() || ents.isProcessing()) {
                return null;
            }
            ChunkGrid g = new ChunkGrid(w, new ChunkGridBounds(1, 1, 1));
            g.setLoader(new Vacio());
            g.setGenerator(new Gen());
            Holder<ChunkStore> hg = ChunkStore.REGISTRY.newHolder();
            hg.putComponent(ChunkGrid.getComponentType(), g);
            Ref<ChunkStore> refGrid = chunks.addEntity(hg, AddReason.SPAWN);
            if (refGrid == null) {
                return null;
            }
            Holder<EntityStore> he = EntityStore.REGISTRY.newHolder();
            he.addComponent(TransformComponent.getComponentType(), new TransformComponent(new Vector3d(c), new Rotation3f(0f, 0f, 0f)));
            he.addComponent(NetworkId.getComponentType(), new NetworkId(ents.getExternalData().takeNextNetworkId()));
            he.addComponent(UUIDComponent.getComponentType(), UUIDComponent.randomUUID());
            HitboxCollisionConfig choque = HitboxCollisionConfig.getAssetMap().getAsset("ChunkGridCollision");
            if (choque != null) {
                he.addComponent(HitboxCollision.getComponentType(), new HitboxCollision(choque));
            }
            he.ensureComponent(EntityStore.REGISTRY.getNonSerializedComponentType());
            @SuppressWarnings("removal")
            ChunkGridAttachment pegado = ChunkGridAttachment.dev_createChunkGridAttachment(refGrid, new Vector3d(PX, PY, PZ));
            he.addComponent(ChunkGridAttachment.getComponentType(), pegado);
            Ref<EntityStore> refEnt = ents.addEntity(he, AddReason.SPAWN);
            if (refEnt == null) {
                chunks.removeEntity(refGrid, RemoveReason.REMOVE);
                return null;
            }
            GruaPlataforma p = new GruaPlataforma(refEnt, refGrid, g);
            p.anclar(w);
            return p;
        } catch (Throwable t) {
            Pulido.aviso1("grua-suelo", "Vagon grua sin suelo pisable: " + t);
            return null;
        }
    }

    private void anclar(World w) {
        if (pedida) {
            return;
        }
        pedida = true;
        chunkGrid.getChunkSectionReferenceAsync(0, 0, 0).thenAcceptAsync(ref -> {
            pedida = false;
            if (ref == null || !ref.isValid() || !portador.isValid()) {
                return;
            }
            ChunkSection s = ref.getStore().getComponent(ref, ChunkSection.getComponentType());
            if (s != null && seccion == null) {
                s.addKeepLoaded();
                seccion = ref;
            }
            avivar();
        }, w).exceptionally(e -> {
            pedida = false;
            return null;
        });
    }

    private void avivar() {
        Ref<ChunkStore> r = seccion;
        if (r == null || !r.isValid()) {
            return;
        }
        ChunkSection s = r.getStore().getComponent(r, ChunkSection.getComponentType());
        if (s != null) {
            s.resetActiveTimer();
        }
        r.getStore().tryRemoveComponent(r, ChunkStore.REGISTRY.getNonTickingComponentType());
    }

    boolean valida() {
        return portador != null && portador.isValid();
    }

    boolean lista() {
        return valida() && bloque(DEP_X0, Y_ENCIMA, Z0) == Bloques.id(DEPOSITO);
    }

    private int bloque(int x, int y, int z) {
        try {
            Ref<ChunkStore> sec = chunkGrid.getChunkSectionReferenceAtBlock(x, y, z);
            if (sec == null || !sec.isValid()) {
                return -1;
            }
            BlockSection bs = chunkGrid.getStore().getComponent(sec, BlockSection.getComponentType());
            return bs == null ? -1 : bs.get(x, y, z);
        } catch (Throwable t) {
            return -1;
        }
    }

    void alSegundo(World w) {
        if (!valida()) {
            return;
        }
        if (seccion == null || !seccion.isValid()) {
            seccion = null;
            anclar(w);
            return;
        }
        avivar();
        try {
            for (int y = Y_SUELO; y <= Y_TOPE; y++) {
                for (int z = 0; z < LZ; z++) {
                    for (int x = 0; x < LX; x++) {
                        int quiero = que(x, y, z), hay = bloque(x, y, z);
                        if (quiero != 0 && hay >= 0 && hay != quiero) {
                            BlockType tipo = BlockType.getAssetMap().getAsset(quiero);
                            Ref<ChunkStore> sec = chunkGrid.getChunkSectionReferenceAtBlock(x, y, z);
                            if (tipo != null && sec != null && sec.isValid()) {
                                BlockOperations.setBlock(chunkGrid, sec, x, y, z, quiero, tipo, 0, 0, 4);
                            }
                        }
                    }
                }
            }
        } catch (Throwable t) {
            Pulido.aviso1("grua-suelo-rep", "Vagon grua: no se pudo reponer el suelo: " + t);
        }
    }

    private boolean girado;

    void mover(Store<EntityStore> st, double x, double y, double z, double pendiente) {
        TransformComponent tc = portador == null || !portador.isValid() ? null : st.getComponent(portador, TransformComponent.getComponentType());
        if (tc != null) {
            tc.setPosition(new Vector3d(x, y, z));
            if (Giro.activo() || girado) {
                tc.setRotation(new com.hypixel.hytale.math.vector.Rotation3f(0f, 0f, Giro.activo() ? (float) Math.atan(pendiente) : 0f));
                Giro.pegar(tc);
                girado = Giro.activo();
            }
        }
    }

    void quitar(Store<EntityStore> st) {
        try {
            Ref<ChunkStore> r = seccion;
            seccion = null;
            if (r != null && r.isValid()) {
                ChunkSection s = r.getStore().getComponent(r, ChunkSection.getComponentType());
                if (s != null) {
                    s.removeKeepLoaded();
                }
            }
        } catch (Throwable ignorado) {
        }
        try {
            if (portador != null && portador.isValid()) {
                st.removeEntity(portador, RemoveReason.REMOVE);
            } else if (grid != null && grid.isValid()) {
                grid.getStore().removeEntity(grid, RemoveReason.REMOVE);
            }
        } catch (Throwable t) {
            Bloques.aviso("[HS_TrenGancho] No se pudo quitar el suelo del vagon grua", t);
        }
    }

    private static final class Vacio implements IChunkLoader.Cubic {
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

    private static final class Gen implements IWorldGen.Cubic {
        @Override
        public WorldGenTimingsCollector getTimings() {
            return null;
        }

        @Override
        public Transform[] getSpawnPoints(int seed) {
            return new Transform[]{new Transform(0.0, Y_ENCIMA, 0.0)};
        }

        @Override
        public WorkItem<GeneratedChunk> generate(int seed, long index, int cx, int cz) {
            GeneratedBlockChunk chunk = new GeneratedBlockChunk(index, cx, cz);
            if (cx == 0 && cz == 0) {
                for (int y = Y_SUELO; y <= Y_TOPE; y++) {
                    for (int z = 0; z < LZ; z++) {
                        for (int x = 0; x < LX; x++) {
                            int id = que(x, y, z);
                            if (id != 0) {
                                chunk.setBlock(x, y, z, id, 0, 0);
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
                for (int y = Y_SUELO; y <= Y_TOPE; y++) {
                    for (int z = 0; z < LZ; z++) {
                        for (int x = 0; x < LX; x++) {
                            int id = que(x, y, z);
                            if (id != 0) {
                                if (section == null) {
                                    section = new GeneratedChunkSection();
                                }
                                section.setBlock(x, y, z, id, 0, 0);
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
            Arrays.fill(tops, Y_TOPE);
            return tops;
        }
    }
}

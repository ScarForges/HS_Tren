package com.hubsocial.tren;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.math.util.ChunkUtil;
import com.hypixel.hytale.server.core.modules.entity.player.ChunkTracker;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.chunk.WorldChunk;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.chunk.section.BlockComponentSection;
import com.hypixel.hytale.server.core.universe.world.chunk.section.ChunkSection;
import com.hypixel.hytale.server.core.universe.world.chunk.section.EntitySection;
import com.hypixel.hytale.server.core.universe.world.storage.ChunkGrid;
import com.hypixel.hytale.server.core.universe.world.storage.ChunkStore;
import com.hypixel.hytale.server.core.universe.world.storage.GetChunkFlags;
import com.hypixel.hytale.server.core.universe.world.storage.Savable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.joml.Vector3d;

final class Anclas {
    static final int DETRAS = 80, DELANTE = Via.DELANTE + 32, ALTO = 40;
    private static final int[] CZ = {-1, 0};
    private static final int PRIMERO = GetChunkFlags.HIGH_PRIORITY;

    private final World mundo;
    private final double y;
    private final Map<String, Ref<ChunkStore>> ancladas = new HashMap<>();
    private final Set<String> pedidas = new HashSet<>();
    private boolean soltadas;
    volatile int hastaExtra = Integer.MIN_VALUE;
    volatile int desdeExtra = Integer.MAX_VALUE;
    volatile boolean tomada;
    volatile boolean arranque;
    static final int ARRANQUE_R = 40;
    static volatile String progreso = "";

    Anclas(World mundo, double y) {
        this.mundo = mundo;
        this.y = y;
    }

    private long recuentoEn;

    private void recuento(double x) {
        long ahora = System.currentTimeMillis();
        if (ahora < recuentoEn) {
            return;
        }
        recuentoEn = ahora + 60_000;
        try {
            var cs = mundo.getChunkStore();
            var g = cs.getStore().getResource(ChunkStore.SAVE_RESOURCE);
            Runtime r = Runtime.getRuntime();
            Registro.R.info("[OffTheRails] cargado en x " + (int) x + ": " + cs.getLoadedChunksCount() + " columnas, " + ancladas.size() + " anclas, guardando "
                    + g.getInFlightSaveCount() + "/" + g.getMaxInFlightSaves() + ", cola " + g.getQueueDepth() + ", secciones por guardar "
                    + g.getDirtySectionsBacklog() + ", detras " + detras + " columnas (" + olvidadas + " secciones sin guardar), memoria " + (r.totalMemory() - r.freeMemory() >> 20) + " MB");
        } catch (Throwable sinDatos) {
            recuentoEn = Long.MAX_VALUE;
        }
    }

    static final int OLVIDO = 256;
    private long olvidoEn;
    private int detras, olvidadas;

    private void olvidar(double x) {
        long ahora = System.currentTimeMillis();
        if (ahora < olvidoEn) {
            return;
        }
        olvidoEn = ahora + 1000;
        try {
            List<ChunkTracker> vistas = new ArrayList<>();
            for (PlayerRef p : mundo.getPlayerRefs()) {
                if (p.getChunkTracker() != null) {
                    vistas.add(p.getChunkTracker());
                }
            }
            ChunkStore cs = mundo.getChunkStore();
            var st = cs.getStore();
            int tope = Math.floorDiv((int) Math.floor(x) - OLVIDO, 32), n = 0;
            for (long i : cs.getChunkIndexes().toLongArray()) {
                int cx = ChunkUtil.xOfChunkIndex(i), cz = ChunkUtil.zOfChunkIndex(i);
                Ref<ChunkStore> col = cx < tope ? cs.getChunkReference(i) : null;
                WorldChunk wc = col == null || !col.isValid() ? null : st.getComponent(col, WorldChunk.getComponentType());
                if (wc == null || wc.shouldKeepLoaded()) {
                    continue;
                }
                n++;
                boolean seVe = false;
                for (int cy = cs.lowestLoadedSectionBelow(cx, cz, 0), y1 = cs.highestLoadedSectionAbove(cx, cz, 9); cy <= y1; cy++) {
                    if (seVe(vistas, cx, cy, cz)) {
                        seVe = true;
                        continue;
                    }
                    Ref<ChunkStore> r = cs.getChunkSectionReference(cx, cy, cz);
                    ChunkSection s = r == null || !r.isValid() ? null : st.getComponent(r, ChunkSection.getComponentType());
                    if (s != null && !s.shouldKeepLoaded()
                            && (guardada(s) | guardada(st.getComponent(r, EntitySection.getComponentType()))
                            | guardada(st.getComponent(r, BlockComponentSection.getComponentType())))) {
                        olvidadas++;
                    }
                }
                if (!seVe && !wc.isSaving()) {
                    wc.consumeNeedsSaving();
                }
            }
            detras = n;
        } catch (Throwable fallo) {
            olvidoEn = ahora + 60_000;
            Registro.R.log(java.util.logging.Level.WARNING, "[OffTheRails] No se pudo soltar lo de detras del tren", fallo);
        }
    }

    private static boolean seVe(List<ChunkTracker> vistas, int cx, int cy, int cz) {
        for (ChunkTracker v : vistas) {
            if (v.getSectionVisibility(cx, cy, cz) != ChunkTracker.ChunkVisibility.NONE) {
                return true;
            }
        }
        return false;
    }

    private static boolean guardada(Savable s) {
        return s != null && !s.isSaving() && s.consumeNeedsSaving();
    }

    void actualizar(double x) {
        if (soltadas) {
            return;
        }
        if (tomada) {
            olvidar(x);
            recuento(x);
            Jornada.actualizar(mundo, x);
            Ambiente.actualizar(mundo, x);
        }
        int c0 = Math.floorDiv(Math.min((int) Math.floor(x) - (arranque ? ARRANQUE_R : DETRAS), desdeExtra), 32);
        int c1 = Math.floorDiv(arranque ? (int) Math.floor(x) + ARRANQUE_R : Math.max((int) Math.floor(x) + DELANTE, hastaExtra), 32);
        int y0 = Math.max(1, Math.floorDiv((int) y - 72, 32)), y1 = Math.min(9, Math.floorDiv((int) y + ALTO, 32));
        Set<String> quiero = new HashSet<>();
        for (int cx = c0; cx <= c1; cx++) {
            for (int cz : CZ) {
                for (int cy = y0; cy <= y1; cy++) {
                    String k = "m " + cx + " " + cy + " " + cz;
                    quiero.add(k);
                    pedir(k, mundo.getChunkStore(), cx, cy, cz);
                }
                String kc = "c " + cx + " " + cz;
                quiero.add(kc);
                pedirColumna(kc, cx, cz);
            }
        }
        Iterator<Map.Entry<String, Ref<ChunkStore>>> it = ancladas.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<String, Ref<ChunkStore>> e = it.next();
            avivar(e.getValue());
            if (!e.getKey().startsWith("g") && !quiero.contains(e.getKey())) {
                soltar(e.getValue());
                it.remove();
            }
        }
    }

    void anclarGrid(ChunkGrid g) {
        for (int cx = 0; cx < Diseno.CHUNKS_X; cx++) {
            for (int cy = 0; cy < Diseno.CHUNKS_Y; cy++) {
                for (int cz = 0; cz < Diseno.CHUNKS_Z; cz++) {
                    pedir("g" + System.identityHashCode(g) + " " + cx + " " + cy + " " + cz, g, cx, cy, cz);
                }
            }
        }
    }

    private void pedirColumna(String k, int cx, int cz) {
        if (soltadas || ancladas.containsKey(k) || !pedidas.add(k)) {
            return;
        }
        mundo.getChunkStore().getChunkReferenceAsync(ChunkUtil.indexChunk(cx, cz), PRIMERO).thenAcceptAsync(ref -> {
            pedidas.remove(k);
            if (soltadas || ref == null || !ref.isValid() || ancladas.containsKey(k)) {
                return;
            }
            WorldChunk wc = ref.getStore().getComponent(ref, WorldChunk.getComponentType());
            if (wc != null) {
                wc.addKeepLoaded();
                ancladas.put(k, ref);
                avivar(ref);
            }
        }, mundo).exceptionally(e -> {
            mundo.execute(() -> pedidas.remove(k));
            return null;
        });
    }

    private void pedir(String k, ChunkGrid g, int cx, int cy, int cz) {
        if (soltadas || ancladas.containsKey(k) || !pedidas.add(k)) {
            return;
        }
        CompletableFuture<Ref<ChunkStore>> f = g == mundo.getChunkStore()
                ? g.getChunkReferenceAsync(ChunkUtil.indexChunk(cx, cz), PRIMERO)
                        .thenComposeAsync(c -> g.getChunkSectionReferenceAsync(cx, cy, cz, PRIMERO), mundo)
                : g.getChunkSectionReferenceAsync(cx, cy, cz);
        f.thenAcceptAsync(ref -> {
            pedidas.remove(k);
            if (soltadas || ref == null || !ref.isValid() || ancladas.containsKey(k)) {
                return;
            }
            ChunkSection s = ref.getStore().getComponent(ref, ChunkSection.getComponentType());
            if (s != null) {
                s.addKeepLoaded();
                ancladas.put(k, ref);
                avivar(ref);
            }
        }, mundo).exceptionally(e -> {
            mundo.execute(() -> pedidas.remove(k));
            return null;
        });
    }

    int ancladasArranque(double x) {
        int n = 0, cy = Math.floorDiv((int) y, 32);
        for (int d = -32; d <= 32; d += 32) {
            int cx = Math.floorDiv((int) Math.floor(x + d), 32);
            n += (ancladas.containsKey("m " + cx + " " + cy + " 0") ? 1 : 0) + (ancladas.containsKey("m " + cx + " " + cy + " -1") ? 1 : 0);
        }
        return n;
    }

    boolean anclada(double x) {
        int cx = Math.floorDiv((int) Math.floor(x), 32), cy = Math.floorDiv((int) y, 32);
        return ancladas.containsKey("m " + cx + " " + cy + " 0") && ancladas.containsKey("m " + cx + " " + cy + " -1");
    }

    void mantener(double x) {
        if (soltadas || tomada) {
            return;
        }
        actualizar(x);
        CompletableFuture.delayedExecutor(1, TimeUnit.SECONDS).execute(() -> mundo.execute(() -> mantener(x)));
    }

    boolean enTick(double x, double y, double z) {
        Ref<ChunkStore> r = mundo.getChunkStore().getChunkSectionReferenceAtBlock((int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z));
        return r != null && r.isValid() && !r.getStore().getArchetype(r).contains(ChunkStore.REGISTRY.getNonTickingComponentType());
    }

    double libre(double x, double y, double z0, double z1, double tope) {
        double fin = x;
        while (fin - x < tope && enTick(fin, y, z0) && enTick(fin, y, z1)) {
            fin = Math.floor(fin / 32) * 32 + 32;
        }
        return Math.min(tope, fin - x);
    }

    static void cuandoListo(World w, Anclas a, Vector3d pivote, Runnable accion) {
        w.execute(() -> esperarTick(w, a, pivote, accion, 40));
    }

    private static void esperarTick(World w, Anclas a, Vector3d p, Runnable accion, int quedan) {
        if (a == null || quedan <= 0 || a.enTick(p.x, p.y, p.z)) {
            if (a != null) {
                a.tomada = true;
            }
            accion.run();
            return;
        }
        a.actualizar(p.x);
        CompletableFuture.delayedExecutor(250, TimeUnit.MILLISECONDS).execute(() -> w.execute(() -> esperarTick(w, a, p, accion, quedan - 1)));
    }

    void soltarTodo() {
        soltadas = true;
        for (Ref<ChunkStore> r : ancladas.values()) {
            soltar(r);
        }
        ancladas.clear();
    }

    private static void avivar(Ref<ChunkStore> r) {
        if (r == null || !r.isValid()) {
            return;
        }
        ChunkSection s = r.getStore().getComponent(r, ChunkSection.getComponentType());
        if (s != null) {
            s.resetActiveTimer();
        }
        r.getStore().tryRemoveComponent(r, ChunkStore.REGISTRY.getNonTickingComponentType());
    }

    private static void soltar(Ref<ChunkStore> r) {
        if (r != null && r.isValid()) {
            ChunkSection s = r.getStore().getComponent(r, ChunkSection.getComponentType());
            if (s != null) {
                s.removeKeepLoaded();
            }
            WorldChunk wc = r.getStore().getComponent(r, WorldChunk.getComponentType());
            if (wc != null) {
                wc.removeKeepLoaded();
            }
        }
    }

    static CompletableFuture<Anclas> preparar(World w, double x) {
        Frontera.de(w).saltarA(Despegue.esPrueba(x) ? Tramos.SIERRAS + 1 : Tramos.nivelV(x));
        Anclas a = new Anclas(w, Partida.ARRANQUE.y);
        a.arranque = true;
        progreso = "0/6";
        CompletableFuture<Anclas> listo = new CompletableFuture<>();
        long fin = System.currentTimeMillis() + 600_000;
        Runnable[] mirar = new Runnable[1];
        long inicio = System.currentTimeMillis();
        long[] aviso = {inicio + 60_000};
        mirar[0] = () -> {
            if (a.soltadas) {
                listo.complete(a);
                return;
            }
            a.actualizar(x);
            if (System.currentTimeMillis() > aviso[0]) {
                aviso[0] += 30_000;
                Registro.R.info("[OffTheRails] Preparando " + w.getName() + " (" + (System.currentTimeMillis() - inicio) / 1000 + " s): "
                        + a.ancladas.size() + " anclas, faltan " + a.pedidas);
            }
            progreso = a.ancladasArranque(x) + "/6";
            if (a.anclada(x) && a.anclada(x + 32) && a.anclada(x - 32) || System.currentTimeMillis() > fin) {
                a.arranque = false;
                Registro.R.info("[OffTheRails] " + w.getName() + " listo para el tren en " + (System.currentTimeMillis() - inicio) / 1000 + " s");
                a.mantener(x);
                listo.complete(a);
            } else {
                CompletableFuture.delayedExecutor(250, TimeUnit.MILLISECONDS).execute(() -> w.execute(mirar[0]));
            }
        };
        w.execute(mirar[0]);
        return listo;
    }
}

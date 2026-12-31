package com.hubsocial.tren;

import com.hypixel.hytale.component.AddReason;
import com.hypixel.hytale.component.Holder;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.RemoveReason;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.math.vector.Rotation3f;
import com.hypixel.hytale.server.core.entity.UUIDComponent;
import com.hypixel.hytale.server.core.modules.entity.chunkgrid.ChunkGridAttachment;
import com.hypixel.hytale.server.core.modules.entity.hitboxcollision.HitboxCollision;
import com.hypixel.hytale.server.core.modules.entity.hitboxcollision.HitboxCollisionConfig;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.modules.entity.tracker.NetworkId;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.ChunkGrid;
import com.hypixel.hytale.server.core.universe.world.storage.ChunkGridBounds;
import com.hypixel.hytale.server.core.universe.world.storage.ChunkStore;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import com.hypixel.hytale.server.core.universe.world.chunk.BlockOperations;
import com.hypixel.hytale.server.core.universe.world.worldgen.IWorldGen;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.List;
import java.util.logging.Level;
import org.joml.Vector3d;

final class Tren {
    final World mundo;
    final Ref<EntityStore> portador;
    final Ref<ChunkStore> grid;
    final ChunkGrid chunkGrid;
    final List<Mesas.Mesa> mesasPendientes = new ArrayList<>();
    private boolean avisoMesa;
    volatile double velocidad;
    volatile boolean frenoCarga;
    volatile double ritmoCarga = 1;
    private double ritmoVia = 1;

    private static final double PARADA_S = 0.5;

    double ritmoVia(double dt) {
        double meta = frenoCarga ? 0 : ritmoCarga;
        ritmoVia = frenoCarga ? Math.max(0, ritmoVia - dt / PARADA_S) : ritmoVia < meta ? Math.min(meta, ritmoVia + dt / 1.2) : Math.max(meta, ritmoVia - dt / 1.2);
        return ritmoVia;
    }

    private static final double TAU_V = 0.2;
    private double vSuave;
    private boolean rodado;

    double velocidadSuave(double dt) {
        double v = Math.max(0, velocidad);
        if (!rodado || Despegue.enCurso(this)) {
            rodado |= v > 0;
            return vSuave = v;
        }
        vSuave += (v - vSuave) * (1 - Math.exp(-dt / TAU_V));
        if (Math.abs(v - vSuave) < 0.02) {
            vSuave = v;
        }
        return vSuave;
    }

    volatile double vuelta;
    double acumulado, acumuladoCuarto;
    double baseY;
    final Salto salto = new Salto();
    final Mando mando = new Mando();
    volatile double flota;
    volatile double navY, navZ;
    double navVY, navVZ;
    double baseZ;
    final Tren[] sueltos = new Tren[Vagones.N];
    final Vagones.Estado vag = new Vagones.Estado();
    int slot = Vagones.PRINCIPAL;
    volatile double altoPrincipal;
    final List<ChunkGrid> porAnclar = new ArrayList<>();

    private Tren(World mundo, Ref<EntityStore> portador, Ref<ChunkStore> grid, ChunkGrid chunkGrid) {
        this.chunkGrid = chunkGrid;
        this.mundo = mundo;
        this.portador = portador;
        this.grid = grid;
    }

    static Tren crear(World mundo, Vector3d donde) {
        Tren t = montar(mundo, donde, new ChunkGridBounds(Diseno.CHUNKS_X, Diseno.CHUNKS_Y, Diseno.CHUNKS_Z), new TrenGen(Vagones.PRINCIPAL),
                new Vector3d(Diseno.PIVOTE_X, Diseno.PIVOTE_Y, Diseno.PIVOTE_Z));
        try {
            t.asegurarSueltos();
        } catch (Throwable fallo) {
            Registro.R.log(Level.WARNING, "[OffTheRails] No se pudieron poner los vagones (se reintenta)", fallo);
        }
        precargarFases();
        return t;
    }

    private static void precargarFases() {
        try {
            Diseno.forma();
            java.util.concurrent.CompletableFuture.runAsync(() -> {
                for (int n = 1; n <= Fases.MAX; n++) {
                    Diseno.forma(n);
                }
            }).exceptionally(fallo -> {
                Registro.R.log(Level.WARNING, "[OffTheRails] No se pudieron leer antes los trenes de las fases (se leen al llegar)", fallo);
                return null;
            });
        } catch (RuntimeException fallo) {
            Registro.R.log(Level.WARNING, "[OffTheRails] No se pudo leer antes el tren de la fase", fallo);
        }
    }

    private static Tren crearVagon(World mundo, Vector3d donde, int slot, double pivDx) {
        Tren t = montar(mundo, new Vector3d(donde.x + pivDx, donde.y, donde.z), new ChunkGridBounds(Diseno.CHUNKS_X, Diseno.CHUNKS_Y, Diseno.CHUNKS_Z),
                new TrenGen(slot), new Vector3d(Diseno.PIVOTE_X + pivDx, Diseno.PIVOTE_Y, Diseno.PIVOTE_Z));
        t.slot = slot;
        t.pivDx = pivDx;
        return t;
    }

    double pivDx;

    List<ChunkGrid> asegurarSueltos() {
        List<ChunkGrid> nuevos = new ArrayList<>();
        if (!Vagones.ACTIVO || slot != Vagones.PRINCIPAL) {
            return nuevos;
        }
        Vector3d p = posicion();
        if (p == null || mundo.getEntityStore().getStore().isProcessing() || mundo.getChunkStore().getStore().isProcessing()) {
            return nuevos;
        }
        int fase = Fases.actual;
        for (int s = 0; s < Vagones.N; s++) {
            if (s == Vagones.PRINCIPAL) {
                continue;
            }
            Tren v = sueltos[s];
            boolean quiero = Vagones.hay(fase, s);
            if (v != null && (!quiero || !v.portador.isValid())) {
                if (v.portador.isValid()) {
                    v.quitar();
                } else {
                    Registro.R.log(Level.WARNING, "[OffTheRails] Vagones: el vagon " + s + " desaparecio; se vuelve a poner");
                }
                sueltos[s] = null;
                v = null;
            }
            if (v == null && quiero) {
                double pd = Math.round(Vagones.centro(Fases.de(fase), s) * 2) / 2.0;
                Tren n = crearVagon(mundo, new Vector3d(p.x, p.y, p.z), s, pd);
                sueltos[s] = n;
                nuevos.add(n.chunkGrid);
                porAnclar.add(n.chunkGrid);
            }
        }
        return nuevos;
    }

    ChunkGrid gridDe(int x) {
        if (slot != Vagones.PRINCIPAL) {
            return chunkGrid;
        }
        int s = Vagones.slotGrid(x);
        if (s == Vagones.PRINCIPAL) {
            return chunkGrid;
        }
        Tren v = sueltos[s];
        return v == null || !v.portador.isValid() ? null : v.chunkGrid;
    }

    boolean esMio(ChunkGrid g) {
        if (g == null) {
            return false;
        }
        if (g == chunkGrid) {
            return true;
        }
        for (Tren v : sueltos) {
            if (v != null && v.chunkGrid == g) {
                return true;
            }
        }
        return false;
    }

    double dyEn(double gx) {
        return Vagones.dy(this, gx);
    }

    static Tren crearTrozo(World mundo, Vector3d donde, IWorldGen.Cubic gen, Vector3d pivote) {
        return montar(mundo, donde, new ChunkGridBounds(1, 1, 1), gen, pivote);
    }

    private static Tren montar(World mundo, Vector3d donde, ChunkGridBounds limites, IWorldGen.Cubic gen, Vector3d pivote) {
        Store<ChunkStore> chunks = mundo.getChunkStore().getStore();
        ChunkGrid g = new ChunkGrid(mundo, limites);
        g.setLoader(new CargadorVacio());
        g.setGenerator(gen);
        Holder<ChunkStore> hg = ChunkStore.REGISTRY.newHolder();
        hg.putComponent(ChunkGrid.getComponentType(), g);
        Ref<ChunkStore> refGrid = chunks.addEntity(hg, AddReason.SPAWN);
        if (refGrid == null) {
            throw new IllegalStateException("el ChunkStore no acepto el grid");
        }

        Store<EntityStore> ents = mundo.getEntityStore().getStore();
        Holder<EntityStore> he = EntityStore.REGISTRY.newHolder();
        he.addComponent(TransformComponent.getComponentType(), new TransformComponent(new Vector3d(donde), new Rotation3f(0f, 0f, 0f)));
        he.addComponent(NetworkId.getComponentType(), new NetworkId(ents.getExternalData().takeNextNetworkId()));
        he.addComponent(UUIDComponent.getComponentType(), UUIDComponent.randomUUID());
        HitboxCollisionConfig choque = HitboxCollisionConfig.getAssetMap().getAsset("ChunkGridCollision");
        if (choque != null) {
            he.addComponent(HitboxCollision.getComponentType(), new HitboxCollision(choque));
        } else {
            Registro.R.log(Level.WARNING, "[OffTheRails] Falta HitboxCollision ChunkGridCollision: el suelo del tren no sera pisable");
        }
        he.ensureComponent(EntityStore.REGISTRY.getNonSerializedComponentType());
        @SuppressWarnings("removal")
        ChunkGridAttachment pegado = ChunkGridAttachment.dev_createChunkGridAttachment(refGrid, new Vector3d(pivote));
        he.addComponent(ChunkGridAttachment.getComponentType(), pegado);
        Ref<EntityStore> refEnt = ents.addEntity(he, AddReason.SPAWN);
        if (refEnt == null) {
            chunks.removeEntity(refGrid, RemoveReason.REMOVE);
            throw new IllegalStateException("el EntityStore no acepto el portador");
        }
        Tren tren = new Tren(mundo, refEnt, refGrid, g);
        if (!(gen instanceof TrenGen)) {
            tren.slot = -1;
        }
        tren.baseY = donde.y;
        tren.baseZ = donde.z;
        return tren;
    }

    void quitar() {
        for (int s = 0; s < sueltos.length; s++) {
            Tren v = sueltos[s];
            sueltos[s] = null;
            if (v != null) {
                try {
                    v.quitar();
                } catch (Throwable fallo) {
                    Registro.R.log(Level.WARNING, "[OffTheRails] No se pudo quitar un vagon", fallo);
                }
            }
        }
        if (portador.isValid()) {
            portador.getStore().removeEntity(portador, RemoveReason.REMOVE);
        } else if (grid.isValid()) {
            grid.getStore().removeEntity(grid, RemoveReason.REMOVE);
        }
    }

    void pedirMesas(int tramo) {
        for (Mesas.Mesa m : Mesas.TODAS) {
            if (m.desdeTramo() <= tramo) {
                pedir(Mesas.enFase(m));
            }
        }
    }

    static final Mesas.Mesa[] EXTRAS = {
            new Mesas.Mesa("Furniture_Crude_Chest_Small", "Cofre", Fases.gx(3), Fases.gz(3), 0),
            new Mesas.Mesa("Furniture_Crude_Chest_Large", "Cofre grande", Fases.gx(6), Fases.gz(-3), 0),
            new Mesas.Mesa("Furniture_Crude_Chest_Large", "Cofre grande", Fases.gx(6), Fases.gz(3), 0)};

    void pedirExtras(int n) {
        for (Mesas.Mesa m : extras(n)) {
            pedir(m);
        }
    }

    static List<Mesas.Mesa> extras(int n) {
        List<Mesas.Mesa> l = new ArrayList<>();
        int[][] c = Fases.actual().cofres;
        for (int i = 0; i < Math.min(n, Math.min(EXTRAS.length, c.length)); i++) {
            l.add(new Mesas.Mesa(EXTRAS[i].bloque(), EXTRAS[i].nombre(), Fases.gx(c[i][0]), Fases.gz(c[i][1]), 0));
        }
        return l;
    }

    void pedirCanones() {
        for (Mesas.Mesa m : canones()) {
            pedir(m);
        }
    }

    static List<Mesas.Mesa> canones() {
        List<Mesas.Mesa> l = new ArrayList<>();
        Fases.Fase f = Fases.actual();
        if (!f.canonesForma) {
            for (int[] c : f.canones) {
                l.add(new Mesas.Mesa(Jefe.CANON, "Cañón", Fases.gx(c[0]), Fases.gz(c[1]), 0));
            }
        }
        return l;
    }

    private void pedir(Mesas.Mesa m) {
        if (m != null && !mesasPendientes.contains(m) && !mesaPuesta(m)) {
            mesasPendientes.add(m);
        }
    }

    private boolean mesaPuesta(Mesas.Mesa m) {
        ChunkGrid g = gridDe(m.x());
        Ref<ChunkStore> sec = g == null ? null : g.getChunkSectionReferenceAtBlock(m.x(), Diseno.SUELO, m.z());
        if (sec == null || !sec.isValid()) {
            return false;
        }
        var bs = g.getStore().getComponent(sec,
                com.hypixel.hytale.server.core.universe.world.chunk.section.BlockSection.getComponentType());
        return bs != null && bs.get(m.x(), Diseno.SUELO, m.z()) == Bloques.id(m.bloque());
    }

    private int[] cambios;
    private int hechos, total;
    private boolean avisoCambio;

    boolean reconstruyendo() {
        return cambios != null;
    }

    int cambiarFase(int n, List<Mesas.Mesa> piezas) {
        Fases.actual = Fases.de(n).n;
        mesasPendientes.clear();
        Diseno.Forma f = Diseno.forma(n);
        int[] id = f.id(), rot = f.rot(), fill = f.fill();
        Map<Integer, Integer> idPieza = new HashMap<>();
        for (Mesas.Mesa m : piezas) {
            idPieza.put(Bloques.id(m.bloque()), 1);
        }
        int[] buf = new int[4096];
        int nAire = 0, nSolido = 0;
        int[] aire = new int[4096];
        var tipoSeccion = com.hypixel.hytale.server.core.universe.world.chunk.section.BlockSection.getComponentType();
        try {
            asegurarSueltos();
        } catch (Throwable fallo) {
            Registro.R.log(Level.WARNING, "[OffTheRails] Cambio de fase: no se pudieron poner los vagones (se reintenta)", fallo);
        }
        for (int vs = 0; vs < Vagones.N; vs++) {
        ChunkGrid gv = vs == slot ? chunkGrid : sueltos[vs] == null ? null : sueltos[vs].chunkGrid;
        if (gv == null || (!Vagones.ACTIVO && vs != slot)) {
            continue;
        }
        boolean[] mia = new boolean[Diseno.LX];
        for (int x = 0; x < mia.length; x++) {
            mia[x] = Vagones.slotGrid(x) == vs;
        }
        for (int cx = 0; cx < Diseno.CHUNKS_X; cx++) {
            for (int cy = 0; cy < Diseno.CHUNKS_Y; cy++) {
                for (int cz = 0; cz < Diseno.CHUNKS_Z; cz++) {
                    Ref<ChunkStore> sec = gv.getChunkSectionReferenceAtBlock(cx * 32, cy * 32, cz * 32);
                    if (sec == null || !sec.isValid()) {
                        continue;
                    }
                    var bs = gv.getStore().getComponent(sec, tipoSeccion);
                    if (bs == null) {
                        continue;
                    }
                    for (int y = cy * 32; y < cy * 32 + 32; y++) {
                        for (int z = cz * 32; z < cz * 32 + 32; z++) {
                            for (int x = cx * 32; x < cx * 32 + 32; x++) {
                                if (!mia[x]) {
                                    continue;
                                }
                                int k = Diseno.indice(x, y, z);
                                int hay = bs.get(x, y, z), quiero = id[k];
                                if (hay == quiero && (quiero == 0 || (bs.getRotationIndex(x, y, z) == rot[k] && bs.getFiller(x, y, z) == fill[k]))) {
                                    continue;
                                }
                                if (hay != 0 && idPieza.containsKey(hay) && seQueda(piezas, hay, x, y, z)) {
                                    continue;
                                }
                                if (quiero == 0 && hay != 0 && rellenoBueno(f, bs.getFiller(x, y, z), hay, x, y, z)) {
                                    continue;
                                }
                                if (quiero == 0) {
                                    aire = crecer(aire, nAire + 1);
                                    aire[nAire++] = k;
                                } else {
                                    buf = crecer(buf, (nSolido + 1) * 4);
                                    int b = nSolido++ * 4;
                                    buf[b] = k;
                                    buf[b + 1] = quiero;
                                    buf[b + 2] = rot[k];
                                    buf[b + 3] = fill[k];
                                }
                            }
                        }
                    }
                }
            }
        }
        }
        int[] todo = new int[(nSolido + nAire) * 4];
        Integer[] orden = new Integer[nSolido];
        for (int i = 0; i < nSolido; i++) {
            orden[i] = i;
        }
        final int[] origen = buf;
        java.util.Arrays.sort(orden, java.util.Comparator.comparingInt((Integer i) -> {
            int k = origen[i * 4];
            int x = k % Diseno.LX, y = k / (Diseno.LX * Diseno.LZ);
            return Math.abs(x - (int) Diseno.PIVOTE_X) * 64 + y;
        }));
        int b4 = 0;
        for (int i = 0; i < nSolido; i++) {
            if (!Diseno.piezaGancho(buf[orden[i] * 4 + 1])) {
                System.arraycopy(buf, orden[i] * 4, todo, b4, 4);
                b4 += 4;
            }
        }
        for (int i = 0; i < nAire; i++) {
            todo[b4] = aire[i];
            b4 += 4;
        }
        for (int i = 0; i < nSolido; i++) {
            if (Diseno.piezaGancho(buf[orden[i] * 4 + 1])) {
                System.arraycopy(buf, orden[i] * 4, todo, b4, 4);
                b4 += 4;
            }
        }
        cambios = todo;
        total = nSolido + nAire;
        hechos = 0;
        ritmo = Math.max(40, total / 45);
        return total;
    }

    private boolean rellenoBueno(Diseno.Forma f, int relleno, int hay, int x, int y, int z) {
        if (relleno == 0) {
            return false;
        }
        int ox = x - com.hypixel.hytale.server.core.util.FillerBlockUtil.unpackX(relleno),
                oy = y - com.hypixel.hytale.server.core.util.FillerBlockUtil.unpackY(relleno),
                oz = z - com.hypixel.hytale.server.core.util.FillerBlockUtil.unpackZ(relleno);
        return ox >= 0 && oy >= 0 && oz >= 0 && ox < Diseno.LX && oy < Diseno.LY && oz < Diseno.LZ
                && f.id()[Diseno.indice(ox, oy, oz)] == hay && bloque(ox, oy, oz) == hay;
    }

    private void repasarPiezas() {
        Diseno.Forma f = Diseno.forma(Fases.actual);
        for (int k = 0; k < f.id().length; k++) {
            int id = f.id()[k];
            if (id == 0 || !Diseno.piezaGancho(id)) {
                continue;
            }
            int x = k % Diseno.LX, z = (k / Diseno.LX) % Diseno.LZ, y = k / (Diseno.LX * Diseno.LZ);
            ChunkGrid g = gridDe(x);
            Ref<ChunkStore> sec = g == null ? null : g.getChunkSectionReferenceAtBlock(x, y, z);
            if (sec == null || !sec.isValid() || bloque(x, y, z) == id) {
                continue;
            }
            BlockOperations.setBlock(g, sec, x, y, z, id, BlockType.getAssetMap().getAsset(id), f.rot()[k], f.fill()[k], 4);
            Registro.R.log(Level.INFO, "[OffTheRails] Cambio de fase: faltaba " + BlockType.getAssetMap().getAsset(id).getId() + " y se ha vuelto a poner");
        }
    }

    private static int[] crecer(int[] a, int n) {
        return n <= a.length ? a : java.util.Arrays.copyOf(a, Math.max(n, a.length * 2));
    }

    private static boolean seQueda(List<Mesas.Mesa> piezas, int hay, int x, int y, int z) {
        for (Mesas.Mesa m : piezas) {
            if (Bloques.id(m.bloque()) == hay && Math.abs(x - m.x()) <= 1 && Math.abs(z - m.z()) <= 1 && y >= Diseno.SUELO
                    && y <= Diseno.SUELO + 1) {
                return true;
            }
        }
        return false;
    }

    private int ritmo = 40;
    double barreDelante = Double.NaN, barreDetras = Double.NaN;

    boolean reconstruir(int max) {
        int[] c = cambios;
        if (c == null) {
            return false;
        }
        if (max != Integer.MAX_VALUE) {
            max = Math.min(max, ritmo);
        }
        int fin = Math.min(total, hechos + max);
        for (; hechos < fin; hechos++) {
            int b = hechos * 4;
            int k = c[b], idb = c[b + 1];
            int x = k % Diseno.LX, z = (k / Diseno.LX) % Diseno.LZ, y = k / (Diseno.LX * Diseno.LZ);
            ChunkGrid g = gridDe(x);
            Ref<ChunkStore> sec = g == null ? null : g.getChunkSectionReferenceAtBlock(x, y, z);
            if (sec == null || !sec.isValid()) {
                continue;
            }
            BlockType tipo = idb == 0 ? BlockType.EMPTY : BlockType.getAssetMap().getAsset(idb);
            if (tipo == null) {
                continue;
            }
            if (idb != 0 && max != Integer.MAX_VALUE) {
                double rx = x - Diseno.PIVOTE_X;
                if (rx >= 0) {
                    barreDelante = Double.isNaN(barreDelante) ? rx : Math.max(barreDelante, rx);
                } else {
                    barreDetras = Double.isNaN(barreDetras) ? rx : Math.min(barreDetras, rx);
                }
            }
            try {
                BlockOperations.setBlock(g, sec, x, y, z, idb, tipo, c[b + 2], c[b + 3], 4);
            } catch (Throwable fallo) {
                if (!avisoCambio) {
                    avisoCambio = true;
                    Registro.R.log(Level.WARNING, "[OffTheRails] Cambio de fase: no se pudo poner un bloque en el tren", fallo);
                }
            }
        }
        if (hechos >= total) {
            cambios = null;
            repasarPiezas();
            return true;
        }
        return false;
    }

    int bloque(int x, int y, int z) {
        if (x < 0 || y < 0 || z < 0 || x >= Diseno.LX || y >= Diseno.LY || z >= Diseno.LZ) {
            return 0;
        }
        ChunkGrid g = gridDe(x);
        Ref<ChunkStore> sec = g == null ? null : g.getChunkSectionReferenceAtBlock(x, y, z);
        if (sec == null || !sec.isValid()) {
            return 0;
        }
        var bs = g.getStore().getComponent(sec,
                com.hypixel.hytale.server.core.universe.world.chunk.section.BlockSection.getComponentType());
        return bs == null ? 0 : bs.get(x, y, z);
    }

    void colocarMesas() {
        if (mesasPendientes.isEmpty() || cambios != null) {
            return;
        }
        var it = mesasPendientes.iterator();
        while (it.hasNext()) {
            Mesas.Mesa m = it.next();
            int id = Bloques.id(m.bloque());
            BlockType tipo = id == 0 ? null : BlockType.getAssetMap().getAsset(id);
            if (tipo == null) {
                it.remove();
                continue;
            }
            ChunkGrid g = gridDe(m.x());
            Ref<ChunkStore> sec = g == null ? null : g.getChunkSectionReferenceAtBlock(m.x(), Diseno.SUELO, m.z());
            if (sec == null || !sec.isValid()) {
                continue;
            }
            try {
                BlockOperations.setBlock(g, sec, m.x(), Diseno.SUELO, m.z(), id, tipo, 0, 0, 4);
            } catch (Throwable fallo) {
                if (!avisoMesa) {
                    avisoMesa = true;
                    Registro.R.log(Level.WARNING, "[OffTheRails] No se pudo poner la mesa " + m.bloque() + " en el tren", fallo);
                }
            }
            it.remove();
        }
    }

    Vector3d posicion() {
        if (!portador.isValid()) {
            return null;
        }
        TransformComponent t = portador.getStore().getComponent(portador, TransformComponent.getComponentType());
        return t == null ? null : new Vector3d(t.getPosition());
    }

    boolean encima(Vector3d pivote, Vector3d p) {
        return encimaCaja(pivote, p);
    }

    static final double SEGURO_ATRAS = 15, SEGURO_DELANTE = 2, SEGURO_LADO = 2, SEGURO_ABAJO = 4, SEGURO_ARRIBA = 3;

    boolean zonaSegura(Vector3d pivote, Vector3d p) {
        if (pivote == null || p == null) {
            return false;
        }
        if (encimaCaja(pivote, p)) {
            return true;
        }
        Fases.Fase f = Fases.actual();
        double a = Diseno.PIVOTE_X + f.x0, b = Diseno.PIVOTE_X + f.x1 + 1;
        Vector3d l = Vagones.aLocal(this, pivote, p);
        if (l.x + Diseno.PIVOTE_X >= a - SEGURO_ATRAS && l.x + Diseno.PIVOTE_X <= b + SEGURO_DELANTE && segura(l.y, l.z)) {
            return true;
        }
        double lx = p.x - pivote.x + Diseno.PIVOTE_X;
        if (lx < a - SEGURO_ATRAS || lx > b + SEGURO_DELANTE) {
            return false;
        }
        double lc = Math.max(a, Math.min(b, lx));
        return segura(p.y - pivote.y - dyEn(lc), p.z - pivote.z - Vagones.dz(this, lc));
    }

    private static boolean segura(double y, double z) {
        double ly = y + Diseno.PIVOTE_Y, lz = z + Diseno.PIVOTE_Z;
        return ly >= Diseno.SUELO - SEGURO_ABAJO && ly <= Diseno.SUELO + Diseno.ALTO_ENCIMA + SEGURO_ARRIBA
                && lz >= Diseno.Z0 - SEGURO_LADO && lz <= Diseno.Z1 + 1 + SEGURO_LADO;
    }

    private boolean encimaCaja(Vector3d pivote, Vector3d p) {
        Vector3d l = Vagones.aLocal(this, pivote, p);
        return Diseno.encima(l.x + Diseno.PIVOTE_X, l.y + Diseno.PIVOTE_Y, l.z + Diseno.PIVOTE_Z)
                || (Serpiente.esDe(this) && Serpiente.encimaTrozo(pivote, p));
    }
}

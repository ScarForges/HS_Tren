package com.hubsocial.tren;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.math.vector.Rotation3f;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.inventory.container.SimpleItemContainer;
import com.hypixel.hytale.server.core.modules.block.BlockModule;
import com.hypixel.hytale.server.core.modules.block.components.ItemContainerBlock;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.universe.world.chunk.BlockOperations;
import com.hypixel.hytale.server.core.universe.world.chunk.section.BlockSection;
import com.hypixel.hytale.server.core.universe.world.storage.ChunkGrid;
import com.hypixel.hytale.server.core.universe.world.storage.ChunkStore;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import com.hypixel.hytale.server.core.util.FillerBlockUtil;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Level;
import org.joml.Vector3d;

final class Serpiente {
    private static final Registro LOG = Registro.R;

    static volatile boolean activo = true;
    static final double V_MIN = 9;
    static final double ONDA_Z = 0.9, ONDA_Y = 0.55, ONDA_W = 2.3, ONDA_DESFASE = 1.15;
    static final double DES_MAX = 24;
    static final double TAU = 0.10, TAU_VUELTA = 0.45;
    static final double CARGA_MAX_S = 8, COFRE_MAX_S = 3, REINTENTO_S = 30;
    static final int POR_PASO = 1500;

    enum Fase { NADA, FORMANDO, VACIANDO, ACTIVA, VOLVIENDO, RELLENANDO, DEVOLVIENDO }

    private static final class Trozo {
        final int gx0, gx1, off;
        final double centro;
        final SegGen gen = new SegGen();
        Tren seg;
        int sx = -1, sy, sz;
        double dy, dz, vdz;
        double ra, rg, rc;
        final double[] m = {1, 0, 0, 0, 1, 0, 0, 0, 1};
        boolean girado;

        Trozo(int gx0, int gx1) {
            this.gx0 = gx0;
            this.gx1 = gx1;
            int largo = gx1 - gx0 + 1;
            this.off = (SegGen.L - largo) / 2;
            this.centro = gx0 + largo / 2.0;
        }

        int lx(int gx) {
            return gx - gx0 + off;
        }

        double pivoteLX() {
            return off + (gx1 - gx0 + 1) / 2.0;
        }
    }

    private static final class Cofre {
        final Trozo t;
        final int gx, y, z;
        boolean copiado, seQueda;

        Cofre(Trozo t, int gx, int y, int z) {
            this.t = t;
            this.gx = gx;
            this.y = y;
            this.z = z;
        }
    }

    private static Tren tren;
    private static Fase fase = Fase.NADA;
    private static final List<Trozo> TROZOS = new ArrayList<>();
    private static final List<Cofre> COFRES = new ArrayList<>();
    static volatile int huecoX0 = Integer.MAX_VALUE, huecoX1 = Integer.MIN_VALUE;
    private static volatile int corte = -1;
    private static int[] obra;
    private static int hechos, nObra;
    private static double reloj, enFase, onda, amp, reintento, cargadoEn = -1, estela, chispas;
    private static boolean roto, aviso;
    static volatile int formadas, deshechas, abortadas, cofresMovidos;
    static volatile String ultimoFallo = "";

    private static final int H = 2048;
    private static final double[] HT = new double[H], HY = new double[H], HZ = new double[H], HR = new double[H];
    private static final double[] HX = new double[H];
    private static int hN, hI;
    private static double ultY, ultZ, ultX;
    static final double ANTES_SALTO = 320;
    static final double V_TOPE = 2.5;
    static final int FASE_VAGONES = 2;

    private Serpiente() {
    }

    static boolean partida() {
        if (Vagones.ACTIVO) {
            Tren t = Vagones.ultimo;
            return fase != Fase.NADA || (t != null && t.vag.serpiente);
        }
        return fase != Fase.NADA;
    }

    static int corte() {
        if (Vagones.ACTIVO && fase == Fase.NADA) {
            Tren t = Vagones.ultimo;
            int[] r = Vagones.rango(Fases.actual(), Vagones.PRINCIPAL);
            return t != null && t.vag.serpiente && t.vag.conSueltos && r != null ? (int) Diseno.PIVOTE_X + r[0] : -1;
        }
        return fase == Fase.NADA ? -1 : corte;
    }

    static double dy(double gx) {
        if (Vagones.ACTIVO && fase == Fase.NADA) {
            return Vagones.dy(Vagones.ultimo, gx);
        }
        Trozo t = trozo(gx);
        return t == null ? 0 : t.dy;
    }

    static double dz(double gx) {
        if (Vagones.ACTIVO && fase == Fase.NADA) {
            return Vagones.dz(Vagones.ultimo, gx);
        }
        Trozo t = trozo(gx);
        return t == null ? 0 : t.dz;
    }

    static Vector3d girar(double gx, Vector3d p, Vector3d piv) {
        if (Vagones.ACTIVO && fase == Fase.NADA) {
            return Vagones.girar(Vagones.ultimo, gx, p, piv);
        }
        Trozo t = trozo(gx);
        if (t == null) {
            return Inclina.girar(piv, p);
        }
        if (!t.girado || piv == null || p == null) {
            return p;
        }
        return Inclina.aplicar(t.m, new Vector3d(piv.x + t.centro - Diseno.PIVOTE_X, piv.y + t.dy, piv.z + t.dz), p);
    }

    static Rotation3f orientar(double gx, float x, float y, float z) {
        if (Vagones.ACTIVO && fase == Fase.NADA) {
            return Vagones.orientar(Vagones.ultimo, gx, x, y, z);
        }
        Trozo t = trozo(gx);
        if (t == null) {
            return Inclina.orientar(x, y, z);
        }
        return t.girado ? Inclina.componer(t.m, x, y, z) : new Rotation3f(x, y, z);
    }

    private static Trozo trozo(double gx) {
        if (fase == Fase.NADA) {
            return null;
        }
        int x = (int) Math.floor(gx);
        for (int i = 0; i < TROZOS.size(); i++) {
            Trozo t = TROZOS.get(i);
            if (x >= t.gx0 && x <= t.gx1) {
                return t;
            }
        }
        return null;
    }

    static boolean quiere(Juego j) {
        return !Vagones.ACTIVO && quiereVagones(j);
    }

    static boolean quiereVagones(Juego j) {
        if (!activo || !Nave.activo || j.retirado || Fases.actual < (Vagones.ACTIVO ? FASE_VAGONES : 4)) {
            return false;
        }
        if (Despegue.enCurso(j.tren) || antesDelSalto(j)) {
            return true;
        }
        return zona3(j);
    }

    static boolean zona3(Juego j) {
        return Tramos.zona(j.tramo) == 3 && !Despegue.enCurso(j.tren)
                && (j.estado == Juego.Estado.MARCHA || (j.estado == Juego.Estado.JEFE && j.jefe != null && j.jefe.activo()));
    }

    static boolean antesDelSalto(Juego j) {
        Vector3d p = j.ultimaPos;
        if (p == null || j.tramo != Tramos.SIERRAS || j.estado != Juego.Estado.MARCHA || !j.abierto) {
            return false;
        }
        double fr = p.x + Fases.actual().x1 + 1, f5 = Despegue.borde();
        return !Double.isNaN(f5) && fr >= f5 - ANTES_SALTO && fr < f5;
    }

    static double[] desplazamiento(double gx) {
        if (Vagones.ACTIVO && fase == Fase.NADA) {
            Tren v = Vagones.ultimo;
            return new double[]{Vagones.dy(v, gx), Vagones.dz(v, gx)};
        }
        Trozo t = trozo(gx);
        return t == null ? new double[]{0, 0} : new double[]{t.dy, t.dz};
    }

    static boolean esDe(Tren t) {
        return t != null && t == tren && fase != Fase.NADA;
    }

    static boolean encimaTrozo(Vector3d piv, Vector3d p) {
        double lx = p.x - piv.x + Diseno.PIVOTE_X;
        Trozo t = trozo(lx);
        return t != null && Diseno.encima(lx, p.y - piv.y - t.dy + Diseno.PIVOTE_Y, p.z - piv.z - t.dz + Diseno.PIVOTE_Z);
    }

    static void paso(Juego j, float dt) {
        try {
            if (tren != null && tren != j.tren) {
                quitarTrozos();
                limpiar();
            }
            Store<EntityStore> st = j.mundo.getEntityStore().getStore();
            if (st.isProcessing()) {
                return;
            }
            enFase += dt;
            reintento -= dt;
            if (roto && fase != Fase.NADA) {
                ultimoFallo = "un trozo desaparecio";
                LOG.log(Level.WARNING, "[OffTheRails] Serpiente: un trozo desaparecio; el tren vuelve a ser uno");
                deshacerYa(j, true);
                return;
            }
            boolean q = quiere(j);
            switch (fase) {
                case NADA -> {
                    if (q && reintento <= 0 && !j.tren.reconstruyendo()) {
                        formar(j);
                    }
                }
                case FORMANDO -> formando(j);
                case VACIANDO -> {
                    if (obrar(j.tren, false)) {
                        cambiar(Fase.ACTIVA);
                        formadas++;
                        LOG.log(Level.INFO, "[OffTheRails] Serpiente: " + TROZOS.size() + " trozos sueltos (desde x " + (corte - (int) Diseno.PIVOTE_X)
                                + ")");
                    }
                }
                case ACTIVA -> {
                    if (!q) {
                        cambiar(Fase.VOLVIENDO);
                    } else {
                        vida(j, st, dt);
                    }
                }
                case VOLVIENDO -> {
                    if (q) {
                        cambiar(Fase.ACTIVA);
                    } else if (enFase > 0.6 && alineada()) {
                        empezarRelleno();
                    }
                }
                case RELLENANDO -> {
                    if (obrar(j.tren, true)) {
                        cambiar(Fase.DEVOLVIENDO);
                    }
                }
                case DEVOLVIENDO -> {
                    if (devolverCofres() || enFase > COFRE_MAX_S) {
                        quitarTrozos();
                        limpiar();
                        deshechas++;
                        reintento = 3;
                        LOG.log(Level.INFO, "[OffTheRails] Serpiente: el tren vuelve a ser uno");
                    }
                }
            }
        } catch (Throwable fallo) {
            if (!aviso) {
                aviso = true;
                LOG.log(Level.WARNING, "[OffTheRails] Serpiente: fallo; el tren vuelve a ser uno", fallo);
            }
            ultimoFallo = String.valueOf(fallo);
            try {
                deshacerYa(j, true);
            } catch (Throwable otro) {
                limpiar();
            }
            reintento = REINTENTO_S;
        }
    }

    private static void cambiar(Fase f) {
        fase = f;
        enFase = 0;
    }

    static int[][] plan() {
        Diseno.Forma f = Diseno.forma();
        int[] id = f.id();
        int minX = Diseno.LX, maxX = -1;
        boolean[] pasarela = new boolean[Diseno.LX];
        for (int x = 0; x < Diseno.LX; x++) {
            int suelo = 0, col = 0;
            for (int z = Diseno.Z0; z <= Diseno.Z1; z++) {
                if (id[Diseno.indice(x, Diseno.SUELO - 1, z)] != 0) {
                    suelo++;
                }
            }
            for (int y = 0; y < Diseno.LY && col == 0; y++) {
                for (int z = 0; z < Diseno.LZ; z++) {
                    if (id[Diseno.indice(x, y, z)] != 0) {
                        col++;
                        break;
                    }
                }
            }
            if (col > 0) {
                minX = Math.min(minX, x);
                maxX = Math.max(maxX, x);
            }
            pasarela[x] = col > 0 && suelo >= 1 && suelo <= 7;
        }
        if (maxX < 0) {
            return null;
        }
        List<Integer> inicios = new ArrayList<>();
        for (int x = minX; x <= maxX; ) {
            if (!pasarela[x]) {
                x++;
                continue;
            }
            int a = x;
            while (x <= maxX && pasarela[x]) {
                x++;
            }
            int largo = x - a;
            if (largo >= 2 && largo <= 5 && a > minX) {
                inicios.add(a);
            }
        }
        int c = -1;
        for (int a : inicios) {
            if (a < Diseno.PIVOTE_X && a > c) {
                c = a;
            }
        }
        if (c < 0) {
            return null;
        }
        List<int[]> l = new ArrayList<>();
        l.add(new int[]{c, minX});
        int hasta = c - 1;
        for (int k = inicios.size() - 1; k >= 0; k--) {
            int a = inicios.get(k);
            if (a < c) {
                l.add(new int[]{a, hasta});
                hasta = a - 1;
            }
        }
        l.add(new int[]{minX, hasta});
        for (int i = 1; i < l.size(); i++) {
            int largo = l.get(i)[1] - l.get(i)[0] + 1;
            if (largo < 5 || largo > SegGen.L - 2) {
                return null;
            }
        }
        return l.size() < 2 ? null : l.toArray(new int[0][]);
    }

    private static void formar(Juego j) {
        Tren t = j.tren;
        Vector3d piv = t.posicion();
        int[][] p = plan();
        if (piv == null || p == null) {
            reintento = REINTENTO_S;
            ultimoFallo = p == null ? "esta fase no tiene pasarelas para partir" : "sin tren";
            return;
        }
        limpiar();
        tren = t;
        corte = p[0][0];
        Diseno.Forma f = Diseno.forma();
        Store<ChunkStore> cs = t.chunkGrid.getStore();
        var tipo = BlockSection.getComponentType();
        int[] o = new int[4096];
        int n = 0;
        for (int i = 1; i < p.length; i++) {
            Trozo tr = new Trozo(p[i][0], p[i][1]);
            for (int gx = tr.gx0; gx <= tr.gx1; gx++) {
                Ref<ChunkStore> sec = t.chunkGrid.getChunkSectionReferenceAtBlock(gx, 0, 0);
                BlockSection bs = sec != null && sec.isValid() ? cs.getComponent(sec, tipo) : null;
                for (int y = 0; y < Diseno.LY; y++) {
                    for (int z = 0; z < Diseno.LZ; z++) {
                        int k = Diseno.indice(gx, y, z);
                        int idb, r, fl;
                        if (bs != null) {
                            idb = bs.get(gx, y, z);
                            r = idb == 0 ? 0 : bs.getRotationIndex(gx, y, z);
                            fl = idb == 0 ? 0 : bs.getFiller(gx, y, z);
                        } else {
                            idb = f.id()[k];
                            r = f.rot()[k];
                            fl = f.fill()[k];
                        }
                        if (idb == 0) {
                            continue;
                        }
                        if (fl != 0) {
                            int ox = gx - FillerBlockUtil.unpackX(fl);
                            if (ox < tr.gx0 || ox > tr.gx1) {
                                continue;
                            }
                        }
                        int ks = SegGen.indice(tr.lx(gx), y, z);
                        tr.gen.id[ks] = idb;
                        tr.gen.rot[ks] = r;
                        tr.gen.fill[ks] = fl;
                        if (tr.sx < 0 && fl == 0 && y == Diseno.SUELO - 1) {
                            tr.sx = tr.lx(gx);
                            tr.sy = y;
                            tr.sz = z;
                        }
                        if (fl == 0 && bs != null && contenedor(t.chunkGrid, gx, y, z) != null) {
                            COFRES.add(new Cofre(tr, gx, y, z));
                        }
                        if ((n + 1) * 4 > o.length) {
                            o = java.util.Arrays.copyOf(o, o.length * 2);
                        }
                        o[n * 4] = k;
                        o[n * 4 + 1] = idb;
                        o[n * 4 + 2] = r;
                        o[n * 4 + 3] = fl;
                        n++;
                    }
                }
            }
            if (tr.sx < 0) {
                reintento = REINTENTO_S;
                ultimoFallo = "un trozo sin suelo";
                limpiar();
                return;
            }
            TROZOS.add(tr);
        }
        obra = o;
        nObra = n;
        hechos = 0;
        for (Trozo tr : TROZOS) {
            tr.seg = Tren.crearTrozo(j.mundo, new Vector3d(piv.x + tr.centro - Diseno.PIVOTE_X, piv.y, piv.z), tr.gen,
                    new Vector3d(tr.pivoteLX(), Diseno.PIVOTE_Y, Diseno.PIVOTE_Z));
        }
        hN = 0;
        cargadoEn = -1;
        cambiar(Fase.FORMANDO);
    }

    private static void formando(Juego j) {
        boolean todos = true;
        for (Trozo tr : TROZOS) {
            if (!cargado(tr)) {
                todos = false;
                break;
            }
        }
        if (!todos) {
            if (enFase > CARGA_MAX_S) {
                abortar(j, "los trozos no cargaron en " + (int) CARGA_MAX_S + " s");
            }
            return;
        }
        if (cargadoEn < 0) {
            cargadoEn = enFase;
        }
        boolean listos = true;
        for (Cofre c : COFRES) {
            if (c.copiado || c.seQueda) {
                continue;
            }
            SimpleItemContainer src = contenedor(tren.chunkGrid, c.gx, c.y, c.z);
            if (src == null || src.isEmpty()) {
                c.copiado = true;
                continue;
            }
            SimpleItemContainer dst = contenedor(c.t.seg.chunkGrid, c.t.lx(c.gx), c.y, c.z);
            if (dst == null) {
                if (enFase - cargadoEn > COFRE_MAX_S) {
                    c.seQueda = true;
                } else {
                    listos = false;
                }
                continue;
            }
            if (mover(src, dst)) {
                c.copiado = true;
                cofresMovidos++;
            } else {
                c.seQueda = true;
            }
        }
        if (!listos) {
            return;
        }
        for (Cofre c : COFRES) {
            if (c.seQueda) {
                LOG.log(Level.WARNING, "[OffTheRails] Serpiente: un cofre de la cola se queda en su sitio (no se pudo pasar lo de dentro)");
                quitarDeObra(c.gx, c.y, c.z);
                Ref<ChunkStore> sec = c.t.seg.chunkGrid.getChunkSectionReferenceAtBlock(c.t.lx(c.gx), c.y, c.z);
                if (sec != null && sec.isValid()) {
                    BlockOperations.setBlock(c.t.seg.chunkGrid, sec, c.t.lx(c.gx), c.y, c.z, 0, BlockType.EMPTY, 0, 0, 4);
                }
            }
        }
        huecoX0 = TROZOS.get(TROZOS.size() - 1).gx0;
        huecoX1 = corte - 1;
        hechos = 0;
        cambiar(Fase.VACIANDO);
    }

    private static void quitarDeObra(int gx, int y, int z) {
        for (int i = 0; i < nObra; i++) {
            int k = obra[i * 4];
            int x = k % Diseno.LX, zz = (k / Diseno.LX) % Diseno.LZ, yy = k / (Diseno.LX * Diseno.LZ);
            boolean mismo = x == gx && yy == y && zz == z;
            int fl = obra[i * 4 + 3];
            boolean suRelleno = fl != 0 && x - FillerBlockUtil.unpackX(fl) == gx && yy - FillerBlockUtil.unpackY(fl) == y
                    && zz - FillerBlockUtil.unpackZ(fl) == z;
            if (mismo || suRelleno) {
                obra[i * 4 + 1] = -1;
            }
        }
    }

    private static boolean cargado(Trozo tr) {
        if (tr.seg == null || !tr.seg.portador.isValid()) {
            return false;
        }
        ChunkGrid g = tr.seg.chunkGrid;
        Ref<ChunkStore> sec = g.getChunkSectionReferenceAtBlock(tr.sx, tr.sy, tr.sz);
        if (sec == null || !sec.isValid()) {
            return false;
        }
        BlockSection bs = g.getStore().getComponent(sec, BlockSection.getComponentType());
        return bs != null && bs.get(tr.sx, tr.sy, tr.sz) != 0;
    }

    private static boolean obrar(Tren t, boolean poner) {
        int fin = Math.min(nObra, hechos + POR_PASO);
        ChunkGrid g = t.chunkGrid;
        for (; hechos < fin; hechos++) {
            int b = hechos * 4;
            int idb = obra[b + 1];
            if (idb < 0) {
                continue;
            }
            int k = obra[b];
            int x = k % Diseno.LX, z = (k / Diseno.LX) % Diseno.LZ, y = k / (Diseno.LX * Diseno.LZ);
            Ref<ChunkStore> sec = g.getChunkSectionReferenceAtBlock(x, y, z);
            if (sec == null || !sec.isValid()) {
                continue;
            }
            try {
                if (poner) {
                    BlockType tipo = BlockType.getAssetMap().getAsset(idb);
                    if (tipo != null && t.bloque(x, y, z) != idb) {
                        BlockOperations.setBlock(g, sec, x, y, z, idb, tipo, obra[b + 2], obra[b + 3], 4);
                    }
                } else if (t.bloque(x, y, z) != 0) {
                    BlockOperations.setBlock(g, sec, x, y, z, 0, BlockType.EMPTY, 0, 0, 4);
                }
            } catch (Throwable fallo) {
                if (!aviso) {
                    aviso = true;
                    LOG.log(Level.WARNING, "[OffTheRails] Serpiente: no se pudo " + (poner ? "poner" : "quitar") + " un bloque", fallo);
                }
            }
        }
        return hechos >= nObra;
    }

    private static boolean alineada() {
        if (amp > 0.01) {
            return false;
        }
        for (Trozo tr : TROZOS) {
            if (Math.abs(tr.dy) > 0.05 || Math.abs(tr.dz) > 0.05) {
                return false;
            }
        }
        return true;
    }

    private static void empezarRelleno() {
        huecoX0 = Integer.MAX_VALUE;
        huecoX1 = Integer.MIN_VALUE;
        hechos = 0;
        cambiar(Fase.RELLENANDO);
    }

    private static boolean devolverCofres() {
        boolean todo = true;
        for (Cofre c : COFRES) {
            if (c.seQueda || c.t.seg == null) {
                continue;
            }
            SimpleItemContainer src = contenedor(c.t.seg.chunkGrid, c.t.lx(c.gx), c.y, c.z);
            if (src == null || src.isEmpty()) {
                continue;
            }
            SimpleItemContainer dst = contenedor(tren.chunkGrid, c.gx, c.y, c.z);
            if (dst == null || !mover(src, dst)) {
                todo = false;
            }
        }
        return todo;
    }

    static void deshacerYa(Juego j, boolean sigue) {
        if (fase == Fase.NADA) {
            return;
        }
        try {
            if (sigue && tren != null && tren == j.tren && tren.portador.isValid()) {
                huecoX0 = Integer.MAX_VALUE;
                huecoX1 = Integer.MIN_VALUE;
                if (fase != Fase.FORMANDO && fase != Fase.DEVOLVIENDO) {
                    hechos = 0;
                    while (!obrar(tren, true)) {
                    }
                }
                if (!devolverCofres()) {
                    LOG.log(Level.WARNING, "[OffTheRails] Serpiente: lo de algun cofre de la cola no pudo volver a su sitio");
                }
            }
        } catch (Throwable fallo) {
            LOG.log(Level.WARNING, "[OffTheRails] Serpiente: no se pudo recomponer el tren", fallo);
        } finally {
            quitarTrozos();
            limpiar();
            deshechas++;
            reintento = sigue ? 5 : 0;
        }
    }

    private static void abortar(Juego j, String porque) {
        abortadas++;
        ultimoFallo = porque;
        LOG.log(Level.WARNING, "[OffTheRails] Serpiente: " + porque + "; el tren sigue entero");
        deshacerYa(j, true);
        reintento = REINTENTO_S;
    }

    private static void quitarTrozos() {
        for (Trozo tr : TROZOS) {
            try {
                if (tr.seg != null) {
                    tr.seg.quitar();
                }
            } catch (Throwable fallo) {
                LOG.log(Level.WARNING, "[OffTheRails] Serpiente: no se pudo quitar un trozo", fallo);
            }
        }
    }

    private static void limpiar() {
        TROZOS.clear();
        COFRES.clear();
        fase = Fase.NADA;
        enFase = 0;
        huecoX0 = Integer.MAX_VALUE;
        huecoX1 = Integer.MIN_VALUE;
        corte = -1;
        obra = null;
        nObra = 0;
        hechos = 0;
        tren = null;
        hN = 0;
        amp = 0;
        roto = false;
        cargadoEn = -1;
    }

    static void olvidar() {
        quitarTrozos();
        limpiar();
        reintento = 0;
    }

    private static SimpleItemContainer contenedor(ChunkGrid g, int x, int y, int z) {
        try {
            Ref<ChunkStore> sec = g.getChunkSectionReferenceAtBlock(x, y, z);
            if (sec == null || !sec.isValid()) {
                return null;
            }
            Ref<ChunkStore> be = BlockModule.getBlockEntity(g.getStore(), sec, x, y, z);
            if (be == null || !be.isValid()) {
                return null;
            }
            ItemContainerBlock icb = g.getStore().getComponent(be, ItemContainerBlock.getComponentType());
            return icb == null ? null : icb.getItemContainer();
        } catch (Throwable fallo) {
            return null;
        }
    }

    private static boolean mover(SimpleItemContainer src, SimpleItemContainer dst) {
        short n = (short) Math.min(src.getCapacity(), dst.getCapacity());
        for (short s = 0; s < n; s++) {
            ItemStack it = src.getItemStack(s);
            if (ItemStack.isEmpty(it) || !ItemStack.isEmpty(dst.getItemStack(s))) {
                continue;
            }
            var tx = dst.setItemStackForSlot(s, it);
            if (tx != null && tx.succeeded()) {
                src.removeItemStackFromSlot(s);
            }
        }
        return src.isEmpty();
    }

    static void arrastrarTick(Juego j, Store<EntityStore> st, Vector3d piv, float dt) {
        if (fase == Fase.NADA || tren != j.tren || dt <= 0 || dt > 0.5) {
            return;
        }
        reloj += dt;
        if (hN > 0 && (Math.abs(piv.y - ultY) > 8 || Math.abs(piv.z - ultZ) > 8 || piv.x < ultX - 1)) {
            hN = 0;
        }
        ultY = piv.y;
        ultZ = piv.z;
        ultX = piv.x;
        hI = (hI + 1) % H;
        HT[hI] = reloj;
        HX[hI] = piv.x;
        HY[hI] = piv.y;
        HZ[hI] = piv.z;
        HR[hI] = Inclina.alabeoCabeza();
        hN = Math.min(H, hN + 1);
        boolean sigue = fase == Fase.ACTIVA, vuelve = fase == Fase.VOLVIENDO;
        boolean ondea = sigue && Tramos.zona(j.tramo) == 3 && !Despegue.enCurso(j.tren);
        amp = ondea ? Math.min(1, amp + dt / 2.0) : Math.max(0, amp - dt / 0.8);
        onda += dt * ONDA_W;
        double v = Math.max(V_MIN, j.tren.velocidad);
        int n = TROZOS.size();
        for (int i = 0; i < n; i++) {
            Trozo tr = TROZOS.get(i);
            if (tr.seg == null || !tr.seg.portador.isValid()) {
                roto = true;
                continue;
            }
            if (sigue || vuelve) {
                double ty = 0, tz = 0;
                if (sigue) {
                    double[] h = caminoDe(tr, piv);
                    ty = h[0] - piv.y;
                    tz = h[1] - piv.z;
                }
                double cola = 0.6 + 0.4 * (i + 1) / n;
                ty += amp * cola * ONDA_Y * Math.sin(onda - (i + 1) * ONDA_DESFASE + 1.3);
                tz += amp * cola * ONDA_Z * Math.sin(onda - (i + 1) * ONDA_DESFASE);
                ty = Math.max(-DES_MAX, Math.min(DES_MAX, ty));
                tz = Math.max(-DES_MAX, Math.min(DES_MAX, tz));
                double k = 1 - Math.exp(-dt / (sigue ? (enFase < 1.2 ? TAU_VUELTA : TAU) : TAU_VUELTA));
                double dzAntes = tr.dz;
                tr.dy += (ty - tr.dy) * k;
                tr.dz += (tz - tr.dz) * k;
                tr.vdz = (tr.dz - dzAntes) / dt;
            } else {
                tr.dy = 0;
                tr.dz = 0;
                tr.vdz = 0;
            }
            TransformComponent tc = st.getComponent(tr.seg.portador, TransformComponent.getComponentType());
            if (tc != null) {
                tc.setPosition(new Vector3d(piv.x + tr.centro - Diseno.PIVOTE_X, piv.y + tr.dy, piv.z + tr.dz));
            }
        }
        girarTrozos(st, piv, v, dt);
    }

    private static void girarTrozos(Store<EntityStore> st, Vector3d piv, double v, float dt) {
        int n = TROZOS.size();
        boolean inclina = Inclina.ahora() && fase == Fase.ACTIVA;
        double k = 1 - Math.exp(-dt / 0.12);
        for (int i = 0; i < n; i++) {
            Trozo tr = TROZOS.get(i);
            double a = 0, g = 0, c = 0;
            if (inclina) {
                Trozo del = i > 0 ? TROZOS.get(i - 1) : null, tras = i < n - 1 ? TROZOS.get(i + 1) : null;
                double xA = del != null ? del.centro : Math.max(tr.gx1 + 1, corte) + 2, yA = del != null ? del.dy : 0, zA = del != null ? del.dz : 0;
                double xB = tras != null ? tras.centro : tr.centro, yB = tras != null ? tras.dy : tr.dy, zB = tras != null ? tras.dz : tr.dz;
                double dx = Math.max(1, xA - xB);
                g = Math.max(-0.6, Math.min(0.6, -Math.atan((zA - zB) / dx)));
                c = Math.max(-0.5, Math.min(0.5, Math.atan((yA - yB) / dx)));
                a = Math.max(-Inclina.MAX_ALABEO, Math.min(Inclina.MAX_ALABEO, caminoDe(tr, piv)[2]));
            }
            tr.ra += (a - tr.ra) * k;
            tr.rg += (g - tr.rg) * k;
            tr.rc += (c - tr.rc) * k;
            boolean recto = !inclina && Math.abs(tr.ra) < 1e-3 && Math.abs(tr.rg) < 1e-3 && Math.abs(tr.rc) < 1e-3;
            if (recto) {
                tr.ra = 0;
                tr.rg = 0;
                tr.rc = 0;
            }
            Inclina.matriz(tr.m, tr.ra, tr.rg, tr.rc);
            if (recto && !tr.girado) {
                continue;
            }
            TransformComponent tc = tr.seg == null || !tr.seg.portador.isValid() ? null
                    : st.getComponent(tr.seg.portador, TransformComponent.getComponentType());
            if (tc != null) {
                tc.setRotation(new Rotation3f((float) tr.ra, (float) tr.rg, (float) tr.rc));
            }
            tr.girado = !recto;
        }
    }

    private static double[] caminoDe(Trozo tr, Vector3d piv) {
        double d = Math.max(0, Fases.actual().x1 + Diseno.PIVOTE_X - tr.gx1);
        return camino(reloj - d / V_TOPE, piv.x - d, piv);
    }

    private static double[] camino(double tCap, double xObj, Vector3d piv) {
        if (hN == 0) {
            return new double[]{piv.y, piv.z, 0};
        }
        for (int n = 0; n < hN; n++) {
            int a = (hI - n + H) % H;
            boolean porX = HX[a] <= xObj, porT = HT[a] <= tCap;
            if (porX || porT) {
                if (n == 0) {
                    return new double[]{HY[a], HZ[a], HR[a]};
                }
                int b = (a + 1) % H;
                double fx = porX ? (xObj - HX[a]) / Math.max(1e-6, HX[b] - HX[a]) : 0;
                double ft = porT ? (tCap - HT[a]) / Math.max(1e-6, HT[b] - HT[a]) : 0;
                double f = Math.max(0, Math.min(1, Math.max(fx, ft)));
                return new double[]{HY[a] + (HY[b] - HY[a]) * f, HZ[a] + (HZ[b] - HZ[a]) * f, HR[a] + (HR[b] - HR[a]) * f};
            }
        }
        int o = (hI - hN + 1 + H) % H;
        return new double[]{HY[o], HZ[o], HR[o]};
    }

    private static void vida(Juego j, Store<EntityStore> st, float dt) {
        Vector3d piv = j.ultimaPos;
        if (piv == null || TROZOS.isEmpty()) {
            return;
        }
        estela -= dt;
        chispas -= dt;
        if (estela <= 0) {
            estela = 0.16;
            Trozo cola = TROZOS.get(TROZOS.size() - 1);
            ThreadLocalRandom r = ThreadLocalRandom.current();
            Efectos.fx(j.mundo, Efectos.P_VAPOR, new Vector3d(piv.x + cola.gx0 - Diseno.PIVOTE_X - 1.5, piv.y + cola.dy + 1 + r.nextDouble() * 2,
                    piv.z + cola.dz + (r.nextDouble() - 0.5) * 4));
        }
        if (chispas <= 0) {
            for (int i = 0; i < TROZOS.size(); i++) {
                Trozo tr = TROZOS.get(i);
                double delante = i == 0 ? 0 : TROZOS.get(i - 1).vdz;
                if (Math.abs(tr.vdz - delante) > 2.5) {
                    chispas = 0.15;
                    Efectos.fx(j.mundo, Efectos.P_CHISPAS, new Vector3d(piv.x + tr.gx1 + 1 - Diseno.PIVOTE_X, piv.y + tr.dy - 0.5,
                            piv.z + tr.dz + (tr.vdz > 0 ? -4.5 : 4.5)), 0.7f);
                }
            }
        }
    }

    static String resumen() {
        try {
            return resumen0();
        } catch (RuntimeException cambiando) {
            return fase.name().toLowerCase() + " (changing)";
        }
    }

    private static String resumen0() {
        StringBuilder sb = new StringBuilder();
        sb.append(activo ? "on" : "off").append(", ").append(fase.name().toLowerCase());
        if (fase != Fase.NADA) {
            sb.append(", ").append(TROZOS.size()).append(" pieces from x ").append(corte - (int) Diseno.PIVOTE_X);
            for (Trozo tr : TROZOS) {
                sb.append(String.format(" [%d..%d dy %.1f dz %.1f]", tr.gx0 - (int) Diseno.PIVOTE_X, tr.gx1 - (int) Diseno.PIVOTE_X, tr.dy, tr.dz));
            }
            sb.append(", ").append(COFRES.size()).append(" chests");
        }
        sb.append("; formed ").append(formadas).append(", undone ").append(deshechas).append(", aborted ").append(abortadas)
                .append(", chests moved ").append(cofresMovidos);
        if (!ultimoFallo.isEmpty()) {
            sb.append("; last error: ").append(ultimoFallo);
        }
        return sb.toString();
    }
}

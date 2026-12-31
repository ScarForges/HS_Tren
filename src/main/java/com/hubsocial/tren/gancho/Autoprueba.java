package com.hubsocial.tren.gancho;

import com.hypixel.hytale.component.AddReason;
import com.hypixel.hytale.component.Holder;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.RemoveReason;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.math.util.ChunkUtil;
import com.hypixel.hytale.math.vector.Rotation3f;
import com.hypixel.hytale.server.core.asset.type.model.config.Model;
import com.hypixel.hytale.server.core.asset.type.model.config.ModelAsset;
import com.hypixel.hytale.server.core.entity.UUIDComponent;
import com.hypixel.hytale.server.core.modules.entity.component.ModelComponent;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.modules.entity.tracker.NetworkId;
import com.hypixel.hytale.server.core.modules.physics.component.Velocity;
import com.hypixel.hytale.server.core.modules.projectile.ProjectileModule;
import com.hypixel.hytale.server.core.modules.projectile.config.ProjectileConfig;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import com.hypixel.hytale.server.core.universe.world.storage.ChunkStore;
import com.hypixel.hytale.server.core.universe.world.chunk.WorldChunk;
import com.hypixel.hytale.server.core.universe.world.chunk.section.ChunkSection;
import com.hypixel.hytale.server.core.universe.world.storage.GetChunkFlags;
import com.hypixel.hytale.server.core.modules.entity.component.HeadRotation;
import com.hypixel.hytale.server.core.modules.entity.component.Intangible;
import com.hypixel.hytale.component.NonSerialized;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import org.joml.Vector3d;

final class Autoprueba {
    private static final ScheduledExecutorService RELOJ = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "HS_TrenGancho-autoprueba");
        t.setDaemon(true);
        return t;
    });

    private static final List<Ref<ChunkStore>> CHUNKS = new java.util.concurrent.CopyOnWriteArrayList<>();
    private static final List<WorldChunk> FIJADOS = new java.util.concurrent.CopyOnWriteArrayList<>();

    private Autoprueba() {
    }

    static void lanzar(World w, int x0, int z0, Consumer<String> out) {
        List<CompletableFuture<?>> cargas = new ArrayList<>();
        for (int x = x0 - 16; x <= x0 + 32; x += 16) {
            for (int z = z0 - 16; z <= z0 + 16; z += 16) {
                int cx = x >> 5, cz = z >> 5;
                for (int cy = 0; cy < 10; cy++) {
                    int fy = cy;
                    cargas.add(w.getChunkStore().getChunkReferenceAsync(ChunkUtil.indexChunkFromBlock(x, z), GetChunkFlags.SET_TICKING)
                            .thenComposeAsync(c -> {
                                if (fy == 0 && c != null) {
                                    CHUNKS.add(c);
                                }
                                return w.getChunkStore().getChunkSectionReferenceAsync(cx, fy, cz, GetChunkFlags.SET_TICKING);
                            }, w));
                }
            }
        }
        CompletableFuture.allOf(cargas.toArray(new CompletableFuture[0]))
                .orTimeout(30, TimeUnit.SECONDS)
                .whenComplete((ok, err) -> w.execute(() -> {
                    try {
                        for (Ref<ChunkStore> c : CHUNKS) {
                            WorldChunk wc = c.isValid() ? w.getChunkStore().getStore().getComponent(c, WorldChunk.getComponentType()) : null;
                            if (wc != null) {
                                wc.addKeepLoaded();
                                FIJADOS.add(wc);
                            }
                        }
                        avivarZona(w, x0, z0);
                        empezar(w, x0, z0, out);
                    } catch (Throwable t) {
                        out.accept("AUTOPRUEBA gancho FALLA: excepcion " + t);
                        Bloques.aviso("[HS_TrenGancho] autoprueba", t);
                    }
                }));
    }

    private static void empezar(World w, int x0, int z0, Consumer<String> out) {
        Store<EntityStore> store = w.getEntityStore().getStore();
        int xm = x0 + 12;
        StringBuilder diag = new StringBuilder();
        for (int y : new int[]{1, 32, 64, 100, 128, 200}) {
            var sec = w.getChunkStore().getChunkSectionReferenceAtBlock(xm, y, z0);
            diag.append(y).append('=').append(sec == null ? "null" : sec.isValid() ? Bloques.get(w, xm, y, z0) : "inv").append(' ');
        }
        out.accept("[HS_TrenGancho] autoprueba: columna " + xm + "," + z0 + " -> " + diag);
        int losa = losa(w, xm, z0);
        out.accept("[HS_TrenGancho] autoprueba: losa a Y " + LOSA_Y + " con " + losa + " bloques");
        Montones.Monton m = Montones.crear(w, Montones.Tipo.ROCAS, xm, z0, LOSA_Y + 3, LOSA_Y - 1, false);
        if (m == null || m == Montones.SIN_CARGAR) {
            out.accept("AUTOPRUEBA gancho FALLA: no se pudo poner el monton (" + (m == null ? "sin suelo" : "sin cargar") + ")");
            return;
        }
        int u0 = m.tirones, b0 = m.bloquesEnMundo();
        out.accept("[HS_TrenGancho] autoprueba: monton de rocas en " + xm + "," + (int) m.centro.y + "," + z0 + " con " + b0
                + " bloques y " + u0 + " tirones");
        if (u0 < Ajustes.TIRONES_MIN || u0 > Ajustes.TIRONES_MAX) {
            out.accept("AUTOPRUEBA gancho FALLA: el monton tiene " + u0 + " tirones (se esperaban " + Ajustes.TIRONES_MIN + "-"
                    + Ajustes.TIRONES_MAX + ")");
            m.borrar();
            return;
        }
        if (b0 != m.bloques.size() || b0 < 10) {
            out.accept("AUTOPRUEBA gancho FALLA: el monton no quedo puesto en el mundo (" + b0 + " de " + m.bloques.size() + ")");
            m.borrar();
            return;
        }
        int g0 = Bloques.suelo(w, x0, z0, LOSA_Y + 3, LOSA_Y - 1);
        int g = Math.max(g0 == Integer.MIN_VALUE ? Integer.MIN_VALUE : g0, (int) Math.floor(m.centro.y) - 2);
        int libres = despejar(w, m, x0, xm, z0, g);
        out.accept("[HS_TrenGancho] autoprueba: pasillo despejado (" + libres + " bloques quitados)");
        intentarManiqui(w, store, x0, z0, g, m, u0, b0, 1, out);
    }

    static final int LOSA_Y = 230;

    static int losa(World w, int xm, int z0) {
        int piedra = Bloques.id("Rock_Stone"), n = 0;
        for (int x = xm - 4; x <= xm + 4; x++) {
            for (int z = z0 - 4; z <= z0 + 4; z++) {
                if (Bloques.set(w, x, LOSA_Y, z, piedra)) {
                    n++;
                }
                for (int y = LOSA_Y + 1; y <= LOSA_Y + 8; y++) {
                    if (Bloques.get(w, x, y, z) != 0) {
                        Bloques.set(w, x, y, z, 0);
                    }
                }
            }
        }
        return n;
    }

    static int despejar(World w, Montones.Monton m, int x0, int xm, int z0, int g) {
        int aire = 0, n = 0, y1 = (int) Math.floor(m.centro.y) + 4;
        java.util.Set<Long> suyos = new java.util.HashSet<>();
        for (var b : m.bloques) {
            suyos.add((((long) b[0]) << 40) ^ (((long) b[1]) << 20) ^ (b[2] & 0xFFFFF));
        }
        for (int x = x0 - 1; x < xm; x++) {
            for (int z = z0 - 2; z <= z0 + 2; z++) {
                for (int y = g + 1; y <= y1; y++) {
                    if (suyos.contains((((long) x) << 40) ^ (((long) y) << 20) ^ (z & 0xFFFFF))) {
                        continue;
                    }
                    if (Bloques.get(w, x, y, z) != aire && Bloques.set(w, x, y, z, aire)) {
                        n++;
                    }
                }
            }
        }
        return n;
    }

    private static void intentarManiqui(World w, Store<EntityStore> store, int x0, int z0, int g, Montones.Monton m, int u0, int b0,
                                        int intento, Consumer<String> out) {
        UUID id = UUID.randomUUID();
        ModelAsset ma = ModelAsset.getAssetMap().getAsset("Rubble_Stone");
        Model mod = Model.createScaledModel(ma, 1.0f);
        Vector3d pie = new Vector3d(x0 + 0.5, g + 1.0, z0 + 0.5);
        Rotation3f rot = new Rotation3f(0f, 0f, 0f);
        Holder<EntityStore> h = store.getRegistry().newHolder();
        h.addComponent(NetworkId.getComponentType(), new NetworkId(store.getExternalData().takeNextNetworkId()));
        h.addComponent(TransformComponent.getComponentType(), new TransformComponent(pie, rot));
        h.addComponent(ModelComponent.getComponentType(), new ModelComponent(mod));
        h.addComponent(HeadRotation.getComponentType(), new HeadRotation(rot));
        h.addComponent(UUIDComponent.getComponentType(), new UUIDComponent(id));
        h.ensureComponent(Intangible.getComponentType());
        h.addComponent(Velocity.getComponentType(), new Velocity());
        h.addComponent(EntityStore.REGISTRY.getNonSerializedComponentType(), NonSerialized.get());
        Ref<EntityStore> maniqui = store.addEntity(h, AddReason.SPAWN);
        if ((maniqui == null || !maniqui.isValid()) && intento < 40) {
            RELOJ.schedule(() -> w.execute(() -> intentarManiqui(w, store, x0, z0, g, m, u0, b0, intento + 1, out)), 1, TimeUnit.SECONDS);
            return;
        }
        if (maniqui == null || !maniqui.isValid()) {
            out.accept("AUTOPRUEBA gancho FALLA: el motor no acepto el maniqui (" + intento + " intentos)");
            m.borrar();
            soltar();
            return;
        }
        Gancho.ENTREGADO_SIN_JUGADOR.remove(id);
        out.accept("[HS_TrenGancho] autoprueba: maniqui puesto al intento " + intento);

        Vector3d boca = new Vector3d(pie).add(0, 1.0, 0);
        Vector3d dir = new Vector3d(m.centro).sub(boca);
        dir.y += dir.length() * 0.02;
        dir.normalize();
        ProjectileConfig cfg = ProjectileConfig.getAssetMap().getAsset(Gancho.CFG_IDA);
        if (cfg == null) {
            out.accept("AUTOPRUEBA gancho FALLA: no existe el ProjectileConfig " + Gancho.CFG_IDA);
            fin(store, maniqui, m);
            return;
        }
        int e0 = Gancho.enganches;
        @SuppressWarnings("unchecked")
        Ref<EntityStore>[] p = new Ref[1];
        Gancho.conBuffer(store, cb -> p[0] = ProjectileModule.get().spawnProjectile(maniqui, cb, cfg, boca, dir));
        out.accept("[HS_TrenGancho] autoprueba: gancho disparado desde " + fmt(boca) + " (proyectil " + (p[0] != null) + ")");
        long t0 = System.nanoTime();
        RELOJ.schedule(() -> w.execute(() -> mirar(w, store, maniqui, id, m, u0, b0, e0, t0, out)), 250, TimeUnit.MILLISECONDS);
    }

    private static void mirar(World w, Store<EntityStore> store, Ref<EntityStore> maniqui, UUID id, Montones.Monton m,
                              int u0, int b0, int e0, long t0, Consumer<String> out) {
        double seg = (System.nanoTime() - t0) / 1e9;
        int dado = Gancho.ENTREGADO_SIN_JUGADOR.getOrDefault(id, 0);
        if (dado <= 0 && seg < 10) {
            RELOJ.schedule(() -> w.execute(() -> mirar(w, store, maniqui, id, m, u0, b0, e0, t0, out)), 250, TimeUnit.MILLISECONDS);
            return;
        }
        List<String> mal = new ArrayList<>();
        pruebaVariante(store, mal, out);
        pruebaMesaTren(store, mal, out);
        pruebaReinicio(mal, out);
        pruebaMontonesB(mal, out);
        pruebaProyectilB(store, maniqui, mal, out);
        int esperado = Ajustes.itemsDe(id);
        if (Gancho.enganches <= e0) {
            mal.add("el gancho no mordio el monton");
        }
        int b1 = m.bloquesEnMundo();
        if (m.tirones != u0 - 1 || b1 >= b0) {
            mal.add("el monton no encogio con el tiron (tirones " + u0 + " -> " + m.tirones + ", bloques " + b0 + " -> " + b1 + ")");
        }
        if (dado < 2 * esperado || dado > 3 * esperado) {
            mal.add("al dueno llegaron " + dado + " items (se esperaban " + 2 * esperado + "-" + 3 * esperado + ")");
        }
        if (Gancho.cargas <= 0) {
            mal.add("la vuelta no llevo la carga visible");
        }
        out.accept("[HS_TrenGancho] autoprueba: ida+vuelta en " + String.format("%.2f", seg) + " s; tirones " + u0 + " -> "
                + m.tirones + ", bloques " + b0 + " -> " + b1 + "; entregado " + dado + " " + m.tipo.item);
        List<int[]> copia = new ArrayList<>(m.bloques);
        int antes = b1;
        StringBuilder serie = new StringBuilder().append(b0).append(" -> ").append(b1);
        for (int k = 0; k < u0 - 1 && m.vivo(); k++) {
            m.quitar(1);
            int ahora = m.vivo() ? m.bloquesEnMundo() : 0;
            serie.append(" -> ").append(ahora);
            if (ahora >= antes) {
                mal.add("un tiron no quito bloques (" + antes + " -> " + ahora + ")");
            }
            antes = ahora;
        }
        int restos = 0;
        for (int[] b : copia) {
            if (Bloques.get(w, b[0], b[1], b[2]) == b[3]) {
                restos++;
            }
        }
        if (m.vivo() || restos > 0 || Montones.de(w).contains(m)) {
            mal.add("tras " + u0 + " tirones quedaron " + restos + " bloques / vivo=" + m.vivo());
        }
        out.accept("[HS_TrenGancho] autoprueba: bloques por tiron " + serie + "; restos " + restos);
        pruebaMesa(w, store, m, mal, out);
        Vector3d sitioTren = new Vector3d(m.centro.x - 4, m.centro.y + 6, m.centro.z);
        pruebaCajas(w, store, maniqui, id, mal, out, () -> pruebaTren(w, store, sitioTren, mal, out, () -> {
            fin(store, maniqui, m);
            out.accept(mal.isEmpty() ? "AUTOPRUEBA gancho OK" : "AUTOPRUEBA gancho FALLA: " + String.join("; ", mal));
        }));
    }

    static void pruebaCajas(World w, Store<EntityStore> store, Ref<EntityStore> maniqui, UUID id, List<String> mal,
                            Consumer<String> out, Runnable despues) {
        TransformComponent tc = maniqui == null || !maniqui.isValid() ? null : store.getComponent(maniqui, TransformComponent.getComponentType());
        if (tc == null) {
            mal.add("cajas: no hay maniqui");
            despues.run();
            return;
        }
        Vector3d pie = new Vector3d(tc.getPosition());
        int c0 = Cajas.creadas, r0 = Cajas.recogidas;
        List<Cajas.Caja> antes = new ArrayList<>(Cajas.de(w));
        int n = Cajas.lanzar(w, pie.x - 10, (int) Math.floor(pie.z), (int) Math.floor(pie.y) - 14, false);
        List<Cajas.Caja> mias = new ArrayList<>(Cajas.de(w));
        mias.removeAll(antes);
        if (n < 3 || n > 5 || Cajas.creadas - c0 != n || mias.size() != n) {
            mal.add("cajas: el evento creo " + n + " (" + mias.size() + " en la lista; se esperaban 3-5)");
        }
        double[][] rango = new double[mias.size()][5];
        for (int i = 0; i < mias.size(); i++) {
            rango[i] = new double[]{9, -9, 9, -9, mias.get(i).pos.y};
        }
        int[] k = {0};
        Runnable[] paso = new Runnable[1];
        paso[0] = () -> {
            for (int i = 0; i < mias.size(); i++) {
                Cajas.Caja c = mias.get(i);
                double dx = c.pos.x - c.ancla.x, dz = c.pos.z - c.ancla.z;
                rango[i][0] = Math.min(rango[i][0], dx);
                rango[i][1] = Math.max(rango[i][1], dx);
                rango[i][2] = Math.min(rango[i][2], dz);
                rango[i][3] = Math.max(rango[i][3], dz);
            }
            if (++k[0] < 12) {
                RELOJ.schedule(() -> w.execute(paso[0]), 250, TimeUnit.MILLISECONDS);
                return;
            }
            int sinBalanceo = 0, sinBajar = 0;
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < mias.size(); i++) {
                double ox = rango[i][1] - rango[i][0], oz = rango[i][3] - rango[i][2], baja = rango[i][4] - mias.get(i).pos.y;
                sb.append(String.format(java.util.Locale.ROOT, " [x %.2f z %.2f baja %.2f]", ox, oz, baja));
                if (ox < 0.3 && oz < 0.3) {
                    sinBalanceo++;
                }
                if (baja < 2.5) {
                    sinBajar++;
                }
            }
            out.accept("[HS_TrenGancho] autoprueba: " + mias.size() + " cajas, oscilacion y bajada en 3 s:" + sb);
            if (sinBalanceo > 0) {
                mal.add("cajas: " + sinBalanceo + " sin balanceo");
            }
            if (sinBajar > 0) {
                mal.add("cajas: " + sinBajar + " no bajan");
            }
            if (Cajas.escala() < 1.45f) {
                mal.add("cajas: escala " + Cajas.escala() + " (se esperaba 1,5)");
            }
            Cajas.Caja blanco = null;
            for (Cajas.Caja c : mias) {
                if (c.cofre != null && (blanco == null || c.pos.distance(pie) < blanco.pos.distance(pie))) {
                    blanco = c;
                }
            }
            if (blanco == null) {
                mal.add("cajas: ninguna a tiro");
                limpiarCajas(w, mias);
                despues.run();
                return;
            }
            Vector3d boca = new Vector3d(pie).add(0, 1.0, 0);
            Vector3d dir = new Vector3d(blanco.pos).add(0, 0.5 - Cajas.VEL_CAIDA * 0.3, 0).sub(boca);
            dir.y += dir.length() * 0.02;
            dir.normalize();
            int dado0 = Gancho.ENTREGADO_SIN_JUGADOR.getOrDefault(id, 0);
            Cajas.Caja b = blanco;
            ProjectileConfig cfg = ProjectileConfig.getAssetMap().getAsset(Gancho.CFG_IDA);
            Gancho.conBuffer(store, cb -> ProjectileModule.get().spawnProjectile(maniqui, cb, cfg, boca, dir));
            out.accept("[HS_TrenGancho] autoprueba: gancho a la caja en " + fmt(b.pos) + " (" + String.format("%.1f", b.pos.distance(boca))
                    + " bl, botin " + b.n + " " + b.item + ")");
            long t0 = System.nanoTime();
            Runnable[] mira = new Runnable[1];
            mira[0] = () -> {
                int dado = Gancho.ENTREGADO_SIN_JUGADOR.getOrDefault(id, 0) - dado0;
                if (dado <= 0 && (System.nanoTime() - t0) / 1e9 < 6) {
                    RELOJ.schedule(() -> w.execute(mira[0]), 250, TimeUnit.MILLISECONDS);
                    return;
                }
                if (!b.recogida || Cajas.recogidas <= r0) {
                    mal.add("cajas: el gancho no recogio la caja");
                }
                if (dado != b.n) {
                    mal.add("cajas: llegaron " + dado + " de botin (se esperaba " + b.n + " " + b.item + ")");
                }
                if (b.cofre != null || b.tela != null) {
                    mal.add("cajas: la caja recogida sigue en el mundo");
                }
                out.accept("[HS_TrenGancho] autoprueba: caja recogida=" + b.recogida + ", botin entregado " + dado);
                limpiarCajas(w, mias);
                despues.run();
            };
            RELOJ.schedule(() -> w.execute(mira[0]), 250, TimeUnit.MILLISECONDS);
        };
        RELOJ.schedule(() -> w.execute(paso[0]), 250, TimeUnit.MILLISECONDS);
    }

    private static void limpiarCajas(World w, List<Cajas.Caja> l) {
        for (Cajas.Caja c : l) {
            Cajas.quitar(w, c);
        }
    }

    private static void pruebaTren(World w, Store<EntityStore> store, Vector3d donde, List<String> mal, Consumer<String> out,
                                   Runnable despues) {
        Object tren;
        try {
            Class<?> cVia = Class.forName("com.hubsocial.tren.Via", false, AccesoTren.cargadorTren());
            java.lang.reflect.Field fh = cVia.getDeclaredField("HAY_NODOS");
            fh.setAccessible(true);
            boolean nodos = fh.getBoolean(null);
            out.accept("[HS_TrenGancho] autoprueba tren: cajas de pesca junto a la via = " + nodos);
            if (nodos) {
                mal.add("HS_Tren pone cajas de pesca (botin pasivo)");
            }
        } catch (Throwable t) {
            mal.add("HS_Tren sin Via.HAY_NODOS (se esperaba 0.5.3+): " + t);
        }
        try {
            MejoraHud.Vista v = MejoraHud.vista(UUID.randomUUID(), store, null);
            out.accept("[HS_TrenGancho] autoprueba HUD: " + T.es(v.titulo()) + " | " + T.es(String.join(", ", v.nombres())) + " | "
                    + String.join(", ", v.cuentas()));
            if (!T.es(v.titulo()).contains("nivel 1") || !v.cuentas()[0].equals("0 / 4") || !T.es(v.nombres()[0]).equals("Palos")) {
                mal.add("HUD de mejora mal: " + T.es(v.clave()));
            }
        } catch (Throwable t) {
            mal.add("HUD de mejora: excepcion " + t);
        }
        pruebaCaldera(w, store, donde, mal, out);
        try {
            if (!TrenMesa.cambiada) {
                mal.add("la mesa del tren no se cambio (" + TrenMesa.fallo + ")");
                pruebaMapa(w, store, null, mal, out, despues);
                return;
            }
            TrenMesa.parchearDiseno();
            tren = TrenMesa.crearTren(w, donde);
        } catch (Throwable t) {
            mal.add("no se pudo crear el tren de prueba " + t);
            despues.run();
            return;
        }
        int esperado = Bloques.id(Mesa.BLOQUE);
        mirarTren(w, store, tren, esperado, 0, mal, out, despues);
    }

    private static void mirarTren(World w, Store<EntityStore> store, Object tren, int esperado, int intento, List<String> mal,
                                  Consumer<String> out, Runnable despues) {
        try {
            TrenMesa.pedirYColocar(tren);
        } catch (Throwable t) {
            mal.add("el tren fallo al poner sus mesas " + t);
            TrenMesa.quitarTren(tren);
            despues.run();
            return;
        }
        int hay = TrenMesa.bloqueEnTren(tren);
        int cal = -1;
        try {
            cal = TrenMesa.calderaEnTren(tren);
        } catch (Throwable t) {
            mal.add("caldera del tren: excepcion " + t);
        }
        int calEsperada = Bloques.id(Caldera.BLOQUE);
        if (cal != calEsperada && intento < 60) {
            RELOJ.schedule(() -> w.execute(() -> mirarTren(w, store, tren, esperado, intento + 1, mal, out, despues)), 500,
                    TimeUnit.MILLISECONDS);
            return;
        }
        out.accept("[HS_TrenGancho] autoprueba tren: celda " + TrenMesa.mx + "," + TrenMesa.my + "," + TrenMesa.mz + " del grid = "
                + hay + " (mesa del gancho = " + esperado + ") tras " + intento + " intentos");
        out.accept("[HS_TrenGancho] autoprueba caldera: boca " + TrenMesa.cx + "," + TrenMesa.my + "," + TrenMesa.cz
                + " de la cabina = " + cal + " (caldera = " + calEsperada + ")");
        if (cal != calEsperada || calEsperada == 0) {
            mal.add("la caldera no esta en la cabina de la locomotora (boca = " + cal + ")");
        }
        int bronce = Bloques.id("Metal_Bronze_Ornate");
        StringBuilder pared = new StringBuilder();
        for (int y = 0; y < TrenMesa.CALDERA.length; y++) {
            for (int k = 0; k < 3; k++) {
                int id = TrenMesa.celda(tren, TrenMesa.cx, TrenMesa.my + y, TrenMesa.cz - 1 + k);
                int quiero = Bloques.id(TrenMesa.CALDERA[y][k]);
                pared.append(id).append(k == 2 ? " / " : ",");
                if (id == bronce || id == 0 || (quiero > 0 && id != quiero)) {
                    mal.add("caldera: celda y+" + y + " z" + (k - 1) + " = " + id + " (quiero " + quiero + ", bronce " + bronce + ")");
                }
            }
        }
        int pasillo = TrenMesa.celda(tren, TrenMesa.pasX, TrenMesa.my, TrenMesa.pasZ);
        out.accept("[HS_TrenGancho] autoprueba caldera: pared " + pared + "pasillo " + TrenMesa.pasX + "," + TrenMesa.my + ","
                + TrenMesa.pasZ + " = " + pasillo);
        if (pasillo != 0) {
            mal.add("el pasillo de z=" + TrenMesa.pasZ + " no esta libre (" + pasillo + ")");
        }
        Vector3d baseSal = null;
        if (hay == esperado || TrenMesa.mesaTrenEnTren(tren) != Bloques.id(MesaTren.BLOQUE)) {
            mal.add("la mesa vieja del gancho sigue en el tren o falta la mesa unica (celda = " + hay + ")");
        } else {
            Vector3d[] esq = {new Vector3d(10, 120, 10)};
            UUID yo = UUID.randomUUID();
            Mesa.Inventario inv = new Mesa.Inventario() {
                @Override
                public boolean tiene(List<Mejoras.Material> c) {
                    return false;
                }

                @Override
                public boolean gastar(List<Mejoras.Material> c) {
                    return false;
                }
            };
            Vector3d base = TrenMesa.esquina(w) != null ? TrenMesa.esquina(w) : new Vector3d(0, 0, 0);
            esq[0] = base;
            Mesa.Sesion s = tren == null ? null : Mesa.abrir(yo, null, null, w, inv,
                    new org.joml.Vector3i((int) Math.floor(base.x), (int) Math.floor(base.y), (int) Math.floor(base.z)), () -> esq[0]);
            try {
                String vis = s == null ? "sin sesion" : ganchoVisible(store, s);
                out.accept("[HS_TrenGancho] autoprueba tren: gancho de la mesa " + vis);
                if (!vis.startsWith("visible")) {
                    mal.add("gancho de la mesa del tren: " + vis);
                }
                Vector3d g0 = s == null ? null : Modelos.posicion(store, s.gancho);
                esq[0] = new Vector3d(base).add(1, 0, 0);
                if (s != null) {
                    Mesa.arrastrarConTren(s, store);
                }
                Vector3d g1 = s == null ? null : Modelos.posicion(store, s.gancho);
                double dx = g0 == null || g1 == null ? 0 : g1.x - g0.x;
                out.accept("[HS_TrenGancho] autoprueba tren: el gancho de la mesa se movio " + String.format("%.2f", dx) + " con el tren");
                if (Math.abs(dx - 1) > 0.01) {
                    mal.add("la mesa del tren no sigue al tren (" + dx + ")");
                }
                if (s != null) {
                    medirCamara(store, tren, s, esq, mal, out);
                }
                org.joml.Vector3i suelta = new org.joml.Vector3i((int) Math.floor(base.x), (int) Math.floor(base.y), (int) Math.floor(base.z) + 12);
                permanencia(w, store, "mesa suelta", suelta, null, 0, mal, out);
                permanencia(w, store, "tren parado", null, base, 0, mal, out);
                permanencia(w, store, "tren en marcha", null, base, 2.0, mal, out);
                permanencia(w, store, "andar en marcha (debe salir)", null, base, 2.0, mal, out);
                baseSal = base;
            } finally {
                if (s != null) {
                    Mesa.terminar(s);
                }
                Mejoras.olvidar(yo);
            }
        }
        if (baseSal == null) {
            TrenMesa.quitarTren(tren);
            despues.run();
            return;
        }
        String[][] casos = {{"parado", "F"}, {"parado", "derecho"}, {"parado", "andar"},
                {"marcha", "F"}, {"marcha", "derecho"}, {"marcha", "andar"},
                {"parado", "sinmat"}, {"marcha", "sinmat"},
                {"parado", "salto"}};
        Vector3d bs = baseSal;
        pruebaMapa(w, store, tren, mal, out, () -> salida(w, store, bs, casos, 0, mal, out, () -> {
            TrenMesa.quitarTren(tren);
            despues.run();
        }));
    }

    private static void pruebaMapa(World w, Store<EntityStore> store, Object tren, List<String> mal, Consumer<String> out,
                                   Runnable despues) {
        int idMapa = Bloques.id(Mapa.BLOQUE);
        int hay = -2;
        for (int k = 0; k < 40 && hay != idMapa; k++) {
            hay = tren == null ? -1 : TrenMesa.mapaEnTren(tren);
            if (hay != idMapa) {
                try {
                    Thread.sleep(50);
                } catch (InterruptedException ignorado) {
                    break;
                }
            }
        }
        String modelo = "?";
        try {
            com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType bt =
                    com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType.getAssetMap().getAsset(Mapa.BLOQUE);
            modelo = bt == null ? "sin BlockType" : String.valueOf(bt.getCustomModel());
        } catch (Throwable t) {
            modelo = "excepcion " + t;
        }
        out.accept("[HS_TrenGancho] autoprueba mapa: celda " + Mapa.CELDA_X + "," + TrenMesa.my + "," + Mapa.CELDA_Z + " = " + hay
                + " (mesa de mapa = " + idMapa + "); modelo " + modelo);
        if (idMapa <= 0 || hay != idMapa) {
            mal.add("la mesa de mapa no esta en el tren (celda = " + hay + ")");
        }
        try {
            com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType bc =
                    com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType.getAssetMap().getAsset(Caldera.BLOQUE);
            String mc = bc == null ? "sin BlockType" : String.valueOf(bc.getCustomModel());
            out.accept("[HS_TrenGancho] autoprueba caldera: modelo " + mc);
            if (!mc.contains("HS_Gancho_Caldera")) {
                mal.add("la caldera usa el modelo vanilla descentrado (" + mc + ")");
            }
        } catch (Throwable t) {
            mal.add("caldera: excepcion " + t);
        }
        if (!modelo.contains(Mapa.MODELO_MESA)) {
            mal.add("la mesa de mapa no lleva su modelo (" + modelo + ")");
        }
        if (!Mapa.preparar()) {
            mal.add("mapa: no se leen los tramos de HS_Tren (" + Mapa.fallo + ")");
            despues.run();
            return;
        }
        out.accept("[HS_TrenGancho] autoprueba mapa: tramos " + String.join(", ", Mapa.nombres()));
        if (Mapa.cuantos() != 7 && Mapa.cuantos() != 10) {
            mal.add("mapa: " + Mapa.cuantos() + " tramos en la ruta (se esperaban 7)");
        }
        Vector3d base = Mapa.base(w);
        try {
            for (int i = 0; i < Mapa.cuantos(); i++) {
                String info = Mapa.info(i);
                String sinZona = info.replaceFirst("^Zona [123] · ", "");
                if (!sinZona.startsWith((i + 1) + ". ") || !Mapa.cabe(info) || !Mapa.faltan(i).isEmpty() && !info.contains(Mapa.faltan(i).get(0).nombre())) {
                    mal.add("mapa: cartel " + (i + 1) + " incompleto o no cabe: " + info);
                }
                if (Mapa.MAQUETA && com.hypixel.hytale.server.core.asset.type.model.config.ModelAsset.getAssetMap().getAsset(Mapa.modelo(i)) == null) {
                    mal.add("mapa: falta " + Mapa.modelo(i));
                }
                for (Mapa.Pedido p : Mapa.faltan(i)) {
                    if (com.hypixel.hytale.server.core.asset.type.model.config.ModelAsset.getAssetMap().getAsset("HS_Gancho_Pide_" + p.item()) == null) {
                        mal.add("mapa: falta la pieza de " + p.item());
                    }
                }
            }
            if (base != null) {
                Mapa.Escena e = Mapa.paso(w, store, base, 0.05);
                Mapa.arrastrar(store, w, 0.05);
                int vivas = 0;
                for (Mapa.Bioma b : e.biomas) {
                    vivas += b != null && b.ref != null && b.ref.isValid() ? 1 : 0;
                }
                int antes = e.elegido;
                Mapa.siguiente(w);
                out.accept("[HS_TrenGancho] autoprueba mapa: " + vivas + " biomas sobre la mesa; F: " + antes + " -> " + e.elegido);
                int esperadas = Mapa.MAQUETA ? Mapa.cuantos() : 0;
                if (vivas != esperadas || antes != Mapa.actual() || e.elegido != (antes + 1) % Mapa.cuantos()) {
                    mal.add("mapa: biomas " + vivas + ", elegido " + antes + " -> " + e.elegido);
                }
                Mapa.quitar(w);
            }
        } catch (Throwable t) {
            mal.add("mapa: excepcion " + t);
        }
        despues.run();
    }

    private static void pruebaCaldera(World w, Store<EntityStore> store, Vector3d donde, List<String> mal, Consumer<String> out) {
        Runnable perderViejo = Combustible.perder;
        int[] perdida = {0};
        try {
            Combustible.perder = () -> perdida[0]++;
            boolean[] anda = {true};
            int[] paradas = {0};
            int[] reanudas = {0};
            Combustible.Motor m = new Combustible.Motor() {
                public boolean anda() {
                    return anda[0];
                }

                public void parar() {
                    paradas[0]++;
                    anda[0] = false;
                }

                public void reanudar() {
                    reanudas[0]++;
                    anda[0] = true;
                }

                public void avisar(String a, String b) {
                }
            };
            Combustible.reiniciar();
            for (int i = 0; i < 90; i++) {
                Combustible.paso(1, m);
            }
            double mitad = Combustible.nivel;
            anda[0] = false;
            for (int i = 0; i < 30; i++) {
                Combustible.paso(1, m);
            }
            double parado = Combustible.nivel;
            anda[0] = true;
            for (int i = 0; i < 90; i++) {
                Combustible.paso(1, m);
            }
            out.accept("[HS_TrenGancho] autoprueba combustible: 90 s = " + Math.round(mitad) + " %, 30 s parado = "
                    + Math.round(parado) + " %, 180 s = " + Math.round(Combustible.nivel) + " %, paradas " + paradas[0]);
            if (Combustible.GASTA && (Math.abs(mitad - 50) > 1 || Math.abs(parado - mitad) > 0.01 || Combustible.nivel > 0.01 || paradas[0] != 1)) {
                mal.add("gasto de combustible mal (" + mitad + "/" + parado + "/" + Combustible.nivel + ", paradas " + paradas[0] + ")");
            }
            for (int i = 0; i < 10; i++) {
                Combustible.paso(1, m);
            }
            boolean echo = Combustible.echarPalo();
            Combustible.paso(1, m);
            out.accept("[HS_TrenGancho] autoprueba combustible: repuesto a los 10 s -> " + Math.round(Combustible.nivel)
                    + " %, reanudado " + reanudas[0] + ", perdidas " + perdida[0]);
            if (Combustible.GASTA && (!echo || reanudas[0] != 1 || perdida[0] != 0 || !anda[0])) {
                mal.add("reponer antes de 20 s no salva la partida (reanudar " + reanudas[0] + ", perdidas " + perdida[0] + ")");
            }
            Combustible.fijar(0);
            int segs = 0;
            while (perdida[0] == 0 && segs < 40) {
                Combustible.paso(1, m);
                segs++;
            }
            out.accept("[HS_TrenGancho] autoprueba combustible: sin combustible se pierde a los " + segs + " s (perdidas " + perdida[0] + ")");
            if (Combustible.GASTA && (perdida[0] != 1 || segs < 20 || segs > 22)) {
                mal.add("a los 20 s sin combustible no se pierde (" + segs + " s, " + perdida[0] + ")");
            }
            CombustibleHud.Vista hv = CombustibleHud.vista(0, 12, 0);
            CombustibleHud.Vista hl = CombustibleHud.vista(45, 0, 0);
            out.accept("[HS_TrenGancho] autoprueba HUD combustible: " + T.es(hv.clave()) + " / " + T.es(hl.clave()));
            if (hv.llenos() != 0 || !T.es(hv.aviso()).contains("8 s") || hl.llenos() != 9 || !T.es(hl.aviso()).contains("Faltan palos")) {
                mal.add("HUD de combustible mal: " + T.es(hv.clave()) + " / " + T.es(hl.clave()));
            }
        } catch (Throwable t) {
            mal.add("combustible: excepcion " + t);
        } finally {
            Combustible.perder = perderViejo;
            Combustible.reiniciar();
        }
        Mesa.Sesion s0 = null;
        Mesa.Sesion s1 = null;
        UUID yo = UUID.randomUUID();
        try {
            int[] palos = {0};
            Mesa.Inventario inv = new Mesa.Inventario() {
                @Override
                public boolean tiene(List<Mejoras.Material> c) {
                    return c.stream().allMatch(x -> palos[0] >= x.cantidad());
                }

                @Override
                public boolean gastar(List<Mejoras.Material> c) {
                    if (!tiene(c)) {
                        return false;
                    }
                    c.forEach(x -> palos[0] -= x.cantidad());
                    return true;
                }
            };
            org.joml.Vector3i b = new org.joml.Vector3i((int) Math.floor(donde.x), (int) Math.floor(donde.y) + 20, (int) Math.floor(donde.z));
            s0 = Mesa.abrir(yo, null, null, w, inv, b, null, true);
            int sinPalos = s0 == null ? -1 : s0.piezas.size();
            if (s0 != null) {
                Mesa.terminar(s0);
                s0 = null;
            }
            palos[0] = 20;
            Combustible.fijar(50);
            s1 = Mesa.abrir(yo, null, null, w, inv, b, null, true);
            int monton = s1 == null ? -1 : s1.piezas.size();
            if (s1 != null) {
                camaraCaldera(s1, mal, out);
            }
            int efectos0 = Caldera.efectos;
            for (int k = 0; k < 2 && s1 != null && !s1.piezas.isEmpty(); k++) {
                Mesa.Pieza p = s1.piezas.get(0);
                s1.cogida = p;
                Mesa.soltar(s1, s1.gancho, s1.posGancho());
            }
            out.accept("[HS_TrenGancho] autoprueba caldera: monton sin palos " + sinPalos + ", con 20 palos " + monton
                    + "; tras quemar 2: deposito " + Math.round(Combustible.nivel) + " %, palos en inventario " + palos[0]
                    + ", efectos " + (Caldera.efectos - efectos0));
            if (sinPalos != 0) {
                mal.add("sin palos aparece el monton (" + sinPalos + ")");
            }
            if (monton < 10 || Combustible.GASTA && Math.abs(Combustible.nivel - 60) > 0.01 || palos[0] != 18) {
                mal.add("quemar palos mal (monton " + monton + ", deposito " + Combustible.nivel + ", palos " + palos[0] + ")");
            }
            if (s1 != null) {
                Vector3d a = Mesa.proyectar(s1, 0f, 0f);
                Vector3d c = Mesa.proyectar(s1, 0f, -0.5f);
                Vector3d frente = Mesa.ejeF(s1.yawCam());
                double arriba = new Vector3d(c).sub(a).dot(frente);
                double arribaPx = new Vector3d(Mesa.proyectar(s1, 960f, 270f)).sub(Mesa.proyectar(s1, 960f, 540f)).dot(frente);
                arriba = Math.min(arriba, arribaPx);
                out.accept("[HS_TrenGancho] autoprueba arrastre: raton arriba mueve la pieza " + String.format(java.util.Locale.ROOT, "%.2f", arriba)
                        + " hacia arriba de la pantalla");
                if (arriba <= 0) {
                    mal.add("arrastre vertical invertido (" + arriba + ")");
                }
            }
        } catch (Throwable t) {
            mal.add("caldera: excepcion " + t);
        } finally {
            if (s0 != null) {
                Mesa.terminar(s0);
            }
            if (s1 != null) {
                Mesa.terminar(s1);
            }
            Mejoras.olvidar(yo);
            Combustible.reiniciar();
        }
    }

    static String contratoCamara() {
        com.hypixel.hytale.protocol.packets.camera.SetServerCamera[] ps = {
                Mesa.paquete(new Vector3d(), 0, -90),
                Mesa.paqueteJugador(new Vector3d(0, 2, 0), 0, -90),
                Mesa.paqueteEntidad(1, new Vector3d(0, 2, 0), 0, -90)};
        for (var p : ps) {
            if (p.cameraSettings.canMoveType != com.hypixel.hytale.protocol.CanMoveType.Always) {
                return "la camara bloquea al jugador (canMoveType " + p.cameraSettings.canMoveType
                        + "): no anda ni va con el tren, se cae y el tren lo devuelve a su punto de aparicion";
            }
        }
        return null;
    }

    static void salida(World w, Store<EntityStore> store, Vector3d base, String[][] casos, int i, List<String> mal,
                       Consumer<String> out, Runnable fin) {
        if (i >= casos.length) {
            fin.run();
            return;
        }
        String como = casos[i][1];
        double vel = "marcha".equals(casos[i][0]) ? 2.0 : 0;
        String caso = "salir con " + como + ", tren " + casos[i][0];
        Runnable siguiente = () -> salida(w, store, base, casos, i + 1, mal, out, fin);
        long real = System.currentTimeMillis();
        if (Math.abs(Mesa.AHORA.getAsLong() - real) > 1000) {
            mal.add(caso + ": la mesa no usa el reloj real");
            out.accept("[HS_TrenGancho] autoprueba salida (" + caso + "): la mesa no usa el reloj real");
            siguiente.run();
            return;
        }
        UUID yo = UUID.randomUUID();
        boolean sinMat = "sinmat".equals(como);
        boolean salta = "salto".equals(como);
        long momento = sinMat ? 3000 : salta ? 2500 : 1500;
        Mesa.Inventario inv = new Mesa.Inventario() {
            @Override
            public boolean tiene(List<Mejoras.Material> c) {
                return !sinMat;
            }

            @Override
            public boolean gastar(List<Mejoras.Material> c) {
                return false;
            }
        };
        org.joml.Vector3i celda = new org.joml.Vector3i((int) Math.floor(base.x), (int) Math.floor(base.y), (int) Math.floor(base.z));
        Vector3d[] esq = {new Vector3d(base)};
        Vector3d pies0 = new Vector3d(base).add(0.5, 0, 2.0);
        long t0 = real;
        boolean[] anda = {false};
        Vector3d posPort = new Vector3d(pies0).add(9.0, 0, -1.5);
        Ref<EntityStore> port = salta ? Modelos.crear(store, Mejoras.NIVELES.get(1).coste().get(0).modelo(), posPort, 0f, 0f,
                Mesa.ESCALA_PIEZA, true) : null;
        boolean[] enPortador = {false}, yaSalto = {false};
        java.util.function.Supplier<Vector3d> pies = () -> enPortador[0] ? new Vector3d(posPort) : new Vector3d(pies0)
                .add(vel * Math.max(0, System.currentTimeMillis() - t0 - 250) / 1000.0, 0, anda[0] ? 2.0 : 0);
        java.util.function.Supplier<Vector3d> seguir = () -> esq[0];
        Mesa.Sesion s = Mesa.abrir(yo, null, null, w, inv, celda, seguir);
        if (s == null) {
            mal.add(caso + ": no se abrio");
            siguiente.run();
            return;
        }
        s.posSimulada = pies;
        s.pies = pies.get();
        if (salta) {
            s.portador = () -> port;
            s.alDevolver = p -> enPortador[0] = false;
        }
        String[] motivo = {null};
        long[] salioEn = {-1};
        if ("andar".equals(como)) {
            motivo[0] = contratoCamara();
        }
        java.util.concurrent.ScheduledFuture<?>[] f = new java.util.concurrent.ScheduledFuture<?>[1];
        boolean[] hecho = {false};
        f[0] = RELOJ.scheduleAtFixedRate(() -> w.execute(() -> {
            if (hecho[0]) {
                return;
            }
            long ms = System.currentTimeMillis() - t0;
            boolean abierta = Mesa.SESIONES.get(yo) == s && s.fase != Mesa.Fase.VUELTA;
            try {
                esq[0] = new Vector3d(base).add(vel * ms / 1000.0, 0, 0);
                if (salta && !yaSalto[0] && ms >= 300) {
                    yaSalto[0] = true;
                    enPortador[0] = true;
                }
                if (abierta) {
                    Mesa.paso(s);
                    abierta = Mesa.SESIONES.get(yo) == s && s.fase != Mesa.Fase.VUELTA;
                }
                if (salioEn[0] < 0 && motivo[0] == null && !abierta) {
                    motivo[0] = "se cerro sola a los " + ms + " ms";
                }
                if (salioEn[0] < 0 && ms >= momento && motivo[0] == null) {
                    salioEn[0] = ms;
                    if (Mesa.enGracia(s)) {
                        motivo[0] = "la gracia sigue activa a los " + ms + " ms";
                    } else if ("F".equals(como)) {
                        String tapa = tapaRayo(store, s);
                        if (tapa != null) {
                            motivo[0] = "la F no llega a la mesa: " + tapa;
                        } else {
                            Mesa.Sesion otra = Mesa.abrir(yo, null, null, w, inv, celda, seguir);
                            if (otra != null && otra != s) {
                                Mesa.terminar(otra);
                            }
                        }
                    } else if (salta && (!s.devuelto || enPortador[0])) {
                        motivo[0] = "no se le devolvio a sus pies tras el salto al portador";
                    } else if ("derecho".equals(como) || sinMat || salta) {
                        Mesa.clicDerecho(s);
                    } else {
                        anda[0] = true;
                    }
                }
                if (salioEn[0] >= 0 && !abierta && ms < salioEn[0] + 1500) {
                    hecho[0] = true;
                } else if (ms >= momento + 1700) {
                    hecho[0] = true;
                    if (motivo[0] == null) {
                        motivo[0] = "sigue dentro " + (ms - Math.max(0, salioEn[0])) + " ms despues de salir con " + como;
                    }
                }
            } catch (Throwable t) {
                hecho[0] = true;
                motivo[0] = "excepcion " + t;
            }
            if (hecho[0]) {
                f[0].cancel(false);
                if (port != null) {
                    Modelos.quitar(store, port);
                }
                Mesa.terminar(s);
                Mesa.Sesion q = Mesa.SESIONES.get(yo);
                if (q != null) {
                    Mesa.terminar(q);
                }
                Mejoras.olvidar(yo);
                out.accept("[HS_TrenGancho] autoprueba salida (" + caso + ", reloj real): "
                        + (motivo[0] == null ? "bien, salio a los " + salioEn[0] + " ms" : motivo[0]));
                if (motivo[0] != null) {
                    mal.add("salida " + caso + ": " + motivo[0]);
                }
                siguiente.run();
            }
        }), Mesa.PASO_MS, Mesa.PASO_MS, TimeUnit.MILLISECONDS);
    }

    static String tapaRayo(Store<EntityStore> store, Mesa.Sesion s) {
        List<Ref<EntityStore>> l = new ArrayList<>();
        l.add(s.gancho);
        for (Mesa.Pieza p : s.piezas) {
            l.add(p.ref);
        }
        for (Ref<EntityStore> r : l) {
            if (r != null && r.isValid() && store.getComponent(r, Intangible.getComponentType()) == null) {
                return r == s.gancho ? "el gancho es tangible y tapa la mesa" : "una pieza es tangible y tapa la mesa";
            }
        }
        return null;
    }

    static void arrastreEnMarcha(Store<EntityStore> store, Ref<EntityStore> port, Mesa.Sesion s, Vector3d[] esq,
                                 List<String> mal, Consumer<String> out) {
        Mejoras.Material m = Mejoras.NIVELES.get(1).coste().get(0);
        Vector3d hueco = s.puntoMesa(Mesa.X_MATERIAL, 0.3, 0.05);
        Ref<EntityStore> r = Modelos.crear(store, m.modelo(), hueco, 0f, (float) s.yawMesa, Mesa.ESCALA_PIEZA, true);
        if (r == null) {
            mal.add("arrastre en marcha: no se pudo crear la pieza");
            return;
        }
        Mesa.Pieza pz = new Mesa.Pieza(m, r, hueco);
        s.piezas.add(pz);
        Mesa.anclar(s, store);
        Mesa.Fase antes = s.fase;
        s.fase = Mesa.Fase.FIJA;
        s.cogida = pz;
        Vector3d p0 = Modelos.posicion(store, port);
        double deriva = 0, recorrido = 0;
        java.util.Random azar = new java.util.Random(11);
        try {
            for (int i = 0; i < 60; i++) {
                recorrido += 0.07 * (0.5 + azar.nextDouble());
                Modelos.mover(store, port, new Vector3d(p0).add(recorrido, 0, 0));
                Mesa.seguirPortadores(store);
                Vector3d off = new Vector3d(0.3 * Math.sin(i * 0.2), 0, 0.2 * Math.cos(i * 0.15));
                Vector3d punto = s.posGancho().add(off);
                Mesa.mover(s, punto);
                Mesa.seguirPortadores(store);
                Vector3d q = Modelos.posicion(store, r), g = Modelos.posicion(store, s.gancho);
                if (q == null || g == null) {
                    deriva = 99;
                    break;
                }
                Vector3d esperado = new Vector3d(off.x, s.centro.y + 0.12 - s.posGancho().y, off.z);
                deriva = Math.max(deriva, q.sub(g).distance(esperado));
                esq[0] = TrenMesa.esquina(Modelos.posicion(store, port));
                Mesa.arrastrarConTren(s, store);
            }
        } finally {
            s.cogida = null;
            s.fase = antes;
            Modelos.mover(store, port, p0);
            esq[0] = TrenMesa.esquina(p0);
            Mesa.arrastrarConTren(s, store);
            Mesa.seguirPortadores(store);
        }
        out.accept("[HS_TrenGancho] autoprueba tren: pieza arrastrada en marcha, deriva maxima respecto al portador "
                + String.format("%.6f", deriva) + " tras " + String.format("%.2f", recorrido) + " bloques");
        if (deriva > 0.001) {
            mal.add("la pieza arrastrada va a tirones con el tren (deriva " + deriva + ")");
        }
    }

    static void medirCamara(Store<EntityStore> store, Object tren, Mesa.Sesion s, Vector3d[] esq, List<String> mal,
                            Consumer<String> out) {
        Ref<EntityStore> port = TrenMesa.portador(tren);
        if (port == null || !port.isValid()) {
            mal.add("no se pudo leer el portador del tren");
            return;
        }
        s.portador = () -> port;
        Vector3d p0 = Modelos.posicion(store, port);
        esq[0] = TrenMesa.esquina(p0);
        Mesa.arrastrarConTren(s, store);
        Object[] r0 = Mesa.respectoPortador(s, store, s.camaraFin());
        if (r0 == null) {
            mal.add("la camara no encuentra el portador");
            return;
        }
        Vector3d off0 = (Vector3d) r0[1];
        Mesa.anclar(s, store);
        Vector3d gp0 = Modelos.posicion(store, s.gancho);
        Vector3d offG = gp0 == null ? null : gp0.sub(p0);
        double derivaG = offG == null ? 99 : 0;
        double deriva = 0, recorrido = 0;
        java.util.Random azar = new java.util.Random(7);
        try {
            for (int i = 0; i < 100; i++) {
                double paso = 0.07 * (0.5 + azar.nextDouble());
                recorrido += paso;
                Modelos.mover(store, port, new Vector3d(p0).add(recorrido, 0, 0));
                esq[0] = TrenMesa.esquina(Modelos.posicion(store, port));
                Mesa.arrastrarConTren(s, store);
                Object[] r = Mesa.respectoPortador(s, store, s.camaraFin());
                deriva = Math.max(deriva, ((Vector3d) r[1]).distance(off0));
                Mesa.seguirPortadores(store);
                Vector3d g = Modelos.posicion(store, s.gancho);
                Vector3d pt = Modelos.posicion(store, port);
                if (offG != null) {
                    derivaG = g == null || pt == null ? 99 : Math.max(derivaG, g.sub(pt).distance(offG));
                }
            }
        } finally {
            Modelos.mover(store, port, p0);
            Mesa.seguirPortadores(store);
        }
        out.accept("[HS_TrenGancho] autoprueba tren: gancho pegado al portador, deriva maxima " + String.format("%.6f", derivaG)
                + " (" + s.rel.size() + " entidades pegadas)");
        if (derivaG > 0.001 || s.rel.isEmpty()) {
            mal.add("el gancho no va pegado al portador (deriva " + derivaG + ", pegadas " + s.rel.size() + ")");
        }
        arrastreEnMarcha(store, port, s, esq, mal, out);
        com.hypixel.hytale.protocol.ServerCameraSettings cs =
                Mesa.paqueteEntidad((Integer) r0[0], off0, 0, -90).cameraSettings;
        if (cs.followAttachedEntity) {
            mal.add("la camara de la mesa lleva followAttachedEntity=true (el cliente teletransporta al jugador al portador)");
        }
        out.accept("[HS_TrenGancho] autoprueba tren: camara pegada al portador (id " + r0[0] + ", desplazamiento "
                + fmt(off0) + "); tras " + String.format("%.2f", recorrido) + " bloques de marcha la deriva maxima es "
                + String.format("%.6f", deriva));
        if (deriva > 0.001 || cs.attachedToType != com.hypixel.hytale.protocol.AttachedToType.EntityId
                || cs.positionType != com.hypixel.hytale.protocol.PositionType.AttachedToPlusOffset) {
            mal.add("la camara del tren deriva (" + deriva + ") o no va pegada al portador");
        }
    }

    static void permanencia(World w, Store<EntityStore> store, String caso, org.joml.Vector3i suelta, Vector3d base,
                            double velocidad, List<String> mal, Consumer<String> out) {
        UUID yo = UUID.randomUUID();
        Mesa.Inventario inv = new Mesa.Inventario() {
            @Override
            public boolean tiene(List<Mejoras.Material> c) {
                return false;
            }

            @Override
            public boolean gastar(List<Mejoras.Material> c) {
                return false;
            }
        };
        long[] reloj = {1_000_000L};
        long t0 = reloj[0];
        java.util.function.LongSupplier antes = Mesa.AHORA;
        Mesa.AHORA = () -> reloj[0];
        Vector3d[] esq = {base == null ? null : new Vector3d(base)};
        org.joml.Vector3i celda = suelta != null ? suelta
                : new org.joml.Vector3i((int) Math.floor(base.x), (int) Math.floor(base.y), (int) Math.floor(base.z));
        Vector3d pies0 = base != null ? new Vector3d(base).add(0.5, 0, 2.0) : new Vector3d(celda.x + 0.5, celda.y, celda.z + 2.0);
        java.util.function.Supplier<Vector3d> pies = () -> {
            double t = Math.max(0, reloj[0] - t0 - 250) / 1000.0;
            boolean anda = caso.startsWith("andar") && reloj[0] - t0 >= 1500;
            return new Vector3d(pies0).add(velocidad * t, 0, anda ? 2.0 : 0);
        };
        java.util.function.Supplier<Vector3d> seguir = base == null ? null : () -> esq[0];
        Mesa.Sesion s = null;
        String motivo = null;
        try {
            s = Mesa.abrir(yo, null, null, w, inv, celda, seguir);
            if (s == null) {
                motivo = "no se abrio";
            } else {
                s.posSimulada = pies;
                s.pies = pies.get();
                for (int i = 1; i <= 60 && motivo == null; i++) {
                    reloj[0] += Mesa.PASO_MS;
                    if (base != null) {
                        esq[0] = new Vector3d(base).add(velocidad * (reloj[0] - t0) / 1000.0, 0, 0);
                    }
                    if (reloj[0] - t0 == 100) {
                        Mesa.Sesion otra = Mesa.abrir(yo, null, null, w, inv, celda, seguir);
                        if (otra != null && otra != s) {
                            Mesa.terminar(otra);
                        }
                    }
                    Mesa.paso(s);
                    if (Mesa.SESIONES.get(yo) != s || s.fase == Mesa.Fase.VUELTA) {
                        motivo = "se cerro sola a los " + (reloj[0] - t0) + " ms";
                    }
                }
            }
        } catch (Throwable t) {
            motivo = "excepcion " + t;
        } finally {
            Mesa.AHORA = antes;
            if (s != null) {
                Mesa.terminar(s);
            }
            Mesa.Sesion q = Mesa.SESIONES.get(yo);
            if (q != null) {
                Mesa.terminar(q);
            }
            Mejoras.olvidar(yo);
        }
        if (caso.startsWith("andar")) {
            motivo = motivo != null && motivo.startsWith("se cerro sola a los ") && Long.parseLong(motivo.replaceAll("\\D", "")) >= 1500
                    ? null : (motivo == null ? "no salio al andar 2 bloques" : motivo);
        }
        out.accept("[HS_TrenGancho] autoprueba permanencia (" + caso + "): " + (motivo == null ? "bien" : motivo));
        if (motivo != null) {
            mal.add("permanencia " + caso + ": " + motivo);
        }
    }

    static String ganchoVisible(Store<EntityStore> store, Mesa.Sesion s) {
        if (s.gancho == null || !s.gancho.isValid()) {
            return "sin entidad (" + Modelos.ultimoFallo + ")";
        }
        com.hypixel.hytale.server.core.modules.entity.component.ModelComponent mc =
                store.getComponent(s.gancho, com.hypixel.hytale.server.core.modules.entity.component.ModelComponent.getComponentType());
        if (mc == null || mc.getModel() == null) {
            return "sin ModelComponent";
        }
        String mod = mc.getModel().getModel();
        if (mod == null || !mod.contains("Scrap_Centrado")) {
            return "modelo inesperado " + mod;
        }
        com.hypixel.hytale.server.core.modules.entity.component.EntityScaleComponent es = store.getComponent(s.gancho,
                com.hypixel.hytale.server.core.modules.entity.component.EntityScaleComponent.getComponentType());
        float esc = es == null ? 1f : es.getScale();
        Vector3d p = Modelos.posicion(store, s.gancho);
        if (p == null) {
            return "sin posicion";
        }
        TransformComponent tg = store.getComponent(s.gancho, TransformComponent.getComponentType());
        double giro = tg == null ? 0 : tg.getRotation().y - s.yawMesa;
        if (Math.abs(Math.sin(giro)) < 0.99) {
            return "no esta a lo largo de la mesa (giro " + Math.toDegrees(giro) + ")";
        }
        double sobre = p.y - s.centro.y;
        if (esc < 0.8f || esc > 0.9f || sobre < 0 || sobre > 0.3) {
            return "escala " + esc + ", altura sobre el tablero " + String.format("%.2f", sobre);
        }
        double[] ext = extensionModelo("Common/Items/HS_Gancho/Scrap_Centrado.blockymodel");
        if (ext == null) {
            return "no se pudo leer la geometria del modelo";
        }
        if (!(ext[2] > ext[0] && ext[2] > ext[1] && ext[1] < ext[0])) {
            return String.format("no esta tumbado de costado (ancho %.1f, alto %.1f, largo %.1f)", ext[0], ext[1], ext[2]);
        }
        if (store.getComponent(s.gancho, Intangible.getComponentType()) == null) {
            return "el gancho no es intangible (tapa el rayo de F y del clic a la mesa)";
        }
        return "visible: " + mod + ", escala " + esc + ", " + String.format("%.2f", sobre) + " sobre el tablero, tumbado"
                + String.format(" (ancho %.1f, alto %.1f, largo %.1f = %.2f bloques)", ext[0], ext[1], ext[2], ext[2] * esc / 32);
    }

    static void pruebaVariante(Store<EntityStore> store, List<String> mal, Consumer<String> out) {
        java.util.regex.Pattern garra = java.util.regex.Pattern.compile("\"size\": \\{\\s*\"x\": (4,\\s*\"y\": 11|5,\\s*\"y\": 10)");
        java.util.regex.Pattern punta = java.util.regex.Pattern.compile("\"stretch\": \\{\\s*\"x\": 2\\.5,\\s*\"y\": 2\\.5");
        for (String[] par : new String[][]{{"Scrap_Centrado", "Scrap_Centrado_B"}, {"Scrap_Projectile_B", null}, {"Scrap_B", null}}) {
            String b = par[1] == null ? par[0] : par[1];
            String txt = recurso("Common/Items/HS_Gancho/" + b + ".blockymodel");
            if (txt == null) {
                mal.add("gancho B: falta el modelo " + b);
                continue;
            }
            int garras = 0, puntas = 0;
            for (var m = garra.matcher(txt); m.find(); ) {
                garras++;
            }
            for (var m = punta.matcher(txt); m.find(); ) {
                puntas++;
            }
            out.accept("[HS_TrenGancho] autoprueba gancho B: " + b + " garras " + garras + ", piezas de punta x2,5 " + puntas);
            if (garras != 0 || puntas != 2) {
                mal.add("gancho B: " + b + " con " + garras + " piezas de garra y " + puntas + " de punta grande");
            }
            if (par[1] != null) {
                String a = recurso("Common/Items/HS_Gancho/" + par[0] + ".blockymodel");
                int ga = 0;
                for (var m = garra.matcher(a == null ? "" : a); m.find(); ) {
                    ga++;
                }
                if (ga == 0) {
                    mal.add("gancho A: el original ya no tiene sus garras (" + ga + ")");
                }
            }
        }
        boolean antes = Variante.b;
        try {
            Variante.b = !Ajustes.sabotaje();
            String ida = Variante.modeloIda(), mesa = Variante.modeloMesa(), item = Variante.item();
            boolean hay = com.hypixel.hytale.server.core.asset.type.model.config.ModelAsset.getAssetMap().getAsset(ida) != null
                    && com.hypixel.hytale.server.core.asset.type.model.config.ModelAsset.getAssetMap().getAsset(mesa) != null
                    && com.hypixel.hytale.server.core.asset.type.item.config.Item.getAssetMap().getAsset(item) != null;
            out.accept("[HS_TrenGancho] autoprueba gancho B: con /gancho modelo b -> " + ida + ", " + mesa + ", " + item
                    + (hay ? " (cargados)" : " (FALTAN)"));
            if (!ida.equals(Variante.IDA_B) || !mesa.equals(Variante.MESA_B) || !item.equals(Variante.ITEM_B) || !hay) {
                mal.add("gancho B: /gancho modelo b no cambia el modelo (" + ida + ", " + mesa + ", " + item + ")");
            }
        } finally {
            Variante.b = antes;
        }
    }

    static void pruebaReinicio(List<String> mal, Consumer<String> out) {
        java.util.UUID yo = java.util.UUID.randomUUID();
        int motor0 = MejorasTren.nivel(MejorasTren.MOTOR);
        try {
            MejorasTren.fijar(MejorasTren.MOTOR, 1, false);
            Mejoras.fijar(yo, 1);
            double antes = MejorasTren.multVelocidad();
            int n = ReinicioMejoras.partida;
            boolean hecho = ReinicioMejoras.comprobar(n == Integer.MAX_VALUE ? 0 : n + 1);
            int m = MejorasTren.nivel(MejorasTren.MOTOR), g = Mejoras.nivel(yo);
            double vel = MejorasTren.multVelocidad();
            out.accept("[HS_TrenGancho] autoprueba reinicio de partida: motor 1 (x" + String.format(java.util.Locale.ROOT, "%.2f", antes)
                    + ") y gancho 1 -> reinicio " + hecho + ": motor " + m + ", gancho " + g + ", velocidad x"
                    + String.format(java.util.Locale.ROOT, "%.2f", vel) + ", deposito x" + MejorasTren.multDeposito());
            if (!hecho || m != 0 || g != 0 || Math.abs(vel - 1) > 1e-9 || MejorasTren.multDeposito() != 1.0) {
                mal.add("reinicio: la partida nueva no deja las mejoras a 0 (motor " + m + ", gancho " + g + ", vel x" + vel + ")");
            }
        } finally {
            Mejoras.olvidar(yo);
            if (Ajustes.sabotaje()) {
                MejorasTren.fijar(MejorasTren.MOTOR, motor0, false);
            }
        }
    }

    static void pruebaMesaTren(Store<EntityStore> store, List<String> mal, Consumer<String> out) {
        int motor0 = MejorasTren.nivel(MejorasTren.MOTOR), cald0 = MejorasTren.nivel(MejorasTren.CALDERA);
        try {
            MejorasTren.fijar(MejorasTren.MOTOR, 0, false);
            MejorasTren.fijar(MejorasTren.CALDERA, 0, false);
            final int[] gastados = {0};
            Mesa.Inventario lleno = new Mesa.Inventario() {
                @Override
                public boolean tiene(List<Mejoras.Material> c) {
                    return true;
                }

                @Override
                public boolean gastar(List<Mejoras.Material> c) {
                    for (Mejoras.Material m : c) {
                        gastados[0] += m.cantidad();
                    }
                    return true;
                }
            };
            Mesa.Inventario vacio = new Mesa.Inventario() {
                @Override
                public boolean tiene(List<Mejoras.Material> c) {
                    return false;
                }

                @Override
                public boolean gastar(List<Mejoras.Material> c) {
                    return false;
                }
            };
            MejorasTren.fijar(MejorasTren.VAGONES, 0, false);
            int nivel0 = MejorasTren.nivelTren(), costeMotor = 0;
            for (Mejoras.Material m : MejorasTren.siguiente(MejorasTren.MOTOR).coste()) {
                costeMotor += m.cantidad();
            }
            double dur0 = Combustible.duracion();
            Taller.Resultado a1 = Taller.comprar("motor", false, lleno, false);
            double vel1 = MejorasTren.multVelocidad();
            Taller.Resultado a2 = Taller.comprar("motor", true, lleno, false);
            double vel = MejorasTren.multVelocidad();
            int g1 = gastados[0];
            Taller.comprar("caldera", true, lleno, false);
            double dep = MejorasTren.multDeposito(), dur1 = Combustible.duracion();
            Taller.Resultado a3 = Taller.comprar("motor", false, vacio, false);
            Taller.Resultado a4 = Taller.comprar("vagones", true, lleno, false);
            int sube = MejorasTren.nivelTren() - nivel0;
            out.accept(String.format(java.util.Locale.ROOT,
                    "[HS_TrenGancho] autoprueba mesa del tren: motor paso 1 -> x%.2f, rango 1 -> x%.2f (gastado %d de %d) | caldera 1 -> deposito x%.2f, duracion %.0f -> %.0f s | sin materiales: %s | vagones: %s | nivel del tren +%d",
                    vel1, vel, g1, costeMotor, dep, dur0, dur1, a3.texto(), a4.titulo(), sube));
            double ele = Eleccion.multVelocidad();
            if (a1.pasos() != 1 || Math.abs(vel1 / ele - 1.02) > 1e-6 || !a2.rango() || Math.abs(vel / ele - 1.1) > 1e-6 || g1 != costeMotor || costeMotor <= 0) {
                mal.add("mesa del tren: motor 1 no sube la velocidad un 10 % por pasos o no cobra (" + a1 + ", " + a2 + ", gastado " + g1 + "/" + costeMotor + ")");
            }
            if (Math.abs(dep - 1.25) > 1e-6 || Math.abs(dur1 - dur0 * 1.25) > 0.5) {
                mal.add("mesa del tren: caldera 1 no agranda el deposito un 25 % (x" + dep + ")");
            }
            if (a3.pasos() != 0 || MejorasTren.paso(MejorasTren.MOTOR) != 0) {
                mal.add("mesa del tren: se compro sin materiales");
            }
            if (MejorasTren.nivel(MejorasTren.VAGONES) != 0) {
                mal.add("mesa del tren: vagones se ha podido comprar (" + a4 + ")");
            }
            if (sube != 2 * MejorasTren.PASOS) {
                mal.add("mesa del tren: el nivel del tren sube " + sube + " y no " + 2 * MejorasTren.PASOS);
            }
            MejorasTren.fijar(MejorasTren.VAGONES, 0, false);
            if (MejorasTren.RAMAS.size() != 7) {
                mal.add("mesa del tren: " + MejorasTren.RAMAS.size() + " ramas");
            }
            if (com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType.getAssetMap().getAsset(MesaTren.BLOQUE) == null) {
                mal.add("mesa del tren: no carga el bloque " + MesaTren.BLOQUE);
            }
        } catch (Throwable e) {
            mal.add("mesa del tren: excepcion " + e);
        } finally {
            MejorasTren.fijar(MejorasTren.MOTOR, motor0, false);
            MejorasTren.fijar(MejorasTren.CALDERA, cald0, false);
        }
        UUID yo = UUID.randomUUID();
        try {
            Mejoras.fijar(yo, Mejoras.MAXIMO);
            Mejoras.Nivel n6 = Mejoras.de(yo);
            out.accept("[HS_TrenGancho] autoprueba gancho nivel " + Mejoras.MAXIMO + ": nivel " + Mejoras.nivel(yo)
                    + ", items " + n6.items() + ", alcance x" + n6.multAlcance() + ", vel x" + n6.multVelocidad());
            if (Mejoras.MAXIMO != Mejoras.NV_ARPON || Mejoras.nivel(yo) != Mejoras.MAXIMO || n6.items() != 3) {
                mal.add("gancho: no llega al maximo con 3 items (maximo " + Mejoras.MAXIMO + ")");
            }
        } finally {
            Mejoras.olvidar(yo);
        }
    }

    static void pruebaMontonesB(List<String> mal, Consumer<String> out) {
        int bien = 0;
        for (Materiales.Material mt : Materiales.POR_ITEM.values()) {
            boolean va = (mt.mena() ? Bloques.id(mt.bloque()) != 0
                    : Bloques.id(mt.bloque() + 1) != 0 && Bloques.id(mt.bloque() + 2) != 0 && Bloques.id(mt.bloque() + 3) != 0)
                    && com.hypixel.hytale.server.core.asset.type.model.config.ModelAsset.getAssetMap().getAsset(mt.pieza()) != null;
            if (va) {
                bien++;
            } else {
                mal.add("material " + mt.clave() + ": falta un bloque o su pieza");
            }
        }
        out.accept("[HS_TrenGancho] autoprueba materiales: " + bien + " de " + Materiales.POR_ITEM.size());
        String txt = recurso("Common/Items/HS_Gancho/Scrap_B.blockymodel");
        boolean ok = txt != null && txt.contains("HS_PuntaBase0") && txt.contains("\"name\": \"Hookshot-Head8\"")
                && txt.contains("\"name\": \"Hookshot-Head9\"");
        out.accept("[HS_TrenGancho] autoprueba gancho B en mano: punta colgando de su base y con nombre de la animacion Shoot = " + ok);
        if (!ok || Ajustes.sabotaje()) {
            mal.add("gancho B: la punta en mano no se oculta al disparar o cuelga del prisma");
        }
    }

    static void camaraCaldera(Mesa.Sesion s, List<String> mal, Consumer<String> out) {
        Vector3d c = s.camaraFin(), bo = s.boca();
        double yaw = Ajustes.sabotaje() ? s.yawMesa : s.yawCam();
        Vector3d f = Mesa.ejeF(yaw);
        double dx = bo.x - c.x, dz = bo.z - c.z;
        double errYaw = Math.toDegrees(Math.abs(Math.atan2(f.x * dz - f.z * dx, f.x * dx + f.z * dz)));
        double perp = Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, f.dot(Mesa.ejeA(s.yawMesa))))));
        double pitch = -s.pitchCam();
        double alPunto = Math.toDegrees(Math.atan2(c.y - bo.y, Math.hypot(dx, dz)));
        double techo = c.y - s.centro.y;
        out.accept(String.format(java.util.Locale.ROOT, "[HS_TrenGancho] autoprueba caldera camara: error de yaw a la boca %.1f, a la normal de la pared %.1f, pitch %.1f (a la boca %.1f), %.2f sobre el tablero, %.2f bloques de la pared",
                errYaw, perp, pitch, alPunto, techo, Math.hypot(dx, dz)));
        if (errYaw > 5 || perp > 5 || pitch < 30 || pitch > 50 || Math.abs(alPunto - pitch) > 5 || techo > Caldera.ALTURA_CAM) {
            mal.add(String.format(java.util.Locale.ROOT, "camara de la caldera mal (yaw %.1f, pared %.1f, pitch %.1f, altura %.2f)", errYaw, perp, pitch, techo));
        }
    }

    static void pruebaProyectilB(Store<EntityStore> store, Ref<EntityStore> maniqui, List<String> mal, Consumer<String> out) {
        boolean antes = Variante.b;
        String modelo = "(sin proyectil)";
        try {
            Variante.b = !Ajustes.sabotaje();
            ProjectileConfig cfg = ProjectileConfig.getAssetMap().getAsset(Variante.cfgIda());
            TransformComponent tc = maniqui == null || !maniqui.isValid() ? null : store.getComponent(maniqui, TransformComponent.getComponentType());
            if (cfg != null && tc != null) {
                Vector3d desde = new Vector3d(tc.getPosition()).add(0, 3, 0);
                @SuppressWarnings("unchecked")
                Ref<EntityStore>[] p = new Ref[1];
                Gancho.conBuffer(store, cb -> p[0] = ProjectileModule.get().spawnProjectile(maniqui, cb, cfg, desde, new Vector3d(0, 1, 0)));
                if (p[0] != null && p[0].isValid()) {
                    var mc = store.getComponent(p[0], com.hypixel.hytale.server.core.modules.entity.component.ModelComponent.getComponentType());
                    modelo = mc == null || mc.getModel() == null ? "(sin modelo)" : mc.getModel().getModelAssetId();
                    store.removeEntity(p[0], RemoveReason.REMOVE);
                }
            }
        } catch (Throwable t) {
            modelo = "error " + t;
        } finally {
            Variante.b = antes;
        }
        out.accept("[HS_TrenGancho] autoprueba gancho B: proyectil disparado con b -> " + modelo);
        if (!Variante.IDA_B.equals(modelo)) {
            mal.add("gancho B: el proyectil con b sale con " + modelo);
        }
        for (String n : new String[]{"Scrap_Projectile_B", "Scrap_B", "Scrap_Centrado_B"}) {
            double dist = distanciaPunta(recurso("Common/Items/HS_Gancho/" + n + ".blockymodel"));
            out.accept(String.format(java.util.Locale.ROOT, "[HS_TrenGancho] autoprueba gancho B: %s base de la punta a %.2f px del prisma", n, dist));
            if (!(dist <= 0)) {
                mal.add("gancho B: en " + n + " la punta queda separada del prisma (" + dist + " px)");
            }
        }
    }

    static int vaciasBase(int alto) {
        return alto == 9 ? 2 : 3;
    }

    static double distanciaPunta(String txt) {
        if (txt == null) {
            return Double.NaN;
        }
        com.google.gson.JsonObject raiz = com.google.gson.JsonParser.parseString(txt).getAsJsonObject();
        double[] peor = {Double.NaN};
        java.util.function.Consumer<com.google.gson.JsonArray>[] rec = new java.util.function.Consumer[1];
        rec[0] = lista -> {
            com.google.gson.JsonObject prisma = null;
            for (var h : lista) {
                var c = h.getAsJsonObject();
                var sh = c.getAsJsonObject("shape");
                var st = sh == null ? null : sh.getAsJsonObject("settings");
                var sz = st == null ? null : st.getAsJsonObject("size");
                if (sz != null && sz.has("z") && sz.get("x").getAsInt() == 8 && sz.get("y").getAsInt() == 10 && sz.get("z").getAsInt() == 8) {
                    prisma = c;
                }
            }
            for (var h : lista) {
                var c = h.getAsJsonObject();
                if (prisma != null && c.get("name").getAsString().startsWith("HS_PuntaBase")) {
                    var pp = prisma.getAsJsonObject("position");
                    var bp = c.getAsJsonObject("position");
                    double sep = Math.abs(pp.get("x").getAsDouble() - bp.get("x").getAsDouble())
                            + Math.abs(pp.get("y").getAsDouble() - bp.get("y").getAsDouble())
                            + Math.abs(pp.get("z").getAsDouble() - bp.get("z").getAsDouble());
                    var tip = c.getAsJsonArray("children").get(0).getAsJsonObject();
                    var cs = tip.getAsJsonObject("shape");
                    double est = cs.getAsJsonObject("stretch").get("y").getAsDouble();
                    int alto = cs.getAsJsonObject("settings").getAsJsonObject("size").get("y").getAsInt();
                    var po = tip.getAsJsonObject("position");
                    var q = tip.getAsJsonObject("orientation");
                    double qx = q.get("x").getAsDouble(), qy = q.get("y").getAsDouble(), qz = q.get("z").getAsDouble(), qw = q.get("w").getAsDouble();
                    double dx = 2 * (qx * qy - qw * qz), dy = 1 - 2 * (qx * qx + qz * qz), dz = 2 * (qy * qz + qw * qx);
                    double l = alto * est / 2 - vaciasBase(alto) * est;
                    double bx = po.get("x").getAsDouble() - dx * l, by = po.get("y").getAsDouble() - dy * l, bz = po.get("z").getAsDouble() - dz * l;
                    var pq = prisma.getAsJsonObject("orientation");
                    double x = pq.get("x").getAsDouble(), y = pq.get("y").getAsDouble(), z = pq.get("z").getAsDouble(), w = pq.get("w").getAsDouble();
                    double[][] r = {{1 - 2 * (y * y + z * z), 2 * (x * y - z * w), 2 * (x * z + y * w)},
                            {2 * (x * y + z * w), 1 - 2 * (x * x + z * z), 2 * (y * z - x * w)},
                            {2 * (x * z - y * w), 2 * (y * z + x * w), 1 - 2 * (x * x + y * y)}};
                    double lx = r[0][0] * bx + r[1][0] * by + r[2][0] * bz;
                    double ly = r[0][1] * bx + r[1][1] * by + r[2][1] * bz;
                    double lz = r[0][2] * bx + r[1][2] * by + r[2][2] * bz;
                    var psh = prisma.getAsJsonObject("shape");
                    var off = psh.getAsJsonObject("offset");
                    var sz = psh.getAsJsonObject("settings").getAsJsonObject("size");
                    double d = Math.max(Math.abs(lx - off.get("x").getAsDouble()) - sz.get("x").getAsDouble() / 2,
                            Math.max(Math.abs(ly - off.get("y").getAsDouble()) - sz.get("y").getAsDouble() / 2,
                                    Math.abs(lz - off.get("z").getAsDouble()) - sz.get("z").getAsDouble() / 2));
                    if (sep > 1e-3) {
                        d = 99;
                    }
                    peor[0] = Double.isNaN(peor[0]) ? d : Math.max(peor[0], d);
                }
                if (c.has("children")) {
                    rec[0].accept(c.getAsJsonArray("children"));
                }
            }
        };
        rec[0].accept(raiz.getAsJsonArray("nodes"));
        return peor[0];
    }

    static String recurso(String ruta) {
        try (java.io.InputStream in = Autoprueba.class.getClassLoader().getResourceAsStream(ruta)) {
            return in == null ? null : new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        } catch (Throwable t) {
            return null;
        }
    }

    static double[] extensionModelo(String ruta) {
        try (java.io.InputStream in = Autoprueba.class.getClassLoader().getResourceAsStream(ruta)) {
            if (in == null) {
                return null;
            }
            com.google.gson.JsonObject raiz = com.google.gson.JsonParser.parseReader(
                    new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
            double[] mm = {1e9, 1e9, 1e9, -1e9, -1e9, -1e9};
            for (com.google.gson.JsonElement n : raiz.getAsJsonArray("nodes")) {
                recorrer(n.getAsJsonObject(), new org.joml.Matrix3d(), new Vector3d(), mm);
            }
            return new double[] {mm[3] - mm[0], mm[4] - mm[1], mm[5] - mm[2]};
        } catch (Throwable t) {
            return null;
        }
    }

    private static Vector3d v3(com.google.gson.JsonObject o, String k, double def) {
        com.google.gson.JsonObject v = o.has(k) ? o.getAsJsonObject(k) : null;
        return v == null ? new Vector3d(def) : new Vector3d(v.get("x").getAsDouble(), v.get("y").getAsDouble(), v.get("z").getAsDouble());
    }

    private static void recorrer(com.google.gson.JsonObject n, org.joml.Matrix3d r, Vector3d t, double[] mm) {
        com.google.gson.JsonObject q = n.getAsJsonObject("orientation");
        org.joml.Matrix3d r2 = new org.joml.Matrix3d(r).mul(new org.joml.Matrix3d().set(new org.joml.Quaterniond(
                q.get("x").getAsDouble(), q.get("y").getAsDouble(), q.get("z").getAsDouble(), q.get("w").getAsDouble())));
        Vector3d t2 = new Vector3d(t).add(r.transform(v3(n, "position", 0)));
        com.google.gson.JsonObject sh = n.getAsJsonObject("shape");
        if (sh != null && "box".equals(sh.get("type").getAsString())) {
            Vector3d tam = v3(sh.getAsJsonObject("settings"), "size", 0);
            Vector3d est = v3(sh, "stretch", 1);
            Vector3d off = v3(sh, "offset", 0);
            for (int i = 0; i < 8; i++) {
                Vector3d c = new Vector3d(off).add(((i & 1) == 0 ? -0.5 : 0.5) * tam.x * est.x,
                        ((i & 2) == 0 ? -0.5 : 0.5) * tam.y * est.y, ((i & 4) == 0 ? -0.5 : 0.5) * tam.z * est.z);
                Vector3d w = r2.transform(c).add(t2);
                mm[0] = Math.min(mm[0], w.x); mm[1] = Math.min(mm[1], w.y); mm[2] = Math.min(mm[2], w.z);
                mm[3] = Math.max(mm[3], w.x); mm[4] = Math.max(mm[4], w.y); mm[5] = Math.max(mm[5], w.z);
            }
        }
        if (n.has("children")) {
            for (com.google.gson.JsonElement c : n.getAsJsonArray("children")) {
                recorrer(c.getAsJsonObject(), r2, t2, mm);
            }
        }
    }

    private static void pruebaMesa(World w, Store<EntityStore> store, Montones.Monton m, List<String> mal, Consumer<String> out) {
        UUID yo = UUID.randomUUID();
        int[] gastos = {0};
        Mesa.Inventario inv = new Mesa.Inventario() {
            @Override
            public boolean tiene(List<Mejoras.Material> coste) {
                return true;
            }

            @Override
            public boolean gastar(List<Mejoras.Material> coste) {
                gastos[0]++;
                return true;
            }
        };
        int bx = (int) Math.floor(m.centro.x) - 6, by = (int) Math.floor(m.centro.y), bz = (int) Math.floor(m.centro.z);
        double alc0 = Ajustes.alcanceDe(yo);
        Mesa.Sesion s = Mesa.abrir(yo, null, null, w, inv, new org.joml.Vector3i(bx, by, bz));
        try {
            if (s == null || s.gancho == null || !s.gancho.isValid()) {
                mal.add("la mesa no puso el gancho (" + Modelos.ultimoFallo + ")");
                return;
            }
            String vis = ganchoVisible(store, s);
            out.accept("[HS_TrenGancho] autoprueba mesa: gancho " + vis);
            if (!vis.startsWith("visible")) {
                mal.add("gancho de la mesa: " + vis);
            }
            int ef0 = Mesa.efectos;
            int piezas = s.piezas.size(), coste = Mejoras.siguiente(yo).coste().size();
            if (piezas != coste) {
                mal.add("la mesa puso " + piezas + " piezas de " + coste + " materiales (" + Modelos.ultimoFallo + ")");
                return;
            }
            int e0 = Mesa.entregadas;
            s.fase = Mesa.Fase.FIJA;
            Mesa.tocar(s, store);
            long t0 = s.autoDesde;
            if (t0 <= 0) {
                mal.add("el toque no empezo la mejora");
            }
            for (int k = 0; k <= 200 && s.autoDesde > 0; k++) {
                Mesa.auto(s, store, t0 + k * (long) Mesa.PASO_MS);
            }
            int nivel = Mejoras.nivel(yo);
            double alc1 = Ajustes.alcanceDe(yo);
            out.accept("[HS_TrenGancho] autoprueba mesa: " + piezas + " piezas, entregadas " + (Mesa.entregadas - e0) + ", gastos "
                    + gastos[0] + ", nivel " + nivel + ", alcance " + alc0 + " -> " + alc1 + ", siguientes piezas " + s.piezas.size());
            if (Mesa.entregadas - e0 != piezas || gastos[0] != 1) {
                mal.add("la mesa no recibio todas las piezas o no gasto los materiales");
            }
            if (nivel != 1 || !(alc1 > alc0)) {
                mal.add("la mesa no subio el nivel del gancho (nivel " + nivel + ", alcance " + alc0 + " -> " + alc1 + ")");
            }
            boolean hayParticulas = com.hypixel.hytale.server.core.asset.type.particle.config.ParticleSystem.getAssetMap()
                    .getAsset(Mesa.PARTICULAS_MEJORA) != null;
            out.accept("[HS_TrenGancho] autoprueba mesa: efecto de mejora " + (Mesa.efectos - ef0) + " (particulas "
                    + Mesa.PARTICULAS_MEJORA + " existe=" + hayParticulas + ", sonido " + Mesa.SONIDO_MEJORA + ") "
                    + Mesa.falloEfecto);
            if (Mesa.efectos - ef0 != 1 || !Mesa.falloEfecto.isEmpty() || !hayParticulas) {
                mal.add("sin efecto de mejora (" + Mesa.falloEfecto + ", particulas " + hayParticulas + ")");
            }
            com.hypixel.hytale.protocol.ServerCameraSettings cj =
                    Mesa.paqueteJugador(new Vector3d(0, 2, 0), 0, -90).cameraSettings;
            if (cj.attachedToType != com.hypixel.hytale.protocol.AttachedToType.LocalPlayer
                    || cj.positionType != com.hypixel.hytale.protocol.PositionType.AttachedToPlusOffset || cj.positionOffset == null) {
                mal.add("la camara del tren no va pegada al jugador");
            }
        } catch (Throwable t) {
            mal.add("excepcion en la mesa " + t);
            Bloques.aviso("[HS_TrenGancho] autoprueba mesa", t);
        } finally {
            if (s != null) {
                Mesa.terminar(s);
            }
            Mejoras.olvidar(yo);
        }
    }

    private static void fin(Store<EntityStore> store, Ref<EntityStore> maniqui, Montones.Monton m) {
        if (m.vivo()) {
            m.borrar();
        }
        if (maniqui != null && maniqui.isValid()) {
            store.removeEntity(maniqui, RemoveReason.REMOVE);
        }
        soltar();
    }

    private static volatile boolean avivando;

    private static void avivarZona(World w, int x0, int z0) {
        avivando = true;
        Runnable paso = new Runnable() {
            @Override
            public void run() {
                if (!avivando) {
                    return;
                }
                var cs = w.getChunkStore();
                for (int x = x0 - 16; x <= x0 + 32; x += 16) {
                    for (int z = z0 - 16; z <= z0 + 16; z += 16) {
                        for (int y = 0; y < 320; y += 32) {
                            Ref<ChunkStore> sec = cs.getChunkSectionReferenceAtBlock(x, y, z);
                            ChunkSection s = sec == null || !sec.isValid() ? null : cs.getStore().getComponent(sec, ChunkSection.getComponentType());
                            if (s != null) {
                                s.resetKeepAlive();
                                s.resetActiveTimer();
                            }
                        }
                        Ref<ChunkStore> c = cs.getChunkReference(ChunkUtil.indexChunkFromBlock(x, z));
                        WorldChunk wc = c == null || !c.isValid() ? null : cs.getStore().getComponent(c, WorldChunk.getComponentType());
                        if (wc != null) {
                            wc.resetKeepAlive();
                        }
                    }
                }
                RELOJ.schedule(() -> w.execute(this), 500, TimeUnit.MILLISECONDS);
            }
        };
        paso.run();
    }

    private static void soltar() {
        avivando = false;
        for (WorldChunk wc : FIJADOS) {
            wc.removeKeepLoaded();
        }
        FIJADOS.clear();
        CHUNKS.clear();
    }

    private static String fmt(Vector3d v) {
        return String.format("%.1f,%.1f,%.1f", v.x, v.y, v.z);
    }
}

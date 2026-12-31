package com.hubsocial.tren;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.math.vector.Rotation3f;
import com.hypixel.hytale.server.core.HytaleServer;
import com.hypixel.hytale.server.core.modules.entity.teleport.Teleport;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.Universe;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import org.joml.Vector3d;

final class Antesala {
    static final int Y0 = 280, R = 5, ALTO = 6;
    static final String SUELO = "Rock_Basalt_Brick", PARED = "Wood_Darkwood_Planks", LUZ = "Furniture_Lumberjack_Lantern";
    static final long MS_PASO = 100, ESPERA_MAX_LISTO = 2500, DESPEDIDA_MS = 2800;
    static final long DEMOLER_MS = 15_000;
    static final long ESPERA_PROGRESO = 15_000;
    static final String[] GUION = {
            T.r("hstren.antesala.guion1"),
            T.r("hstren.antesala.guion2"),
            T.r("hstren.antesala.guion3"),
            T.r("hstren.antesala.guion4")};
    static final String[] ESPERA = {
            T.r("hstren.antesala.espera1"),
            T.r("hstren.antesala.espera2"),
            T.r("hstren.antesala.espera3")};
    static final String ADIOS = T.r("hstren.antesala.adios");

    static final class Sala {
        final World w;
        final int x, z;
        int linea, espera;
        long listoDesde, salirEn;
        final long desde = System.currentTimeMillis();
        long avisoEn;
        ScheduledFuture<?> reloj;

        Sala(World w, int x, int z) {
            this.w = w;
            this.x = x;
            this.z = z;
        }

        Vector3d pies() {
            return new Vector3d(x + 0.5, Y0 + 1, z + 1.5);
        }

        Vector3d cubi() {
            return new Vector3d(x + 0.5, Y0 + 1.2, z - 1.5);
        }
    }

    static final Map<World, Sala> SALAS = new ConcurrentHashMap<>();
    static final Map<UUID, World> DENTRO = new ConcurrentHashMap<>();
    private static volatile boolean tren;

    private Antesala() {
    }

    static boolean dentro(UUID u) {
        return u != null && DENTRO.containsKey(u);
    }

    static void salir(UUID u) {
        if (u != null) {
            DENTRO.remove(u);
        }
    }

    static boolean enSala(World w, org.joml.Vector3i pos) {
        if (w == null || pos == null) {
            return false;
        }
        Sala s = SALAS.get(w);
        return s != null && Math.abs(pos.x - s.x) <= R && Math.abs(pos.z - s.z) <= R && pos.y >= Y0 && pos.y <= Y0 + ALTO;
    }

    static void cerrarTodas() {
        DENTRO.clear();
        for (Sala s : SALAS.values().toArray(new Sala[0])) {
            SALAS.remove(s.w, s);
            if (s.reloj != null) {
                s.reloj.cancel(false);
            }
            try {
                s.w.execute(() -> {
                    Cubi.quitar(s.w);
                    demoler(s);
                });
            } catch (Throwable ignorado) {
            }
        }
    }

    static void todos() {
        tren = false;
        for (PlayerRef pr : Universe.get().getPlayers()) {
            UUID wid = pr.getWorldUuid();
            World w = wid == null ? null : Universe.get().getWorld(wid);
            if (w != null) {
                w.execute(() -> entrar(pr, w));
            }
        }
    }

    static void entrar(PlayerRef pr, World w) {
        entrar(pr, w, 10);
    }

    private static void entrar(PlayerRef pr, World w, int reintentos) {
        try {
            Ref<EntityStore> ref = pr.getReference();
            if (ref == null || !ref.isValid() || Juego.PARTIDAS.containsKey(w)) {
                return;
            }
            if (tren && Partida.P.activo != null) {
                Partida.P.llevarAlTren(pr, null);
                return;
            }
            Sala s = SALAS.get(w);
            if (s == null) {
                var tc = ref.getStore().getComponent(ref, com.hypixel.hytale.server.core.modules.entity.component.TransformComponent.getComponentType());
                if (tc == null) {
                    return;
                }
                int cx = ((int) Math.floor(tc.getPosition().x) & ~31) + 16;
                int cz = ((int) Math.floor(tc.getPosition().z) & ~31) + 16;
                if (!construir(w, cx, cz)) {
                    if (reintentos > 0) {
                        w.getChunkStore().getChunkSectionReferenceAsync(Math.floorDiv(cx, 32), Math.floorDiv(Y0, 32), Math.floorDiv(cz, 32));
                        HytaleServer.get().getTaskScheduler().schedule(() -> {
                            try {
                                w.execute(() -> entrar(pr, w, reintentos - 1));
                            } catch (Throwable ignorado) {
                            }
                        }, 250, TimeUnit.MILLISECONDS);
                    }
                    return;
                }
                s = new Sala(w, cx, cz);
                SALAS.put(w, s);
                Sala sf = s;
                s.reloj = HytaleServer.get().getTaskScheduler().scheduleAtFixedRate(() -> {
                    try {
                        w.execute(() -> paso(sf));
                    } catch (Throwable ignorado) {
                        if (sf.reloj != null) {
                            sf.reloj.cancel(false);
                        }
                    }
                }, MS_PASO, MS_PASO, TimeUnit.MILLISECONDS);
                Cubi c = Cubi.de(w);
                c.fijo = s.cubi();
            }
            ref.getStore().putComponent(ref, Teleport.getComponentType(), Teleport.createForPlayer(w, s.pies(), new Rotation3f(0f, 0f, 0f)));
            DENTRO.put(pr.getUuid(), w);
            Objetivos.soltar(pr);
            Espacio.soltar(pr, ref);
        } catch (Throwable t) {
            Registro.R.log(Level.WARNING, "[OffTheRails] No se pudo llevar a " + pr.getUsername() + " a la antesala", t);
        }
    }

    private static boolean construir(World w, int cx, int cz) {
        if (!Bloques.cargado(w, cx, Y0, cz)) {
            return false;
        }
        Prefabs.Pieza p = Prefabs.pieza(Prefabs.ANTESALA);
        if (p != null) {
            for (int dx = -R; dx <= R; dx++) {
                for (int dz = -R; dz <= R; dz++) {
                    for (int y = 0; y <= ALTO; y++) {
                        Bloques.setPrefab(w, cx + dx, Y0 + y, cz + dz, 0);
                    }
                }
            }
            for (int i = 0; i < p.n; i++) {
                Bloques.setPrefab(w, cx + p.x[i], Y0 + p.y[i], cz + p.z[i], p.id[i], p.rot[i], p.fill[i]);
            }
            return true;
        }
        int suelo = Bloques.id(SUELO), pared = Bloques.id(PARED), luz = Bloques.id(LUZ);
        if (suelo == 0 || pared == 0) {
            return false;
        }
        for (int dx = -R; dx <= R; dx++) {
            for (int dz = -R; dz <= R; dz++) {
                boolean borde = Math.abs(dx) == R || Math.abs(dz) == R;
                Bloques.set(w, cx + dx, Y0, cz + dz, suelo);
                Bloques.set(w, cx + dx, Y0 + ALTO, cz + dz, suelo);
                for (int y = 1; y < ALTO; y++) {
                    Bloques.set(w, cx + dx, Y0 + y, cz + dz, borde ? pared : 0);
                }
            }
        }
        if (luz != 0) {
            for (int[] e : new int[][]{{-2, -2}, {2, -2}, {-2, 2}, {2, 2}}) {
                Bloques.set(w, cx + e[0], Y0 + 1, cz + e[1], luz);
            }
        }
        return true;
    }

    private static void paso(Sala s) {
        if (SALAS.get(s.w) != s) {
            return;
        }
        Cubi c = Cubi.de(s.w);
        c.fijo = s.cubi();
        c.paso(null);
        long ahora = System.currentTimeMillis();
        boolean hayAlguien = false;
        for (PlayerRef pr : s.w.getPlayerRefs()) {
            if (DENTRO.get(pr.getUuid()) == s.w) {
                hayAlguien = true;
                break;
            }
        }
        if (!hayAlguien) {
            DENTRO.values().removeIf(x -> x == s.w);
        }
        if (!hayAlguien && (s.listoDesde > 0 ? ahora - s.listoDesde > 2000 : ahora - s.desde > 5000)) {
            cerrar(s);
            return;
        }
        if (tren && s.listoDesde == 0) {
            s.listoDesde = ahora;
        }
        if (s.salirEn > 0) {
            if (ahora >= s.salirEn) {
                llevar(s);
            }
            return;
        }
        if (s.listoDesde > 0 && (!c.ocupado() || ahora - s.listoDesde > ESPERA_MAX_LISTO)) {
            c.decir(ADIOS, "GiroEntero");
            s.salirEn = ahora + DESPEDIDA_MS;
            return;
        }
        if (s.listoDesde == 0 && ahora - s.desde > ESPERA_PROGRESO && ahora >= s.avisoEn) {
            s.avisoEn = ahora + 6000;
            for (PlayerRef pr : s.w.getPlayerRefs()) {
                if (DENTRO.get(pr.getUuid()) == s.w) {
                    Juego.titulo(pr, T.r("hstren.titulo.preparandoMundo"), T.r("hstren.titulo.preparandoMundo.sub", "progreso", Anclas.progreso), false);
                }
            }
        }
        if (c.ocupado()) {
            return;
        }
        if (s.linea < GUION.length) {
            c.decir(GUION[s.linea], s.linea == 0 ? "Aparecer" : s.linea % 2 == 0 ? "Inclinar" : "Pensar");
            s.linea++;
        } else if (s.listoDesde == 0) {
            c.decir(ESPERA[s.espera++ % ESPERA.length], "Pensar");
        }
    }

    static boolean pulsar(World w, PlayerRef pr) {
        Sala s = SALAS.get(w);
        if (s == null) {
            return false;
        }
        if (s.listoDesde > 0) {
            if (s.salirEn == 0) {
                Cubi.de(w).decir(ADIOS, "GiroEntero");
            }
            s.salirEn = System.currentTimeMillis() + 900;
        } else {
            Cubi.de(w).pulsado();
        }
        return true;
    }

    static void listo() {
        tren = true;
    }

    private static void llevar(Sala s) {
        Partida pa = Partida.P;
        for (PlayerRef pr : s.w.getPlayerRefs()) {
            if (DENTRO.remove(pr.getUuid(), s.w)) {
                pa.llevarAlTren(pr, null);
            }
        }
        DENTRO.values().removeIf(x -> x == s.w);
        cerrar(s);
    }

    private static void cerrar(Sala s) {
        SALAS.remove(s.w, s);
        if (s.reloj != null) {
            s.reloj.cancel(false);
        }
        Cubi.quitar(s.w);
        HytaleServer.get().getTaskScheduler().schedule(() -> {
            try {
                s.w.execute(() -> demoler(s));
            } catch (Throwable ignorado) {
            }
        }, DEMOLER_MS, TimeUnit.MILLISECONDS);
    }

    private static void demoler(Sala s) {
        Sala actual = SALAS.get(s.w);
        if (actual != null && actual.x == s.x && actual.z == s.z) {
            return;
        }
        var st = s.w.getEntityStore().getStore();
        for (PlayerRef pr : s.w.getPlayerRefs()) {
            Ref<EntityStore> ref = pr.getReference();
            var tc = ref == null || !ref.isValid() ? null : st.getComponent(ref,
                    com.hypixel.hytale.server.core.modules.entity.component.TransformComponent.getComponentType());
            if (tc != null && Math.abs(tc.getPosition().x - s.x - 0.5) <= R + 2 && Math.abs(tc.getPosition().z - s.z - 0.5) <= R + 2
                    && tc.getPosition().y >= Y0 - 3 && tc.getPosition().y <= Y0 + ALTO + 2) {
                return;
            }
        }
        if (!Bloques.cargado(s.w, s.x, Y0, s.z)) {
            return;
        }
        for (int dx = -R; dx <= R; dx++) {
            for (int dz = -R; dz <= R; dz++) {
                for (int y = 0; y <= ALTO; y++) {
                    Bloques.setPrefab(s.w, s.x + dx, Y0 + y, s.z + dz, 0);
                }
            }
        }
    }
}

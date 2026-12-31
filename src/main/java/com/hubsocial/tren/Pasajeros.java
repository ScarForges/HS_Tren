package com.hubsocial.tren;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.math.vector.Rotation3f;
import com.hypixel.hytale.protocol.ChangeVelocityType;
import com.hypixel.hytale.protocol.MovementStates;
import com.hypixel.hytale.server.core.entity.movement.MovementStatesComponent;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.modules.entity.damage.DeathComponent;
import com.hypixel.hytale.server.core.modules.entity.teleport.Teleport;
import com.hypixel.hytale.server.core.modules.physics.component.Velocity;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import org.joml.Vector3d;

final class Pasajeros {
    private static final Registro LOG = Registro.R;
    static final double EMPUJE = 1.12, EMPUJE_ESPACIO = 1.22;
    static final double V_MIN = 0.8;
    static final double SUELO_MIN_S = 0.2;
    static final double ESCALERA_ENTRE_S = 1.2;
    static final int[][] ESTRIBOS = {{0}, {2}, {2, -18}, {2, -18, -38}, {2, -18, -38, -54}};
    static final double CAIDO_SUELO_S = 0.25, CAIDO_AIRE_S = 0.6;
    static final double ALCANCE_LADO = 3.5, ALCANCE_COLA = 14;
    static final double BAJO_GRUA = 2.5;
    static final double ESTRIBO_X = 1.3, ESTRIBO_Z = 1.7;
    static volatile boolean activo = true;

    private static final class Estado {
        boolean suelo;
        double enSuelo;
        double escaleraSig;
        double reloj;
        double caido;
        double fuera;
    }

    private static final Map<UUID, Estado> ESTADOS = new ConcurrentHashMap<>();
    static volatile int empujones, subidas;
    private static boolean aviso;

    private Pasajeros() {
    }

    static void tick(Juego j, Store<EntityStore> st, Vector3d piv, double vx, double vz, float dt) {
        if (!activo || j.retirado) {
            return;
        }
        try {
            for (PlayerRef pr : j.mundo.getPlayerRefs()) {
                Ref<EntityStore> ref = pr.getReference();
                if (ref == null || !ref.isValid() || ref.getStore() != st || st.getComponent(ref, DeathComponent.getComponentType()) != null) {
                    continue;
                }
                MovementStatesComponent mc = st.getComponent(ref, MovementStatesComponent.getComponentType());
                TransformComponent tc = st.getComponent(ref, TransformComponent.getComponentType());
                MovementStates s = mc == null ? null : mc.getMovementStates();
                if (s == null || tc == null) {
                    continue;
                }
                Estado e = ESTADOS.computeIfAbsent(pr.getUuid(), k -> new Estado());
                e.reloj += dt;
                Vector3d q = tc.getPosition();
                Vector3d l = Vagones.aLocal(j.tren, piv, q);
                double lx = l.x + Diseno.PIVOTE_X, ly = l.y + Diseno.PIVOTE_Y, lz = l.z + Diseno.PIVOTE_Z;
                boolean libre = !s.flying && !s.gliding && !s.mounting && !s.sitting && !s.passenger && !s.swimming && !s.inFluid
                        && !s.sleeping;
                boolean aBordo = Diseno.encima(lx, ly, lz);
                boolean escalera = false;
                boolean marcha = Math.hypot(vx, vz) > V_MIN;
                boolean puede = !s.flying && !s.gliding && !s.mounting && !s.sitting && !s.passenger && !s.sleeping && !Cinematica.activa
                        && !Nave.pilotando(pr.getUuid()) && !Serpiente.encimaTrozo(piv, q);
                e.caido = puede && marcha && caido(lx, ly, lz) ? e.caido + dt : 0;
                double fuera = Math.max(Math.abs(lz - Diseno.PIVOTE_Z), Diseno.PIVOTE_X + Fases.actual().x0 - lx + 4.5);
                boolean seAcerca = fuera < e.fuera - 0.5 * dt;
                e.fuera = fuera;
                boolean pide = e.caido >= (s.onGround || s.inFluid || s.swimming ? CAIDO_SUELO_S : CAIDO_AIRE_S)
                        || puede && !marcha && seAcerca && enEstribo(lx, ly, lz);
                if (pide && e.reloj >= e.escaleraSig) {
                    int[] destino = arriba(lx, lz);
                    if (destino != null) {
                        subidas++;
                        escalera = true;
                        e.escaleraSig = e.reloj + ESCALERA_ENTRE_S;
                        e.caido = 0;
                        double rx = destino[0] + 0.5 - Diseno.PIVOTE_X, rz = destino[1] + 0.5 - Diseno.PIVOTE_Z;
                        Rotation3f giro = tc.getRotation() == null ? new Rotation3f(0f, 0f, 0f) : new Rotation3f(tc.getRotation());
                        j.mundo.execute(() -> subir(j, ref, rx, 0, rz, giro));
                    }
                }
                if (s.onGround) {
                    e.enSuelo = e.suelo ? e.enSuelo + dt : dt;
                } else if (!escalera && e.suelo && aBordo && libre && !s.climbing && e.enSuelo >= SUELO_MIN_S && marcha
                        && (s.jumping || s.falling || s.fallingFar)) {
                    double k = Tramos.zona(j.tramo) == 3 ? EMPUJE_ESPACIO : EMPUJE;
                    Vector3d imp = new Vector3d(vx * k, 0, vz * k);
                    j.mundo.execute(() -> empujar(ref, imp));
                    empujones++;
                }
                e.suelo = s.onGround && aBordo && !escalera;
            }
        } catch (Throwable fallo) {
            if (!aviso) {
                aviso = true;
                LOG.log(Level.WARNING, "[OffTheRails] Pasajeros: fallo (se sigue)", fallo);
            }
        }
    }

    static void olvidar(UUID u) {
        ESTADOS.remove(u);
    }

    static void olvidarTodos() {
        ESTADOS.clear();
    }

    private static void empujar(Ref<EntityStore> ref, Vector3d imp) {
        if (!ref.isValid() || !Double.isFinite(imp.x) || !Double.isFinite(imp.z)) {
            return;
        }
        Store<EntityStore> st = ref.getStore();
        if (st.getComponent(ref, DeathComponent.getComponentType()) != null) {
            return;
        }
        MovementStatesComponent mc = st.getComponent(ref, MovementStatesComponent.getComponentType());
        if (mc != null && mc.getMovementStates() != null && mc.getMovementStates().onGround) {
            return;
        }
        Velocity v = st.getComponent(ref, Velocity.getComponentType());
        if (v != null) {
            v.addInstruction(imp, null, ChangeVelocityType.Add);
        }
    }

    private static void subir(Juego j, Ref<EntityStore> ref, double rx, double ry, double rz, Rotation3f giro) {
        if (!ref.isValid() || !j.tren.portador.isValid()) {
            return;
        }
        Store<EntityStore> st = ref.getStore();
        if (st.getComponent(ref, DeathComponent.getComponentType()) != null) {
            return;
        }
        TransformComponent t = st.getComponent(j.tren.portador, TransformComponent.getComponentType());
        if (t == null) {
            return;
        }
        Vector3d destino = Vagones.enTren(j.tren, t.getPosition(), rx, ry + 0.05, rz).add(j.tren.velocidad * 0.06, 0, 0);
        st.putComponent(ref, Teleport.getComponentType(), Teleport.createForPlayer(destino, giro));
        Aros.a3(j, Escena.CINE + "T_Trepa", destino, 0.8f, 1f);
    }

    static boolean caido(double lx, double ly, double lz) {
        Fases.Fase f = Fases.actual();
        double x = lx - Diseno.PIVOTE_X;
        if (ly > Diseno.SUELO - 0.8 || ly < Diseno.SUELO - 12 || lz < Diseno.Z0 - ALCANCE_LADO || lz > Diseno.Z1 + 1 + ALCANCE_LADO) {
            return false;
        }
        return x <= f.x1 + 1 && (x >= f.x0 || x >= f.x0 - ALCANCE_COLA && ly <= Diseno.SUELO - BAJO_GRUA);
    }

    static boolean enEstribo(double lx, double ly, double lz) {
        if (ly > Diseno.SUELO - 0.8 || ly < Diseno.SUELO - 6) {
            return false;
        }
        Fases.Fase f = Fases.actual();
        double x = lx - Diseno.PIVOTE_X, z = Math.abs(lz - Diseno.PIVOTE_Z), medio = (Diseno.Z1 + 1 - Diseno.Z0) / 2.0;
        if (x <= f.x0 && x >= f.x0 - ESTRIBO_Z && z <= ESTRIBO_X) {
            return true;
        }
        for (int e : ESTRIBOS[f.n - 1]) {
            if (Math.abs(x - e - 0.5) <= ESTRIBO_X && z >= medio - 0.5 && z <= medio + ESTRIBO_Z) {
                return true;
            }
        }
        return false;
    }

    static int[] arriba(double lx, double lz) {
        Llegada.Mapa m = Llegada.mapa();
        double[] sp = m.fase.spawn;
        int[] s = m.cerca(Diseno.PIVOTE_X + sp[0], Diseno.PIVOTE_Z + sp[2]);
        if (s == null) {
            return null;
        }
        int[][] d = m.distancias(s[0], s[1], null);
        int[] mejor = null;
        double md = Double.MAX_VALUE;
        for (int i = 0; i < m.n; i++) {
            for (int k = 1; k < Llegada.Mapa.ANCHO - 1; k++) {
                double q = Math.abs(m.x0 + i + 0.5 - lx) + 0.5 * Math.abs(Diseno.Z0 + k + 0.5 - lz);
                if (d[i][k] >= 0 && q < md) {
                    md = q;
                    mejor = new int[]{m.x0 + i, Diseno.Z0 + k};
                }
            }
        }
        return mejor;
    }
}

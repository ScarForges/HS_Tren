package com.hubsocial.tren;

import com.hypixel.hytale.component.ArchetypeChunk;
import com.hypixel.hytale.component.CommandBuffer;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.component.SystemGroup;
import com.hypixel.hytale.component.query.Query;
import com.hypixel.hytale.server.core.asset.type.camera.CameraEffect;
import com.hypixel.hytale.server.core.modules.entity.damage.Damage;
import com.hypixel.hytale.server.core.modules.entity.damage.DamageCause;
import com.hypixel.hytale.server.core.modules.entity.damage.DamageEventSystem;
import com.hypixel.hytale.server.core.modules.entity.damage.DamageModule;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import java.util.logging.Level;
import org.joml.Vector3d;

final class VidaTren {
    private static final Registro LOG = Registro.R;
    static final double MAX = 100;
    static final int VIDAS = NaveHud.VIDAS;
    static final double FACTOR = 0.8, DANO_MIN = 4, DANO_MAX = 30;
    static final double INVULNERABLE_GOLPE = 0.6, INVULNERABLE_VIDA = 3.0, DESTELLO = 0.2;
    static final String S_GOLPE = "SFX_Gobliterator_Rocket_Barrage_Explosion", P_GOLPE = "Explosion_Small", P_CAE = "Explosion_Medium";
    static volatile boolean activo = true;
    static volatile int golpes, caidas, anulados;

    private final Juego j;
    private double vida = MAX;
    private int vidas = VIDAS;
    private int recibidos, perdidas;
    private double invulnerableHasta, destelloHasta, esquivaHasta;
    static volatile int esquivados;
    private boolean perdida;

    VidaTren(Juego j) {
        this.j = j;
    }

    private static double ahora() {
        return System.nanoTime() / 1e9;
    }

    double vida() {
        return vida;
    }

    int vidas() {
        return vidas;
    }

    int recibidos() {
        return recibidos;
    }

    int perdidas() {
        return perdidas;
    }

    void curar(double d) {
        if (!perdida && vida > 0) {
            vida = Math.min(MAX, vida + d);
        }
    }

    double frac() {
        return Math.max(0, Math.min(1, vida / MAX));
    }

    boolean destello() {
        return ahora() < destelloHasta;
    }

    boolean respiro() {
        return ahora() < invulnerableHasta && vida >= MAX;
    }

    void golpe(double dano) {
        if (!activo || perdida || j.retirado || !Nave.modo(j) || dano <= 0) {
            return;
        }
        double t = ahora();
        if (t < invulnerableHasta) {
            return;
        }
        if (t < esquivaHasta) {
            esquivados++;
            return;
        }
        double d = Math.max(DANO_MIN, Math.min(DANO_MAX, dano * FACTOR * Enlace.multDanoTren));
        vida = Math.max(0, vida - d);
        invulnerableHasta = t + INVULNERABLE_GOLPE;
        destelloHasta = t + DESTELLO;
        golpes++;
        recibidos++;
        Vector3d c = cabina();
        if (c != null) {
            Efectos.fx(j.mundo, P_GOLPE, c, 1.2f);
        }
        temblor(d >= 15 ? "Impact_Strong" : "Impact");
        Escena.suena(j, "Golpe", (float) Math.min(1, 0.7 + d * 0.02), (float) Math.max(0.85, 1.1 - d * 0.01));
        Vagones.sacudir(j.tren, 0.03 + d * 0.004);
        avisoDano(c, (float) d);
        if (vida <= 0) {
            caer();
        }
    }

    void esquivar(double s) {
        esquivaHasta = Math.max(esquivaHasta, ahora() + s);
    }

    boolean esquivando() {
        return ahora() < esquivaHasta;
    }

    void golpeTren(double d) {
        golpe(d / FACTOR);
    }

    private void caer() {
        caidas++;
        perdidas++;
        vidas = Math.max(0, vidas - 1);
        Vector3d p = j.ultimaPos;
        if (p != null) {
            Fases.Fase f = Fases.actual();
            for (int i = 0; i < 4; i++) {
                double x = p.x + f.x0 + (f.x1 - f.x0) * (i + 0.5) / 4.0;
                Efectos.fx(j.mundo, P_CAE, new Vector3d(x, p.y + 2, p.z), 1.6f);
            }
        }
        Escena.suena(j, "Cae_Vida", 1f, 1f);
        Nave.voltereta(caidas % 2 == 0 ? 1 : -1);
        temblor("Impact_Strong");
        if (vidas <= 0) {
            perdida = true;
            LOG.log(Level.INFO, "[HS_Tren] El tren ha caido sin vidas: derrota");
            Partida.P.derrota(T.r("hstren.derrota.tren"));
            return;
        }
        vida = MAX;
        invulnerableHasta = ahora() + INVULNERABLE_VIDA;
        boolean jefe = j.estado == Juego.Estado.JEFE && j.jefe.activo();
        String sub = vidas == 1 ? T.r(jefe ? "hstren.vida.ultima.jefe" : "hstren.vida.ultima")
                : T.r(jefe ? "hstren.vida.quedan.jefe" : "hstren.vida.quedan", "n", vidas);
        j.titularTodos(T.r("hstren.vida.caido"), sub);
        if (jefe) {
            j.jefe.reintentarFase();
        }
        GlobosGoblin.despejar(j);
        Acoso.despejar(j);
        j.asaltos.limpiar();
        j.momentos.limpiar();
        LOG.log(Level.INFO, "[HS_Tren] El tren ha caido: quedan " + vidas + " vidas");
    }

    private Vector3d cabina() {
        Vector3d p = j.ultimaPos;
        return p == null ? null : new Vector3d(p.x + Aros.xCabeza(), p.y + 2.5, p.z);
    }

    private void avisoDano(Vector3d donde, float cuanto) {
        try {
            com.hypixel.hytale.server.core.modules.entity.damage.DamageCause causa =
                    com.hypixel.hytale.server.core.modules.entity.damage.DamageCause.getAssetMap().getAsset("Physical");
            if (causa == null || donde == null) {
                return;
            }
            for (PlayerRef pr : j.mundo.getPlayerRefs()) {
                if (Nave.pilotando(pr.getUuid())) {
                    pr.getPacketHandler().writeNoCache(new com.hypixel.hytale.protocol.packets.player.DamageInfo(
                            new com.hypixel.hytale.protocol.Vector3d(donde.x, donde.y, donde.z), cuanto, causa.toPacket()));
                }
            }
        } catch (Throwable sinDestello) {
            Entidades.aviso1("destello-vida", "Sin destello de daño: " + sinDestello);
        }
    }

    private void temblor(String id) {
        try {
            CameraEffect cam = CameraEffect.getAssetMap().getAsset(id);
            if (cam == null) {
                return;
            }
            for (PlayerRef pr : j.mundo.getPlayerRefs()) {
                if (Nave.pilotando(pr.getUuid())) {
                    pr.getPacketHandler().writeNoCache(cam.createCameraShakePacket());
                }
            }
        } catch (Throwable sinTemblor) {
            Entidades.aviso1("temblor-vida", "Sin temblor de camara: " + sinTemblor);
        }
    }

    String resumen() {
        return (activo ? "on" : "off") + "; vida " + Math.round(vida) + "/" + (int) MAX + ", vidas " + vidas + "/" + VIDAS
                + (perdida ? " (perdida)" : "") + "; golpes " + golpes + ", caidas " + caidas + ", esquivados " + esquivados + ", daño anulado a jugadores "
                + anulados;
    }

    void llenar() {
        vida = MAX;
        vidas = VIDAS;
        perdida = false;
    }

    void forzarCaida() {
        invulnerableHasta = 0;
        vida = 0;
        caer();
    }

    static final class Inmortal extends DamageEventSystem {
        @Override
        public SystemGroup<EntityStore> getGroup() {
            return DamageModule.get().getFilterDamageGroup();
        }

        @Override
        @SuppressWarnings({"rawtypes", "unchecked"})
        public Query<EntityStore> getQuery() {
            return Query.and(new Query[]{PlayerRef.getComponentType()});
        }

        @Override
        public void handle(int i, ArchetypeChunk<EntityStore> chunk, Store<EntityStore> st, CommandBuffer<EntityStore> cb, Damage d) {
            try {
                if (d == null || d.isCancelled()) {
                    return;
                }
                World w = st.getExternalData().getWorld();
                Juego j = w == null ? null : Juego.PARTIDAS.get(w);
                if (j == null || j.retirado || !Nave.modo(j)) {
                    return;
                }
                d.setCancelled(true);
                anulados++;
                DamageCause c = d.getCause();
                if (c != null && (c.isOrInherits(DamageCause.FALL) || c.isOrInherits(DamageCause.DROWNING)
                        || c.isOrInherits(DamageCause.SUFFOCATION) || c.isOrInherits(DamageCause.OUT_OF_WORLD)
                        || c.isOrInherits(DamageCause.COMMAND) || c.isOrInherits(DamageCause.ENVIRONMENT))) {
                    return;
                }
                if (d.getSource() instanceof Damage.EntitySource es) {
                    Ref<EntityStore> r = es.getRef();
                    if (r != null && r.isValid() && r.getStore() == st && st.getComponent(r, PlayerRef.getComponentType()) != null) {
                        return;
                    }
                }
                double dano = d.getAmount();
                if (dano > 0) {
                    w.execute(() -> j.vidaTren.golpe(dano));
                }
            } catch (Throwable fallo) {
                Entidades.aviso1("inmortal", "Filtro de daño de la nave: " + fallo);
            }
        }
    }
}

package com.hubsocial.tren.gancho;

import com.hypixel.hytale.component.ArchetypeChunk;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.server.core.event.events.ecs.UseBlockEvent;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import org.joml.Vector3d;

final class MesaTren {
    static final String BLOQUE = "HS_Gancho_MesaTren", LADO = "HS_Gancho_MesaTren_Lado";
    static volatile int CELDA_X = -1, CELDA_Z = -1;

    static volatile int compras, rechazos;

    private MesaTren() {
    }

    static String comprar(MejorasTren.Rama r, Mesa.Inventario inv, boolean guardar) {
        if (!r.activa()) {
            rechazos++;
            return "[Tren] " + Pulido.conTilde(r.nombre()) + ": próximamente";
        }
        Mejoras.Nivel sig = MejorasTren.siguiente(r);
        if (sig == null) {
            return "[Tren] " + Pulido.conTilde(r.nombre()) + " ya está al máximo";
        }
        if (!MejorasTren.abierta(r)) {
            rechazos++;
            return "[Tren] " + Pulido.conTilde(r.nombre()) + " " + (MejorasTren.nivel(r) + 1) + ": " + T.es(MejorasTren.cuando(r));
        }
        java.util.List<Mejoras.Material> coste = MejorasTren.costePaso(r);
        if (inv == null || !inv.tiene(coste)) {
            rechazos++;
            return "[Tren] " + Pulido.conTilde(r.nombre()) + ": aún te falta material";
        }
        if (!Ajustes.sabotaje() && !inv.gastar(coste)) {
            rechazos++;
            return "[Tren] " + Pulido.conTilde(r.nombre()) + ": aún te falta material";
        }
        boolean rango = MejorasTren.darPaso(r, guardar);
        compras++;
        if (!rango) {
            return "[Tren] " + Pulido.conTilde(r.nombre()) + " " + (MejorasTren.nivel(r) + 1) + ": paso " + MejorasTren.paso(r) + " de "
                    + MejorasTren.PASOS;
        }
        Bloques.log("[HS_TrenGancho] mesa del tren: " + r.nombre() + " nivel " + MejorasTren.nivel(r) + " (" + sig.nombre() + ")");
        return "[Tren] ¡" + Pulido.conTilde(r.nombre()) + " " + MejorasTren.nivel(r) + "! " + sig.nombre();
    }

    static void alUsar(ArchetypeChunk<EntityStore> ch, int i, Store<EntityStore> st, UseBlockEvent.Pre ev) {
        ev.setCancelled(true);
        PlayerRef pr = ch.getComponent(i, PlayerRef.getComponentType());
        if (pr == null) {
            return;
        }
        World w = st.getExternalData().getWorld();
        w.execute(() -> {
            Yunque.alYunque(w, pr);
            try {
                alUsarFx(w);
            } catch (Throwable t) {
                Pulido.aviso1("mesatren-uso", "Mesa del tren (uso): " + t);
            }
        });
    }

    private static final java.util.Map<World, String> VISTA = java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());
    private static volatile long ultimoUso, ultimaChispaUso;
    private static volatile int rachaUso;

    private static double azar(double a, double b) {
        return java.util.concurrent.ThreadLocalRandom.current().nextDouble(a, b);
    }

    private static void sonidoVar(Store<EntityStore> st, String id, Vector3d p, float vol, float tono) {
        int i = Pulido.sonido(id);
        if (i < 0 || p == null) {
            return;
        }
        try {
            com.hypixel.hytale.server.core.universe.world.SoundUtil.playSoundEvent3d(i,
                    com.hypixel.hytale.protocol.SoundCategory.SFX, p.x, p.y, p.z, vol, tono, st);
        } catch (Throwable t) {
            Pulido.sonido3d(st, id, p);
        }
    }

    private static Vector3d en(Vector3d c, double x, double y, double z) {
        return new Vector3d(c).add(x, y, z);
    }

    private static void alUsarFx(World w) {
        Store<EntityStore> st = w.getEntityStore().getStore();
        Vector3d e = st.isProcessing() ? null : TrenMesa.esquinaMesaTren(w);
        if (e == null) {
            return;
        }
        Vector3d c = en(e, 0.5, 0, 0.5);
        long ahora = System.nanoTime() / 1_000_000L;
        rachaUso = ahora - ultimoUso < 1500 ? Math.min(rachaUso + 1, 8) : 0;
        ultimoUso = ahora;
        if (ahora - ultimaChispaUso > 350) {
            ultimaChispaUso = ahora;
            Pulido.particulas(st, Pulido.FX_CHISPAS, en(c, azar(-0.5, 0.5), 0.95, azar(-0.2, 0.2)));
        }
        if (!Yunque.activa()) {
            sonidoVar(st, Pulido.SND_ABRIR_TREN, en(c, 0, 0.8, 0), 0.7f, (float) (0.95 + 0.03 * rachaUso + azar(-0.04, 0.04)));
        }
    }

    static void vivir(World w, Object tren) {
        if (w == null || tren == null || CELDA_X < 0) {
            return;
        }
        Store<EntityStore> st = w.getEntityStore().getStore();
        if (st.isProcessing()) {
            return;
        }
        int id = TrenMesa.mesaTrenEnTren(tren);
        String clave = id == 0 ? null : CELDA_X + "," + CELDA_Z + "#" + id;
        String antes = clave == null ? VISTA.remove(w) : VISTA.put(w, clave);
        if (clave == null) {
            return;
        }
        Vector3d e = TrenMesa.esquinaMesaTren(w);
        if (e == null) {
            return;
        }
        Vector3d c = en(e, 0.5, 0, 0.5);
        if (!clave.equals(antes)) {
            aparecer(st, c);
            return;
        }
        if (Yunque.activa()) {
            return;
        }
        double r = azar(0, 1);
        if (r < 0.30) {
            Pulido.particulas(st, "Smoke_Black", en(c, azar(-0.7, 0.7), 1.0, azar(-0.2, 0.2)));
        }
        if (r > 0.88) {
            Pulido.particulas(st, Pulido.FX_CHISPAS, en(c, azar(-0.6, 0.6), 0.95, azar(-0.2, 0.2)));
            sonidoVar(st, Pulido.SND_ENCAJE, en(c, 0, 0.9, 0), 0.12f, (float) (0.95 + azar(-0.1, 0.15)));
        }
    }

    private static void aparecer(Store<EntityStore> st, Vector3d c) {
        Pulido.particulas(st, "Block_Land_Hard_Dust", en(c, 0, 0.1, 0));
        for (int i = 0; i < 4; i++) {
            double sx = i % 2 == 0 ? -1 : 1, sz = i < 2 ? -1 : 1;
            Pulido.particulas(st, "Seed_Place_Dust", en(c, sx * 0.95, 0.12, sz * 0.35));
        }
        Pulido.particulas(st, "Block_Build_Generic_Dust", en(c, 0, 0.55, 0));
        Pulido.particulas(st, Pulido.FX_ENCAJE, en(c, 0, 0.95, 0));
        Pulido.particulas(st, Pulido.FX_CHISPAS, en(c, azar(-0.4, 0.4), 1.0, 0));
        sonidoVar(st, Pulido.SND_ENCAJE, en(c, 0, 0.8, 0), 0.8f, (float) (0.8 + azar(-0.04, 0.04)));
        sonidoVar(st, Pulido.SND_COGER, en(c, 0, 0.3, 0), 0.5f, (float) (0.9 + azar(-0.05, 0.05)));
    }
}

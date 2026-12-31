package com.hubsocial.tren.gancho;

import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.component.system.tick.TickingSystem;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

final class SistemaGancho extends TickingSystem<EntityStore> {
    private static final class Pend {
        double dt, seg;
        boolean encolado;
    }

    private final Map<World, Pend> pend = new ConcurrentHashMap<>();
    private boolean avisado;
    private static volatile long ultimaPurga;

    @Override
    public void tick(float dt, int systemIndex, Store<EntityStore> store) {
        World w = store.getExternalData().getWorld();
        try {
            Mesa.seguirPortadores(store);
        } catch (Throwable fallo) {
            if (!avisado) {
                avisado = true;
                Bloques.aviso("[HS_TrenGancho] Fallo al pegar la mesa al tren", fallo);
            }
        }
        try {
            Gancho.tickPropio(store, dt);
        } catch (Throwable fallo) {
            if (!avisado) {
                avisado = true;
                Bloques.aviso("[HS_TrenGancho] Fallo al mover el gancho", fallo);
            }
        }
        Pend p = pend.computeIfAbsent(w, k -> new Pend());
        synchronized (p) {
            p.dt += dt;
            p.seg += dt;
            if (p.encolado) {
                return;
            }
            p.encolado = true;
        }
        w.execute(() -> {
            double paso;
            boolean segundo;
            double seg;
            synchronized (p) {
                paso = p.dt;
                seg = p.seg;
                segundo = p.seg >= 1.0;
                if (segundo) {
                    p.seg = 0;
                }
                p.dt = 0;
                p.encolado = false;
            }
            try {
                Gancho.procesar(w, paso);
                Cajas.mover(w, paso);
                Yunque.procesar(w, paso);
                Mapa.procesar(w, paso);
                Eleccion.procesar(w, paso);
                Inventos.procesar(w, paso);
                GuiaMejoras.procesar(w, paso, segundo);
                if (segundo) {
                    AccesoTren.Estado t = AccesoTren.de(w);
                    if (t != null) {
                        Montones.alPaso(w, t);
                        Cajas.alSegundo(w, t, seg);
                        TrenMesa.pedirCaldera(TrenMesa.trenDe(w));
                        Combustible.alSegundo(w, seg);
                        Eleccion.alSegundo(w, t);
                        Mapa.alSegundo();
                        Grua.alSegundo(w, t, seg);
                        TrenCubi.ventajas(MejorasTren.nivel(MejorasTren.MIRADOR), MejorasTren.nivel(MejorasTren.CARGA));
                        if (Mapa.tramo() < 6 && !Boolean.TRUE.equals(Inventos.tren("cine", w))
                                && Inventos.tren("encargosPartida", w) instanceof Integer enc) {
                            int faseActual = Inventos.tren("sitios") instanceof double[] s && s.length > 0 ? (int) Math.round(s[0]) : 1;
                            int yaConstruido = Math.max(0, faseActual - 1);
                            int meta = Math.max(enc, yaConstruido);
                            int antes = MejorasTren.nivel(MejorasTren.VAGONES);
                            if (MejorasTren.vagonDelEncargo(meta) && antes + 1 > yaConstruido) {
                                Inventos.estrenar(w, MejorasTren.VAGONES);
                            }
                        }
                        TrenCubi.vagones(MejorasTren.nivel(MejorasTren.VAGONES));
                        Yunque.alSegundo(w, System.nanoTime() / 1e9);
                        RotulosTren.alSegundo();
                    } else {
                        Montones.finDePartida(w);
                        Cajas.finDePartida(w);
                        Grua.finDePartida(w);
                    }
                    MejoraHud.refrescar(w, t != null);
                    CombustibleHud.refrescar(w, t != null);
                    Gancho.repartirPendientes(w);
                    long ahora = System.nanoTime();
                    if (ahora - ultimaPurga > 5_000_000_000L) {
                        ultimaPurga = ahora;
                        Gancho.purgarMundos();
                        pend.keySet().removeIf(Gancho::muerto);
                        Yunque.purgar(Gancho::muerto);
                        Mapa.purgar(Gancho::muerto);
                        Eleccion.purgar(Gancho::muerto);
                        Inventos.purgar(Gancho::muerto);
                    }
                }
            } catch (Throwable fallo) {
                if (!avisado) {
                    avisado = true;
                    Bloques.aviso("[HS_TrenGancho] Fallo en el tick del gancho", fallo);
                }
            }
        });
    }
}

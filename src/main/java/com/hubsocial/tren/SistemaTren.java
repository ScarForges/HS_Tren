package com.hubsocial.tren;

import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.component.system.tick.TickingSystem;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import java.util.logging.Level;
import org.joml.Vector3d;

final class SistemaTren extends TickingSystem<EntityStore> {
    private static final Registro LOG = Registro.R;
    private boolean avisadoFallo, avisadoExtra;
    private static volatile java.util.function.BiConsumer<Store<EntityStore>, double[]> arrastreExtra;

    static void registrarArrastre(java.util.function.BiConsumer<Store<EntityStore>, double[]> f) {
        arrastreExtra = f;
    }

    static final float DT_MAX = 0.1f;

    @Override
    public void tick(float dtTick, int systemIndex, Store<EntityStore> store) {
        final float dt = Math.min(dtTick, DT_MAX);
        World mundo = store.getExternalData().getWorld();
        Juego j = Juego.PARTIDAS.get(mundo);
        if (j == null) {
            return;
        }
        try {
            Tren tren = j.tren;
            if (!tren.portador.isValid()) {
                Juego.PARTIDAS.remove(mundo, j);
                LOG.log(Level.WARNING, "[OffTheRails] El tren de " + mundo.getName() + " desaparecio: partida nueva");
                j.retirado = true;
                mundo.execute(() -> {
                    try {
                        j.terminar();
                    } catch (Throwable fallo) {
                        LOG.log(Level.WARNING, "[OffTheRails] No se pudo limpiar la partida sin tren", fallo);
                    }
                });
                Partida pa = Partida.P;
                if (pa.activo == j) {
                    pa.reiniciarEn(3, pa.numero);
                }
                return;
            }
            TransformComponent t = store.getComponent(tren.portador, TransformComponent.getComponentType());
            double dxTick = 0, dxAsaltos = 0;
            double dzTick = 0;
            boolean salta = tren.salto.activo();
            if (t != null) {
                Nave.tick(j, store, t.getPosition(), dt);
            }
            boolean navega = tren.navY != 0 || tren.navZ != 0 || tren.navVY != 0 || tren.navVZ != 0;
            double vuelta = t != null ? tren.vuelta : 0;
            final double ritmo = tren.ritmoVia(dt);
            final double vel = tren.velocidadSuave(dt);
            if (vuelta != 0) {
                tren.vuelta = 0;
            }
            if (t != null && (vuelta != 0 || salta || navega || vel > 0 && ritmo > 0)) {
                Vector3d p = new Vector3d(t.getPosition());
                double dx = vuelta != 0 ? vuelta : tren.salto.velocidad(vel) * Nave.multAvance() * ritmo * dt;
                tren.salto.tick(dt);
                final double pxNuevo = p.x + dx;
                aislar(() -> Rampa.apuntar(mundo, tren, pxNuevo));
                double altoP = tren.salto.alto;
                try {
                    double[] ar = Vagones.principal(tren, pxNuevo);
                    altoP = ar[0];
                    tren.salto.rampa = ar[1];
                } catch (RuntimeException fallo) {
                    tren.salto.rampa = 0;
                }
                tren.altoPrincipal = altoP;
                p.y = tren.baseY + altoP + tren.salto.rampa + tren.flota + tren.navY;
                double z = tren.baseZ + tren.navZ;
                dzTick = z - p.z;
                p.z = z;
                dxTick = vuelta != 0 ? 0 : dx;
                p.x += dx;
                dxAsaltos = dx;
                t.setPosition(p);
            }
            if (t != null) {
                Vector3d piv = new Vector3d(t.getPosition());
                final double vxT = dt > 0 ? dxTick / dt : 0, vzT = dt > 0 ? dzTick / dt : 0, dxT = dxTick;
                aislar(() -> Inclina.tick(j, store, dt));
                aislar(() -> Vagones.moverTick(j, store, piv, dt));
                if (j.asaltos != null) {
                    final double dxA = dxAsaltos;
                    aislar(() -> j.asaltos.arrastrarTick(store, piv, dxA));
                }
                if (j.jefe != null) {
                    final double dxJ = dxAsaltos;
                    aislar(() -> j.jefe.arrastrarTick(store, piv, dxJ));
                }
                aislar(() -> j.apertura.arrastrarTick(store, piv, dt));
                aislar(() -> Nave.moverOjo(store, piv));
                aislar(() -> Laser.colocar(j, store, piv));
                aislar(() -> Serpiente.arrastrarTick(j, store, piv, dt));
                aislar(() -> Pasajeros.tick(j, store, piv, vxT, vzT, dt));
                aislar(() -> Ruedas.arrastrarTick(store, mundo, tren, piv, dxT));
                aislar(() -> Adornos.arrastrarTick(store, mundo, tren, piv, dxT));
                aislar(() -> Cubi.arrastrarTick(store, mundo, piv, dt));
                aislar(() -> Rotulos.arrastrarTick(store, mundo, piv, dt));
                aislar(() -> Vitrina.arrastrarTick(store, mundo, piv));
                java.util.function.BiConsumer<Store<EntityStore>, double[]> extra = arrastreExtra;
                if (extra != null) {
                    try {
                        extra.accept(store, new double[]{piv.x, piv.y, piv.z, dt, dxTick});
                    } catch (Throwable fallo) {
                        if (!avisadoExtra) {
                            avisadoExtra = true;
                            LOG.log(Level.WARNING, "[OffTheRails] Fallo en el arrastre de HS_TrenGancho", fallo);
                        }
                    }
                }
            }
            tren.acumulado += dtTick;
            tren.acumuladoCuarto += dtTick;
            boolean segundo = tren.acumulado >= 1.0;
            boolean cuarto = tren.acumuladoCuarto >= 0.25;
            if (segundo) {
                tren.acumulado -= 1.0;
            }
            if (cuarto) {
                tren.acumuladoCuarto -= 0.25;
            }
            synchronized (j) {
                j.pendDt += dt;
                j.pendSegundo |= segundo;
                j.pendCuarto |= cuarto;
                if (j.pasoPendiente) {
                    return;
                }
                j.pasoPendiente = true;
            }
            mundo.execute(() -> {
                float paso;
                boolean seg, cua;
                synchronized (j) {
                    paso = j.pendDt;
                    seg = j.pendSegundo;
                    cua = j.pendCuarto;
                    j.pendDt = 0;
                    j.pendSegundo = false;
                    j.pendCuarto = false;
                    j.pasoPendiente = false;
                }
                try {
                    if (Juego.PARTIDAS.get(mundo) == j) {
                        j.paso(paso, seg, cua);
                    }
                } catch (Throwable fallo) {
                    avisar(fallo);
                }
            });
        } catch (Throwable fallo) {
            avisar(fallo);
        }
    }

    private void aislar(Runnable r) {
        try {
            r.run();
        } catch (Throwable fallo) {
            avisar(fallo);
        }
    }

    private void avisar(Throwable fallo) {
        if (!avisadoFallo) {
            avisadoFallo = true;
            LOG.log(Level.WARNING, "[OffTheRails] Fallo en el tick del tren", fallo);
        }
    }
}

package com.hubsocial.tren.gancho;

import com.hypixel.hytale.component.ArchetypeChunk;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.server.core.event.events.ecs.UseBlockEvent;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import java.util.List;
import org.joml.Vector3d;
import org.joml.Vector3i;

final class Caldera {
    static final String BLOQUE = "HS_Gancho_Caldera", LADO = "HS_Gancho_Caldera_Lado";
    static final String PALO = "Ingredient_Stick";
    static final double X_BOCA = 0.12, X_PALOS = -0.85, ALTO_PALOS = -0.92, CENTRO_VISTA = -0.35, ALTURA_CAM = 1.9;
    static final double PITCH_CAM = -40, ALTO_CAM = 1.5;
    static final double[][] MONTON = {
            {-0.1, -0.24, 0, 0}, {0.1, -0.12, 0, 0.2}, {-0.08, 0, 0, -0.1}, {0.1, 0.12, 0, 0.15}, {-0.1, 0.24, 0, -0.2},
            {0, -0.18, 0.09, 1.5}, {0.02, -0.06, 0.09, 1.7}, {-0.02, 0.06, 0.09, 1.4}, {0, 0.18, 0.09, 1.6},
            {0.04, -0.12, 0.18, 0.3}, {-0.04, 0, 0.18, -0.1}, {0.02, 0.12, 0.18, 0.1}};
    static final String SONIDO = "HS_Tren_SFX_Carbon";
    static final String SONIDO_PURGA = "HS_Tren_SFX_Purga";
    static final long PURGA_MS = 700;
    private static volatile long ultimaPurga;
    static final String PARTICULAS = "Impact_Fire";
    static volatile int palosEchados, efectos;
    static volatile String falloEfecto = "";

    private Caldera() {
    }

    static Mejoras.Material palos(int n) {
        return new Mejoras.Material(PALO, n, Mejoras.PALO);
    }

    static int cuantos(Mesa.Inventario inv, int tope) {
        int n = 0;
        while (n < tope && inv.tiene(List.of(palos(n + 1)))) {
            n++;
        }
        return n;
    }

    static void ponerPalos(Mesa.Sesion s, Store<EntityStore> st) {
        int n = cuantos(s.inv, MONTON.length);
        if (n == 0) {
            Mesa.decir(s, T.r("hsgancho.caldera.faltanPalos", "n", Math.round(Combustible.nivel)));
            Mesa.trz(s, "caldera: sin palos, no sale el monton", null);
            return;
        }
        Mesa.decir(s, T.r("hsgancho.caldera.arrastra", "pct", pctPalo(), "n", Math.round(Combustible.nivel)));
        for (int i = 0; i < n; i++) {
            Vector3d hueco = s.puntoMesa(X_PALOS + MONTON[i][0], MONTON[i][1], ALTO_PALOS + MONTON[i][2]);
            Ref<EntityStore> r = Modelos.crear(st, Mejoras.PALO, hueco, 0f, (float) (s.yawMesa + MONTON[i][3]), Mesa.ESCALA_PIEZA, true);
            if (r != null) {
                s.piezas.add(new Mesa.Pieza(palos(1), r, hueco));
            }
        }
        Mesa.anclar(s, st);
    }

    static void soltar(Mesa.Sesion s, Mesa.Pieza p, Ref<EntityStore> apuntada, Vector3d punto) {
        Store<EntityStore> st = s.mundo.getEntityStore().getStore();
        Vector3d g = s.posGancho();
        Vector3d donde = punto != null ? punto : Modelos.posicion(st, p.ref);
        boolean enBoca = (apuntada != null && apuntada.equals(s.gancho))
                || (donde != null && Math.hypot(donde.x - g.x, donde.z - g.z) <= Mesa.RADIO_ENTREGA);
        if (!enBoca) {
            Mesa.colocar(s, st, p.ref, p.hueco);
            return;
        }
        if (Combustible.nivel >= 100) {
            Mesa.colocar(s, st, p.ref, p.hueco);
            Mesa.decir(s, T.r("hsgancho.caldera.lleno"));
            return;
        }
        if (!s.inv.gastar(List.of(palos(1)))) {
            Mesa.decir(s, T.r("hsgancho.caldera.sinPalos"));
            quitarPalos(s, st);
            ponerPalos(s, st);
            return;
        }
        Combustible.echarPalo();
        palosEchados++;
        TrenCubi.evento(s.mundo, "palo");
        p.entregada = true;
        s.rel.remove(p.ref);
        efectos++;
        entrar(s, p.ref, donde);
        Mesa.trz(s, "caldera: palo quemado, deposito " + String.format(java.util.Locale.ROOT, "%.1f", Combustible.nivel), null);
        for (Mesa.Pieza o : s.piezas) {
            if (!o.entregada) {
                return;
            }
        }
        s.piezas.clear();
        ponerPalos(s, st);
    }

    static void quitarPalos(Mesa.Sesion s, Store<EntityStore> st) {
        for (Mesa.Pieza o : s.piezas) {
            s.rel.remove(o.ref);
            Modelos.quitar(st, o.ref);
        }
        s.piezas.clear();
        s.cogida = null;
    }

    private static final java.util.concurrent.ScheduledExecutorService RELOJ =
            java.util.concurrent.Executors.newSingleThreadScheduledExecutor(r -> {
                Thread th = new Thread(r, "HS-Caldera-fx");
                th.setDaemon(true);
                return th;
            });
    private static final String FX_HUMO = "Smoke_Black", FX_ESTALLIDO = "Explosion_Small";
    private static final java.util.Set<Mesa.Sesion> RESPIRANDO = java.util.concurrent.ConcurrentHashMap.newKeySet();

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

    private static float azar(double a, double b) {
        return (float) java.util.concurrent.ThreadLocalRandom.current().nextDouble(a, b);
    }

    private static void luego(World w, long ms, java.util.function.Consumer<Store<EntityStore>> r) {
        if (w == null) {
            return;
        }
        RELOJ.schedule(() -> {
            try {
                w.execute(() -> {
                    try {
                        Store<EntityStore> es = w.getEntityStore().getStore();
                        if (!es.isProcessing()) {
                            r.accept(es);
                        }
                    } catch (Throwable t) {
                        falloEfecto = String.valueOf(t);
                    }
                });
            } catch (Throwable t) {
                falloEfecto = String.valueOf(t);
            }
        }, ms, java.util.concurrent.TimeUnit.MILLISECONDS);
    }

    private static void entrar(Mesa.Sesion s, Ref<EntityStore> ref, Vector3d desde) {
        Store<EntityStore> st0 = s.mundo.getEntityStore().getStore();
        Vector3d g0 = s.posGancho().add(0, 0.2, 0);
        Vector3d d = desde != null ? desde : Modelos.posicion(st0, ref);
        if (d == null || ref == null || !ref.isValid()) {
            Modelos.quitar(st0, ref);
            efecto(s, st0);
            return;
        }
        final Vector3d off = new Vector3d(d).sub(g0);
        final int pasos = 7;
        final long dt = 40;
        sonidoVar(st0, Pulido.SND_COGER, d, 0.35f, azar(1.2, 1.5));
        for (int k = 1; k <= pasos; k++) {
            final double u = k / (double) pasos;
            luego(s.mundo, dt * k, es -> {
                if (ref == null || !ref.isValid()) {
                    return;
                }
                if (u >= 1) {
                    Modelos.quitar(es, ref);
                    efecto(s, es);
                    return;
                }
                Vector3d g = s.posGancho().add(0, 0.2, 0);
                double arco = 0.55 * 4 * u * (1 - u);
                Modelos.mover(es, ref, new Vector3d(g.x + off.x * (1 - u), g.y + off.y * (1 - u) * (1 - u) + arco, g.z + off.z * (1 - u)));
                Pulido.escala(es, ref, (float) (Mesa.ESCALA_PIEZA * (1 - 0.45 * u * u)));
            });
        }
    }

    static void efecto(Mesa.Sesion s, Store<EntityStore> st) {
        Vector3d g = s.posGancho().add(0, 0.2, 0);
        try {
            double fuerza = Math.max(0.3, Math.min(1, Combustible.nivel / 100.0));
            sonidoVar(st, SONIDO, g, (float) (0.8 + 0.2 * fuerza), azar(0.9, 1.12));
            long ahora = System.currentTimeMillis();
            if (ahora - ultimaPurga >= PURGA_MS) {
                ultimaPurga = ahora;
                sonidoVar(st, SONIDO_PURGA, new Vector3d(g.x, g.y + 0.4, g.z), 0.8f, azar(0.92, 1.1));
            }
            sonidoVar(st, Pulido.SND_COGER, g, 0.22f, azar(0.5, 0.7));
            Pulido.particulas(st, PARTICULAS, g);
            Pulido.particulas(st, Pulido.FX_CHISPAS, new Vector3d(g.x, g.y + 0.12, g.z));
            if (fuerza > 0.6) {
                Pulido.particulas(st, PARTICULAS, new Vector3d(g.x, g.y + 0.3, g.z));
            }
            luego(s.mundo, 90, es -> Pulido.particulas(es, Pulido.FX_CHISPAS, new Vector3d(g.x, g.y + 0.25, g.z)));
        } catch (Throwable t) {
            falloEfecto = String.valueOf(t);
            Bloques.aviso("[HS_TrenGancho] Efecto de la caldera", t);
        }
        respirar(s);
    }

    private static void respirar(Mesa.Sesion s) {
        if (s == null || !RESPIRANDO.add(s)) {
            return;
        }
        paso(s, 0);
    }

    private static void paso(Mesa.Sesion s, int n) {
        luego(s.mundo, 850, es -> {
            if (s.reloj == null || s.reloj.isCancelled() || !s.caldera || n > 400) {
                RESPIRANDO.remove(s);
                return;
            }
            double niv = Combustible.nivel;
            Vector3d g = s.posGancho().add(0, 0.15, 0);
            if (niv > 66) {
                Pulido.particulas(es, PARTICULAS, g);
                if (n % 3 == 0) {
                    sonidoVar(es, SONIDO_PURGA, g, 0.12f, azar(0.8, 1.0));
                }
            } else if (niv > 25) {
                if (n % 2 == 0) {
                    Pulido.particulas(es, PARTICULAS, g);
                }
            } else if (niv > 0) {
                if (n % 3 == 0) {
                    Pulido.particulas(es, PARTICULAS, new Vector3d(g.x, g.y - 0.05, g.z));
                }
                Pulido.particulas(es, FX_HUMO, new Vector3d(g.x, g.y + 0.3, g.z));
            }
            paso(s, n + 1);
        });
    }

    static void celebrarLinea(World w, Vector3d p) {
        if (w == null || p == null) {
            return;
        }
        Store<EntityStore> st = w.getEntityStore().getStore();
        if (st.isProcessing()) {
            return;
        }
        sonidoVar(st, Pulido.SND_COMPRA, p, 0.8f, azar(0.95, 1.05));
        sonidoVar(st, Pulido.SND_ENCAJE, p, 0.5f, azar(0.9, 1.05));
        Pulido.particulas(st, Pulido.FX_CHISPAS, p);
        Pulido.particulas(st, PARTICULAS, new Vector3d(p.x, p.y + 0.2, p.z));
        luego(w, 110, es -> Pulido.particulas(es, Pulido.FX_ENCAJE, p));
    }

    static void celebrarEncargo(World w, Vector3d p) {
        if (w == null || p == null) {
            return;
        }
        float[] tonos = {1f, 0.92f, 1.04f, 0.96f};
        for (int k = 0; k < 8; k++) {
            final int kk = k;
            luego(w, 150L * k, es -> {
                double a = kk * 2.4;
                Vector3d q = new Vector3d(p.x + Math.cos(a) * 0.35, p.y + 0.25 + 0.2 * (kk % 3), p.z + Math.sin(a) * 0.35);
                Pulido.particulas(es, kk % 2 == 0 ? FX_ESTALLIDO : PARTICULAS, q);
                Pulido.particulas(es, Pulido.FX_CHISPAS, q);
                if (kk % 2 == 0) {
                    sonidoVar(es, kk == 0 ? Mesa.SONIDO_MEJORA : Pulido.SND_COMPRA, q, 0.85f,
                            tonos[(kk / 2) % tonos.length] + azar(-0.03, 0.03));
                } else {
                    sonidoVar(es, Pulido.SND_ENTREGA, q, 0.5f, azar(0.85, 1.1));
                }
            });
        }
        luego(w, 700, es -> sonidoVar(es, SONIDO_PURGA, p, 1f, azar(0.75, 0.9)));
    }

    static void alUsar(ArchetypeChunk<EntityStore> ch, int i, Store<EntityStore> st, UseBlockEvent.Pre ev) {
        ev.setCancelled(true);
        PlayerRef pr = ch.getComponent(i, PlayerRef.getComponentType());
        Vector3i b = ev.getTargetBlock();
        if (pr == null || b == null) {
            return;
        }
        World w = st.getExternalData().getWorld();
        w.execute(() -> {
            Store<EntityStore> es = w.getEntityStore().getStore();
            if (es.isProcessing()) {
                return;
            }
            if (Boolean.TRUE.equals(Inventos.tren("entregarAhora", w, pr))) {
                return;
            }
            if (Combustible.enEspacio(w)) {
                return;
            }
            TrenCubi.evento(w, "palo");
            Vector3d enTren = TrenMesa.esquinaCaldera(w);
            Vector3d boca = enTren != null ? new Vector3d(enTren.x - 0.05, enTren.y + 0.85, enTren.z + 0.5)
                    : new Vector3d(b.x + 0.5, b.y + 0.6, b.z + 0.5);
            if (Combustible.encendida) {
                Pulido.particulas(es, FX_HUMO, new Vector3d(boca.x, boca.y + 0.2, boca.z));
                Pulido.particulas(es, "Block_Hit_Dust", boca);
                sonidoVar(es, "HS_Tren_SFX_Hierro", boca, 0.8f, azar(0.75, 0.85));
                return;
            }
            Combustible.alternar(w);
            efectoEn(es, boca, 2);
            pr.sendMessage(T.t("hsgancho.chat.encendida"));
        });
    }

    static String pctPalo() {
        double v = Combustible.POR_PALO / MejorasTren.multDeposito();
        return Math.abs(v - Math.rint(v)) < 0.05 ? String.valueOf((int) Math.rint(v))
                : T.dec(String.format(java.util.Locale.ROOT, "%.1f", v));
    }

    static int faltan() {
        double por = Combustible.POR_PALO / MejorasTren.multDeposito();
        return por <= 0 ? 0 : (int) Math.ceil((100 - Combustible.nivel) / por - 1e-6);
    }

    static int echarDeGolpe(PlayerRef pr, Ref<EntityStore> ref, World w, Vector3i b) {
        Store<EntityStore> es = w.getEntityStore().getStore();
        if (ref == null || !ref.isValid() || es.isProcessing()) {
            return 0;
        }
        if (Combustible.nivel >= 100) {
            pr.sendMessage(T.t("hsgancho.chat.llena"));
            return 0;
        }
        int tengo = MejoraHud.cuenta(es, ref, PALO);
        if (tengo <= 0) {
            pr.sendMessage(T.t("hsgancho.chat.noLlevas", "n", Math.round(Combustible.nivel)));
            return 0;
        }
        int n = Math.min(tengo, Math.max(1, faltan()));
        Mesa.Inventario inv = Mesa.inventarioDe(es, ref);
        if (!inv.gastar(List.of(palos(n)))) {
            return 0;
        }
        int echados = 0;
        for (int k = 0; k < n; k++) {
            if (Combustible.echarPalo()) {
                echados++;
            }
        }
        if (echados < n) {
            Gancho.entregar(w, es, pr.getUuid(), PALO, n - echados);
        }
        if (echados <= 0) {
            return 0;
        }
        palosEchados += echados;
        Inventos.presion(w, Math.min(Inventos.P_PALOS_MAX, echados * Inventos.P_PALO));
        TrenCubi.evento(w, "palo");
        Vector3d enTren = TrenMesa.esquinaCaldera(w);
        Vector3d boca = enTren != null ? new Vector3d(enTren.x - 0.05, enTren.y + 0.85, enTren.z + 0.5)

                : new Vector3d(b.x + 0.5, b.y + 0.6, b.z + 0.5);
        efectoEn(es, boca, Math.min(3, echados));
        int quedan = tengo - n;
        long dep = Math.round(Combustible.nivel);
        pr.sendMessage(quedan > 0 ? T.t(echados == 1 ? "hsgancho.chat.echadoQuedan" : "hsgancho.chat.echadosQuedan", "e", echados, "n", dep, "q", quedan)
                : T.t(echados == 1 ? "hsgancho.chat.echado" : "hsgancho.chat.echados", "e", echados, "n", dep));
        return echados;
    }

    static void efectoEn(Store<EntityStore> st, Vector3d p, int veces) {
        try {
            sonidoVar(st, SONIDO, p, 0.85f, azar(0.9, 1.12));
            long ahora = System.currentTimeMillis();
            if (ahora - ultimaPurga >= PURGA_MS) {
                ultimaPurga = ahora;
                sonidoVar(st, SONIDO_PURGA, new Vector3d(p.x, p.y + 0.4, p.z), 0.8f, azar(0.92, 1.1));
            }
            int n = Math.max(1, veces);
            for (int k = 0; k < n; k++) {
                Pulido.particulas(st, PARTICULAS, new Vector3d(p).add(0, 0.15 * k, 0));
            }
            Pulido.particulas(st, Pulido.FX_CHISPAS, new Vector3d(p.x, p.y + 0.1, p.z));
            sonidoVar(st, Pulido.SND_COGER, p, 0.2f, azar(0.5, 0.7));
            efectos++;
        } catch (Throwable t) {
            falloEfecto = String.valueOf(t);
            Bloques.aviso("[HS_TrenGancho] Efecto de la caldera", t);
        }
    }

    static Mesa.Sesion abrirPara(PlayerRef pr, Ref<EntityStore> ref, World w, Vector3i b) {
        Store<EntityStore> es = w.getEntityStore().getStore();
        Vector3d enTren = TrenMesa.esquinaCaldera(w);
        TransformComponent tc = es.getComponent(ref, TransformComponent.getComponentType());
        if (enTren != null && tc != null && tc.getPosition().distance(enTren.x + 0.5, enTren.y, enTren.z + 0.5) < 8) {
            Vector3i celda = new Vector3i((int) Math.floor(enTren.x), (int) Math.floor(enTren.y), (int) Math.floor(enTren.z));
            Mesa.Sesion ns = Mesa.abrir(pr.getUuid(), pr, ref, w, Mesa.inventarioDe(es, ref), celda,
                    () -> TrenMesa.esquinaCaldera(w), true);
            if (ns != null && ns.portador == null) {
                ns.portador = () -> TrenMesa.portadorDe(w);
                Mesa.anclar(ns, es);
            }
            return ns;
        }
        Vector3i o = b == null ? null : Mesa.origen(w, b.x, b.y, b.z);
        return o == null ? null : Mesa.abrir(pr.getUuid(), pr, ref, w, Mesa.inventarioDe(es, ref), o, null, true);
    }
}

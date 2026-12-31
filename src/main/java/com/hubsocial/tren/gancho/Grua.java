package com.hubsocial.tren.gancho;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.math.vector.Rotation3f;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.joml.Vector3d;

final class Grua {
    static final double ALCANCE = 24, MARGEN_X = 8;
    static volatile double X0 = -12, X1 = 38;
    static final double ATRAS_ITEMS = 24, ALTO_ITEMS = 8, HONDO_ITEMS = 12;
    static volatile double TREN_X0 = -13, TREN_X1 = 40;
    static final double TREN_Z = 5.5, TREN_Y0 = -3, TREN_Y1 = 11;

    static final String MODELO = "HS_Gancho_Grua", NODO = "R-Attachment";
    static final float ESCALA = 1f;
    static final String GARRA_ABIERTA = "HS_Gancho_Garra_Abierta", GARRA_MEDIA = "HS_Gancho_Garra_Media", GARRA_CERRADA = "HS_Gancho_Garra";
    private static final float NO_SE_VE = 0.05f;
    static final double GARRA_SOBRE = 1.6, GARRA_CARGA = 1.7, T_SUELTA = 0.4;
    static final double BALANCEO_VISTO = 0.3;
    static final double DEP_X = 76 / 32.0, HUECO = 0.8, CAPA = 0.45;
    static final double DEP_Y = 0.8, BOCA = 0.35;
    static final int TOPE = 27;
    static final double VAGON_X = -6.0, LARGO_VAGON = 11, DX = VAGON_X - 1.94, DY = 1.0;
    static final String VAGON = "HS_Gancho_Vagon_Grua", EJE = "HS_Gancho_Eje";
    static final float ESC_VAGON = 2f, ESC_EJE = 4f;
    static final double EJES = 2.3, RUEDA_Y = -2, YAW_VAGON = Math.PI / 2;
    static final double PEND_MAX = 0.6;
    private static final Map<World, Double> ALTO = new ConcurrentHashMap<>();

    static void alto(World w, double y) {
        ALTO.put(w, y);
    }
    static final double PUNTA_ALTO = 339.67 / 64.0, PUNTA_FUERA = 301.77 / 64.0;
    static final double MODELO_YAW = 0;
    static final double GIRO = 3.0, ALINEADO = 0.15, ESPERA_MAX = 0.7;
    static final double REPOSO = -Math.PI / 2;

    static final double ACEL = 14, FRENO = 22, GANANCIA = 6.5, OMEGA = 6.5, ZETA = 0.16, LIMITE_PEND = 0.2;
    static final double ANTICIPA = 0.18, ANTICIPA_RAFAGA = 0.10;

    private static double espera;
    private static boolean avisado, avisadoModelo;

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

    private static final class Brazo {
        Ref<EntityStore> ref;
        double rumbo = REPOSO, objetivo = REPOSO, cabeceo;
        double vel, pend, pendV, balanceo, reloj, fling;
        boolean enAnt;
        double ant, antTotal = ANTICIPA;
        boolean llega, giraba, ruedaFx;
        boolean teniaCuerda;
        double relojGiro, relojCrujido;
        double y, z;
        Ref<EntityStore> vagon, eje1, eje2;
        Ref<EntityStore> garra;
        double suelta;
        double yv = Double.NaN, vy, giro, pxAntes = Double.NaN;
        double pendiente, yObjAntes = Double.NaN, vObj;
        float aterriza;
        final Vector3d pos = new Vector3d();
        World w;
        GruaPlataforma suelo;
        final List<Carga> deposito = new java.util.ArrayList<>();
        String rotulo;
        Montones.Monton pm;
        Ref<EntityStore> ps;
        UUID pd;
        double tp;
    }

    private static final Map<World, Brazo> BRAZOS = new ConcurrentHashMap<>();

    private Grua() {
    }

    static boolean hayBrazo(World w) {
        Brazo b = BRAZOS.get(w);
        return b != null && b.ref != null && b.ref.isValid();
    }

    static void alSegundo(World w, AccesoTren.Estado t, double dt) {
        double cada = MejorasTren.cadaGrua();
        Store<EntityStore> st = w.getEntityStore().getStore();
        if (cada <= 0 || t == null) {
            espera = 0;
            avisado = false;
            quitarBrazo(w, st);
            return;
        }
        Brazo b = brazo(w, st, t);
        if (b != null) {
            try {
                cuidarDeposito(w, st, b, t);
            } catch (Throwable e) {
                Pulido.aviso1("grua-deposito", "Deposito de la grua: " + e);
            }
        }
        espera += dt;
        if (espera < cada / (Inventos.enTurbo(w) ? 2 : 1) && rafaga <= 0) {
            return;
        }
        if (b != null && (b.pm != null || b.ps != null || Gancho.gruaOcupada(w))) {
            return;
        }
        Ref<EntityStore> suelto = elegirSuelto(st, t);
        if (suelto != null) {
            TransformComponent ts = st.getComponent(suelto, TransformComponent.getComponentType());
            UUID d = ts == null ? null : jugador(w, st, ts.getPosition());
            if (d != null) {
                if (b != null) {
                    apuntar(b, null, suelto, d, ts.getPosition());
                    avisar(w);
                    return;
                }
                if (Gancho.tironGruaSuelto(w, st, suelto, d)) {
                    avisar(w);
                    return;
                }
            }
        }
        Montones.Monton m = elegir(w, t);
        if (m == null) {
            return;
        }
        UUID dueno = jugador(w, st, m.centro);
        if (dueno == null) {
            return;
        }
        if (b != null) {
            apuntar(b, m, null, dueno, m.centro);
            avisar(w);
        } else if (Gancho.tironGrua(w, st, m, dueno)) {
            avisar(w);
        }
    }

    private static int rafaga;

    static void yaMismo() {
        rafaga = 2 + MejorasTren.nivel(MejorasTren.GRUA);
    }

    private static void avisar(World w) {
        espera = 0;
        rafaga = rafaga > 0 ? rafaga - 1 : MejorasTren.nivel(MejorasTren.GRUA) - 1;
        if (!avisado) {
            avisado = true;
            TrenCubi.evento(w, "grua");
        }
    }

    private static void apuntar(Brazo b, Montones.Monton m, Ref<EntityStore> s, UUID d, Vector3d donde) {
        b.pm = m;
        b.ps = s;
        b.pd = d;
        b.tp = 0;
        b.objetivo = rumboHacia(b, donde);
    }

    private static Brazo brazo(World w, Store<EntityStore> st, AccesoTren.Estado t) {
        Brazo b = BRAZOS.computeIfAbsent(w, k -> new Brazo());
        b.w = w;
        b.y = t.ey();
        b.z = t.ez();
        if (b.vagon == null || !b.vagon.isValid()) {
            Vector3d c = new Vector3d(t.x() + X0 + VAGON_X, b.y, b.z);
            b.vagon = Modelos.crear(st, VAGON, c, 0f, (float) YAW_VAGON, ESC_VAGON, true);
            Pulido.particulas(st, Mesa.PARTICULAS_MEJORA, new Vector3d(c).add(0, 1.5, 0));
            Pulido.sonido3d(st, Pulido.SND_COMPRA, c);
        }
        if (b.eje1 == null || !b.eje1.isValid()) {
            b.eje1 = Modelos.crear(st, EJE, new Vector3d(t.x() + X0 + VAGON_X, b.y + RUEDA_Y, b.z), 0f, (float) (Math.PI / 2), ESC_EJE, true);
        }
        if (b.eje2 == null || !b.eje2.isValid()) {
            b.eje2 = Modelos.crear(st, EJE, new Vector3d(t.x() + X0 + VAGON_X, b.y + RUEDA_Y, b.z), 0f, (float) (Math.PI / 2), ESC_EJE, true);
        }
        if (b.suelo == null || !b.suelo.valida()) {
            b.suelo = GruaPlataforma.crear(w, new Vector3d(t.x() + X0 + VAGON_X, Double.isNaN(b.yv) ? b.y : b.yv, b.z));
        }
        if (b.ref != null && b.ref.isValid()) {
            if (b.garra == null || !b.garra.isValid()) {
                b.garra = Modelos.crear(st, GARRA_MEDIA, punta(b), 0f, (float) (b.rumbo + MODELO_YAW), NO_SE_VE, true);
            }
            return b;
        }
        b.pos.set(t.x() + X0 + DX, b.y + DY, b.z);
        b.ref = Modelos.crear(st, MODELO, b.pos, 0f, (float) (b.rumbo + MODELO_YAW), ESCALA, true);
        if (b.ref == null) {
            if (!avisadoModelo) {
                avisadoModelo = true;
                Bloques.aviso("[HS_TrenGancho] Grua sin brazo (" + Modelos.ultimoFallo + "): tiron directo", null);
            }
            BRAZOS.remove(w);
            return null;
        }
        return b;
    }

    private static void quitarBrazo(World w, Store<EntityStore> st) {
        Brazo b = BRAZOS.remove(w);
        if (b != null) {
            Modelos.quitar(st, b.ref);
            Modelos.quitar(st, b.vagon);
            Modelos.quitar(st, b.eje1);
            Modelos.quitar(st, b.eje2);
            Modelos.quitar(st, b.garra);
            for (Carga c : b.deposito) {
                Modelos.quitar(st, c.pieza);
                Gancho.entregarDeposito(w, st, c.dueno, c.item, c.n, c.pila);
            }
            b.deposito.clear();
            if (b.suelo != null) {
                b.suelo.quitar(st);
            }
            if (b.rotulo != null) {
                TrenCubi.rotulo("gancho:deposito", null, 0, 0, 0);
            }
        }
    }

    static final class Carga {
        final UUID dueno;
        final String item;
        final int n;
        final ItemStack pila;
        Ref<EntityStore> pieza;
        final float escala;

        Carga(UUID dueno, String item, int n, ItemStack pila, float escala) {
            this.dueno = dueno;
            this.item = item;
            this.n = n;
            this.pila = pila;
            this.escala = escala;
        }

        int cuantos() {
            return pila != null ? pila.getQuantity() : n;
        }
    }

    static boolean depositoListo(World w) {
        Brazo b = BRAZOS.get(w);
        return b != null && b.suelo != null && b.suelo.lista() && b.ref != null && b.ref.isValid();
    }

    private static Vector3d hueco(int k) {
        int capa = k / 9, i = k % 9;
        return new Vector3d(DEP_X + (i % 3 - 1) * HUECO, DEP_Y + capa * CAPA, (i / 3 - 1) * HUECO);
    }

    static Vector3d boca(World w) {
        Brazo b = BRAZOS.get(w);
        if (b == null || b.suelo == null || !b.suelo.lista() || Double.isNaN(b.yv)) {
            return null;
        }
        Vector3d h = hueco(Math.min(b.deposito.size(), TOPE - 1));
        h.x = DEP_X + (h.x - DEP_X) * BOCA;
        h.z *= BOCA;
        return Giro.punto(w, new Vector3d(b.pos.x - DX + VAGON_X + h.x, b.yv + h.y + GARRA_CARGA + 0.15, b.z + h.z));
    }

    private static double centroX(Brazo b) {
        return b.pos.x - DX + VAGON_X;
    }

    static boolean depositar(World w, Store<EntityStore> st, UUID dueno, String item, int n, ItemStack pila, String pieza, float escala) {
        if (st.isProcessing() || !depositoListo(w) || dueno == null || (pila == null && (item == null || n <= 0))) {
            return false;
        }
        Brazo b = BRAZOS.get(w);
        Carga c = new Carga(dueno, item, n, pila, Math.min(1.1f, Math.max(0.3f, escala)) * 0.8f);
        int k = b.deposito.size();
        Vector3d h = hueco(k);
        Vector3d p = new Vector3d(centroX(b) + h.x, b.yv + h.y, b.z + h.z);
        if (k < TOPE && pieza != null) {
            c.pieza = Modelos.crear(st, pieza, p, 0f, (float) (k * 1.3), c.escala, true);
        }
        b.deposito.add(c);
        Pulido.particulas(st, Gancho.P_MADERA, p);
        sonidoVar(st, "SFX_Drop_Blocks_Wood", p, 0.55f, azar(0.85, 1.05));
        b.rotulo = null;
        refrescarRotulo(w, b);
        return true;
    }

    static void recoger(World w, PlayerRef pr, Ref<EntityStore> ref) {
        Store<EntityStore> st = w.getEntityStore().getStore();
        Brazo b = BRAZOS.get(w);
        if (st.isProcessing() || b == null || pr == null) {
            return;
        }
        Vector3d c = new Vector3d(centroX(b) + DEP_X, Double.isNaN(b.yv) ? b.y : b.yv, b.z).add(0, 0.6, 0);
        if (b.deposito.isEmpty()) {
            sonidoVar(st, Pulido.SND_ENCAJE, c, 0.3f, 0.6f);
            return;
        }
        for (Carga k : b.deposito) {
            Modelos.quitar(st, k.pieza);
            Gancho.entregarDeposito(w, st, pr.getUuid(), k.item, k.n, k.pila);
        }
        b.deposito.clear();
        Pulido.particulas(st, Gancho.P_POP, c);
        Pulido.particulas(st, Gancho.P_MADERA, c);
        sonidoVar(st, Gancho.SND_POP, c, 0.9f, 1.0f);
        refrescarRotulo(w, b);
    }

    private static int total(Brazo b) {
        int n = 0;
        for (Carga c : b.deposito) {
            n += c.cuantos();
        }
        return n;
    }

    private static void cuidarDeposito(World w, Store<EntityStore> st, Brazo b, AccesoTren.Estado t) {
        if (b.suelo != null) {
            b.suelo.alSegundo(w);
        }
        refrescarRotulo(w, b);
    }

    private static void refrescarRotulo(World w, Brazo b) {
        if (b.suelo == null || !b.suelo.lista()) {
            return;
        }
        int n = total(b);
        String texto = T.r("hsgancho.rotulo.deposito", "n", n) + (n > 0 ? " \n " + T.r("hsgancho.rotulo.depositoCoger") : "");
        int cx = (int) Math.floor(X0 + VAGON_X + DEP_X + TrenMesa.px - 0.5 + 0.5);
        int cz = (int) Math.floor(TrenMesa.pz - 0.5 + 0.5);
        if ((texto + "@" + cx).equals(b.rotulo)) {
            return;
        }
        b.rotulo = texto + "@" + cx;
        TrenCubi.rotulo("gancho:deposito", texto, cx, cz, 2.7);
    }

    static final class Usar extends com.hypixel.hytale.component.system.EntityEventSystem<EntityStore,
            com.hypixel.hytale.server.core.event.events.ecs.UseBlockEvent.Pre> {
        Usar() {
            super(com.hypixel.hytale.server.core.event.events.ecs.UseBlockEvent.Pre.class);
        }

        @Override
        public com.hypixel.hytale.component.query.Query<EntityStore> getQuery() {
            return com.hypixel.hytale.component.query.Query.and(new com.hypixel.hytale.component.query.Query[]{
                    com.hypixel.hytale.server.core.entity.entities.Player.getComponentType()});
        }

        @Override
        public void handle(int i, com.hypixel.hytale.component.ArchetypeChunk<EntityStore> ch, Store<EntityStore> st,
                           com.hypixel.hytale.component.CommandBuffer<EntityStore> cb,
                           com.hypixel.hytale.server.core.event.events.ecs.UseBlockEvent.Pre ev) {
            try {
                if (ev.getBlockType() == null || !GruaPlataforma.DEPOSITO.equals(ev.getBlockType().getId())) {
                    return;
                }
                ev.setCancelled(true);
                PlayerRef pr = ch.getComponent(i, PlayerRef.getComponentType());
                Ref<EntityStore> ref = ch.getReferenceTo(i);
                World w = st.getExternalData().getWorld();
                w.execute(() -> recoger(w, pr, ref));
            } catch (Throwable t) {
                Bloques.aviso("[HS_TrenGancho] Fallo al usar el deposito de la grua", t);
            }
        }
    }

    static void finDePartida(World w) {
        if (!BRAZOS.containsKey(w)) {
            return;
        }
        quitarBrazo(w, w.getEntityStore().getStore());
        espera = 0;
        avisado = false;
    }

    static void olvidar() {
        BRAZOS.keySet().removeIf(Gancho::muerto);
        ALTO.keySet().removeIf(Gancho::muerto);
    }

    static void paso(World w, Store<EntityStore> st, double dt) {
        Brazo b = BRAZOS.get(w);
        if (b == null) {
            return;
        }
        try {
            efectos(st, b, dt);
        } catch (Throwable e) {
        }
        if (b.pm == null && b.ps == null) {
            return;
        }
        if (!b.enAnt) {
            b.tp += dt;
        }
        Vector3d obj = null;
        if (b.pm != null && b.pm.vivo()) {
            obj = b.pm.centro;
        } else if (b.ps != null && b.ps.isValid()) {
            TransformComponent tc = st.getComponent(b.ps, TransformComponent.getComponentType());
            obj = tc == null ? null : tc.getPosition();
        }
        if (obj == null) {
            soltar(b);
            return;
        }
        b.objetivo = rumboHacia(b, obj);
        if (!b.enAnt) {
            if (Math.abs(dif(b.objetivo, b.rumbo)) > ALINEADO && b.tp < ESPERA_MAX) {
                return;
            }
            b.enAnt = true;
            b.antTotal = rafaga > 0 ? ANTICIPA_RAFAGA : ANTICIPA;
            b.ant = b.antTotal;
            sonidoVar(st, Gancho.SND_CLAC, punta(b), 0.45f, azar(0.62, 0.78));
            return;
        }
        b.ant -= dt;
        if (b.ant > 0) {
            return;
        }
        Montones.Monton m = b.pm;
        Ref<EntityStore> s = b.ps;
        UUID d = b.pd;
        soltar(b);
        b.fling = 1;
        b.pendV += azar(-2.4, 2.4);
        Vector3d pt = punta(b);
        Pulido.particulas(st, Gancho.P_CHISPAS, pt);
        sonidoVar(st, Pulido.SND_ENCAJE, pt, 0.55f, azar(1.05, 1.3));
        if (!Gancho.lanzarGrua(w, st, m, s, d, pt, b.ref)) {
            if (m != null) {
                Gancho.tironGrua(w, st, m, d);
            } else {
                Gancho.tironGruaSuelto(w, st, s, d);
            }
        }
    }

    private static void soltar(Brazo b) {
        b.pm = null;
        b.ps = null;
        b.pd = null;
        b.tp = 0;
        b.enAnt = false;
        b.ant = 0;
    }

    private static void efectos(Store<EntityStore> st, Brazo b, double dt) {
        if (b.ref == null || !b.ref.isValid()) {
            return;
        }
        b.relojGiro -= dt;
        b.relojCrujido -= dt;
        double av = Math.abs(b.vel);
        Vector3d pie = new Vector3d(Giro.punto(b.w, b.pos)).add(0, 0.2, 0);
        if (av > 1.0 && !b.giraba) {
            b.giraba = true;
            sonidoVar(st, Gancho.SND_CLAC, pie, 0.3f, azar(0.5, 0.62));
        }
        if (av > 1.4 && b.relojGiro <= 0) {
            b.relojGiro = azar(0.22, 0.34);
            Pulido.particulas(st, Gancho.P_FALLO, pie);
        }
        if (av > 1.8 && b.relojCrujido <= 0) {
            b.relojCrujido = azar(0.3, 0.5);
            sonidoVar(st, Pulido.SND_COGER, pie, 0.18f, azar(0.55, 0.75));
        }
        if (av < 0.35 && b.giraba) {
            b.giraba = false;
            sonidoVar(st, Pulido.SND_ENCAJE, pie, 0.4f, azar(0.7, 0.85));
            Pulido.particulas(st, Gancho.P_FALLO, pie);
        }
        if (b.aterriza > 0) {
            float f = b.aterriza;
            b.aterriza = 0;
            double x = b.pos.x - DX + VAGON_X, yr = b.yv + RUEDA_Y;
            for (int s = -1; s <= 1; s += 2) {
                Pulido.particulas(st, Gancho.P_FALLO, new Vector3d(x + s * EJES, yr, b.z + 1.2));
                Pulido.particulas(st, Gancho.P_FALLO, new Vector3d(x + s * EJES, yr, b.z - 1.2));
            }
            sonidoVar(st, Gancho.SND_CLAC, new Vector3d(x, b.yv, b.z), 0.5f + 0.4f * f, azar(0.45, 0.6));
            sonidoVar(st, Pulido.SND_ENCAJE, new Vector3d(x, b.yv, b.z), 0.4f + 0.3f * f, azar(0.6, 0.75));
        }
        if (b.llega) {
            b.llega = false;
            Vector3d pt = punta(b);
            Pulido.particulas(st, Gancho.P_FALLO, pt);
            sonidoVar(st, Pulido.SND_COGER, pt, 0.5f, azar(0.85, 1.0));
        }
    }

    static void arrastrar(Store<EntityStore> st, World w, double px, double dt) {
        Brazo b = BRAZOS.get(w);
        if (b == null || b.ref == null || !b.ref.isValid()) {
            return;
        }
        AccesoTren.Estado t = AccesoTren.de(w);
        if (t != null) {
            b.y = t.ey();
            b.z = t.ez();
        }
        double yObj = ALTO.getOrDefault(w, b.y), pend = 0;
        double ya = AccesoTren.articulado(w, X0 + VAGON_X);
        if (!Double.isNaN(ya)) {
            double yd = AccesoTren.articulado(w, X0 + VAGON_X + EJES), yt = AccesoTren.articulado(w, X0 + VAGON_X - EJES);
            yObj = ya;
            if (!Double.isNaN(yd) && !Double.isNaN(yt)) {
                pend = Math.max(-PEND_MAX, Math.min(PEND_MAX, (yd - yt) / (2 * EJES)));
            }
        }
        b.pendiente += (pend - b.pendiente) * (1 - Math.exp(-Math.min(dt, 0.2) * 14));
        if (!Double.isNaN(b.yObjAntes) && dt > 1e-4) {
            double v = (yObj - b.yObjAntes) / dt;
            if (b.vObj < -3 && v > -1 && Math.abs(yObj - b.yObjAntes) < 4) {
                b.aterriza = (float) Math.min(1, -b.vObj / 10);
            }
            b.vObj = v;
        }
        b.yObjAntes = yObj;
        vagon(st, b, px, yObj, dt);
        b.pos.set(px + X0 + DX, b.yv + DY, b.z);
        Vector3d pg = Gancho.puntaGrua(w);
        if (pg != null) {
            b.objetivo = rumboHacia(b, pg);
        } else if (b.pm == null && b.ps == null) {
            b.objetivo = REPOSO;
        }
        double h = Math.min(Math.max(0, dt), 0.1);
        if (b.teniaCuerda && pg == null) {
            b.llega = true;
            b.suelta = T_SUELTA;
            b.pendV += azar(-1.8, 1.8);
        }
        b.teniaCuerda = pg != null;
        b.suelta = Math.max(0, b.suelta - h);
        double d = dif(b.objetivo, b.rumbo);
        double deseada = Math.max(-GIRO, Math.min(GIRO, d * GANANCIA));
        double lim = (Math.abs(deseada) >= Math.abs(b.vel) && deseada * b.vel >= 0 ? ACEL : FRENO) * h;
        double velAntes = b.vel;
        b.vel += Math.max(-lim, Math.min(lim, deseada - b.vel));
        b.rumbo = envolver(b.rumbo + b.vel * h);
        b.reloj += h;
        b.balanceo = Math.max(0, b.balanceo - 0.7 * h);
        double acelGiro = h > 1e-6 ? (b.vel - velAntes) / h : 0;
        double empuje = -0.2 * acelGiro + Math.max(-0.4, Math.min(0.4, b.vy * -0.02)) * 4
                + (pg != null ? 1.2 * Math.sin(b.reloj * 7.5) : 0) + 3.0 * b.balanceo * Math.sin(b.reloj * 6.2);
        for (double q = h; q > 1e-6; q -= 0.02) {
            double s = Math.min(q, 0.02);
            b.pendV += (-OMEGA * OMEGA * b.pend - 2 * ZETA * OMEGA * b.pendV + empuje) * s;
            b.pend = Math.max(-LIMITE_PEND, Math.min(LIMITE_PEND, b.pend + b.pendV * s));
        }
        b.cabeceo = Math.max(0, b.cabeceo - 3.2 * h);
        b.fling = Math.max(0, b.fling - 4.5 * h);
        double ant = 0;
        if (b.enAnt && b.antTotal > 1e-6) {
            double p = Math.max(0, Math.min(1, 1 - b.ant / b.antTotal));
            ant = 0.11 * (1 - (1 - p) * (1 - p));
        }
        double tiron = -0.14 * b.cabeceo * Math.cos(Math.PI * 2.2 * (1 - b.cabeceo));
        double lat = -0.10 * b.fling * b.fling;
        TransformComponent tc = st.getComponent(b.ref, TransformComponent.getComponentType());
        if (tc != null) {
            tc.setPosition(new Vector3d(b.pos));
            tc.setRotation(new Rotation3f((float) ((tiron + ant + lat) * BALANCEO_VISTO), (float) (b.rumbo + MODELO_YAW),
                    (float) (b.pend * BALANCEO_VISTO)));
            Giro.pegar(tc);
        }
        TransformComponent tg = b.garra == null || !b.garra.isValid() ? null : st.getComponent(b.garra, TransformComponent.getComponentType());
        if (tg != null) {
            tg.setPosition(punta(b));
            tg.setRotation(new Rotation3f(0f, (float) envolver(b.rumbo + MODELO_YAW + Giro.guinada(b.w, b.pos)), (float) b.pend));
            Pulido.escala(st, b.garra, pg != null || b.suelta > 0 ? NO_SE_VE : 1f);
        }
    }

    private static void vagon(Store<EntityStore> st, Brazo b, double px, double y, double dt) {
        if (Double.isNaN(b.yv) || Math.abs(y - b.yv) > 12) {
            b.yv = y;
            b.vy = 0;
        }
        for (double q = Math.min(dt, 0.2); q > 1e-6; q -= 0.02) {
            double h = Math.min(q, 0.02);
            b.vy += ((y - b.yv) * 150 - b.vy * 13) * h;
            b.yv = Math.max(b.y - 0.35, b.yv + b.vy * h);
        }
        double dx = Double.isNaN(b.pxAntes) || Math.abs(px - b.pxAntes) > 5 ? 0 : px - b.pxAntes, x = px + X0 + VAGON_X;
        b.pxAntes = px;
        b.giro = envolver(b.giro + dx);
        colocar(st, b.vagon, x, b.yv, b.z, -Math.atan(b.pendiente), YAW_VAGON);
        if (b.suelo != null) {
            b.suelo.mover(st, x, b.yv, b.z, b.pendiente);
        }
        for (int k = 0; k < b.deposito.size(); k++) {
            Carga c = b.deposito.get(k);
            if (c.pieza != null) {
                Vector3d h = hueco(k);
                colocar(st, c.pieza, x + h.x, b.yv + h.y, b.z + h.z, 0, k * 1.3);
            }
        }
        double yr = Math.max(b.y, b.yv - 0.25) + RUEDA_Y;
        colocar(st, b.eje1, x - EJES, yr - EJES * b.pendiente, b.z, b.giro, Math.PI / 2);
        colocar(st, b.eje2, x + EJES, yr + EJES * b.pendiente, b.z, b.giro, Math.PI / 2);
    }

    private static void colocar(Store<EntityStore> st, Ref<EntityStore> r, double x, double y, double z, double pitch, double yaw) {
        TransformComponent tc = r == null || !r.isValid() ? null : st.getComponent(r, TransformComponent.getComponentType());
        if (tc != null) {
            tc.setPosition(new Vector3d(x, y, z));
            tc.setRotation(new Rotation3f((float) pitch, (float) yaw, 0f));
            Giro.pegar(tc);
        }
    }

    static void tiron(World w) {
        Brazo b = BRAZOS.get(w);
        if (b != null) {
            b.cabeceo = 1;
            b.pendV += azar(0, 1) < 0.5 ? -3.2 : 3.2;
            b.balanceo = 1;
            try {
                Store<EntityStore> st = w.getEntityStore().getStore();
                if (!st.isProcessing() && b.ref != null && b.ref.isValid()) {
                    Vector3d pt = punta(b);
                    Pulido.particulas(st, Gancho.P_FALLO, pt);
                    sonidoVar(st, Pulido.SND_ENCAJE, pt, 0.6f, azar(0.6, 0.78));
                }
            } catch (Throwable e) {
            }
        }
    }

    static Vector3d puntaDe(World w) {
        Brazo b = BRAZOS.get(w);
        return b == null || b.ref == null || !b.ref.isValid() ? null : punta(b);
    }

    private static Vector3d punta(Brazo b) {
        double pend = b.pend * BALANCEO_VISTO;
        double lado = Math.sin(pend) * PUNTA_ALTO * ESCALA;
        return Giro.punto(b.w, new Vector3d(b.pos).add(-Math.sin(b.rumbo) * PUNTA_FUERA * ESCALA + Math.cos(b.rumbo) * lado,
                Math.cos(pend) * PUNTA_ALTO * ESCALA, -Math.cos(b.rumbo) * PUNTA_FUERA * ESCALA - Math.sin(b.rumbo) * lado));
    }

    private static double rumboHacia(Brazo b, Vector3d p) {
        Vector3d pie = Giro.punto(b.w, b.pos);
        double dx = p.x - pie.x, dz = p.z - pie.z;
        if (dx * dx + dz * dz < 1e-6) {
            return b.rumbo;
        }
        return envolver(Math.atan2(-dx, -dz) - Giro.guinada(b.w, b.pos));
    }

    private static double dif(double a, double b) {
        return envolver(a - b);
    }

    private static double envolver(double a) {
        while (a > Math.PI) {
            a -= 2 * Math.PI;
        }
        while (a < -Math.PI) {
            a += 2 * Math.PI;
        }
        return a;
    }

    private static Montones.Monton elegir(World w, AccesoTren.Estado t) {
        List<Montones.Monton> l = Montones.POR_MUNDO.get(w);
        if (l == null) {
            return null;
        }
        Montones.Monton mejor = null;
        double md = Double.MAX_VALUE;
        for (Montones.Monton m : l) {
            if (!m.vivo()) {
                continue;
            }
            double dx = Math.max(0, Math.max(t.x() + X0 - MARGEN_X - m.centro.x, m.centro.x - (t.x() + X1 + MARGEN_X)));
            double dz = Math.abs(m.centro.z - t.ez());
            if (dx > 0 || dz > ALCANCE) {
                continue;
            }
            double d = Math.abs(m.centro.x - (t.x() + (X0 + X1) / 2)) + dz;
            if (d < md) {
                md = d;
                mejor = m;
            }
        }
        return mejor;
    }

    private static Ref<EntityStore> elegirSuelto(Store<EntityStore> st, AccesoTren.Estado t) {
        if (st.isProcessing()) {
            return null;
        }
        double ejeZ = t.ez();
        Ref<EntityStore> mejor = null;
        double md = Double.MAX_VALUE;
        for (Ref<EntityStore> r : Gancho.sueltos(st)) {
            if (r == null || !r.isValid()) {
                continue;
            }
            TransformComponent tc = st.getComponent(r, TransformComponent.getComponentType());
            if (tc == null) {
                continue;
            }
            Vector3d q = tc.getPosition();
            double rx = q.x - t.x(), rz = q.z - ejeZ, ry = q.y - t.ey();
            if (rx < X0 - ATRAS_ITEMS || rx > X1 + MARGEN_X || Math.abs(rz) > ALCANCE || ry > ALTO_ITEMS || ry < -HONDO_ITEMS) {
                continue;
            }
            if (rx >= TREN_X0 && rx <= TREN_X1 && Math.abs(rz) <= TREN_Z && ry >= TREN_Y0 && ry <= TREN_Y1) {
                continue;
            }
            double d = Math.abs(rz) + Math.max(0, (X0 - rx)) * 0.5;
            if (d < md) {
                md = d;
                mejor = r;
            }
        }
        return mejor;
    }

    static UUID jugador(World w, Store<EntityStore> st, Vector3d c) {
        UUID mejor = null;
        double md = 80 * 80;
        for (PlayerRef pr : w.getPlayerRefs()) {
            Ref<EntityStore> ref = pr.getReference();
            TransformComponent tc = ref == null || !ref.isValid() ? null : st.getComponent(ref, TransformComponent.getComponentType());
            if (tc == null || st.getComponent(ref, com.hypixel.hytale.server.core.modules.entity.damage.DeathComponent.getComponentType()) != null) {
                continue;
            }
            double d = tc.getPosition().distanceSquared(c);
            if (d < md) {
                md = d;
                mejor = pr.getUuid();
            }
        }
        return mejor;
    }
}

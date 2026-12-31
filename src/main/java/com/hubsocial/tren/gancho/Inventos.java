package com.hubsocial.tren.gancho;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Predicate;
import org.joml.Vector3d;

final class Inventos {
    static final double TURBO_BASE_S = 6, TURBO_RANGO_S = 1, TURBO_BOTIN = 2, VETA_VIDA_S = 14;
    static final double RECARGA_PUNTO = 0.08;
    static final double P_TIRON = 6, P_AUTO = 2, P_PALO = 2, P_PALOS_MAX = 16, P_GOLPE = 3, P_AIRE = 9, P_VETA = 15;
    static final double[] CHIMENEA_S = {0, 26, 22, 18, 14}, VETA_S = {0, 34, 24, 18}, CORAZA_S = {0, 24, 21, 18, 15, 12},
            CANON_S = {0, 9, 8, 7, 5.5};
    static final double[] REVENTON = {0, 0.15, 0.25, 0.35};
    static final double G_BALA = 12, VEL_BALA = 26;
    private static final String CANON = "HS_Gancho_Canon", BALA = "HS_Gancho_Bala", ESCUDO = "HS_Gancho_Escudo";
    private static final String S_CANON = "SFX_Weapon_Goblin_Cannon_Fire", S_BOOM = "SFX_Gobliterator_Rocket_Barrage_Explosion";
    private static final double[][] SITIO = {{5.2, 4.0}, {5.2, -4.0}, {-5.2, 4.0}, {-5.2, -4.0}};
    private static final int MAX_PAREJAS = SITIO.length / 2;
    private static final double REPOSO_CANON = -Math.PI / 2;
    static final double CANON_Y = 1.0;
    static final float ESC_CANON = 1.0f, ESC_BALA = 0.34f;
    private static final int MAX_NUMEROS = 8;

    static final Map<World, Estado> MUNDOS = new ConcurrentHashMap<>();
    static volatile double multBotin = 1;
    static int turbos, disparos, impactos, despedidos, cajas, vetas, vetasCogidas, reventones;

    static final class Canon {
        Ref<EntityStore> ref;
        double x, z, yaw, meta, recarga = 2, retroceso = 9;
        boolean cargado;
        double humo;
    }

    private static final String S_CARGA = "SFX_Weapon_Goblin_Cannon_Charge";
    private static final double GIRO_MAX = 3.2, TOLERA = 0.10;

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
        return (float) ThreadLocalRandom.current().nextDouble(a, b);
    }

    static final class Bala {
        Ref<EntityStore> ref, enemigo;
        Montones.Monton monton;
        final Vector3d pos = new Vector3d(), vel = new Vector3d();
        double t, dura, estela;
    }

    static final class Numero {
        Ref<EntityStore> ref;
        Vector3d pos;
        double t, dura, yaw;
        float esc;
        String txt;
    }

    static final class Estado {
        final World w;
        volatile Vector3d p;
        volatile double v;
        volatile long visto;
        double turbo, fuego, chimenea, veta, coraza, vetaVida, vetaT, escupe;
        int porEscupir, salvas;
        boolean regalo;
        int seguros;
        final List<Canon> canones = new ArrayList<>();
        final List<Ref<EntityStore>> escudos = new ArrayList<>(), lingotes = new ArrayList<>();
        final List<Bala> balas = new ArrayList<>();
        final List<Numero> numeros = new ArrayList<>();
        Montones.Monton oro;
        String estreno;
        double estrenoEn;

        Estado(World w) {
            this.w = w;
        }
    }

    private Inventos() {
    }

    private static volatile Map<String, Method> TREN = Map.of();
    private static volatile boolean sinTren;
    private static volatile long calderaAvisada;

    static Object tren(String n, Object... a) {
        if (sinTren) {
            return null;
        }
        try {
            if (TREN.isEmpty()) {
                Map<String, Method> m = new java.util.HashMap<>();
                for (Method x : Class.forName("com.hubsocial.tren.Enlace", true, AccesoTren.cargadorTren()).getDeclaredMethods()) {
                    x.setAccessible(true);
                    m.put(x.getName(), x);
                }
                TREN = m;
            }
            return TREN.get(n).invoke(null, a);
        } catch (ClassNotFoundException viejo) {
            sinTren = true;
            Bloques.log("[HS_TrenGancho] HS_Tren sin Enlace (version vieja): los inventos trabajan a medias");
        } catch (Throwable t) {
            Pulido.aviso1("enlace-" + n, "Enlace." + n + ": " + (t.getCause() == null ? t : t.getCause()));
        }
        return null;
    }

    private static boolean si(Object o) {
        return Boolean.TRUE.equals(o);
    }

    static double turboDura(int rango) {
        return TURBO_BASE_S + TURBO_RANGO_S * rango;
    }

    static boolean enTurbo(World w) {
        Estado e = MUNDOS.get(w);
        return e != null && e.turbo > 0;
    }

    static String rotulo() {
        for (Estado e : MUNDOS.values()) {
            return e.turbo > 0 ? T.r("hsgancho.turbo.botin") : "";
        }
        return "";
    }

    static void presion(World w, double cuanta) {
        tren("recargarTurbo", w, cuanta * RECARGA_PUNTO);
    }

    static void llenar(World w) {
        Estado e = MUNDOS.get(w);
        if (e != null) {
            e.regalo = true;
        }
    }

    private static void arrancarTurbo(Estado e) {
        turbos++;
        e.fuego = 0;
        multBotin = TURBO_BOTIN;
        tren("vapor", e.w, true);
        tren("saltar", e.w, 2.2);
        Store<EntityStore> st = e.w.getEntityStore().getStore();
        Vector3d c = (Vector3d) tren("chimenea", e.w);
        if (c != null) {
            Pulido.particulas(st, "Explosion_Medium", c);
            Pulido.sonido3d(st, S_BOOM, c);
        }
    }

    private static void pararTurbo() {
        multBotin = 1;
    }
    static int tiron(World w, Store<EntityStore> st, Montones.Monton mon, String item, int n, UUID dueno, boolean auto) {
        int q = MejorasTren.conBonus(n);
        Estado e = MUNDOS.get(w);
        if (e == null || e.p == null || st.isProcessing()) {
            return q;
        }
        Vector3d c = new Vector3d(mon.centro).add(0, 2.2, 0);
        String grito = "";
        if (mon == e.oro) {
            int x = MejorasTren.nivel(MejorasTren.MIRADOR) >= 3 ? 8 : 5;
            q *= x;
            grito = T.r("hsgancho.veta.grito", "x", x);
            vetasCogidas++;
            quitarVeta(e, st);
            Pulido.particulas(st, Mesa.PARTICULAS_MEJORA, c);
            Pulido.sonido3d(st, Mesa.SONIDO_MEJORA, e.p);
            presion(w, P_VETA);
        } else if (e.seguros > 0
                || ThreadLocalRandom.current().nextDouble() < REVENTON[Math.min(3, MejorasTren.nivel(MejorasTren.CARGA))]) {
            e.seguros = Math.max(0, e.seguros - 1);
            q *= 3;
            grito = T.r("hsgancho.grito.reventon");
            reventones++;
            Pulido.particulas(st, "Explosion_Medium", mon.centro);
            Pulido.particulas(st, mon.madera() ? "Block_Break_Wood" : "Block_Break_Stone", c);
            Pulido.sonido3d(st, S_BOOM, mon.centro);
        }
        boolean gordo = !grito.isEmpty();
        numero(e, st, (gordo ? grito + " \n " : "") + "+" + q + " " + Pulido.corto(item), c, dueno, gordo ? 1.9 : 1.1, gordo ? 1.5 : 1);
        presion(w, auto ? P_AUTO : P_TIRON);
        return q;
    }

    static int alVuelo(World w, Store<EntityStore> st, Vector3d p, String item, int n, UUID dueno) {
        int q = MejorasTren.conBonus(n);
        Estado e = MUNDOS.get(w);
        if (e != null && !st.isProcessing()) {
            numero(e, st, T.r("hsgancho.grito.vuelo") + " \n +" + q + " " + Pulido.corto(item), p, dueno, 1.5, 1.3);
            presion(w, P_AIRE);
        }
        return q;
    }

    private static void numero(Estado e, Store<EntityStore> st, String txt, Vector3d p, UUID para, double dura, double grande) {
        if (p == null || e.p == null) {
            return;
        }
        if (e.numeros.size() >= MAX_NUMEROS) {
            Modelos.quitar(st, e.numeros.remove(0).ref);
        }
        Ref<EntityStore> r = para == null ? null : e.w.getEntityRef(para);
        TransformComponent tc = r == null || !r.isValid() || r.getStore() != st ? null
                : st.getComponent(r, TransformComponent.getComponentType());
        Vector3d ojo = tc == null ? new Vector3d(e.p).add(0, 1, 0) : tc.getPosition();
        Numero q = new Numero();
        q.pos = new Vector3d(p);
        q.dura = dura;
        q.txt = txt;
        q.yaw = Math.atan2(p.x - ojo.x, p.z - ojo.z);
        q.esc = (float) (Math.max(0.5, Math.min(2.4, p.distance(ojo) * 0.085)) * grande);
        q.ref = Pulido.crearRotulo(st, txt, q.pos, 0, 0.02f);
        if (q.ref != null) {
            e.numeros.add(q);
        }
    }

    static void estrenar(World w, MejorasTren.Rama r) {
        Estado e = MUNDOS.get(w);
        int n = MejorasTren.nivel(r);
        if (e == null || n < 1) {
            return;
        }
        if (r != MejorasTren.VAGONES) {
            Combustible.avisoTren(w, true, T.r("hsgancho.yunque.rango", "rama", MejorasTren.ramaT(r), "n", n),
                    T.r("hsgancho.yunque.sube", "que", MejorasTren.nivelT(r, n), "botin", MejorasTren.botinT(MejorasTren.nivelTren(), false)));
        }
        tren("vapor", w, true);
        if (e.estreno != null) {
            estrenoYa(e);
        }
        PiezasTren.volar(w, r);
        e.estreno = r.id();
        e.estrenoEn = r == MejorasTren.VAGONES ? 4.5 : 1.2;
    }

    private static void estrenoYa(Estado e) {
        switch (e.estreno) {
            case "motor" -> e.regalo = true;
            case "caldera" -> e.porEscupir += 3 + MejorasTren.nivel(MejorasTren.CALDERA);
            case "carga" -> e.seguros = 3;
            case "grua" -> {
                Grua.yaMismo();
                e.seguros = 3;
            }
            case "mirador" -> e.veta = 999;
            case "blindaje" -> {
                e.coraza = -1;
                e.salvas = 3;
            }
            default -> {
            }
        }
        e.estreno = null;
    }

    static final double FORJA_POR_RANGO = 0.04;
    private static volatile double forjaPuesta = 1, chapaPuesta = 1;
    private static final java.util.Set<World> FORJA_AVISADA = ConcurrentHashMap.newKeySet();

    static double forja() {
        int n = 0;
        for (MejorasTren.Rama r : MejorasTren.RAMAS) {
            if (r != MejorasTren.CARGA) {
                n += MejorasTren.nivel(r);
            }
        }
        return Math.min(2, 1 + FORJA_POR_RANGO * n);
    }

    private static void forjaZona3(World w) {
        boolean z3 = Mapa.tramo() >= 6;
        double m = z3 ? forja() : 1;
        if (m != forjaPuesta) {
            forjaPuesta = m;
            tren("forjar", m);
        }
        double ch = Eleccion.multDano();
        if (ch != chapaPuesta) {
            chapaPuesta = ch;
            tren("chapa", ch);
        }
        if (!z3) {
            FORJA_AVISADA.remove(w);
        } else if (m > 1.001 && FORJA_AVISADA.add(w)) {
            String x = String.format(java.util.Locale.ROOT, "%.2f", m).replace('.', ',');
            Combustible.avisoTren(w, true, T.r("hsgancho.forja"), T.r("hsgancho.forja.sub", "m", x));
        }
    }

    private static volatile int[] celebrado;

    private static void celebrar(World w) {
        if (!(tren("celebraciones") instanceof int[] c)) {
            return;
        }
        int[] antes = celebrado;
        celebrado = c;
        if (antes == null || (c[0] == antes[0] && c[1] == antes[1])) {
            return;
        }
        Vector3d esq = TrenMesa.esquinaCaldera(w);
        if (esq == null) {
            return;
        }
        Vector3d boca = new Vector3d(esq.x - 0.05, esq.y + 0.85, esq.z + 0.5);
        if (c[1] > antes[1]) {
            Caldera.celebrarEncargo(w, boca);
        } else if (c[0] > antes[0]) {
            Caldera.celebrarLinea(w, boca);
        }
    }

    static void procesar(World w, double paso) {
        forjaZona3(w);
        long ya = System.nanoTime();
        if (ya - calderaAvisada > 1_000_000_000L) {
            calderaAvisada = ya;
            Vector3d cq = TrenMesa.esquinaCaldera(w);
            if (cq != null) {
                tren("calderaEn", w, cq.x, cq.y, cq.z);
            }
        }
        celebrar(w);
        Estado e = MUNDOS.get(w);
        Store<EntityStore> st = w.getEntityStore().getStore();
        if (e == null || e.p == null || st.isProcessing()) {
            return;
        }
        if (System.nanoTime() - e.visto > 3_000_000_000L || Mapa.tramo() >= 6) {
            quitar(w);
            return;
        }
        double dt = Math.min(paso, 0.2);
        double queda = tren("turboQueda", w, turboDura(MejorasTren.nivel(MejorasTren.MOTOR))) instanceof Double d ? d : 0;
        if (queda > 0 && e.turbo <= 0) {
            arrancarTurbo(e);
        } else if (queda <= 0 && e.turbo > 0) {
            pararTurbo();
        }
        e.turbo = queda;
        if (e.regalo && si(tren("turboYa", w))) {
            e.regalo = false;
        }
        if (e.turbo > 0) {
            e.fuego -= dt;
            if (e.fuego <= 0) {
                e.fuego = 0.18;
                PiezasTren.fuego(w);
                tren("fuego", w);
            }
        }
        if (e.estreno != null) {
            e.estrenoEn -= dt;
            if (e.estrenoEn <= 0) {
                estrenoYa(e);
            }
        }
        tren("botin", MejorasTren.multBotin(MejorasTren.nivelTren()) * multBotin);
        PiezasTren.procesar(w, st, dt);
        chimenea(e, dt);
        veta(e, st, dt);
        coraza(e, st, dt);
        canones(e, st, dt);
        balas(e, st, dt);
        for (Iterator<Numero> it = e.numeros.iterator(); it.hasNext(); ) {
            Numero q = it.next();
            q.t += dt;
            double u = q.t / q.dura;
            if (u >= 1 || q.ref == null || !q.ref.isValid()) {
                Modelos.quitar(st, q.ref);
                it.remove();
                continue;
            }
            double k = u < 0.15 ? u / 0.15 * 1.2 : u < 0.25 ? 1.2 - 2 * (u - 0.15) : u > 0.8 ? (1 - u) / 0.2 : 1;
            Yunque.poner(st, q.ref, q.pos, 0, 1.8 * (1 - (1 - u) * (1 - u)), 0, 0, q.yaw, Math.max(0.02, q.esc * k));
        }
    }

    private static void chimenea(Estado e, double dt) {
        int n = MejorasTren.nivel(MejorasTren.CALDERA);
        if (n > 0 && Combustible.encendida) {
            e.chimenea += dt * (e.turbo > 0 ? 2 : 1);
            if (e.chimenea >= CHIMENEA_S[n]) {
                e.chimenea = 0;
                e.porEscupir += n;
            }
        }
        e.escupe -= dt;
        if (e.porEscupir > 0 && e.escupe <= 0) {
            e.escupe = 0.35;
            if (si(tren("caja", e.w))) {
                e.porEscupir--;
                cajas++;
            }
        }
    }

    private static void veta(Estado e, Store<EntityStore> st, double dt) {
        if (e.oro != null) {
            e.vetaVida -= dt;
            e.vetaT += dt;
            if (!e.oro.vivo() || e.vetaVida <= 0 || e.oro.centro.x < e.p.x - 45) {
                quitarVeta(e, st);
                return;
            }
            Vector3d c = e.oro.centro;
            for (int i = 0; i < e.lingotes.size(); i++) {
                double a = e.vetaT * 2.6 + i * Math.PI * 2 / e.lingotes.size();
                Yunque.poner(st, e.lingotes.get(i), c, 2.0 * Math.cos(a), 4.0 + 0.4 * Math.sin(e.vetaT * 4 + i), 2.0 * Math.sin(a), 0.3, -a, 3.0);
            }
            if ((int) (e.vetaT / 0.5) != (int) ((e.vetaT - dt) / 0.5)) {
                Pulido.particulas(st, Pulido.FX_CHISPAS, new Vector3d(c).add(0, 2, 0));
            }
            return;
        }
        int n = MejorasTren.nivel(MejorasTren.MIRADOR);
        if (n < 1) {
            return;
        }
        e.veta += dt * (e.turbo > 0 ? 2 : 1);
        if (e.veta < VETA_S[n]) {
            return;
        }
        Montones.Monton mon = monton(e, 6, 45, 24, 0);
        if (mon == null) {
            return;
        }
        e.veta = 0;
        e.oro = mon;
        e.vetaVida = VETA_VIDA_S;
        e.vetaT = 0;
        vetas++;
        for (int i = 0; i < 5; i++) {
            Ref<EntityStore> r = Modelos.crear(st, Mejoras.LINGOTE, mon.centro, 0f, 0f, 0.05f, true);
            if (r != null) {
                Pulido.tinte(st, r, Pulido.RESALTADO, true);
                e.lingotes.add(r);
            }
        }
        Pulido.particulas(st, Mesa.PARTICULAS_MEJORA, new Vector3d(mon.centro).add(0, 2, 0));
        Pulido.sonido3d(st, Pulido.SND_COMPRA, e.p);
        Combustible.avisoTren(e.w, false, T.r("hsgancho.veta"), T.r("hsgancho.veta.sub", "x", n >= 3 ? 8 : 5));
    }

    private static void quitarVeta(Estado e, Store<EntityStore> st) {
        e.lingotes.forEach(r -> Modelos.quitar(st, r));
        e.lingotes.clear();
        e.oro = null;
    }

    private static Montones.Monton monton(Estado e, double atras, double delante, double lado, double z) {
        List<Montones.Monton> l = Montones.POR_MUNDO.get(e.w);
        if (l == null) {
            return null;
        }
        Montones.Monton mejor = null;
        double md = Double.MAX_VALUE;
        for (Montones.Monton mon : l) {
            double dx = mon.centro.x - e.p.x, dz = Math.abs(mon.centro.z - e.p.z);
            if (!mon.vivo() || mon == e.oro || dx < -atras || dx > delante || dz > lado) {
                continue;
            }
            boolean apuntado = false;
            for (Bala b : e.balas) {
                apuntado |= b.monton == mon;
            }
            double d = Math.abs(dx - (delante - atras) / 2) + dz + (z * (mon.centro.z - e.p.z) < 0 ? 100 : 0);
            if (!apuntado && d < md) {
                md = d;
                mejor = mon;
            }
        }
        return mejor;
    }

    private static void coraza(Estado e, Store<EntityStore> st, double dt) {
        int n = MejorasTren.nivel(MejorasTren.BLINDAJE);
        while (e.escudos.size() > n * 2) {
            Modelos.quitar(st, e.escudos.remove(e.escudos.size() - 1));
        }
        while (e.escudos.size() < n * 2) {
            Ref<EntityStore> r = Modelos.crear(st, ESCUDO, e.p, 0f, 0f, 0.05f, true);
            if (r == null) {
                Pulido.aviso1("escudo", "coraza: " + Modelos.ultimoFallo);
                break;
            }
            e.escudos.add(r);
        }
        if (n < 1) {
            return;
        }
        if (e.coraza < 0) {
            e.coraza = 0;
            soltarVapor(e, n, true);
            return;
        }
        e.coraza += dt * (e.turbo > 0 ? 2 : 1);
        if (e.coraza >= CORAZA_S[n] && soltarVapor(e, n, false)) {
            e.coraza = 0;
        }
    }

    private static boolean soltarVapor(Estado e, int n, boolean siempre) {
        Object o = tren("despedir", e.w, 1 + n);
        int k = o instanceof Integer i ? i : 0;
        if (k == 0 && !siempre) {
            return false;
        }
        tren("vapor", e.w, false);
        Pulido.sonido3d(e.w.getEntityStore().getStore(), S_BOOM, e.p);
        if (k > 0) {
            despedidos += k;
            presion(e.w, 5 * k);
            Combustible.avisoTren(e.w, false, T.r("hsgancho.coraza"), T.r("hsgancho.coraza.sub", "n", k));
        }
        return true;
    }

    private static Vector3d boca(Estado e, Canon c) {
        return new Vector3d(e.p.x + c.x - Math.sin(c.yaw) * 0.58, e.p.y + CANON_Y + 1.14, e.p.z + c.z - Math.cos(c.yaw) * 0.58);
    }

    private static void canones(Estado e, Store<EntityStore> st, double dt) {
        int parejas = Math.min(MAX_PAREJAS, MejorasTren.canones());
        int n = parejas * 2;
        while (e.canones.size() > n) {
            Modelos.quitar(st, e.canones.remove(e.canones.size() - 1).ref);
        }
        while (e.canones.size() < n) {
            Canon c = new Canon();
            double[] h = SITIO[e.canones.size()];
            c.x = h[0];
            c.z = h[1];
            c.yaw = c.meta = c.z > 0 ? Math.PI : 0;
            c.ref = Modelos.crear(st, CANON, e.p, 0f, 0f, 0.05f, true);
            if (c.ref == null) {
                return;
            }
            c.yaw = c.meta = REPOSO_CANON;
            c.recarga = 2 + (e.canones.size() / 2) * 0.7 + (e.canones.size() % 2) * 0.35;
            e.canones.add(c);
        }
        if (n == 0) {
            return;
        }
        boolean salva = e.salvas > 0, gastada = false;
        List<Ref<EntityStore>> en = null;
        for (int i = 0; i < n; i++) {
            Canon c = e.canones.get(i);
            c.retroceso += dt;
            if (c.humo > 0) {
                double antes = c.humo;
                c.humo -= dt;
                if (Math.floor(antes / 0.4) != Math.floor(Math.max(0, c.humo) / 0.4)) {
                    Pulido.particulas(st, "Smoke_Black", boca(e, c));
                }
            }
            c.recarga -= dt * (e.turbo > 0 ? 2.5 : 1) * (salva ? 6 : 1);
            if (c.recarga > 0.5) {
                continue;
            }
            if (en == null) {
                @SuppressWarnings("unchecked")
                List<Ref<EntityStore>> l = (List<Ref<EntityStore>>) tren("enemigos", e.w);
                en = l == null ? List.of() : l;
            }
            Bala b = objetivo(e, st, c, en);
            if (b == null) {
                c.recarga = Math.max(c.recarga, 0.3);
                c.meta = REPOSO_CANON;
                c.cargado = false;
                continue;
            }
            Vector3d o = blanco(st, b), de = boca(e, c);
            if (o == null) {
                continue;
            }
            c.meta = Math.atan2(de.x - o.x, de.z - o.z);
            if (!c.cargado) {
                c.cargado = true;
                sonidoVar(st, S_CARGA, de, 0.7f, azar(0.92, 1.08));
            }
            if (c.recarga > 0 || Math.abs(Math.IEEEremainder(c.meta - c.yaw, Math.PI * 2)) > TOLERA) {
                c.recarga = Math.max(c.recarga, -0.6);
                if (c.recarga > -0.6) {
                    continue;
                }
            }
            disparar(e, st, c, b);
            c.cargado = false;
            c.recarga = CANON_S[Math.min(CANON_S.length - 1, parejas)] * ThreadLocalRandom.current().nextDouble(0.85, 1.15);
            if (salva && !gastada) {
                gastada = true;
                e.salvas--;
            }
        }
    }

    private static Bala objetivo(Estado e, Store<EntityStore> st, Canon c, List<Ref<EntityStore>> en) {
        Bala b = new Bala();
        Vector3d de = boca(e, c);
        double md = 34 * 34, lado = c.z >= 0 ? 1 : -1;
        for (Ref<EntityStore> r : en) {
            if (r == null || !r.isValid() || r.getStore() != st
                    || st.getComponent(r, com.hypixel.hytale.server.core.entity.entities.Player.getComponentType()) != null
                    || st.getComponent(r, com.hypixel.hytale.server.core.modules.entity.damage.DeathComponent.getComponentType()) != null) {
                continue;
            }
            TransformComponent t = st.getComponent(r, TransformComponent.getComponentType());
            if (t == null || (t.getPosition().z - e.p.z) * lado < -1.0) {
                continue;
            }
            double d = t.getPosition().distanceSquared(de);
            if (d < md && d > 6) {
                md = d;
                b.enemigo = r;
            }
        }
        return b.enemigo == null ? null : b;
    }

    private static Vector3d blanco(Store<EntityStore> st, Bala b) {
        if (b.monton != null) {
            return new Vector3d(b.monton.centro).add(0, 1, 0);
        }
        TransformComponent t = b.enemigo != null && b.enemigo.isValid()
                ? st.getComponent(b.enemigo, TransformComponent.getComponentType()) : null;
        return t == null ? null : new Vector3d(t.getPosition()).add(0, 0.9, 0);
    }

    private static void disparar(Estado e, Store<EntityStore> st, Canon c, Bala b) {
        Vector3d o = blanco(st, b);
        c.yaw = c.meta;
        b.pos.set(boca(e, c));
        if (b.enemigo != null && Math.abs(o.z - e.p.z) < 6) {
            o.x += e.v * 0.4;
        }
        b.dura = Math.max(0.35, Math.min(1.3, o.distance(b.pos) / VEL_BALA));
        b.vel.set(o).sub(b.pos).div(b.dura).add(0, G_BALA * b.dura / 2, 0);
        b.ref = Modelos.crear(st, BALA, b.pos, 0f, 0f, ESC_BALA, true);
        if (b.ref == null) {
            Pulido.aviso1("bala", "cañones: " + Modelos.ultimoFallo);
            return;
        }
        c.retroceso = 0;
        c.humo = 1.6;
        disparos++;
        e.balas.add(b);
        Vector3d f = new Vector3d(b.pos).add(-Math.sin(c.yaw) * 0.5, 0, -Math.cos(c.yaw) * 0.5);
        Pulido.particulas(st, "Explosion_Small", f);
        Pulido.particulas(st, "Smoke_Black", b.pos);
        sonidoVar(st, S_CANON, b.pos, azar(0.9, 1.0), azar(0.88, 1.1));
    }

    private static void balas(Estado e, Store<EntityStore> st, double dt) {
        for (Bala b : new ArrayList<>(e.balas)) {
            b.t += dt;
            if (b.t < b.dura && b.ref.isValid()) {
                b.vel.y -= G_BALA * dt;
                b.pos.add(b.vel.x * dt, b.vel.y * dt, b.vel.z * dt);
                Yunque.poner(st, b.ref, b.pos, 0, 0, 0, b.t * 14, b.t * 5, ESC_BALA);
                b.estela -= dt;
                if (b.estela <= 0) {
                    b.estela = 0.3;
                    Pulido.particulas(st, "Smoke_Black", b.pos);
                }
                continue;
            }
            e.balas.remove(b);
            Modelos.quitar(st, b.ref);
            Vector3d o = blanco(st, b), p = o == null ? b.pos : o;
            Pulido.particulas(st, "Explosion_Medium", p);
            Pulido.particulas(st, "Block_Land_Hard_Dust", new Vector3d(p).sub(0, 0.8, 0));
            Pulido.particulas(st, "Smoke_Black", p);
            sonidoVar(st, S_BOOM, p, azar(0.85, 1.0), azar(0.85, 1.12));
            if (b.enemigo != null) {
                impactos++;
                tren("golpear", e.w, b.enemigo, 14f + 8f * MejorasTren.nivel(MejorasTren.BLINDAJE));
                presion(e.w, P_AUTO);
            } else if (b.monton.vivo()) {
                impactos++;
                Pulido.particulas(st, b.monton.madera() ? "Block_Break_Wood" : "Block_Break_Stone", p);
                UUID d = Grua.jugador(e.w, st, b.monton.centro);
                if (d != null) {
                    Gancho.tironGrua(e.w, st, b.monton, d);
                }
            }
        }
    }

    static void arrastrar(Store<EntityStore> st, World w, Vector3d p, double dt, double dx) {
        Estado e = MUNDOS.computeIfAbsent(w, Estado::new);
        e.p = p;
        e.visto = System.nanoTime();
        if (dt > 1e-6) {
            e.v = dx / dt;
        }
        PiezasTren.arrastrar(st, w, p, dt);
        double k = 1 - Math.exp(-dt * 7);
        for (Canon c : e.canones) {
            double d = Math.IEEEremainder(c.meta - c.yaw, Math.PI * 2) * k, m = GIRO_MAX * dt;
            c.yaw += Math.max(-m, Math.min(m, d));
            double r = c.retroceso, q = 0, cab = 0;
            if (r < 0.7) {
                double env = Math.exp(-r * 6.5);
                q = 0.18 * env * Math.cos(r * 7.5);
                cab = 0.16 * env * Math.cos(r * 9);
            }
            Yunque.poner(st, c.ref, p, c.x + Math.sin(c.yaw) * q, CANON_Y + Math.max(0, q) * 0.12,
                    c.z + Math.cos(c.yaw) * q, -cab, c.yaw + Math.PI, ESC_CANON);
        }
        for (int i = 0; i < e.escudos.size(); i++) {
            int j = i / 2, l = i % 2 == 0 ? 1 : -1;
            double x = (j % 2 == 0 ? 1 : -1) * ((j + 1) / 2) * 1.9;
            Yunque.poner(st, e.escudos.get(i), p, x, -0.75, l * 4.85, 0, l > 0 ? Math.PI : 0, 1.5);
        }
    }

    static void quitar(World w) {
        Estado e = MUNDOS.remove(w);
        if (e == null) {
            return;
        }
        Store<EntityStore> st = w.getEntityStore().getStore();
        quitarVeta(e, st);
        PiezasTren.quitar(w, st);
        e.canones.forEach(c -> Modelos.quitar(st, c.ref));
        e.escudos.forEach(r -> Modelos.quitar(st, r));
        e.balas.forEach(b -> Modelos.quitar(st, b.ref));
        e.numeros.forEach(q -> Modelos.quitar(st, q.ref));
        if (e.turbo > 0) {
            pararTurbo();
        }
    }

    static void purgar(Predicate<World> muerto) {
        PiezasTren.purgar(muerto);
        for (Estado e : new ArrayList<>(MUNDOS.values())) {
            if (muerto.test(e.w)) {
                MUNDOS.remove(e.w);
                if (e.turbo > 0) {
                    pararTurbo();
                }
            }
        }
    }
}

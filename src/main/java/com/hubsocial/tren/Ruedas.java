package com.hubsocial.tren;

import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.math.vector.Rotation3f;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.ConcurrentHashMap;
import org.joml.Vector3d;

final class Ruedas {
    static final String EJE = "HS_Tren_Util_Eje", BIELA = "HS_Tren_Util_Biela";
    static final String EJE_CARRO = "HS_Tren_Util_Eje_Carro";
    static final float ESCALA = 4f;
    static final String ENGANCHE = "HS_Tren_Util_Enganche";
    static final double ENG_Y = -2.2;
    static final double ENG_LARGO = 4.4, ENG_TUERCE = 0.75;
    static final double RADIO = 1, CENTRO = -2, MUNECA = 0.55, CUELGA = 0.25;
    private static final double RUEDA_ALTO = -RADIO + 0.1;
    private static final float DE_LADO = (float) (Math.PI / 2);

    private static final class Juegos {
        int fase = -1;
        double angulo, colgado, vibra, vAntes, altoAntes, chispas;
        long ultimoNs;
        boolean aireAntes;
        final java.util.concurrent.ConcurrentLinkedQueue<double[]> chispasPend = new java.util.concurrent.ConcurrentLinkedQueue<>();
        final List<Entidades.Ent> ejes = new ArrayList<>(), bielas = new ArrayList<>();
        final List<Double> xEje = new ArrayList<>(), xBiela = new ArrayList<>();
        final List<Entidades.Ent> enganches = new ArrayList<>();
        final List<Integer> juntas = new ArrayList<>();
    }

    private static final Map<World, Juegos> POR_MUNDO = new ConcurrentHashMap<>();

    private Ruedas() {
    }

    static void paso(Juego j, Store<EntityStore> st) {
        if (st.isProcessing() || j.ultimaPos == null) {
            return;
        }
        Juegos r = POR_MUNDO.computeIfAbsent(j.mundo, k -> new Juegos());
        if (r.fase != Fases.actual && !j.tren.reconstruyendo()) {
            vaciar(r);
            r.fase = Fases.actual;
            for (int c : Vagones.juntas(Fases.actual())) {
                r.juntas.add(c);
                r.enganches.add(null);
            }
            int[] e = Diseno.forma().ejes();
            for (int i = 0; i < e.length; i++) {
                r.xEje.add(e[i] + 0.5);
                r.ejes.add(null);
                if (i > 0 && i < e.length - 1 && e[i] - e[i - 1] == 4 && e[i + 1] - e[i] == 4 && !r.xBiela.contains(e[i] - 3.5)) {
                    r.xBiela.add(e[i] + 0.5);
                    r.bielas.add(null);
                }
            }
        }
        rellenar(r.ejes, r.fase == 1 ? EJE_CARRO : EJE, st, j.ultimaPos);
        rellenar(r.bielas, BIELA, st, j.ultimaPos);
        for (int i = 0; i < r.enganches.size(); i++) {
            if (r.enganches.get(i) == null || !r.enganches.get(i).viva()) {
                Vector3d p = j.ultimaPos;
                r.enganches.set(i, Entidades.crear(st, Entidades.modelo(ENGANCHE, 1f), new Vector3d(p.x + r.juntas.get(i) + 0.5, p.y + ENG_Y, p.z), 0f, 1f, false, null));
            }
        }
        soltarChispas(r, j.mundo);
    }

    private static void rellenar(List<Entidades.Ent> l, String asset, Store<EntityStore> st, Vector3d p) {
        for (int i = 0; i < l.size(); i++) {
            if (l.get(i) == null || !l.get(i).viva()) {
                l.set(i, Entidades.crear(st, Entidades.modelo(asset, 1f), new Vector3d(p.x, p.y + CENTRO, p.z), DE_LADO, ESCALA, false, null));
            }
        }
    }

    static void arrastrarTick(Store<EntityStore> st, World w, Tren tren, Vector3d piv, double dx) {
        Juegos r = POR_MUNDO.get(w);
        if (r == null) {
            return;
        }
        long ahora = System.nanoTime();
        double dt = r.ultimoNs == 0 ? 0.05 : Math.max(0.001, Math.min(0.2, (ahora - r.ultimoNs) / 1e9));
        r.ultimoNs = ahora;
        double v = tren.frenoCarga ? 0 : tren.velocidad;
        r.angulo = Math.IEEEremainder(r.angulo + dx / RADIO, Math.PI * 2);
        boolean aire = tren.salto.enAire();
        double alto = tren.salto.alto;

        double objetivo = Math.max(0, alto - CUELGA);
        double k = objetivo > r.colgado ? 14 : 38;
        r.colgado += (objetivo - r.colgado) * (1 - Math.exp(-k * dt));
        if (r.colgado < 0.002) {
            r.colgado = 0;
        }
        double vib = 0;
        r.vibra += dt * (26 + v * 1.5);
        if (!aire && r.colgado < 0.05 && v > 9) {
            vib = 0.022 * Math.min(1, (v - 9) / 10);
        }
        double rampa = tren.salto.rampa;
        double yRiel = tren.baseY + tren.flota + tren.navY + rampa + CENTRO;
        double y = yRiel + r.colgado;
        boolean enTierra = tren.flota == 0 && !aire;

        double cae = (r.altoAntes - alto) / dt;
        if ((r.aireAntes || r.altoAntes > 0.15) && alto <= 0.05 && cae > 2 && tren.flota == 0) {
            float esc = (float) (0.8 + Math.min(1, cae / 10) * 0.9);
            for (int i = 0; i < r.ejes.size(); i++) {
                double gx = Diseno.PIVOTE_X + r.xEje.get(i);
                for (int s = -1; s <= 1; s += 2) {
                    encolar(r, piv.x + r.xEje.get(i), yRiel + RUEDA_ALTO, piv.z + s * Efectos.RUEDA_Z + Serpiente.dz(gx), esc, Serpiente.dy(gx));
                }
            }
        }
        double acel = (v - r.vAntes) / dt;
        r.vAntes = v;
        r.chispas -= dt;
        if (enTierra && acel < -0.5 && v > 0.4 && !tren.frenoCarga && !tren.mando.bajandoTurbo && r.chispas <= 0 && !r.ejes.isEmpty()) {
            r.chispas = 0.09;
            int i = ThreadLocalRandom.current().nextInt(r.ejes.size());
            double gx = Diseno.PIVOTE_X + r.xEje.get(i);
            int s = ThreadLocalRandom.current().nextBoolean() ? 1 : -1;
            encolar(r, piv.x + r.xEje.get(i), yRiel + RUEDA_ALTO, piv.z + s * Efectos.RUEDA_Z + Serpiente.dz(gx), 0.8f, Serpiente.dy(gx));
        }
        r.aireAntes = aire;
        r.altoAntes = alto;

        Vagones.Estado ve = tren.vag;
        boolean porVagon = ve.conSueltos;
        for (int i = 0; i < r.ejes.size(); i++) {
            double gx = Diseno.PIVOTE_X + r.xEje.get(i);
            double vi = vib * Math.sin(r.vibra + i * 1.9);
            if (porVagon) {
                int s = Vagones.slotGrid(gx);
                double ye = tren.baseY + tren.flota + tren.navY + ve.rampa[s] + sy(tren, ve, s) + CENTRO + Math.max(0, ve.alto[s] - CUELGA)
                        + (r.xEje.get(i) - ve.cx[s]) * ve.pend[s];
                double cu = ve.alto[s] > 0.3 || ve.pend[s] != 0 ? 0 : Rampa.cuelga(piv.x + r.xEje.get(i), ve.rampa[s]);
                poner(st, r.ejes.get(i), piv.x + r.xEje.get(i), ye + vi - cu, piv.z + Serpiente.dz(gx), (float) r.angulo, gx, piv);
                continue;
            }
            double cuelga = aire ? 0 : Rampa.cuelga(piv.x + r.xEje.get(i), rampa);
            poner(st, r.ejes.get(i), piv.x + r.xEje.get(i), y + vi - cuelga + Serpiente.dy(gx), piv.z + Serpiente.dz(gx), (float) r.angulo,
                    gx, piv);
        }
        if (porVagon) {
            enganches(st, r, ve, piv, tren);
        }
        for (int i = 0; i < r.bielas.size(); i++) {
            double gx = Diseno.PIVOTE_X + r.xBiela.get(i);
            if (porVagon) {
                int s = Vagones.slotGrid(gx);
                double ye = tren.baseY + tren.flota + tren.navY + ve.rampa[s] + sy(tren, ve, s) + CENTRO + Math.max(0, ve.alto[s] - CUELGA)
                        + (r.xBiela.get(i) - ve.cx[s]) * ve.pend[s];
                double vi = vib * Math.sin(r.vibra + (i + 1) * 1.9 + 0.8) - (ve.alto[s] > 0.3 ? 0 : Rampa.cuelga(piv.x + r.xBiela.get(i), ve.rampa[s]));
                poner(st, r.bielas.get(i), piv.x + r.xBiela.get(i) + MUNECA * Math.sin(r.angulo), ye + vi + MUNECA * Math.cos(r.angulo),
                        piv.z + Serpiente.dz(gx), 0f, gx, piv);
                continue;
            }
            double vi = vib * Math.sin(r.vibra + (i + 1) * 1.9 + 0.8) - (aire ? 0 : Rampa.cuelga(piv.x + r.xBiela.get(i), rampa));
            poner(st, r.bielas.get(i), piv.x + r.xBiela.get(i) + MUNECA * Math.sin(r.angulo), y + vi + MUNECA * Math.cos(r.angulo) + Serpiente.dy(gx),
                    piv.z + Serpiente.dz(gx), 0f, gx, piv);
        }
    }

    private static double sy(Tren tren, Vagones.Estado ve, int s) {
        return Vagones.culebreoY(tren, s);
    }

    private static void enganches(Store<EntityStore> st, Juegos r, Vagones.Estado ve, Vector3d piv, Tren tren) {
        for (int i = 0; i < r.enganches.size(); i++) {
            Entidades.Ent e = r.enganches.get(i);
            TransformComponent t = e == null || !e.viva() ? null : st.getComponent(e.ref, TransformComponent.getComponentType());
            if (t == null) {
                continue;
            }
            int c = r.juntas.get(i);
            int sd = Vagones.slotDe(c), sa = Vagones.slotDe(c - 1);
            if (ve.gir[sd] || ve.gir[sa]) {
                Vector3d pd = Vagones.girarSlot(tren, sd, new Vector3d(piv.x + c + 0.5, ve.y[sd] + (c + 0.5 - ve.cx[sd]) * ve.pend[sd] + ENG_Y,
                        ve.z[sd]), piv);
                Vector3d pa = Vagones.girarSlot(tren, sa, new Vector3d(piv.x + c + 0.5, ve.y[sa] + (c + 0.5 - ve.cx[sa]) * ve.pend[sa] + ENG_Y,
                        ve.z[sa]), piv);
                t.setPosition(new Vector3d((pd.x + pa.x) / 2, (pd.y + pa.y) / 2, (pd.z + pa.z) / 2));
                t.setRotation(new Rotation3f((float) ((ve.ra[sd] + ve.ra[sa]) / 2), (float) ((ve.rg[sd] + ve.rg[sa]) / 2),
                        (float) ((ve.rc[sd] + ve.rc[sa]) / 2)));
                continue;
            }
            double yd = ve.y[sd] + (c - ve.cx[sd]) * ve.pend[sd], ya = ve.y[sa] + (c - ve.cx[sa]) * ve.pend[sa];
            double p = (ve.pend[sd] + ve.pend[sa]) / 2;
            if (!Vagones.pitch()) {
                p = (yd - ya) / ENG_LARGO;
            }
            double dz = ve.z[sd] - ve.z[sa];
            double cab = Math.max(-ENG_TUERCE, Math.min(ENG_TUERCE, Math.atan(p)));
            double yaw = -Math.max(-ENG_TUERCE, Math.min(ENG_TUERCE, Math.atan2(dz, ENG_LARGO)));
            t.setPosition(new Vector3d(piv.x + c + 0.5, (yd + ya) / 2 + 0.5 * Math.tan(cab) + ENG_Y, (ve.z[sd] + ve.z[sa]) / 2));
            t.setRotation(new com.hypixel.hytale.math.vector.Rotation3f(0f, (float) yaw, (float) (Vagones.SIGNO * cab)));
        }
    }

    private static void encolar(Juegos r, double x, double y, double z, float escala, double dy) {
        if (r.chispasPend.size() < 24) {
            r.chispasPend.add(new double[]{x, y + dy, z, escala});
        }
    }

    private static void soltarChispas(Juegos r, World w) {
        double[] c;
        while ((c = r.chispasPend.poll()) != null) {
            Efectos.fx(w, Efectos.P_CHISPAS, new Vector3d(c[0], c[1], c[2]), (float) c[3]);
        }
    }
    private static void poner(Store<EntityStore> st, Entidades.Ent e, double x, double y, double z, float giro, double gx, Vector3d piv) {
        TransformComponent t = e == null || !e.viva() ? null : st.getComponent(e.ref, TransformComponent.getComponentType());
        if (t != null) {
            t.setPosition(Serpiente.girar(gx, new Vector3d(x, y, z), piv));
            t.setRotation(Serpiente.orientar(gx, giro, DE_LADO, 0f));
        }
    }

    private static void vaciar(Juegos r) {
        r.ejes.forEach(Entidades::quitar);
        r.bielas.forEach(Entidades::quitar);
        r.enganches.forEach(Entidades::quitar);
        r.enganches.clear();
        r.juntas.clear();
        r.ejes.clear();
        r.bielas.clear();
        r.xEje.clear();
        r.xBiela.clear();
    }

    static void quitar(World w) {
        Juegos r = POR_MUNDO.remove(w);
        if (r != null) {
            vaciar(r);
        }
    }

    static int[] cuantas(World w) {
        Juegos r = POR_MUNDO.get(w);
        return r == null ? new int[2] : new int[]{(int) r.ejes.stream().filter(e -> e != null && e.viva()).count(),
                (int) r.bielas.stream().filter(e -> e != null && e.viva()).count()};
    }
}

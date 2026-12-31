package com.hubsocial.tren;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.server.core.modules.entity.damage.Damage;
import com.hypixel.hytale.server.core.modules.entity.damage.DamageCause;
import com.hypixel.hytale.server.core.modules.entity.damage.DamageSystems;
import com.hypixel.hytale.server.core.modules.entity.damage.DeathComponent;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import org.joml.Vector3d;

final class Enlace {
    private Enlace() {
    }

    static volatile double forja = 1;

    static volatile int lineasHechas, encargosHechos;

    static int[] celebraciones() {
        return new int[]{lineasHechas, encargosHechos};
    }

    static void forjar(Double m) {
        forja = m == null || !Double.isFinite(m) ? 1 : Math.max(1, Math.min(2, m));
    }

    private static Juego de(World w) {
        Juego j = w == null ? null : Juego.PARTIDAS.get(w);
        return j == null || j.retirado || j.ultimaPos == null || w.getEntityStore().getStore().isProcessing() ? null : j;
    }

    static boolean libre(World w) {
        Juego j = de(w);
        if (j == null || j.estado != Juego.Estado.MARCHA || j.tren.reconstruyendo() || j.tren.velocidad < 1) {
            return false;
        }
        int x0 = (int) (j.ultimaPos.x + Fases.actual().x0), x1 = (int) (j.ultimaPos.x + Fases.actual().x1 + j.tren.velocidad * 2 + 6);
        for (int x = x0; x <= x1; x += 4) {
            if (Tramos.tunelDe(x) >= 0 || Via.enEstacion(x)) {
                return false;
            }
        }
        return true;
    }

    static boolean saltar(World w, double alto) {
        Juego j = de(w);
        if (j == null || !libre(w) || j.tren.salto.enAire()) {
            return false;
        }
        j.tren.salto.pedir(alto, Salto.GRAVEDAD);
        return true;
    }

    static List<Ref<EntityStore>> enemigos(World w) {
        Juego j = de(w);
        return j == null || j.asaltos == null ? List.of() : j.asaltos.blancos();
    }

    static int despedir(World w, int cuantos) {
        Juego j = de(w);
        return j == null || j.asaltos == null ? 0 : j.asaltos.despedir(cuantos);
    }

    static void golpear(World w, Ref<EntityStore> r, float dano) {
        if (de(w) == null || r == null || !r.isValid()) {
            return;
        }
        Store<EntityStore> st = r.getStore();
        if (st.getComponent(r, DeathComponent.getComponentType()) == null) {
            DamageSystems.executeDamage(r, st, new Damage(new Damage.EnvironmentSource("hs_tren"), DamageCause.PHYSICAL, dano));
        }
    }

    static Double turboQueda(World w, Double dura) {
        Juego j = w == null ? null : Juego.PARTIDAS.get(w);
        if (j == null || j.retirado || j.estado == Juego.Estado.JEFE) {
            return 0.0;
        }
        Mando m = j.tren.mando;
        m.dura = Math.max(Mando.TURBO_DURA, dura);
        return m.turbo() ? m.turboHasta - m.reloj : 0.0;
    }

    static void recargarTurbo(World w, Double s) {
        Juego j = w == null ? null : Juego.PARTIDAS.get(w);
        if (j != null && s != null) {
            j.tren.mando.recargar(s);
        }
    }

    static Boolean turboYa(World w) {
        Juego j = de(w);
        if (j == null || !libre(w) || Cinematica.activa || j.velocidadForzada == 0) {
            return false;
        }
        Mando m = j.tren.mando;
        if (!m.turbo()) {
            m.disparar();
            m.usos--;
            Efectos.turbo(j.tren, w);
            j.titularTodosPeq(T.r("hstren.titulo.turbo"), T.r("hstren.titulo.turbo.regalo"));
        }
        return true;
    }

    static Integer encargosPartida(World w) {
        Juego j = de(w);
        return j == null ? 0 : j.tramo + (j.abierto && !Relevo.toca(j) ? 1 : 0);
    }

    static volatile double botin;
    static volatile double chimeneaMas;

    static void botin(Double x) {
        botin = x == null ? 0 : x;
    }

    static void chimeneaMas(Double y) {
        chimeneaMas = y == null ? 0 : y;
    }

    static double[] sitios() {
        Fases.Fase f = Fases.actual();
        return new double[]{f.n, f.caldera, f.chimenea[0] + 0.5, f.chimenea[1], f.x0};
    }

    static double[] pose(World w, Double dx) {
        Juego j = w == null ? null : Juego.PARTIDAS.get(w);
        if (j == null || j.tren == null) {
            return new double[3];
        }
        double gx = Diseno.PIVOTE_X + dx;
        double d = Vagones.dy(j.tren, gx + 0.5) - Vagones.dy(j.tren, gx - 0.5);
        return new double[]{Vagones.dy(j.tren, gx), Vagones.dz(j.tren, gx),
                Math.abs(d) > 1 || Vagones.torcido(j.tren) ? 0 : Vagones.SIGNO * Math.atan(d)};
    }

    static Boolean torcido(World w) {
        Juego j = w == null ? null : Juego.PARTIDAS.get(w);
        return j != null && Vagones.torcido(j.tren);
    }

    static double[] girar(World w, double[] q) {
        Juego j = w == null ? null : Juego.PARTIDAS.get(w);
        Vector3d piv = j == null || j.tren == null ? null : j.tren.posicion();
        if (piv == null) {
            return q;
        }
        Tren t = j.tren;
        double dx = q[0] - piv.x;
        int s = Vagones.slotVivo(dx);
        Vector3d p = new Vector3d(q[0], q[1], q[2]);
        if (t.vag.conSueltos && dx < Fases.actual().x0) {
            if (t.vag.cad <= 0) {
                double a = Vagones.alabeoExtra(t, s);
                double c = Math.abs(a) < 1e-4 ? Double.NaN : Rampa.articulado(w, dx);
                if (Double.isNaN(c)) {
                    return q;
                }
                double[] m = new double[9];
                Inclina.matriz(m, a, 0, 0);
                p = Inclina.aplicar(m, new Vector3d(p.x, c, piv.z), p);
                com.hypixel.hytale.math.vector.Rotation3f o = Inclina.componer(m, (float) q[3], (float) q[4], (float) q[5]);
                return new double[]{p.x, p.y, p.z, o.x, o.y, o.z};
            }
            p.y += Vagones.culebreoY(t, s);
            p.z += t.vag.z[s] - t.vag.z[Vagones.PRINCIPAL];
        }
        p = Vagones.girarSlot(t, s, p, piv);
        com.hypixel.hytale.math.vector.Rotation3f r = Vagones.orientarSlot(t, s, (float) q[3], (float) q[4], (float) q[5]);
        return new double[]{p.x, p.y, p.z, r.x, r.y, r.z};
    }

    static Vector3d chimenea(World w) {
        Juego j = de(w);
        if (j == null) {
            return null;
        }
        double[] c = Fases.actual().chimenea;
        Vector3d p = j.ultimaPos;
        return Vagones.enTren(j.tren, p, c[0] + 0.5, c[1] + 0.2 + chimeneaMas, 0);
    }

    static boolean caja(World w) {
        Juego j = de(w);
        return j != null && libre(w) && j.momentos.escupir(chimenea(w));
    }

    static void vapor(World w, boolean silbato) {
        Juego j = de(w);
        if (j == null) {
            return;
        }
        Vector3d p = j.ultimaPos;
        Fases.Fase f = Fases.actual();
        for (double x = f.x0 + 1; x <= f.x1; x += 4) {
            for (int l = -1; l <= 1; l += 2) {
                Efectos.fx(w, Efectos.P_VAPOR, Vagones.enTren(j.tren, p, x, 0.2, l * 5), 2f);
            }
        }
        if (silbato) {
            Efectos.silbato(j.tren, w);
        }
    }

    static void fuego(World w) {
        Juego j = de(w);
        if (j == null) {
            return;
        }
        ThreadLocalRandom r = ThreadLocalRandom.current();
        Vector3d p = j.ultimaPos;
        Fases.Fase f = Fases.actual();
        for (int l = -1; l <= 1; l += 2) {
            Efectos.fx(w, "Explosion_Small", Vagones.enTren(j.tren, p, f.x0 - 0.8, -0.8 + r.nextDouble(0.6), l * 2.2), 0.8f);
            Efectos.fx(w, Efectos.P_CHISPAS, Vagones.enTren(j.tren, p, r.nextDouble(f.x0, f.x1), -2.8, l * 4.3));
        }
        Efectos.fx(w, "Explosion_Small", chimenea(w), 0.7f);
    }

    static void calderaEn(World w, Double x, Double y, Double z) {
        Juego j = w == null ? null : Juego.PARTIDAS.get(w);
        Vector3d p = j == null ? null : j.ultimaPos;
        if (p != null && x != null && y != null && z != null) {
            j.calderaRel = new Vector3d(x + 0.5 - p.x, y + 0.5 - p.y, z + 0.5 - p.z);
        }
    }

    static String encargoTexto() {
        return Partida.P.encargoCompleto() ? T.r("hstren.hud.encargoCumplido") : Partida.P.progresoTexto();
    }

    static Boolean entregarAhora(World w, Object jugador) {
        Juego j = de(w);
        if (j == null) {
            return false;
        }
        boolean palada = j.faenas.palada();
        if (j.estado != Juego.Estado.MARCHA || !(jugador instanceof com.hypixel.hytale.server.core.universe.PlayerRef pr)) {
            return palada;
        }
        Ref<EntityStore> ref = pr.getReference();
        if (ref == null || !ref.isValid()) {
            return palada;
        }
        if (j.entregar(pr, ref, ref.getStore())) {
            j.faenas.tragar();
            return true;
        }
        return palada;
    }

    private static volatile long eleccionHasta;

    static void eleccionViva(World w) {
        eleccionHasta = System.currentTimeMillis() + 1500;
    }

    static boolean eligiendo() {
        return System.currentTimeMillis() < eleccionHasta;
    }

    private static volatile String[] guiaObj;
    private static volatile Vector3d guiaPos;
    private static volatile Vector3d guiaRel;
    private static volatile World guiaMundo;
    private static volatile long guiaHasta;
    static volatile int guiaOrdenPedida;
    static volatile boolean guiaHayPendiente;

    static Integer partida() {
        return Partida.P.numero;
    }

    static volatile double multDanoTren = 1.0;

    static void chapa(Double m) {
        if (m != null && Double.isFinite(m)) {
            multDanoTren = Math.max(0.4, Math.min(1.0, m));
        }
    }

    static Boolean cine(World w) {
        Juego j = de(w);
        return j != null && (Cinematica.activa || Relevo.enCurso(j.tren) || Despegue.enCurso(j.tren)
                || Despegue.enVuelo(j.tren) || Nave.modo(j) || j.tramo >= 6);
    }

    static Boolean guiaLibre(World w) {
        Juego j = de(w);
        return j != null && j.estado == Juego.Estado.MARCHA && !Cinematica.activa && (j.asaltos == null || j.asaltos.blancos().isEmpty());
    }

    static void guia(World w, String id, String frase, String p1, String p2, Double x, Double y, Double z) {
        guiaObj = new String[]{id, frase, p1, p2};
        guiaPos = new Vector3d(x, y, z);
        Juego j = w == null ? null : Juego.PARTIDAS.get(w);
        Vector3d piv = j == null ? null : j.tren.posicion();
        if (piv == null && j != null) {
            piv = j.ultimaPos;
        }
        guiaRel = piv == null ? null : new Vector3d(x, y, z).sub(piv);
        guiaMundo = w;
        guiaHasta = System.currentTimeMillis() + 3000;
    }

    static volatile String guiaHechosCsv = "";
    static volatile Vector3d guiaMontonPos;
    static volatile World guiaMontonMundo;

    static void guiaHechos(String csv) {
        guiaHechosCsv = csv == null ? "" : csv;
    }

    static void guiaMonton(World w, Double x, Double y, Double z) {
        guiaMontonMundo = w;
        guiaMontonPos = x == null || y == null || z == null ? null : new Vector3d(x, y, z);
    }

    static void guiaPendiente(Boolean b) {
        guiaHayPendiente = Boolean.TRUE.equals(b);
    }

    static Integer guiaOrden() {
        int o = guiaOrdenPedida;
        guiaOrdenPedida = 0;
        return o;
    }

    static void guiaHecho(World w, String txt) {
        if (w == null || txt == null) {
            return;
        }
        Cubi c = Cubi.de(w);
        if (c.ocupado() && c.nivel < 2) {
            c.encolar(txt, "GiroEntero", 0);
        } else {
            c.decir(txt, "GiroEntero", 0);
        }
        c.animo('A', 1.5);
    }

    static String[] guiaAhora(World w) {
        String[] o = guiaObj;
        return o == null || w != guiaMundo || System.currentTimeMillis() > guiaHasta ? null : o;
    }

    static Vector3d guiaDonde(World w) {
        Vector3d r = guiaRel;
        Juego j = w == null ? null : Juego.PARTIDAS.get(w);
        if (r == null || guiaAhora(w) == null || j == null || j.ultimaPos == null) {
            return null;
        }
        return new Vector3d(j.ultimaPos).add(r);
    }

    static double[] guiaPunto(Juego j) {
        Vector3d r = guiaRel;
        if (r == null || j == null || guiaAhora(j.mundo) == null) {
            return null;
        }
        return new double[]{r.x - 1.6, r.y - 0.6, r.z};
    }

    static void temblor(World w, String id) {
        Juego j = de(w);
        if (j != null) {
            j.momentos.temblar(id);
        }
    }
}

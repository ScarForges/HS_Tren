package com.hubsocial.tren;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.protocol.SoundCategory;
import com.hypixel.hytale.server.core.asset.type.soundevent.config.SoundEvent;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.modules.entity.damage.DeathComponent;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.SoundUtil;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Level;
import org.joml.Vector3d;

final class Aros {
    private static final Registro LOG = Registro.R;

    static volatile boolean activo = true;
    static final String AROS = "HS_Tren_Aros";
    static final int META_AROS = 20;
    static final Tramos.Pedido[] PEDIDOS = {new Tramos.Pedido(AROS, META_AROS, T.r("hstren.item.HS_Tren_Aros"))};
    static final double RADIO = 6, ALTO_CENTRO = 2.5;
    static final double X_CABEZA = 24, DELANTE = 125;
    static final double DIBUJO = 0.45, DIBUJO_MAX = 150;
    static final float TALLA = 1.2f;
    static final double ARO_BOOST = 1, ORO_EMPUJON = 1.2, COMBO_CURA = 10;
    static final double DERRIBO_CURA = 5, DERRIBO_BOOST = 1.5;
    static final int DERRIBO_BALAS = 4;
    static final double DERRIBO_S = 4;

    enum Que { ARO, ORO, ROCA, ESCUADRON, SUELTO, LLEGA, ANDANADA, COHETE, RAYO, HUYE, RISA }

    private record Hito(double x, Que que, double z, double y, int lado) {
        double cuando() {
            return que.ordinal() <= Que.SUELTO.ordinal() ? x - DELANTE : x;
        }
    }

    static final double SUBE = 0;
    static final double FIN = 1530, FIN_S = 240;
    static final double CALMA = 1440, HELICE = 1100;
    static final double PUERTA = 15.5;
    private static final List<Hito> GUION = guion();

    private static List<Hito> guion() {
        List<Hito> l = new ArrayList<>();
        pon(l, 45, Que.ARO, 0, 0, 0);
        pon(l, 65, Que.ARO, 0, 1, 0);
        pon(l, 85, Que.ARO, 0, 2, 0);
        for (int i = 0; i < 8; i++) {
            pon(l, 112 + 24 * i, i == 7 ? Que.ORO : Que.ARO, 10 * Math.sin(2 * Math.PI * i / 7), 2 + 3 * Math.sin(Math.PI * i / 7), 0);
        }
        pon(l, 304, Que.ESCUADRON, 0, 2, 1);
        pon(l, 355, Que.ARO, -8, 3, 0);
        pon(l, 368, Que.SUELTO, -17, 4, 1);
        pon(l, 395, Que.ARO, 8, 1, 0);
        pon(l, 408, Que.SUELTO, 17, 2, -1);
        double[][] puertas = {{450, 0, 2}, {505, -8, 4}, {560, 6, 1}, {615, -5, 6}, {670, 7, 4}};
        for (int i = 0; i < puertas.length; i++) {
            double x = puertas[i][0], z = puertas[i][1], y = puertas[i][2];
            pon(l, x, i == 4 ? Que.ORO : Que.ARO, z, y, 0);
            pon(l, x, Que.ROCA, z - PUERTA, y, 0);
            pon(l, x, Que.ROCA, z + PUERTA, y + 1, 1);
            if (i % 2 == 1) {
                pon(l, x, Que.ROCA, z, y + PUERTA + 1, 0);
            }
        }
        pon(l, 712, Que.ARO, 5, 4, 0);
        pon(l, 736, Que.ARO, 2, 4, 0);
        pon(l, 745, Que.LLEGA, 0, 0, 0);
        pon(l, 790, Que.ANDANADA, 0, 0, 0);
        pon(l, 870, Que.COHETE, 0, 0, 0);
        pon(l, 950, Que.RAYO, 0, 0, 0);
        pon(l, 1040, Que.HUYE, 0, 0, 0);
        for (int i = 0; i < 14; i++) {
            double a = 2 * Math.PI * 24 * i / 210, z = 10 * Math.sin(a), y = 4 - 4 * Math.cos(a), largo = Math.max(1, Math.hypot(z, y - 4));
            pon(l, HELICE + 24 * i, i == 4 || i == 9 || i == 13 ? Que.ORO : Que.ARO, z, y, 0);
            if (i % 3 == 1) {
                pon(l, HELICE + 24 * i, Que.ROCA, z + z / largo * 18, y + (y - 4) / largo * 18, i % 2);
            }
        }
        pon(l, 1430, Que.ESCUADRON, 2, 3, -1);
        pon(l, 1500, Que.RISA, 0, 0, 0);
        l.sort(java.util.Comparator.comparingDouble(Hito::cuando));
        return List.copyOf(l);
    }

    private static void pon(List<Hito> l, double x, Que que, double z, double y, int lado) {
        l.add(new Hito(x, que, z, y + SUBE, lado));
    }

    static final String P_ARO = "HS_Tren_Aro", P_ARO_ORO = "HS_Tren_Aro_Oro", P_ESTRELLA = "HS_Tren_Estrella";
    static final String S_ARO = Escena.CINE + "Aro", S_ORO = Escena.CINE + "Aro_Oro", S_COMBO = Escena.CINE + "Combo", S_HECHO = Escena.CINE + "Hecho",
            S_MONEDA = Escena.CINE + "Moneda", S_FALLA = Escena.CINE + "Falla", S_EXPLOTA = Escena.CINE + "Derribo";
    static final String P_DESTELLO = "HS_Tren_Destello", P_CHISPA = "Explosion_Small", P_FUERTE = "Impact_Explosion";
    static final double DIBUJO_CERCA_D = 30, DIBUJO_CERCA = 0.25;

    private static final class Aro {
        double x, ry, rz, dibujo;
        boolean oro;
        int vistos;
    }

    private static final List<Aro> VIVOS = new ArrayList<>();
    private static final Map<Ref<EntityStore>, Double> TOCADOS = new HashMap<>();
    private static final Map<String, Integer> SONIDOS = new ConcurrentHashMap<>();
    private static double reloj, estrellas;
    private static double x0 = Double.NaN, avance, dura, espera;
    private static int sig, escalon;
    private static boolean avisoFallo, pausa, hecho;
    static volatile int cogidos, fallados, combo, mejorCombo, derribos;

    private Aros() {
    }

    static double xCabeza() {
        return Math.max(4, Fases.actual().x1 - 4);
    }

    static boolean encargoNave() {
        return activo && Nave.activo;
    }

    static void paso(Juego j, float dt) {
        try {
            reloj += dt;
            Vector3d piv = j.ultimaPos;
            if (piv == null) {
                return;
            }
            boolean nave = Nave.modo(j);
            if (nave) {
                estrellas(j, piv, dt);
            }
            Partida pa = Partida.P;
            boolean en = nave && encargoNave() && pa.ultimo() && j.estado == Juego.Estado.MARCHA && !pa.atajoJefe;
            if (!en) {
                VIVOS.clear();
                TOCADOS.clear();
                pausa = true;
                return;
            }
            Store<EntityStore> st = j.mundo.getEntityStore().getStore();
            if (st.isProcessing()) {
                return;
            }
            Tren t = j.tren;
            Vector3d cabeza = Vagones.enTren(t, piv, xCabeza(), ALTO_CENTRO, 0);
            double cab = cabeza.x;
            if (Double.isNaN(x0)) {
                if (!empieza(j, dt)) {
                    return;
                }
                x0 = cab;
                pausa = false;
                LOG.log(Level.INFO, "[OffTheRails] Vuelo: empieza el recorrido en x=" + (int) cab);
            } else if (pausa || Math.abs(cab - x0 - avance) > 60) {
                pausa = false;
                VIVOS.clear();
                x0 = cab - avance;
                while (sig < GUION.size() && GUION.get(sig).x() < avance + 30) {
                    sig++;
                }
            }
            avance = Math.max(avance, cab - x0);
            dura += dt;
            while (sig < GUION.size() && GUION.get(sig).cuando() <= avance) {
                hito(j, st, GUION.get(sig++), cab);
            }
            double cy = cabeza.y, cz = cabeza.z;
            for (Iterator<Aro> it = VIVOS.iterator(); it.hasNext(); ) {
                Aro a = it.next();
                double ay = t.baseY + ALTO_CENTRO + a.ry, az = t.baseZ + a.rz;
                if (a.x <= cab) {
                    it.remove();
                    if (Math.hypot(cy - ay, cz - az) <= RADIO) {
                        coger(j, a, new Vector3d(a.x, ay, az));
                    } else {
                        fallar(j, new Vector3d(a.x, ay, az));
                    }
                    continue;
                }
                a.dibujo -= dt;
                if (a.dibujo <= 0 && a.x - cab < DIBUJO_MAX) {
                    a.dibujo = a.x - cab < DIBUJO_CERCA_D ? DIBUJO_CERCA : DIBUJO;
                    Efectos.fx(j.mundo, a.oro ? P_ARO_ORO : P_ARO, new Vector3d(a.x, ay, az), TALLA * (a.vistos == 0 ? 0.55f : a.vistos == 1 ? 0.8f : 1f));
                    a.vistos++;
                }
            }
            derribos(j, st);
            if (avance >= FIN || dura >= FIN_S) {
                LOG.log(Level.INFO, "[OffTheRails] Vuelo: fin del recorrido a los " + (int) dura + " s; " + resumen());
                VIVOS.clear();
                pa.entregado.merge(AROS, META_AROS, Math::max);
                j.encargoCumplido();
                if (j.estado == Juego.Estado.MARCHA) {
                    j.iniciarJefe();
                }
            }
        } catch (Throwable fallo) {
            if (!avisoFallo) {
                avisoFallo = true;
                LOG.log(Level.WARNING, "[OffTheRails] Aros: fallo (se sigue)", fallo);
            }
        }
    }

    private static boolean empieza(Juego j, float dt) {
        boolean hay = false, piloto = false;
        for (PlayerRef pr : j.mundo.getPlayerRefs()) {
            if (pr.getUuid() != null && !Antesala.dentro(pr.getUuid())) {
                hay = true;
                piloto |= Nave.pilotando(pr.getUuid());
            }
        }
        if (piloto && j.hayCliente()) {
            return true;
        }
        espera = hay ? espera + dt : 0;
        return espera >= (piloto ? 15 : j.hayCliente() ? 12 : 40);
    }

    private static void hito(Juego j, Store<EntityStore> st, Hito h, double cab) {
        double x = x0 + h.x();
        switch (h.que()) {
            case ARO, ORO -> aro(x, h.z(), h.y(), h.que() == Que.ORO);
            case ROCA -> GlobosGoblin.roca(j, st, x, h.z(), h.y(), h.lado());
            case ESCUADRON -> GlobosGoblin.escuadron(j, st, cab, x - cab, h.z(), h.y(), h.lado());
            case SUELTO -> GlobosGoblin.suelto(j, st, cab, x - cab, h.z(), h.y(), h.lado());
            case LLEGA -> Acoso.llega();
            case ANDANADA -> Acoso.ataca(Acoso.Tipo.ANDANADA);
            case COHETE -> Acoso.ataca(Acoso.Tipo.COHETE);
            case RAYO -> Acoso.ataca(Acoso.Tipo.RAYO);
            case HUYE -> Acoso.seVa(j);
            case RISA -> a2(j, Jefe.S_RISA, 0.9f, 0.72f);
        }
    }

    private static void aro(double x, double rz, double ry, boolean oro) {
        Aro a = new Aro();
        a.x = x;
        a.rz = Math.max(-Nave.Z_MAX + 3, Math.min(Nave.Z_MAX - 3, rz));
        a.ry = Math.max(Nave.Y_MIN + 3, Math.min(Nave.Y_MAX - 3, ry));
        a.oro = oro;
        VIVOS.add(a);
    }

    static void guia(double x, double rz, double ry) {
        if (!Double.isNaN(x0)) {
            aro(x, rz, ry, true);
        }
    }

    static void rastro() {
        if (Double.isNaN(x0)) {
            return;
        }
        int n = (int) Math.min(6, Math.floor((HELICE - 35 - avance - 60) / 24) + 1);
        for (int i = 0; i < n; i++) {
            aro(x0 + avance + 60 + 24 * i, 7 * Math.sin(i * 0.9), 4 + 3 * Math.cos(i * 0.9), i == n - 1);
        }
    }

    private static void coger(Juego j, Aro a, Vector3d donde) {
        Partida pa = Partida.P;
        cogidos++;
        combo++;
        escalon++;
        mejorCombo = Math.max(mejorCombo, combo);
        pa.entregado.merge(AROS, a.oro ? 2 : 1, Integer::sum);
        Efectos.fx(j.mundo, Efectos.P_BOTIN, donde, a.oro ? 1.5f : 0.9f);
        Efectos.fx(j.mundo, a.oro ? P_ARO_ORO : P_ARO, donde, a.oro ? 1.9f : 1.5f);
        Efectos.fx(j.mundo, P_DESTELLO, donde, a.oro ? 4.5f : 3.0f);
        if (a.oro) {
            Efectos.fx(j.mundo, P_CHISPA, donde, 0.7f);
        }
        Nave.recargarBoost(ARO_BOOST);
        if (a.oro) {
            Nave.empujon(ORO_EMPUJON);
        }
        if (combo % 5 == 0) {
            Efectos.fx(j.mundo, Efectos.P_BOTIN, new Vector3d(donde).add(0, 1.5, 0), 2f);
            j.vidaTren.curar(COMBO_CURA);
        }
        if (combo == 10) {
            Cubi.comentar(j.mundo, "combo10", T.r("hstren.cubi.combo", "n", combo), "GiroEntero", false);
        }
        int n = pa.entregado.getOrDefault(AROS, 0);
        if (!hecho && n >= META_AROS) {
            hecho = true;
            a2(j, S_HECHO, 1f, 1f);
            Efectos.fx(j.mundo, P_ARO_ORO, donde, 2.6f);
            j.vidaTren.curar(1000);
            j.titularTodosPeq(T.r("hstren.hud.encargoCumplido"), T.r("hstren.aros.hecho.sub"));
        } else {
            a2(j, !a.oro ? S_ARO : escalon >= 5 ? S_COMBO : S_ORO, 1f, a.oro ? 1f : tono(escalon));
            if (a.oro || combo % 10 == 0) {
                String cadena = T.r("hstren.aros.combo", "n", combo);
                j.titularTodosPeq(hecho ? cadena : T.r("hstren.aros.cogido", "n", n, "total", META_AROS),
                        hecho ? "" : combo >= 2 ? cadena : T.r("hstren.aros.oro"));
            }
        }
        if (a.oro) {
            escalon = 0;
        }
    }

    static float tono(int n) {
        return (float) (0.84 * Math.pow(2, 0.9 * Math.max(0, Math.min(10, n - 1)) / 12));
    }

    private static void fallar(Juego j, Vector3d donde) {
        fallados++;
        Efectos.fx(j.mundo, P_DESTELLO, donde, 2.0f);
        a2(j, S_FALLA, 1f, 1f);
        combo = 0;
        escalon = 0;
    }

    static void tocado(Ref<EntityStore> goblin) {
        if (goblin != null) {
            TOCADOS.put(goblin, reloj);
        }
    }

    private static void derribos(Juego j, Store<EntityStore> st) {
        for (Iterator<Map.Entry<Ref<EntityStore>, Double>> it = TOCADOS.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Ref<EntityStore>, Double> e = it.next();
            Ref<EntityStore> g = e.getKey();
            boolean reciente = reloj - e.getValue() < DERRIBO_S;
            boolean muerto = !g.isValid() || st.getComponent(g, DeathComponent.getComponentType()) != null;
            if (muerto) {
                it.remove();
                if (reciente) {
                    Vector3d donde = null;
                    if (g.isValid()) {
                        TransformComponent tc = st.getComponent(g, TransformComponent.getComponentType());
                        donde = tc == null ? null : new Vector3d(tc.getPosition()).add(0, 1, 0);
                    }
                    derriboGlobo(j, donde);
                    j.titularTodosPeq(T.r("hstren.aros.derribo"), T.r("hstren.aros.derribo.sub"));
                }
            } else if (!reciente) {
                it.remove();
            }
        }
    }

    static void derriboGlobo(Juego j, Vector3d donde) {
        derribos++;
        j.vidaTren.curar(DERRIBO_CURA);
        Nave.recargarBalas(DERRIBO_BALAS);
        Nave.recargarBoost(DERRIBO_BOOST);
        if (donde != null) {
            Efectos.fx(j.mundo, Efectos.P_BAJA, donde, 1.6f);
            Efectos.fx(j.mundo, Efectos.P_BOTIN, donde, 0.8f);
            Efectos.fx(j.mundo, P_FUERTE, donde, 1.2f);
        }
        a2(j, S_EXPLOTA, 0.9f, 0.95f + (float) (ThreadLocalRandom.current().nextDouble() * 0.1));
    }

    private static void estrellas(Juego j, Vector3d piv, float dt) {
        estrellas -= dt;
        if (estrellas > 0) {
            return;
        }
        ThreadLocalRandom r = ThreadLocalRandom.current();
        Tren t = j.tren;
        for (int i = 0, n = avance > CALMA ? 3 : 1; i < n; i++) {
            Efectos.fx(j.mundo, P_ESTRELLA, new Vector3d(piv.x + X_CABEZA + 20 + r.nextDouble() * 60, piv.y - 14 + r.nextDouble() * 36,
                    piv.z + (r.nextDouble() * 2 - 1) * 30));
        }
        estrellas = 0.12;
    }

    static void a2(Juego j, String nombre, float vol, float tono) {
        int i = SONIDOS.computeIfAbsent(nombre, n -> SoundEvent.getAssetMap().getIndex(n));
        float k = i < 0 ? 0 : Mezcla.deja(nombre, null);
        if (k <= 0) {
            return;
        }
        for (PlayerRef pr : j.mundo.getPlayerRefs()) {
            try {
                SoundUtil.playSoundEvent2dToPlayer(pr, i, SoundCategory.SFX, vol * k, tono);
            } catch (Throwable ignorado) {
            }
        }
    }

    static void a3(Juego j, String nombre, Vector3d donde, float vol, float tono) {
        if (donde == null) {
            return;
        }
        try {
            int i = SONIDOS.computeIfAbsent(nombre, n -> SoundEvent.getAssetMap().getIndex(n));
            float k = i < 0 ? 0 : Mezcla.deja(nombre, null);
            if (k <= 0) {
                return;
            }
            SoundUtil.playSoundEvent3d(i, SoundCategory.SFX, donde.x, donde.y, donde.z, vol * k, tono, j.mundo.getEntityStore().getStore());
        } catch (Throwable ignorado) {
        }
    }

    static void a1(PlayerRef pr, String nombre, float vol, float tono) {
        int i = SONIDOS.computeIfAbsent(nombre, n -> SoundEvent.getAssetMap().getIndex(n));
        float k = i < 0 || pr == null ? 0 : Mezcla.deja(nombre, pr.getUuid());
        if (k <= 0) {
            return;
        }
        try {
            SoundUtil.playSoundEvent2dToPlayer(pr, i, SoundCategory.SFX, vol * k, tono);
        } catch (Throwable ignorado) {
        }
    }

    static void olvidar() {
        VIVOS.clear();
        TOCADOS.clear();
        combo = 0;
        escalon = 0;
        x0 = Double.NaN;
        avance = 0;
        dura = 0;
        espera = 0;
        sig = 0;
        pausa = false;
        hecho = false;
    }

    static String resumen() {
        return (activo ? "on" : "off") + "; rings " + Partida.P.entregado.getOrDefault(AROS, 0) + "/" + META_AROS + "; route "
                + (Double.isNaN(x0) ? "not started" : (int) avance + "/" + (int) FIN + " b in " + (int) dura + " s") + "; alive " + VIVOS.size()
                + ", taken " + cogidos + ", missed " + fallados + ", combo " + combo + " (best " + mejorCombo + "), kills " + derribos;
    }
}

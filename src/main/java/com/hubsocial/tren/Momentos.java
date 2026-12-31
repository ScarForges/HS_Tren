package com.hubsocial.tren;

import com.hypixel.hytale.component.AddReason;
import com.hypixel.hytale.component.Holder;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.RemoveReason;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.math.vector.Rotation3f;
import com.hypixel.hytale.protocol.BlockMaterial;
import com.hypixel.hytale.protocol.ChangeVelocityType;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import com.hypixel.hytale.server.core.asset.type.camera.CameraEffect;
import com.hypixel.hytale.server.core.entity.UUIDComponent;
import com.hypixel.hytale.server.core.entity.entities.BlockEntity;
import com.hypixel.hytale.server.core.entity.knockback.KnockbackComponent;
import com.hypixel.hytale.server.core.inventory.InventoryComponent;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.inventory.container.CombinedItemContainer;
import com.hypixel.hytale.server.core.modules.entity.component.EntityScaleComponent;
import com.hypixel.hytale.server.core.modules.entity.component.Intangible;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.modules.entity.damage.Damage;
import com.hypixel.hytale.server.core.modules.entity.damage.DamageCause;
import com.hypixel.hytale.server.core.modules.entity.damage.DamageSystems;
import com.hypixel.hytale.server.core.modules.entity.damage.DeathComponent;
import com.hypixel.hytale.server.core.modules.entity.tracker.NetworkId;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Level;
import org.joml.Vector3d;

final class Momentos {
    enum Tipo {
        PRADERA(T.r("hstren.momento.pradera"), T.r("hstren.momento.pradera.sub2"), 22),
        COSTA(T.r("hstren.momento.costa"), T.r("hstren.momento.costa.sub"), 14),
        BOSQUE(T.r("hstren.momento.bosque"), T.r("hstren.momento.bosque.sub"), 13),
        PANTANO(T.r("hstren.momento.pantano"), T.r("hstren.momento.pantano.sub"), 15),
        CANON(T.r("hstren.momento.canon"), T.r("hstren.momento.canon.sub"), 17),
        DESIERTO(T.r("hstren.momento.desierto"), T.r("hstren.momento.desierto.sub"), 19),
        TUNDRA(T.r("hstren.momento.tundra"), T.r("hstren.momento.tundra.sub"), 14),
        MONTANA(T.r("hstren.momento.montana"), T.r("hstren.momento.montana.sub"), 17),
        VOLCAN(T.r("hstren.momento.volcan"), T.r("hstren.momento.volcan.sub"), 19),
        CENIZA(T.r("hstren.momento.ceniza"), T.r("hstren.momento.ceniza.sub"), 20);

        final String titulo, sub;
        final double dura;

        Tipo(String titulo, String sub, double dura) {
            this.titulo = titulo;
            this.sub = sub;
            this.dura = dura;
        }
    }

    static final double ALTO = 3, ALTO_FLOTA = 4.2, G_FLOTA = 5;
    static final double AVISO_S = 3;
    static final int MAX_CUERPOS = 70;
    static final double VAGON = 12;
    private static final Registro LOG = Registro.R;

    static final class Cuerpo {
        Entidades.Ent ent;
        Ref<EntityStore> ref;
        final Vector3d pos = new Vector3d(), vel = new Vector3d();
        double radio, g = 18, rebote = 0.35, giro, vGiro, vida, yaw, roll;
        boolean quieto, bomba, gancho = true;
        double orbR, orbA, orbY;
        boolean regalo;
        boolean saco;
        String tipo = "";
        boolean suelo;
        double polvo;
        double espera;
        int oleada;
        boolean rueda, llego;
        final Vector3d suelta = new Vector3d();
        double carril = Double.NaN, cruce, avisoS, vCruce, bajaS;
        int marcas;
        boolean vioAbordo, fin;
        final java.util.Set<UUID> pegados = new java.util.HashSet<>();
        Cuerpo duenyo;
        double mz;
        double my = 0.02, zAnt = Double.NaN;
        double yHop = Double.NaN;
        double adelanto;
    }

    private double ventana;
    private boolean perfectoPend, deCorte;
    private int ultimoNum = -1;
    private double marcaCool;
    int perfectos, racha;
    private final int[] olTotal = new int[5], olPesca = new int[5], olLlega = new int[5];
    private final boolean[] olCerrada = new boolean[5];
    int despejadas, troncosLlegan;
    private int avCruzan, avEsq, avGolpes, rachaEsq;
    int esquivados, golpesTronco;
    static final double CUBIERTA_Z = 4.5;
    private final List<Object[]> marcasNuevas = new ArrayList<>();
    static final double TR_MEDIO = 1.65, TR_RADIO = 0.55, TR_ESPERA = 0.9, TR_BAJA = 2.2, TR_ENTRE = 1.8;
    static final float TR_ESCALA = 2.2f;
    private int porSoltar;
    private double soltarEn, ultimoCarril = Double.NaN;
    private double frenazo, frenazoCool;
    private int tramoCuenta = -1, cortesT, perfT, matSaltos, matTroncos, troncosT, pescadosT;
    static final double FRENAZO_S = 2.5, FRENAZO_MULT = 0.6;
    private double sonCool, temCool, rotoAhora, grieta;
    private static final String S = Escena.CINE + "T_";

    private final Juego j;
    private final ThreadLocalRandom r() {
        return ThreadLocalRandom.current();
    }

    private final List<Cuerpo> cuerpos = new ArrayList<>();
    private Tipo activo;
    private double t, reloj, reloj2, frenteDerrumbe = Double.NaN, retraso;
    private int cuenta;
    private boolean hecho, saltoHecho, aviso;
    private final Vector3d tornado = new Vector3d();
    private final List<double[]> dianas = new ArrayList<>();
    private int corteAvisado = Integer.MIN_VALUE, corteSaltado = Integer.MIN_VALUE;
    private boolean corriendo;
    private final Map<UUID, Vector3d> abordo = new HashMap<>();
    private double vigila;
    private double hueco = Double.NaN, hundido;
    private boolean granSalto;
    static final int HUECO = 26;
    int grandes, regalos, grandesCaidas;
    int saltos, choques, pescados, rescatados, derrumbados;

    Momentos(Juego j) {
        this.j = j;
    }

    boolean enMomento() {
        return activo != null;
    }

    static final double ESPERA_FAENA = 180;

    boolean corriendo() {
        return corriendo;
    }

    double faltaMomento(Vector3d p) {
        if (hecho || activo != null || j.tramo >= 6 || deApertura()) {
            return Double.MAX_VALUE;
        }
        int x = Via.punto(j.tramo, 0.47);
        return p.x >= x + VENTANA ? Double.MAX_VALUE : Math.max(0, x - p.x);
    }

    private static final int VENTANA = 900;

    private boolean enVentana(Vector3d p, int x) {
        return p.x >= x && (p.x < x + (j.tramo >= 3 ? 400 : 260) || p.x < x + VENTANA
                && !(j.abierto && j.tramo < Tramos.TUNELES && Tramos.bocaEntrada(j.tramo) - Juego.frente(p) < 500));
    }

    boolean poste(Vector3d p, double x, int lado, double vida, Store<EntityStore> st) {
        if (cuerpos.size() > MAX_CUERPOS - 10) {
            return false;
        }
        double via = j.tren.baseY, z = p.z + lado * 8.5, g = terreno(x, z, via + 9, 18);
        if (g > via + 1) {
            z = p.z - lado * 8.5;
            g = terreno(x, z, via + 9, 18);
            if (g > via + 1) {
                return false;
            }
        }
        if (Double.isNaN(g) || g < via - 7) {
            z = p.z + lado * 5.8;
            g = via - 4.6;
        }
        double alto = via + 3.4;
        int n = Math.max(1, (int) Math.round((alto - g) / 2.4));
        float esc = (float) ((alto - g) / n);
        List<Cuerpo> l = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            l.add(bloque("Wood_Darkwood_Beam", esc, new Vector3d(x, g + i * esc, z), st));
        }
        Cuerpo brazo = bloque("Wood_Darkwood_Beam", 1.9f, new Vector3d(x - 0.8, alto - 0.25 - 0.95, z), st);
        if (brazo != null) {
            brazo.roll = Math.PI / 2;
        }
        l.add(brazo);
        l.add(bloque("Deco_Iron_Chain_Small", 0.8f, new Vector3d(x - 1.4, alto - 1.05, z), st));
        Cuerpo s = bloque("Furniture_Ancient_Sack", 2.4f, new Vector3d(x - 1.4, alto - 2.6, z), st);
        l.add(s);
        for (Cuerpo c : l) {
            if (c != null) {
                c.gancho = false;
                c.espera = 1e6;
                c.vida = s == null ? 0 : vida;
            }
        }
        if (s == null) {
            return false;
        }
        s.gancho = s.regalo = s.saco = true;
        s.radio = 1.8;
        return true;
    }

    void vuelta() {
        corteAvisado = Integer.MIN_VALUE;
        corteSaltado = Integer.MIN_VALUE;
    }

    private boolean deApertura() {
        return Apertura.ACTIVA && j.tramo == 0;
    }

    static Tipo deTramo(int tramo) {
        return switch (tramo) {
            case 0 -> Tipo.PRADERA;
            case 1 -> Tipo.BOSQUE;
            case 2 -> Tipo.CANON;
            case 3 -> Tipo.TUNDRA;
            case 4 -> Tipo.DESIERTO;
            case 5 -> Tipo.VOLCAN;
            default -> Tipo.CENIZA;
        };
    }

    void forzar(Tipo q) {
        limpiar();
        empezar(q == null ? deTramo(j.tramo) : q);
    }

    double multVelocidad() {
        return frenazo > 0 ? multBase() * FRENAZO_MULT : multBase();
    }

    private double multBase() {
        if (corriendo) {
            return 1.5;
        }
        if (activo == null || t < 0) {
            return 1;
        }
        return switch (activo) {
            case BOSQUE -> 1.6;
            case PANTANO, CANON, CENIZA, MONTANA -> 1.35;
            case COSTA, DESIERTO -> 0.9;
            default -> 1.15;
        };
    }

    void paso(Vector3d p, float dt, Store<EntityStore> st) {
        if (st.isProcessing()) {
            return;
        }
        if (tramoCuenta != j.tramo) {
            tramoCuenta = j.tramo;
            cortesT = perfT = matSaltos = matTroncos = troncosT = pescadosT = 0;
        }
        frenazo = Math.max(0, frenazo - dt);
        frenazoCool = Math.max(0, frenazoCool - dt);
        saltar(p, dt, st);
        ventanaSalto(p, dt, st);
        if (j.estado == Juego.Estado.MARCHA) {
            cortes(p, dt, st);
            if (!hecho && !deApertura() && activo == null && j.tramo < 6 && !Tramos.enEspacio(p.x)
                    && !j.tren.reconstruyendo() && !j.asaltos.enEvento() && j.tren.velocidad > 1) {
                int x = Via.punto(j.tramo, 0.47);
                if (enVentana(p, x) && !(j.faenas.ocupa() && p.x < x + ESPERA_FAENA)) {
                    empezar(deTramo(j.tramo));
                }
            }
        }
        if (activo != null) {
            t += dt;
            if (t >= activo.dura) {
                acabar(p, st);
            } else if (t >= 0) {
                escena(p, dt, st);
            }
        }
        mover(p, Math.min(dt, 0.1), st);
    }

    private void empezar(Tipo q) {
        activo = q;
        hecho = true;
        t = -AVISO_S;
        reloj = reloj2 = 0;
        cuenta = 0;
        porSoltar = 0;
        saltoHecho = aviso = false;
        frenteDerrumbe = Double.NaN;
        hueco = Double.NaN;
        granSalto = false;
        Efectos.silbato(j.tren, j.mundo);
        j.titularTodos(q.titulo, q.sub);
        Cubi.comentar(j.mundo, "momento" + q.ordinal(), T.r("hstren.cubi.momento", "titulo", q.titulo), "Ups", true);
        LOG.log(Level.INFO, "[OffTheRails] Gran momento: " + q);
        if (Cinematica.activa) {
            Planos.momento(j, j.mundo.getEntityStore().getStore());
        }
    }

    private void acabar(Vector3d p, Store<EntityStore> st) {
        Tipo q = activo;
        activo = null;
        dianas.clear();
        for (Cuerpo c : cuerpos) {
            c.vida = Math.min(c.vida, 2.5);
            if (c.orbR > 0) {
                soltar(c);
            }
        }
        j.titularTodosPeq(T.r("hstren.momento.superado"), q == Tipo.PRADERA && troncosT > 0
                ? T.r("hstren.troncos.resumen", "p", pescadosT, "t", troncosT, "m", matTroncos) : T.r("hstren.momento.superado.sub"));
        Efectos.botin(j.tren, j.mundo);
        Cubi.comentar(j.mundo, "superado" + q.ordinal(), T.r("hstren.cubi.superado"), "GiroEntero", false);
        for (PlayerRef pr : j.mundo.getPlayerRefs()) {
            Ref<EntityStore> ref = pr.getReference();
            TransformComponent tc = ref == null || !ref.isValid() ? null : st.getComponent(ref, TransformComponent.getComponentType());
            if (tc == null || st.getComponent(ref, DeathComponent.getComponentType()) != null
                    || !(j.tren.encima(p, tc.getPosition()) || Nave.pilotando(pr.getUuid()))) {
                continue;
            }
            CombinedItemContainer inv = InventoryComponent.getCombined(st, ref, InventoryComponent.HOTBAR_STORAGE_BACKPACK);
            for (int i = 0; inv != null && i < 3; i++) {
                Tramos.Botin b = Tramos.TRAMOS[j.tramo].tirar();
                inv.addItemStack(new ItemStack(b.item(), r().nextInt(b.min(), b.max() + 1) + 1));
            }
        }
    }

    void limpiar() {
        cuerpos.forEach(Momentos::quitar);
        cuerpos.clear();
        marcasNuevas.clear();
        porSoltar = 0;
        dianas.clear();
        activo = null;
        corriendo = false;
        j.faenas.limpiar();
    }

    static double ejeDelante() {
        int[] e = Diseno.forma().ejes();
        return e.length == 0 ? Fases.actual().x1 - 2 : e[e.length - 1] + 0.5;
    }

    private void cortes(Vector3d p, float dt, Store<EntityStore> st) {
        double rueda = p.x + ejeDelante();
        int[] c = Via.corteDesde(j.tramo, rueda - 2);
        corriendo = false;
        if (c == null || c[0] == corteSaltado) {
            return;
        }
        double d = c[0] - rueda, ritmo = Math.max(6, j.tren.velocidad);
        if (d > 0 && d < 45 + ritmo * 3.5) {
            Avisos.reservar(j.mundo, d / ritmo);
        }
        if (d > 45 || d < -3) {
            return;
        }
        corriendo = true;
        Rampa.carrera(j, c, rueda, p);
        double v = Math.max(1, j.tren.velocidad), despegue = j.tren.velocidad * Salto.AGACHA_S + 0.6, tt = (d - despegue) / v;
        if (corteAvisado != c[0]) {
            corteAvisado = c[0];
            ultimoNum = -1;
            perfectoPend = false;
            ventana = 0;
            Efectos.silbato(j.tren, j.mundo);
            if (!j.apertura.activa()) {
                j.titularTodosPeq(T.r("hstren.momento.corte"), T.r("hstren.salto.instr"));
                Cubi.comentar(j.mundo, "corteSalta", T.r("hstren.cubi.corteSalta"), "Ups", true);
            }
        }
        if ((marcaCool -= dt) <= 0) {
            marcaCool = 0.5;
            for (int l = -1; l <= 1; l += 2) {
                Efectos.fx(j.mundo, Efectos.P_VAPOR, new Vector3d(c[0] - 0.5, j.tren.baseY - 1, p.z + l * 5.5), 1.3f);
                Efectos.fx(j.mundo, Efectos.P_POLVAREDA, new Vector3d(c[0] - 0.5, j.tren.baseY - 2.5, p.z + l * 3), 0.8f);
            }
            j.via.barranco.niebla(c[0], c[1]);
        }
        int n = (int) Math.ceil(tt);
        if (n >= 1 && n <= 3 && n != ultimoNum && !j.apertura.activa()) {
            ultimoNum = n;
            Aros.a2(j, Aros.S_ARO, 0.8f, 0.8f + (3 - n) * 0.15f);
        }
        if (tt <= 0.75 && ventana <= 0 && !perfectoPend && !j.apertura.activa()) {
            ventana = 0.75 + Salto.AGACHA_S + 0.1;
            j.titularTodosPeq(T.r("hstren.salto.ya"), T.r("hstren.salto.ya.sub"));
            Aros.a2(j, Aros.S_ORO, 1f, 1f);
        }
        if (d <= despegue) {
            corteSaltado = c[0];
            j.tren.salto.pedir(ALTO, Salto.GRAVEDAD);
            deCorte = true;
            if (perfectoPend) {
                perfecto();
            }
            desmorona(c, st);
        }
    }

    private void desmorona(int[] c, Store<EntityStore> st) {
        int max = Math.min(8, MAX_CUERPOS - 10 - cuerpos.size());
        if (max <= 0) {
            return;
        }
        double cx = c[0] + c[1] / 2.0;
        for (int[] b : j.via.barranco.desmoronar(c[0], c[1], max)) {
            Vector3d q = new Vector3d(b[0] + 0.5, b[1] + 0.2, b[2] + 0.5);
            BlockType bt = BlockType.getAssetMap().getAsset(b[3]);
            Cuerpo cu = bt == null ? null : bloque(bt.getId(), 1f, q, st);
            if (cu != null) {
                cu.vel.set(Math.signum(cx - q.x) * r().nextDouble(0.5, 2), r().nextDouble(0.5, 2.5), r().nextDouble(-0.6, 0.6));
                cu.vGiro = r().nextDouble(-5, 5);
                cu.vida = 4;
            }
            Efectos.fx(j.mundo, Efectos.P_POLVAREDA, q, 1.1f);
        }
    }

    private void ventanaSalto(Vector3d p, float dt, Store<EntityStore> st) {
        if (ventana <= 0) {
            return;
        }
        ventana -= dt;
        if (perfectoPend || j.tren.salto.perfecto || j.tren.salto.enAire()) {
            return;
        }
        for (PlayerRef pr : j.mundo.getPlayerRefs()) {
            Vector3d q = sitio(pr, st);
            if (q == null || !j.tren.encima(p, q)) {
                continue;
            }
            com.hypixel.hytale.server.core.entity.movement.MovementStatesComponent mc =
                    st.getComponent(pr.getReference(), com.hypixel.hytale.server.core.entity.movement.MovementStatesComponent.getComponentType());
            com.hypixel.hytale.protocol.MovementStates s = mc == null ? null : mc.getMovementStates();
            if (s != null && s.jumping) {
                if (j.tren.salto.paso == Salto.Paso.AGACHA) {
                    perfecto();
                } else {
                    perfectoPend = true;
                }
                return;
            }
        }
    }

    private void perfecto() {
        perfectoPend = false;
        ventana = 0;
        if (!j.tren.salto.potenciar(PERFECTO)) {
            return;
        }
        perfectos++;
        racha++;
        j.titularTodos(T.r("hstren.salto.perfecto"), racha >= 2 ? T.r("hstren.salto.racha", "n", racha) : T.r("hstren.salto.perfecto.sub"));
        Aros.a2(j, Aros.S_COMBO, 1f, (float) Math.min(1.1, 1 + (racha - 1) * 0.02));
    }

    static final double PERFECTO = 1.6;

    private boolean agachado;

    private void saltar(Vector3d p, float dt, Store<EntityStore> st) {
        Salto s = j.tren.salto;
        if (s.paso == Salto.Paso.AGACHA) {
            if (!agachado) {
                agachado = true;
                Efectos.sonarTren(j.tren, j.mundo, Escena.CINE + "Agacha", 1f, 1f);
            }
        } else {
            agachado = false;
        }
        if (s.despega) {
            s.despega = false;
            saltos++;
            abordo.clear();
            vigila = 6;
            Fases.Fase f0 = Fases.actual();
            for (PlayerRef pr : j.mundo.getPlayerRefs()) {
                Vector3d q = sitio(pr, st);
                if (q != null && j.tren.encima(p, q)) {
                    abordo.put(pr.getUuid(), Vagones.aLocal(j.tren, p, q));
                    if (Vagones.atras(f0, Vagones.slotGrid(q.x - p.x + Diseno.PIVOTE_X)) < 0.5) {
                        empujar(pr.getReference(), st, new Vector3d(0, 9, 0));
                    }
                }
            }
            Fases.Fase f = Fases.actual();
            for (double x = f.x0 + 1; x <= f.x1; x += 5) {
                for (int l = -1; l <= 1; l += 2) {
                    Efectos.fx(j.mundo, Efectos.P_VAPOR, Vagones.enTren(j.tren, p, x, -2.6, l * 4), 1.8f);
                }
                Efectos.fx(j.mundo, Efectos.P_POLVAREDA, Vagones.enTren(j.tren, p, x, -3, 0), 0.9f);
            }
            for (int e : Diseno.forma().ejes()) {
                for (int l = -1; l <= 1; l += 2) {
                    Efectos.fx(j.mundo, Efectos.P_CHISPAS, Vagones.enTren(j.tren, p, e + 0.5, -2.8, l * 4.4));
                }
            }
            Efectos.sonido(j.tren, j.mundo, Efectos.ARRANQUE);
            Efectos.sonarTren(j.tren, j.mundo, Efectos.SILBATO, 0.9f, 1.05f);
            Efectos.sonarTren(j.tren, j.mundo, Escena.CINE + "Tonel", 0.9f, 0.85f);
            temblor(s.perfecto ? "Impact_Strong" : "Impact", st);
            if (deCorte) {
                deCorte = false;
                cortesT++;
                if (s.perfecto) {
                    perfT++;
                    String[] dado = darEncargo(p, st, 3);
                    matSaltos += Integer.parseInt(dado[1]);
                    j.titularTodosPeq(T.r("hstren.salto.premio", "n", dado[1], "item", dado[0]),
                            T.r("hstren.salto.cuenta", "p", perfT, "t", cortesT, "m", matSaltos));
                    for (int i = 0; i < 4; i++) {
                        int lado = i % 2 == 0 ? 1 : -1;
                        Cuerpo c = bloque("Furniture_Village_Crate", 1.2f,
                                new Vector3d(p.x + f.x0 + 3 + i * Math.max(3, (f.x1 - f.x0) / 4.0), p.y + 2 + r().nextDouble(1.5), p.z + lado * r().nextDouble(5, 7)), st);
                        if (c != null) {
                            c.vel.set(Math.max(Salto.MINIMA, j.tren.velocidad * Salto.EMPUJE), r().nextDouble(6, 8), 0);
                            c.g = 4.5;
                            c.vGiro = r().nextDouble(-5, 5);
                            c.vida = 6;
                            c.regalo = true;
                            regalos++;
                        }
                    }
                    for (double x = f.x0 + 1; x <= f.x1; x += 4) {
                        Efectos.fx(j.mundo, Efectos.P_SILBATO, Vagones.enTren(j.tren, p, x, -2.4, 0), 1.4f);
                    }
                } else if (!j.apertura.activa() && activo != Tipo.TUNDRA) {
                    racha = 0;
                    j.titularTodosPeq(T.r("hstren.salto.flojo"), T.r("hstren.salto.flojo.sub", "p", perfT, "t", cortesT));
                }
            }
        }
        double golpe = s.golpe;
        if (golpe > 0) {
            s.golpe = 0;
            if (golpe > 3) {
                Fases.Fase f = Fases.actual();
                for (double x = f.x0 + 1; x <= f.x1; x += 4) {
                    for (int l = -1; l <= 1; l += 2) {
                        Efectos.fx(j.mundo, Efectos.P_CHISPAS, Vagones.enTren(j.tren, p, x, -2.8, l * 4.4));
                        Efectos.fx(j.mundo, "Block_Land_Hard_Stone", new Vector3d(p.x + x, p.y - 3, p.z + l * 5.5), 1.6f);
                    }
                }
                Efectos.fx(j.mundo, Efectos.P_POLVAREDA, new Vector3d(p.x + f.x1, p.y - 3, p.z), 1.6f);
                if (golpe > 9) {
                    for (int l = -1; l <= 1; l += 2) {
                        for (double x = f.x0; x <= f.x1; x += 8) {
                            Efectos.fx(j.mundo, Efectos.P_POLVAREDA, new Vector3d(p.x + x, p.y - 3, p.z + l * 8), 1.3f);
                        }
                        Efectos.fx(j.mundo, "Block_Land_Hard_Stone", new Vector3d(p.x + (l < 0 ? f.x0 : f.x1), p.y - 3, p.z + l * 3), 2.2f);
                    }
                    grandesCaidas++;
                }
                Efectos.sonido(j.tren, j.mundo, Efectos.FRENO);
                temblor(golpe > 9 ? "Impact_Strong" : golpe > 6 ? "Impact" : "Impact_Light", st);
                for (PlayerRef pr : j.mundo.getPlayerRefs()) {
                    Vector3d q = sitio(pr, st);
                    if (q != null && j.tren.encima(p, q)) {
                        empujar(pr.getReference(), st, new Vector3d(0, 4, 0));
                    }
                }
                int n = j.asaltos.sacudir((float) (golpe * 2.5));
                if (n > 0) {
                    j.titularTodosPeq(T.r("hstren.momento.trompazo"),
                            n == 1 ? T.r("hstren.momento.trompazo.uno") : T.r("hstren.momento.trompazo.varios", "n", n));
                }
            }
        }
        if (vigila > 0) {
            vigila -= dt;
            for (Iterator<Map.Entry<UUID, Vector3d>> it = abordo.entrySet().iterator(); it.hasNext(); ) {
                Map.Entry<UUID, Vector3d> e = it.next();
                for (PlayerRef pr : j.mundo.getPlayerRefs()) {
                    Vector3d q = pr.getUuid().equals(e.getKey()) ? sitio(pr, st) : null;
                    if (q == null) {
                        continue;
                    }
                    Vector3d l = Vagones.aLocal(j.tren, p, q);
                    if (l.y < -1.2 && Math.abs(l.z) < 5.5 && l.x > Fases.actual().x0 - 2 && l.x < Fases.actual().x1 + 3) {
                        rescatados++;
                        Vector3d rel = e.getValue();
                        Partida.P.llevarAlTren(pr, new Vector3d(rel.x, Math.max(0.2, rel.y + 0.3), rel.z));
                        it.remove();
                        break;
                    }
                }
            }
        }
    }

    static Vector3d sitio(PlayerRef pr, Store<EntityStore> st) {
        Ref<EntityStore> ref = pr.getReference();
        TransformComponent tc = ref == null || !ref.isValid() || ref.getStore() != st ? null : st.getComponent(ref, TransformComponent.getComponentType());
        return tc == null || st.getComponent(ref, DeathComponent.getComponentType()) != null ? null : tc.getPosition();
    }

    static void empujar(Ref<EntityStore> ref, Store<EntityStore> st, Vector3d v) {
        try {
            KnockbackComponent k = new KnockbackComponent();
            k.setVelocity(v);
            k.setVelocityType(ChangeVelocityType.Add);
            k.setDuration(0f);
            st.putComponent(ref, KnockbackComponent.getComponentType(), k);
        } catch (Throwable fallo) {
            Entidades.aviso1("empujon", "No se pudo empujar a un jugador: " + fallo);
        }
    }

    void temblar(String id) {
        temblor(id, j.mundo.getEntityStore().getStore());
    }

    boolean escupir(Vector3d boca) {
        Store<EntityStore> st = j.mundo.getEntityStore().getStore();
        Cuerpo c = bloque("Furniture_Village_Crate", 1.3f, boca, st);
        if (c == null) {
            return false;
        }
        ThreadLocalRandom r = r();
        c.vel.set(j.tren.velocidad * 0.92 + r.nextDouble(-2, 1), r.nextDouble(12, 15), (r.nextBoolean() ? 1 : -1) * r.nextDouble(3.5, 6));
        c.g = 9;
        c.vGiro = r.nextDouble(-7, 7);
        c.vida = 7;
        c.regalo = true;
        Efectos.fx(j.mundo, "Explosion_Small", boca, 1.4f);
        Efectos.fx(j.mundo, Efectos.P_VAPOR, boca, 1.5f);
        sonido3d("SFX_Weapon_Goblin_Cannon_Fire", boca, st);
        return true;
    }

    private void cajaDelPuente(Vector3d p, Store<EntityStore> st) {
        Fases.Fase f = Fases.actual();
        ThreadLocalRandom r = r();
        int lado = r.nextBoolean() ? 1 : -1;
        Vector3d boca = new Vector3d(p.x + r.nextDouble(f.x0 + 1, f.x1 - 1), p.y - j.tren.altoPrincipal - 3, p.z + lado * 9);
        Cuerpo c = bloque("Furniture_Village_Crate", 1.3f, boca, st);
        if (c == null) {
            return;
        }
        c.vel.set(j.tren.velocidad, 13, -lado * 3.5);
        c.g = 9;
        c.vGiro = r.nextDouble(-7, 7);
        c.vida = 5;
        c.regalo = true;
        Efectos.fx(j.mundo, Efectos.P_POLVAREDA, boca, 1.2f);
    }

    private void temblor(String id, Store<EntityStore> st) {
        try {
            CameraEffect cam = CameraEffect.getAssetMap().getAsset(id);
            for (PlayerRef pr : j.mundo.getPlayerRefs()) {
                if (cam != null && sitio(pr, st) != null) {
                    pr.getPacketHandler().writeNoCache(cam.createCameraShakePacket());
                }
            }
        } catch (Throwable sinTemblor) {
            Entidades.aviso1("temblor", "Sin temblor de camara: " + sinTemblor);
        }
    }

    private void escena(Vector3d p, float dt, Store<EntityStore> st) {
        reloj -= dt;
        reloj2 -= dt;
        Fases.Fase f = Fases.actual();
        double v = j.tren.velocidad, frente = p.x + f.x1, via = p.y - j.tren.altoPrincipal, suelo = via - 4;
        ThreadLocalRandom r = r();
        switch (activo) {
            case PRADERA -> {
                if (cuenta < 3 && reloj <= 0) {
                    if (cortaCerca(p, f, v)) {
                        reloj = 0.5;
                    } else {
                        int o = ++cuenta;
                        if (o == 1) {
                            avCruzan = avEsq = avGolpes = rachaEsq = 0;
                        }
                        olTotal[o] = o;
                        olPesca[o] = olLlega[o] = 0;
                        olCerrada[o] = false;
                        porSoltar = o;
                        soltarEn = 0;
                        ultimoCarril = Double.NaN;
                        reloj = TR_ESPERA + TR_BAJA + (o - 1) * TR_ENTRE + 2.6;
                        j.titularTodosPeq(T.r(o % 2 == 1 ? "hstren.troncos.der" : "hstren.troncos.izq"), T.r("hstren.troncos.sub"));
                        if (o == 1) {
                            Cubi.comentar(j.mundo, "troncosGancho", T.r("hstren.cubi.troncos"), "Ups", true);
                        }
                    }
                }
                if (porSoltar > 0 && (soltarEn -= dt) <= 0) {
                    soltarEn = TR_ENTRE;
                    porSoltar--;
                    lanzarTronco(p, f, v, suelo, st);
                }
                cerrarOleadas(p, st);
            }
            case COSTA -> {
                if (reloj <= 0) {
                    reloj = 0.8;
                    int lado = r.nextBoolean() ? 1 : -1;
                    geiser(new Vector3d(p.x + r.nextDouble(f.x0, f.x1 + 14) + v, suelo, p.z + lado * r.nextDouble(8, 13)), st, true);
                }
                if (reloj2 <= 0 && t > 2 && t < 11) {
                    reloj2 = 5;
                    for (double x = f.x0 + 2; x < f.x1; x += 7) {
                        geiser(new Vector3d(p.x + x + v * 0.5, suelo + 1, p.z), st, false);
                    }
                    j.tren.salto.pedir(ALTO_FLOTA, G_FLOTA);
                }
            }
            case BOSQUE -> {
                if (cuenta < 2 && reloj <= 0) {
                    reloj = 5.5;
                    double x = frente + 24 + v * 1.5;
                    int xi = (int) Math.floor(x);
                    if (Via.enEstacion(xi) || Tramos.tunelDe(xi) >= 0) {
                        break;
                    }
                    cuenta++;
                    for (int y = 0; y < 3; y++) {
                        for (int z = -4; z <= 4; z += 2) {
                            Cuerpo c = bloque((y + z) % 3 == 0 ? "Furniture_Village_Crate" : "Wood_Oak_Trunk", 1.9f,
                                    new Vector3d(x + r.nextDouble(-0.4, 0.4), suelo + 1 + y * 1.9, p.z + z + r.nextDouble(-0.3, 0.3)), st);
                            if (c != null) {
                                c.quieto = true;
                                c.vida = 16;
                                c.yaw = r.nextDouble(-0.4, 0.4);
                            }
                        }
                    }
                    for (int z = -4; z <= 4; z += 2) {
                        Efectos.fx(j.mundo, Efectos.P_POLVAREDA, new Vector3d(x, suelo + 1, p.z + z), 1.2f);
                        Efectos.fx(j.mundo, "Block_Break_Wood", new Vector3d(x, suelo + 2, p.z + z), 1.2f);
                    }
                    sonido3d(S + "Barricada", new Vector3d(x, suelo + 2, p.z), st);
                    temblor("Impact_Light", st);
                }
            }
            case PANTANO -> derrumbe(p, v, dt, 5, "Block_Break_Mud", st);
            case CANON -> {
                derrumbe(p, v, dt, 16, "Block_Break_Stone", st);
                ultimoSalto(activo.dura - 4);
                if (reloj2 <= 0 && t > 1 && t < 13) {
                    reloj2 = 2;
                    cajaDelPuente(p, st);
                }
            }
            case DESIERTO -> {
                double k = t / activo.dura, fondo = k < 0.5 ? 34 * (1 - k * 2) : -30 * (k * 2 - 1), dx = 26 - 46 * k;
                tornado.set(p.x + dx + (f.x0 + f.x1) / 2.0, suelo, p.z + fondo);
                if (cuenta < 20 && reloj2 <= 0) {
                    reloj2 = 0.12;
                    String[] que = {"Soil_Sand", "Plant_Bush_Bramble", "Rock_Sandstone", "Furniture_Village_Crate", "Wood_Palm_Trunk"};
                    Cuerpo c = bloque(que[cuenta % que.length], cuenta % 5 == 0 ? 0.9f : 1.4f, new Vector3d(tornado), st);
                    cuenta++;
                    if (c != null) {
                        c.orbY = (cuenta % 10) * 1.3 + 0.5;
                        c.orbR = 2 + c.orbY * 0.42;
                        c.orbA = cuenta * 2.4;
                        c.vida = 30;
                        c.vGiro = 7;
                    }
                }
                if (reloj <= 0) {
                    reloj = 0.12;
                    for (int i = 0; i < 4; i++) {
                        double y = r.nextDouble(13), a = r.nextDouble(Math.PI * 2), q = 1.2 + y * 0.4;
                        Efectos.fx(j.mundo, i == 0 ? Efectos.P_POLVAREDA : "Block_Break_Sand",
                                new Vector3d(tornado.x + Math.cos(a) * q, suelo + y, tornado.z + Math.sin(a) * q), i == 0 ? 0.8f : 1.8f);
                    }
                }
                if (!saltoHecho && Math.abs(fondo) < 6) {
                    saltoHecho = true;
                    j.tren.salto.pedir(5, 4);
                    for (Cuerpo c : cuerpos) {
                        if (c.orbR > 0 && r.nextInt(3) == 0) {
                            soltar(c);
                        }
                    }
                }
                granSalto(p, f, v, via, st);
            }
            case TUNDRA -> {
                int xf = (int) Math.floor(frente + v * (t < 4 ? 2.6 : 2.1) + 2);
                boolean zonaProhibida = Via.enEstacion(xf) || Via.enEstacion((int) Math.floor(p.x)) || Tramos.tunelDe(xf) >= 0;
                if (reloj <= 0) {
                    reloj = 0.45;
                    int lado = cuenta++ % 2 == 0 ? 1 : -1;
                    double qx = p.x + r.nextDouble(f.x0, f.x1 + 12) + v;
                    int qxi = (int) Math.floor(qx);
                    if (!Via.enEstacion(qxi) && Tramos.tunelDe(qxi) < 0) {
                        Vector3d q = new Vector3d(qx, suelo + 0.5, p.z + lado * r.nextDouble(7, 12));
                        Efectos.fx(j.mundo, "IceBall_Explosion", q, 1.6f);
                        Efectos.fx(j.mundo, "Block_Break_Ice", q, 2.5f);
                        sonido3d(S + "Hielo", q, st, 0.75f, 0.95f + r.nextFloat() * 0.2f);
                        for (int i = 0; i < 2; i++) {
                            Cuerpo c = bloque("Rock_Ice", (float) r.nextDouble(0.8, 2), q, st);
                            if (c != null) {
                                c.vel.set(v * 0.8 + r.nextDouble(-2, 2), r.nextDouble(9, 15), -lado * r.nextDouble(0.5, 4));
                                c.vGiro = r.nextDouble(-8, 8);
                                c.vida = 5;
                            }
                        }
                    }
                }
                double demora = t < 4 ? 1.5 : 1.0, xc = frente + v * (demora + 1.1) + 2;
                if (!zonaProhibida && reloj2 <= 0 && t > 1.5 && t < 11) {
                    reloj2 = 4.5;
                    if (!j.apertura.activa()) {
                        ventana = demora + Salto.AGACHA_S + 0.1;
                        perfectoPend = false;
                        j.titularTodosPeq(T.r("hstren.salto.ya"), T.r("hstren.salto.ya.sub"));
                        Aros.a2(j, Aros.S_ORO, 1f, 1f);
                    }
                    for (int z = -4; z <= 4; z += 2) {
                        Cuerpo c = bloque("Rock_Ice", 1.8f, new Vector3d(xc, suelo + 0.6, p.z + z), st);
                        if (c != null) {
                            c.quieto = true;
                            c.yaw = z;
                            c.vida = 9;
                        }
                        Efectos.fx(j.mundo, "Block_Break_Ice", new Vector3d(xc, suelo + 1, p.z + z), 1.6f);
                        Efectos.fx(j.mundo, Efectos.P_POLVAREDA, new Vector3d(xc, suelo + 1, p.z + z), 0.8f);
                    }
                    sonido3d(S + "Grieta", new Vector3d(xc, suelo + 1, p.z), st);
                    temblor("Impact_Light", st);
                    saltoHecho = false;
                }
                if (!zonaProhibida && !saltoHecho && reloj2 < 4.5 - demora && reloj2 > 0) {
                    saltoHecho = true;
                    j.tren.salto.pedir(ALTO, 8);
                    deCorte = true;
                    if (perfectoPend) {
                        perfecto();
                    }
                }
            }
            case MONTANA -> {
                if (cuenta == 0) {
                    perseguidora(p, f, st, 4f);
                }
                if (reloj <= 0 && t < activo.dura - 3) {
                    reloj = 0.28;
                    boolean nieve = cuenta++ % 3 != 0;
                    Cuerpo c = nieve ? bloque("Soil_Snow", (float) r.nextDouble(1.2, 2.6), alud(p, f, v, suelo), st)
                            : roca((float) r.nextDouble(0.7, 1.6), alud(p, f, v, suelo), st);
                    if (c != null) {
                        c.vel.set(v + r.nextDouble(-1, 1), 1, -r.nextDouble(9, 14));
                        c.vGiro = 8;
                        c.rebote = 0.5;
                        c.vida = 7;
                    }
                    if (cuenta % 3 == 0) {
                        Efectos.fx(j.mundo, "Block_Break_Snow", alud(p, f, v, suelo).add(0, -4, -10), 3f);
                    }
                }
                ultimoSalto(8);
            }
            case VOLCAN -> {
                if (reloj <= 0 && t < activo.dura - 8) {
                    reloj = 1.0;
                    bomba(p, f, v, st);
                }
                granSalto(p, f, v, via, st);
            }
            case CENIZA -> {
                if (!Tramos.enEspacio(p.x)) {
                    derrumbe(p, v, dt, 8, "Block_Break_Stone", st);
                }
                if (cuenta == 0) {
                    cuenta = 1;
                    perseguidora(p, f, st, 4.6f);
                }
                if (reloj <= 0 && t < activo.dura - 4) {
                    reloj = 1.6;
                    bomba(p, f, v, st);
                }
                if (reloj2 <= 0 && t > 5 && t < activo.dura - 6) {
                    reloj2 = 6;
                    estallido(new Vector3d(p.x + (f.x0 + f.x1) / 2.0, suelo, p.z), st);
                    j.tren.salto.pedir(ALTO, 8);
                }
                ultimoSalto(activo.dura - 3.5);
            }
        }
        for (Iterator<double[]> it = dianas.iterator(); it.hasNext(); ) {
            double[] d = it.next();
            double antes = d[2];
            d[2] -= dt;
            if ((int) (antes / 0.4) != (int) (d[2] / 0.4)) {
                Efectos.fx(j.mundo, Efectos.P_POLVAREDA, new Vector3d(p.x + d[0] + v * 0.2, p.y + 0.3, p.z + d[1]), 0.6f);
            }
            if (d[2] <= 0) {
                it.remove();
            }
        }
    }

    private void granSalto(Vector3d p, Fases.Fase f, double v, double via, Store<EntityStore> st) {
        if (!Tramos.enAbismo(p.x) || t < activo.dura - 7) {
            return;
        }
        double rueda = p.x + ejeDelante();
        if (Double.isNaN(hueco)) {
            hueco = Math.floor(rueda + Math.max(8, v) * 2.6 + 6);
            hundido = hueco;
            grandes++;
            Efectos.silbato(j.tren, j.mundo);
            temblor("Impact_Strong", st);
            j.titularTodos(T.r("hstren.momento.hunde"), T.r("hstren.momento.hunde.sub"));
            sonido3d(S + "Derrumbe", new Vector3d(hueco, via, p.z), st);
        }
        if (!granSalto) {
            corriendo = true;
        }
        double hasta = Math.min(hueco + HUECO, hundido + 22 * 0.05 + 0.6);
        int xRampa = (int) Math.floor(Tramos.aMundo(Tramos.FV[5])) - 54;
        for (int x = (int) hundido; x < (int) hasta; x++) {
            if (Tramos.tunelDe(x) >= 0 || Via.enEstacion(x) || x >= xRampa) {
                continue;
            }
            for (int[] b : j.via.hundir(x, 16)) {
                BlockType bt = BlockType.getAssetMap().getAsset(b[3]);
                Cuerpo c = bt == null || cuerpos.size() >= MAX_CUERPOS - 10 ? null : bloque(bt.getId(), 1f, new Vector3d(b[0] + 0.5, b[1] + 0.2, b[2] + 0.5), st);
                if (c != null) {
                    c.vel.set(r().nextDouble(-1.5, 1.5), r().nextDouble(0, 4), r().nextDouble(-2.5, 2.5));
                    c.vGiro = r().nextDouble(-6, 6);
                    c.vida = 4;
                    c.gancho = false;
                }
            }
            Efectos.fx(j.mundo, x % 3 == 0 ? Efectos.P_POLVAREDA : "Block_Break_Stone", new Vector3d(x + 0.5, via - 3, p.z + r().nextDouble(-4, 4)), 2.2f);
            if (x % 8 == 0) {
                sonido3d(S + "Derrumbe_Trozo", new Vector3d(x, via - 4, p.z), st, 1f, 0.9f + r().nextFloat() * 0.2f);
            }
        }
        hundido = Math.max(hundido, (int) hasta);
        double d = hueco - rueda;
        if (!granSalto && d <= Math.max(8, v) * Salto.AGACHA_S + 1.2
                && (j.tren.salto.paso == Salto.Paso.NADA || j.tren.salto.paso == Salto.Paso.MUELLE)) {
            granSalto = true;
            corteSaltado = (int) hueco;
            j.tren.salto.pedir(8, 5);
            temblor("Impact_Strong", st);
            Efectos.fx(j.mundo, Efectos.P_VAPOR, new Vector3d(p.x + f.x1, via + 2, p.z), 2f);
            j.titularTodosPeq(T.r("hstren.momento.aire"), T.r("hstren.momento.aire.sub"));
            Cubi.comentar(j.mundo, "granSalto", T.r("hstren.momento.hunde.sub"), "GiroEntero", false);
            for (int i = 0; i < 6; i++) {
                int lado = i % 2 == 0 ? 1 : -1;
                Cuerpo c = bloque("Furniture_Village_Crate", 1.3f,
                        new Vector3d(p.x + f.x1 + 4 + i * 4, via + 3 + r().nextDouble(2), p.z + lado * r().nextDouble(5, 8)), st);
                if (c != null) {
                    c.vel.set(Math.max(8, v) * Salto.EMPUJE * 0.95, r().nextDouble(7, 10), 0);
                    c.g = 4.5;
                    c.vGiro = r().nextDouble(-5, 5);
                    c.vida = 7;
                    c.regalo = true;
                    regalos++;
                }
            }
        }
    }

    private void cerrarOleadas(Vector3d p, Store<EntityStore> st) {
        for (int o = 1; o <= Math.min(cuenta, olTotal.length - 1); o++) {
            if (olCerrada[o] || olTotal[o] == 0) {
                continue;
            }
            boolean quedan = o == cuenta && porSoltar > 0;
            for (Cuerpo c : cuerpos) {
                if (c.oleada == o && (!c.llego || !Double.isNaN(c.carril))) {
                    quedan = true;
                    break;
                }
            }
            if (quedan) {
                continue;
            }
            olCerrada[o] = true;
            if (olPesca[o] >= olTotal[o]) {
                despejadas++;
                Aros.a2(j, Aros.S_COMBO, 1f, 1f);
                Efectos.botin(j.tren, j.mundo);
                String[] dado = darEncargo(p, st, 3);
                matTroncos += Integer.parseInt(dado[1]);
                j.titularTodosPeq(T.r("hstren.troncos.despejada"), T.r("hstren.troncos.despejada.sub", "n", dado[1], "item", dado[0]));
            }
            if (o == 3 && avEsq > 0) {
                if (avGolpes == 0) {
                    Aros.a2(j, Aros.S_COMBO, 1f, 1.15f);
                    Efectos.botin(j.tren, j.mundo);
                    String[] dado = darEncargo(p, st, 4);
                    matTroncos += Integer.parseInt(dado[1]);
                    j.titularTodosPeq(T.r("hstren.troncos.limpio"), T.r("hstren.troncos.limpio.sub", "n", avEsq, "total", avCruzan,
                            "m", dado[1], "item", dado[0]));
                }
            }
        }
    }

    private boolean cortaCerca(Vector3d p, Fases.Fase f, double v) {
        int[] c = Via.corteDesde(j.tramo, p.x + f.x0 - 2);
        return c != null && c[0] < p.x + f.x1 + v * (TR_ESPERA + TR_BAJA + 1.5) + 8;
    }

    private double carrilPara(Vector3d p, Fases.Fase f, Store<EntityStore> st) {
        List<Double> gente = new ArrayList<>();
        for (PlayerRef pr : j.mundo.getPlayerRefs()) {
            Vector3d q = sitio(pr, st);
            if (q != null && j.tren.encima(p, q)) {
                gente.add(q.x - p.x);
            }
        }
        double a = f.x0 + TR_MEDIO + 0.3, b = f.x1 + 1 - TR_MEDIO - 0.3;
        double meta = gente.isEmpty() ? r().nextDouble(a, b) : gente.get(r().nextInt(gente.size()));
        Diseno.Forma forma = Diseno.forma(f.n);
        double mejor = Math.max(a, Math.min(b, meta)), nota = Double.MAX_VALUE;
        for (double x = a; x <= b; x += 0.5) {
            int estorbos = 0;
            for (int gx = (int) Math.floor(Diseno.PIVOTE_X + x - TR_MEDIO); gx <= (int) Math.floor(Diseno.PIVOTE_X + x + TR_MEDIO); gx++) {
                for (int gz = Diseno.Z0 + 1; gz < Diseno.Z1; gz++) {
                    if (gx >= 0 && gx < Diseno.LX && forma.id()[Diseno.indice(gx, Diseno.SUELO, gz)] != 0) {
                        estorbos++;
                    }
                }
            }
            double n = Math.abs(x - meta) + 1.5 * estorbos + (Math.abs(x - ultimoCarril) < 2 * TR_MEDIO ? 6 : 0);
            if (n < nota) {
                nota = n;
                mejor = x;
            }
        }
        return mejor;
    }

    private void lanzarTronco(Vector3d p, Fases.Fase f, double v, double suelo, Store<EntityStore> st) {
        int o = cuenta, lado = o % 2 == 1 ? 1 : -1;
        double carril = carrilPara(p, f, st), cruce = TR_ESPERA + TR_BAJA, x = p.x + carril + v * (TR_ESPERA + TR_BAJA * 2 / 3), z0 = 19, alto = Double.NaN;
        int xi = (int) Math.floor(x);
        if (Via.enEstacion(xi) || Via.enSalida(xi) || Tramos.tunelDe(xi) >= 0) {
            olTotal[o]--;
            return;
        }
        for (double z = 17; z <= 22; z += 1) {
            double g = terreno(x, p.z + lado * z, suelo + 9, 14);
            if (!Double.isNaN(g) && (Double.isNaN(alto) || g < alto)) {
                alto = g;
                z0 = z;
            }
        }
        Vector3d q = new Vector3d(x, (Double.isNaN(alto) ? suelo : alto) + TR_RADIO, p.z + lado * z0);
        Entidades.Ent e = cuerpos.size() >= MAX_CUERPOS ? null
                : Entidades.crear(st, Entidades.modelo("HS_Tren_Util_Tronco", 1f), q, 0f, TR_ESCALA, false, null);
        if (e == null) {
            olTotal[o]--;
            return;
        }
        ultimoCarril = carril;
        Cuerpo c = new Cuerpo();
        c.ent = e;
        c.ref = e.ref;
        c.tipo = "Wood_Oak_Trunk";
        c.radio = TR_RADIO;
        c.pos.set(q);
        c.carril = carril;
        c.cruce = cruce;
        c.bajaS = c.avisoS = TR_BAJA;
        c.vCruce = 9 + o;
        c.oleada = o;
        c.rueda = true;
        c.vida = cruce + 6;
        c.rebote = 0.32;
        c.suelta.set(q);
        c.suelta.z = lado * z0;
        cuerpos.add(c);
        troncosT++;
        Efectos.fx(j.mundo, "Block_Break_Wood", q, 1.4f);
        sonido3d(S + "Tronco_Avisa", q, st);
    }

    private static Vector3d asiento(Cuerpo c) {
        Vector3d q = new Vector3d(c.pos);
        return c.rueda ? q.add(0, c.radio * (Math.abs(Math.cos(c.giro)) + Math.abs(Math.sin(c.giro)) - 1), 0) : q;
    }

    private double terreno(double x, double z, double yArriba, int hondo) {
        int bx = (int) Math.floor(x), bz = (int) Math.floor(z), y0 = (int) Math.floor(yArriba);
        for (int y = y0; y > y0 - hondo; y--) {
            if (solido(bx, y, bz)) {
                return y + 1;
            }
        }
        return Double.NaN;
    }

    private void troncoCarril(Cuerpo c, Vector3d p, double dt, Store<EntityStore> st) {
        double v = j.tren.velocidad, lado = Math.signum(c.suelta.z), ze = CUBIERTA_Z + c.radio + 0.3;
        double cubierta = p.y + Vagones.dy(j.tren, Diseno.PIVOTE_X + c.carril) + c.radio;
        double antes = c.cruce, z;
        c.cruce -= dt;
        if (c.cruce > 0 && c.cruce <= c.avisoS) {
            if (c.marcas == 0) {
                c.marcas = 1;
                marcasNuevas.add(new Object[]{c, 0.0, -1});
            }
            for (; c.marcas <= 4 && 1 - c.cruce / c.avisoS >= 0.05 + 0.2 * (c.marcas - 1); c.marcas++) {
                marcasNuevas.add(new Object[]{c, lado * (5.0 - 2 * c.marcas), c.marcas});
            }
        }
        if (c.cruce > c.bajaS) {
            c.giro = Math.sin(c.vida * 14) * Math.min(0.3, 0.08 / Math.max(0.2, c.cruce - c.bajaS));
            c.pos.set(c.suelta.x, c.suelta.y, p.z + c.suelta.z);
            z = c.suelta.z;
        } else if (c.cruce > 0) {
            if (antes > c.bajaS) {
                c.adelanto = c.suelta.x - p.x - c.carril;
                Efectos.fx(j.mundo, "Block_Break_Wood", c.pos, 1.8f);
                sonido3d(S + "Tronco_Rueda", c.pos, st);
            }
            double s = c.bajaS, u = 1 - c.cruce / s, largo = Math.abs(c.suelta.z) - ze, hecho2 = largo * u * u * (3 - 2 * u) + s * c.vCruce * u * u * (u - 1);
            z = lado * (Math.abs(c.suelta.z) - hecho2);
            double x = p.x + c.carril + c.adelanto * 1.5 * (1 - u - (1 - u * u * u) / 3), y;
            double w = 1 - (largo - hecho2) / Math.min(5, largo);
            if (w <= 0) {
                double g = terreno(x, p.z + z, c.pos.y + 1.2, 8);
                y = Double.isNaN(g) ? c.pos.y : c.pos.y + (g + c.radio - c.pos.y) * Math.min(1, dt * 14);
            } else {
                if (Double.isNaN(c.yHop)) {
                    c.yHop = c.pos.y;
                    Efectos.fx(j.mundo, Efectos.P_POLVAREDA, new Vector3d(c.pos).add(0, -c.radio, 0), 1.1f);
                    sonido3d(S + "Tronco", c.pos, st);
                }
                y = c.yHop + (cubierta + 0.9 - c.yHop) * w + 4.8 * w * (1 - w);
            }
            c.pos.set(x, y, p.z + z);
            if (w <= 0 && (c.polvo -= dt) <= 0) {
                c.polvo = 0.35;
                Efectos.fx(j.mundo, Efectos.P_POLVAREDA, new Vector3d(c.pos.x, c.pos.y - c.radio, c.pos.z), 0.7f);
            }
        } else {
            double tt = -c.cruce;
            if (!c.llego) {
                c.llego = true;
                c.gancho = false;
                choques++;
                olLlega[Math.min(c.oleada, olLlega.length - 1)]++;
                troncosLlegan++;
                sonido3d(S + "Silba", c.pos, st);
            }
            z = lado * (ze - c.vCruce * tt);
            double alto = tt < 0.18 ? 0.9 * (1 - tt * tt / 0.0324) : tt < 0.46 ? 0.3 * Math.sin((tt - 0.18) / 0.28 * Math.PI) : 0;
            if (tt - dt < 0.18 && tt >= 0.18) {
                Efectos.fx(j.mundo, "Block_Break_Wood", new Vector3d(c.pos.x, cubierta - c.radio, c.pos.z), 1.6f);
                sonido3d(S + "Tronco_Cubierta", c.pos, st);
                temblor("Impact_Light", st);
            }
            c.pos.set(p.x + c.carril, cubierta + alto, p.z + z);
            pillar(c, p, st);
            if (lado * z < -ze) {
                c.carril = Double.NaN;
                c.vel.set(v * 0.85, 3, -lado * c.vCruce);
                c.vida = 2.2;
                avCruzan++;
                Efectos.fx(j.mundo, "Block_Break_Wood", c.pos, 1.6f);
                if (c.pegados.isEmpty() && c.vioAbordo) {
                    avEsq++;
                    esquivados++;
                    rachaEsq++;
                    Aros.a2(j, Aros.S_ARO, 0.9f, (float) Math.min(1.12, 0.95 + rachaEsq * 0.02));
                }
            }
        }
        if (c.cruce <= c.bajaS && dt > 0) {
            c.vGiro = Double.isNaN(c.zAnt) ? 0 : (z - c.zAnt) / dt / c.radio * Math.PI / 4;
            c.zAnt = z;
            c.giro = Math.IEEEremainder(c.giro + c.vGiro * dt, Math.PI * 2);
        }
        TransformComponent tc = st.getComponent(c.ref, TransformComponent.getComponentType());
        if (tc != null) {
            tc.setPosition(asiento(c));
            tc.setRotation(new Rotation3f((float) c.giro, (float) c.yaw, 0f));
        }
    }
    private void pillar(Cuerpo c, Vector3d p, Store<EntityStore> st) {
        for (PlayerRef pr : j.mundo.getPlayerRefs()) {
            Vector3d q = sitio(pr, st);
            if (q == null || !j.tren.encima(p, q)) {
                continue;
            }
            c.vioAbordo |= Math.abs(q.x - c.pos.x) < 7;
            if (c.pegados.contains(pr.getUuid()) || Math.abs(q.x - c.pos.x) > TR_MEDIO + 0.2 || Math.abs(q.z - c.pos.z) > c.radio + 0.35
                    || q.y > c.pos.y + c.radio - 0.3) {
                continue;
            }
            c.pegados.add(pr.getUuid());
            avGolpes++;
            golpesTronco++;
            rachaEsq = 0;
            Ref<EntityStore> ref = pr.getReference();
            double dir = q.x >= c.pos.x ? 1 : -1;
            Vector3d golpe = new Vector3d(q);
            j.mundo.execute(() -> {
                if (ref == null || !ref.isValid()) {
                    return;
                }
                Store<EntityStore> s = ref.getStore();
                try {
                    com.hypixel.hytale.server.core.modules.entitystats.EntityStatMap m =
                            s.getComponent(ref, com.hypixel.hytale.server.core.modules.entitystats.EntityStatMap.getComponentType());
                    var hp = m == null ? null : m.get(com.hypixel.hytale.server.core.modules.entitystats.asset.DefaultEntityStatTypes.getHealth());
                    float dano = hp == null || hp.getMax() <= 0 ? 25f : hp.getMax() * 0.25f;
                    if (hp != null) {
                        dano = Math.min(dano, hp.get() - 1f);
                    }
                    if (dano > 0.5f) {
                        DamageSystems.executeDamage(ref, s, new Damage(new Damage.EnvironmentSource("hs_tren_tronco"), DamageCause.ENVIRONMENT, dano));
                    }
                    empujar(ref, s, new Vector3d(dir * 7, 4.5, 0));
                } catch (Throwable sinGolpe) {
                    Entidades.aviso1("tronco-golpe", "Sin golpe de tronco: " + sinGolpe);
                }
            });
            try {
                CameraEffect cam = CameraEffect.getAssetMap().getAsset("Impact_Strong");
                if (cam != null) {
                    pr.getPacketHandler().writeNoCache(cam.createCameraShakePacket());
                }
            } catch (Throwable sinTemblor) {
                Entidades.aviso1("temblor", "Sin temblor de camara: " + sinTemblor);
            }
            Efectos.fx(j.mundo, "Block_Break_Wood", golpe, 2f);
            sonido3d("SFX_Gobliterator_Club_Slam_Impact", golpe, st, 1.1f, 1f);
            Juego.titulo(pr, T.r("hstren.troncos.golpe"), T.r("hstren.troncos.golpe.sub"), false);
        }
    }

    private void ponerMarcas(Vector3d p, Store<EntityStore> st) {
        for (Object[] a : marcasNuevas) {
            Cuerpo dueno = (Cuerpo) a[0];
            double mz = (Double) a[1];
            int n = (Integer) a[2];
            if (dueno.fin || !cuerpos.contains(dueno) || cuerpos.size() >= MAX_CUERPOS) {
                continue;
            }
            double my = n < 0 ? 0.01 : 0.03, dy = Vagones.dy(j.tren, Diseno.PIVOTE_X + dueno.carril);
            Vector3d q = new Vector3d(p.x + dueno.carril, p.y + dy + my, p.z + mz);
            float yaw = dueno.suelta.z > 0 ? 0f : (float) Math.PI;
            Entidades.Ent e = Entidades.crear(st, Entidades.modelo(n < 0 ? "HS_Tren_Util_Aviso" : "HS_Tren_Util_Flecha", 1f), q, yaw, 1f, false, null);
            if (e == null) {
                continue;
            }
            Cuerpo m = new Cuerpo();
            m.ent = e;
            m.ref = e.ref;
            m.pos.set(q);
            m.duenyo = dueno;
            m.mz = mz;
            m.my = my;
            m.gancho = false;
            m.vida = dueno.cruce + 2;
            cuerpos.add(m);
            if (n < 0) {
                sonido3d("SFX_Gobliterator_Saw_Charge_Pre", q, st, 1f, 1f);
            } else {
                sonido3d("HS_Tren_SFX_Hierro", q, st, 0.4f + 0.12f * n, 0.8f + 0.05f * n);
            }
        }
        marcasNuevas.clear();
    }

    private void darBotin(Vector3d p, Store<EntityStore> st, int n) {
        for (PlayerRef pr : j.mundo.getPlayerRefs()) {
            Vector3d q = sitio(pr, st);
            if (q == null || !j.tren.encima(p, q)) {
                continue;
            }
            CombinedItemContainer inv = InventoryComponent.getCombined(st, pr.getReference(), InventoryComponent.HOTBAR_FIRST);
            for (int i = 0; inv != null && i < n; i++) {
                Tramos.Botin b = Tramos.TRAMOS[Math.min(j.tramo, Tramos.TRAMOS.length - 1)].tirar();
                inv.addItemStack(new ItemStack(b.item(), r().nextInt(b.min(), b.max() + 1) + 1));
            }
        }
    }

    private Object[] pendiente(String prefiere) {
        Partida pa = Partida.P;
        if (pa.ultimo() && Aros.encargoNave()) {
            return null;
        }
        Map<String, Integer> llevan;
        try {
            llevan = j.llevanEncargo();
        } catch (Throwable sinInventario) {
            llevan = Map.of();
        }
        List<Object[]> l = new ArrayList<>();
        for (Tramos.Pedido ped : pa.encargo()) {
            String id = ped.item();
            if (id.startsWith("Tool_") || id.startsWith("Weapon_") || id.startsWith("Armor_")) {
                continue;
            }
            int f = ped.cantidad() - pa.entregado.getOrDefault(id, 0) - (llevan == null ? 0 : llevan.getOrDefault(id, 0));
            if (f > 0) {
                if (id.equals(prefiere)) {
                    return new Object[]{id, f};
                }
                l.add(new Object[]{id, f});
            }
        }
        return l.isEmpty() ? null : l.get(r().nextInt(l.size()));
    }

    String[] darEncargo(Vector3d p, Store<EntityStore> st, int n) {
        Object[] pend = pendiente(null);
        String item;
        int cant;
        if (pend != null) {
            item = (String) pend[0];
            cant = Math.max(1, Math.min(n, (Integer) pend[1]));
        } else {
            Tramos.Botin b = Tramos.TRAMOS[Math.min(j.tramo, Tramos.TRAMOS.length - 1)].tirar();
            item = b.item();
            cant = b.max() + 1;
        }
        for (PlayerRef pr : j.mundo.getPlayerRefs()) {
            Vector3d q = sitio(pr, st);
            if (q == null || !j.tren.encima(p, q)) {
                continue;
            }
            com.hubsocial.tren.gancho.GanchoDisparo.dar(j.mundo, st, pr.getUuid(), item, cant);
        }
        return new String[]{Tramos.item(item), String.valueOf(cant)};
    }

    void frenar() {
        if (frenazoCool > 0) {
            return;
        }
        frenazoCool = 0.8;
        frenazo = FRENAZO_S;
        j.tren.velocidad *= 0.8;
        Efectos.sonido(j.tren, j.mundo, Efectos.FRENO);
    }

    private void ultimoSalto(double cuando) {
        if (!aviso && t >= cuando) {
            aviso = true;
            Vector3d up = j.ultimaPos;
            int xi = up == null ? 0 : (int) Math.floor(up.x);
            if (up != null && (Tramos.tunelDe(xi) >= 0 || Via.enEstacion(xi) || Tramos.enEspacio(up.x))) {
                return;
            }
            j.titularTodosPeq(T.r("hstren.momento.saltoFinal"), "");
            Efectos.silbato(j.tren, j.mundo);
            j.tren.salto.pedir(ALTO + 1, 8);
        }
    }

    private Vector3d alud(Vector3d p, Fases.Fase f, double v, double suelo) {
        return new Vector3d(p.x + r().nextDouble(f.x0, f.x1 + 10) + v, suelo + r().nextDouble(8, 13), p.z + r().nextDouble(22, 30));
    }

    private void derrumbe(Vector3d p, double v, float dt, int hondo, String polvo, Store<EntityStore> st) {
        derrumbe(p.x + Fases.actual().x0 - VAGON, 9 + 8 * Math.cos(t * 0.9), p, v, dt, hondo, polvo, st);
    }

    void derrumbeSalida(Vector3d p, double v, float dt, double x0, double x1, Store<EntityStore> st) {
        double cola = p.x + Fases.actual().x0 - 2;
        if (Double.isNaN(frenteDerrumbe) && cola > x0) {
            frenteDerrumbe = x0;
        }
        if (!Double.isNaN(frenteDerrumbe) && frenteDerrumbe < x1) {
            derrumbe(cola, 4 + 3 * Math.cos(p.x * 0.09), p, v, dt, 16, "Block_Break_Stone", st);
        }
    }

    private void derrumbe(double cola, double detras, Vector3d p, double v, float dt, int hondo, String polvo, Store<EntityStore> st) {
        if (Double.isNaN(frenteDerrumbe)) {
            frenteDerrumbe = cola - 22;
        }
        retraso = detras;
        double hasta = Math.min(cola - 1, Math.max(frenteDerrumbe, Math.min(frenteDerrumbe + (v + 5) * dt, cola - retraso)));
        for (int x = (int) Math.floor(frenteDerrumbe) + 1; x <= (int) Math.floor(hasta); x++) {
            if (Tramos.tunelDe(x) >= 0 || Via.enEstacion(x)) {
                continue;
            }
            derrumbados++;
            for (int[] b : j.via.hundir(x, hondo)) {
                BlockType bt = BlockType.getAssetMap().getAsset(b[3]);
                Cuerpo c = bt == null || cuerpos.size() >= MAX_CUERPOS - 8 ? null
                        : bloque(bt.getId(), 1f, new Vector3d(b[0] + 0.5, b[1] + 0.2, b[2] + 0.5), st);
                if (c != null) {
                    c.vel.set(r().nextDouble(-1, 2), r().nextDouble(1, 5), r().nextDouble(-2, 2));
                    c.vGiro = r().nextDouble(-6, 6);
                    c.vida = 3;
                }
            }
            Efectos.fx(j.mundo, polvo, new Vector3d(x + 0.5, j.tren.baseY - 4, p.z + r().nextDouble(-4, 4)), 2.5f);
            if (x % 4 == 0) {
                Efectos.fx(j.mundo, Efectos.P_POLVAREDA, new Vector3d(x, j.tren.baseY - 4, p.z), 1.4f);
            }
            if (x % 9 == 0) {
                sonido3d(S + "Derrumbe_Trozo", new Vector3d(x, j.tren.baseY - 4, p.z), st, 1f, 0.9f + r().nextFloat() * 0.2f);
            }
        }
        frenteDerrumbe = hasta;
        if (activo == Tipo.CANON && (grieta -= dt) <= 0) {
            grieta = 0.12;
            double gx = hasta + 1 + r().nextDouble(5);
            if (gx < cola && Tramos.tunelDe((int) gx) < 0) {
                Vector3d g = new Vector3d(gx, j.tren.baseY - 3, p.z + r().nextDouble(-4, 4));
                Efectos.fx(j.mundo, "Block_Break_Stone", g, 1.1f);
                Efectos.fx(j.mundo, Efectos.P_POLVAREDA, g, 0.7f);
            }
        }
    }

    private void perseguidora(Vector3d p, Fases.Fase f, Store<EntityStore> st, float esc) {
        Cuerpo c = roca(esc, new Vector3d(p.x + f.x0 - 34, p.y + 4, p.z), st);
        if (c != null) {
            c.orbY = -1;
            c.gancho = false;
            c.vida = 30;
            c.rebote = 0.2;
        }
    }

    private void bomba(Vector3d p, Fases.Fase f, double v, Store<EntityStore> st) {
        ThreadLocalRandom r = r();
        double dura = 2.6, dx = r.nextDouble(f.x0 + 1, f.x1), dz = r.nextDouble(-3, 3), g = 10;
        Vector3d de = new Vector3d(p.x + dx + r.nextDouble(-14, 14) + v, p.y + 20, p.z + (r.nextBoolean() ? 26 : -26));
        Cuerpo c = bloque("Rock_Volcanic", 1.7f, de, st);
        if (c == null) {
            return;
        }
        c.g = g;
        c.bomba = true;
        c.vida = 8;
        c.vGiro = 8;
        c.vel.set((p.x + dx + v * dura - de.x) / dura, (p.y + 0.8 - de.y) / dura + g * dura / 2, (p.z + dz - de.z) / dura);
        dianas.add(new double[]{dx, dz, dura});
    }

    private void geiser(Vector3d q, Store<EntityStore> st, boolean caja) {
        for (int i = 0; i < 5; i++) {
            Efectos.fx(j.mundo, i % 2 == 0 ? "Dungeon_Goblin_Water_Spout_Splash" : "Water_Splash", new Vector3d(q).add(0, i * 1.5, 0), 2f);
        }
        if (caja) {
            Cuerpo c = bloque(r().nextBoolean() ? "Furniture_Village_Crate" : "Wood_Palm_Trunk", 1.4f, new Vector3d(q).add(0, 1, 0), st);
            if (c != null) {
                double zRef = j.ultimaPos != null ? j.ultimaPos.z : q.z;
                c.vel.set(j.tren.velocidad + r().nextDouble(-1, 1), r().nextDouble(13, 17), (zRef - q.z) * 0.12);
                c.vGiro = 5;
                c.vida = 5;
                c.g = 12;
            }
        }
    }

    private void estallido(Vector3d q, Store<EntityStore> st) {
        Efectos.fx(j.mundo, "Explosion_Big", q, 1.5f);
        Efectos.fx(j.mundo, "Explosion_Medium", new Vector3d(q).add(4, 0, 4), 2f);
        Efectos.fx(j.mundo, "Explosion_Medium", new Vector3d(q).add(-4, 0, -4), 2f);
        sonido3d(S + "Estallido", q, st);
    }

    private static void sonido3d(String id, Vector3d q, Store<EntityStore> st) {
        try {
            int i = com.hypixel.hytale.server.core.asset.type.soundevent.config.SoundEvent.getAssetMap().getIndex(id);
            if (i >= 0) {
                com.hypixel.hytale.server.core.universe.world.SoundUtil.playSoundEvent3d(i,
                        com.hypixel.hytale.protocol.SoundCategory.SFX, q, st);
            }
        } catch (Throwable sinSonido) {
            Entidades.aviso1("sonido3d-" + id, "Sonido " + id + ": " + sinSonido);
        }
    }

    private static void sonido3d(String id, Vector3d q, Store<EntityStore> st, float vol, float tono) {
        try {
            int i = com.hypixel.hytale.server.core.asset.type.soundevent.config.SoundEvent.getAssetMap().getIndex(id);
            if (i >= 0) {
                com.hypixel.hytale.server.core.universe.world.SoundUtil.playSoundEvent3d(i,
                        com.hypixel.hytale.protocol.SoundCategory.SFX, q.x, q.y, q.z, vol, tono, st);
            }
        } catch (Throwable sinSonido) {
            Entidades.aviso1("sonido3d-" + id, "Sonido " + id + ": " + sinSonido);
        }
    }

    private void impacto(Cuerpo c, Store<EntityStore> st, double fuerza) {
        if (sonCool > 0 || fuerza < 4) {
            return;
        }
        sonCool = 0.11;
        String cual = c.tipo.startsWith("Wood") || c.tipo.startsWith("Furniture") ? "Tronco" : c.tipo.contains("Ice") ? "Hielo" : "Roca";
        float pesado = (float) Math.max(0.6, Math.min(1.3, 1.25 - c.radio * 0.3));
        sonido3d(S + cual, c.pos, st, (float) Math.min(1, 0.4 + fuerza / 24), pesado * (0.9f + r().nextFloat() * 0.25f));
    }

    private void kickGiro(Cuerpo c, double rel) {
        c.vGiro = Math.max(-16, Math.min(16, c.vGiro * 0.6 + Math.signum(rel) * Math.min(10, Math.abs(rel) / Math.max(0.5, c.radio) * 0.5)));
    }

    private Cuerpo roca(float esc, Vector3d q, Store<EntityStore> st) {
        if (cuerpos.size() >= MAX_CUERPOS) {
            return null;
        }
        Entidades.Ent e = Entidades.crear(st, Entidades.modelo(activo == Tipo.CENIZA || activo == Tipo.VOLCAN ? "HS_Tren_Util_Roca_Negra" : "HS_Tren_Util_Roca", 1f), q, 0f, esc, false, null);
        if (e == null) {
            return null;
        }
        Cuerpo c = new Cuerpo();
        c.ent = e;
        c.ref = e.ref;
        c.pos.set(q);
        c.tipo = "Rock";
        c.radio = 0.67 * esc;
        c.vida = 8;
        cuerpos.add(c);
        return c;
    }

    private Cuerpo bloque(String tipo, float esc, Vector3d base, Store<EntityStore> st) {
        Vector3d q = new Vector3d(base).add(0, 0.5 * esc, 0);
        if (cuerpos.size() >= MAX_CUERPOS || BlockType.getAssetMap().getAsset(tipo) == null) {
            return null;
        }
        try {
            Holder<EntityStore> h = EntityStore.REGISTRY.newHolder();
            BlockEntity be = new BlockEntity(tipo);
            h.addComponent(TransformComponent.getComponentType(), new TransformComponent(new Vector3d(q), new Rotation3f(0f, 0f, 0f)));
            h.addComponent(NetworkId.getComponentType(), new NetworkId(st.getExternalData().takeNextNetworkId()));
            h.addComponent(UUIDComponent.getComponentType(), UUIDComponent.randomUUID());
            h.addComponent(BlockEntity.getComponentType(), be);
            h.addComponent(EntityScaleComponent.getComponentType(), new EntityScaleComponent(esc));
            h.ensureComponent(Intangible.getComponentType());
            h.ensureComponent(EntityStore.REGISTRY.getNonSerializedComponentType());
            Ref<EntityStore> ref = st.addEntity(h, AddReason.SPAWN);
            if (ref == null || !ref.isValid()) {
                return null;
            }
            Cuerpo c = new Cuerpo();
            c.ref = ref;
            c.pos.set(q);
            c.tipo = tipo;
            c.radio = 0.5 * esc;
            c.vida = 8;
            cuerpos.add(c);
            return c;
        } catch (Throwable fallo) {
            Entidades.aviso1("cuerpo-" + tipo, "No se pudo soltar un bloque " + tipo + ": " + fallo);
            return null;
        }
    }

    private static void quitar(Cuerpo c) {
        if (c.ent != null) {
            Entidades.quitar(c.ent);
        } else if (c.ref != null && c.ref.isValid()) {
            Store<EntityStore> s = c.ref.getStore();
            if (!s.isProcessing()) {
                s.removeEntity(c.ref, RemoveReason.REMOVE);
            } else {
                Ref<EntityStore> ref = c.ref;
                World w = s.getExternalData().getWorld();
                if (w != null) {
                    w.execute(() -> {
                        if (ref.isValid() && !ref.getStore().isProcessing()) {
                            ref.getStore().removeEntity(ref, RemoveReason.REMOVE);
                        }
                    });
                }
            }
        }
    }

    private void soltar(Cuerpo c) {
        double w = 5;
        c.vel.set(-Math.sin(c.orbA) * c.orbR * w * 0.5 + j.tren.velocidad, 5, Math.cos(c.orbA) * c.orbR * w * 0.5);
        c.orbR = 0;
        c.vida = 5;
    }

    private final Vector3d rotoPos = new Vector3d();
    private final List<Object[]> astillas = new ArrayList<>();

    private void mover(Vector3d p, double dt, Store<EntityStore> st) {
        Fases.Fase f = Fases.actual();
        double v = j.tren.velocidad;
        sonCool -= dt;
        temCool -= dt;
        rotoAhora = 0;
        astillas.clear();
        for (Iterator<Cuerpo> it = cuerpos.iterator(); it.hasNext(); ) {
            Cuerpo c = it.next();
            c.vida -= dt;
            if (c.vida <= 0 || c.ref == null || !c.ref.isValid() || c.pos.y < j.tren.baseY - 40) {
                it.remove();
                c.fin = true;
                if (c.rueda && c.llego && c.ref != null && c.ref.isValid()) {
                    Efectos.fx(j.mundo, "Block_Break_Wood", c.pos, 1.8f);
                }
                quitar(c);
                continue;
            }
            if (c.duenyo != null) {
                Cuerpo d = c.duenyo;
                if (d.fin || d.ref == null || !d.ref.isValid() || (d.llego && Double.isNaN(d.carril))) {
                    it.remove();
                    quitar(c);
                    continue;
                }
                c.pos.set(Vagones.enTren(j.tren, p, d.carril, c.my, c.mz));
                TransformComponent tm = st.getComponent(c.ref, TransformComponent.getComponentType());
                if (tm != null) {
                    tm.setPosition(new Vector3d(c.pos));
                }
                continue;
            }
            if (!Double.isNaN(c.carril)) {
                troncoCarril(c, p, dt, st);
                continue;
            }
            boolean persigue = c.orbY < 0;
            if (c.espera > 0) {
                c.espera -= dt;
                c.giro = Math.sin(c.vida * 22) * Math.min(0.25, 0.06 / Math.max(0.2, c.espera));
                if (c.espera <= 0) {
                    c.vel.set(c.suelta);
                    c.vGiro = -Math.signum(c.suelta.z) * 6;
                    Efectos.fx(j.mundo, "Block_Break_Wood", c.pos, 1.8f);
                    Efectos.fx(j.mundo, Efectos.P_POLVAREDA, new Vector3d(c.pos).add(0, -c.radio, 0), 1.1f);
                    if (sonCool <= 0) {
                        sonCool = 0.11;
                        sonido3d(S + "Tronco_Rueda", c.pos, st, 0.9f, 0.9f + r().nextFloat() * 0.2f);
                    }
                }
                TransformComponent tc = st.getComponent(c.ref, TransformComponent.getComponentType());
                if (tc != null) {
                    tc.setPosition(asiento(c));
                    tc.setRotation(new Rotation3f((float) c.giro, (float) c.yaw, (float) c.roll));
                }
                continue;
            }
            if (c.orbR > 0) {
                c.orbA += dt * 5;
                c.pos.set(tornado.x + Math.cos(c.orbA) * c.orbR, tornado.y + c.orbY + Math.sin(c.orbA * 0.7) * 0.6, tornado.z + Math.sin(c.orbA) * c.orbR);
            } else if (c.quieto) {
                if (c.pos.x - c.radio < p.x + f.x1 + 1 && p.y - 3 < c.pos.y + c.radio * 2) {
                    c.quieto = false;
                    choques++;
                    ThreadLocalRandom r = r();
                    c.vel.set(v + r.nextDouble(6, 14), r.nextDouble(6, 13), (c.pos.z - p.z) * 1.4 + r.nextDouble(-5, 5));
                    c.vGiro = (r.nextBoolean() ? 1 : -1) * Math.min(16, 5 + Math.hypot(c.vel.x - v, c.vel.z) * 0.45);
                    c.vida = 5;
                    boolean hielo = c.tipo.contains("Ice");
                    Efectos.fx(j.mundo, hielo ? "Block_Break_Ice" : "Block_Break_Wood", c.pos, 2f);
                    Efectos.fx(j.mundo, Efectos.P_POLVAREDA, c.pos, 1.1f);
                    impacto(c, st, 12);
                    rotoAhora += c.radio;
                    rotoPos.set(c.pos);
                    for (int a = 0; a < 2; a++) {
                        astillas.add(new Object[]{c.tipo, new Vector3d(c.pos), new Vector3d(c.vel).mul(0.55)
                                .add(r.nextDouble(-4, 4), r.nextDouble(1, 5), r.nextDouble(-4, 4))});
                    }
                }
            } else {
                if (persigue) {
                    double meta = p.x + f.x0 - VAGON - (activo == null ? 40 : 5 + 6 * Math.abs(Math.sin(t * 0.7)));
                    c.vel.x += (Math.max(-6, Math.min(8, (meta - c.pos.x) * 0.9)) + v - c.vel.x) * Math.min(1, dt * 3);
                    c.vel.z += (p.z - c.pos.z) * dt;
                    c.vGiro = c.vel.x / Math.max(0.5, c.radio);
                }
                int n = Math.max(1, (int) Math.ceil(dt / 0.034));
                double h = dt / n;
                boolean estalla = false;
                for (int s = 0; s < n && !estalla; s++) {
                    c.vel.y -= c.g * h;
                    c.pos.x += c.vel.x * h;
                    c.pos.y += c.vel.y * h;
                    c.pos.z += c.vel.z * h;
                    if (s == 0 && c.bomba && cuenta >= 0 && r().nextInt(2) == 0) {
                        Efectos.fx(j.mundo, "Explosion_Small", c.pos, 0.5f);
                    }
                    c.suelo = false;
                    estalla = choca(c, p, f, st);
                }
                if (estalla) {
                    it.remove();
                    quitar(c);
                    continue;
                }
                if (c.rueda && c.suelo) {
                    c.vGiro += (c.vel.z / Math.max(0.5, c.radio) - c.vGiro) * Math.min(1, dt * 8);
                }
                if (c.suelo && !persigue && c.radio > 0.7 && (c.polvo -= dt) <= 0 && Math.hypot(c.vel.x, c.vel.z) > 5
                        && (activo == Tipo.PRADERA || activo == Tipo.BOSQUE || activo == Tipo.TUNDRA)) {
                    c.polvo = 0.22;
                    Efectos.fx(j.mundo, Efectos.P_POLVAREDA, new Vector3d(c.pos.x, c.pos.y - c.radio, c.pos.z), (float) Math.min(1, c.radio * 0.6));
                }
            }
            c.giro = Math.IEEEremainder(c.giro + c.vGiro * dt, Math.PI * 2);
            TransformComponent tc = st.getComponent(c.ref, TransformComponent.getComponentType());
            if (tc != null) {
                tc.setPosition(asiento(c));
                double yaw = Math.hypot(c.vel.x, c.vel.z) > 1 && c.ent != null && !c.rueda ? Math.atan2(c.vel.x, c.vel.z) : c.yaw;
                tc.setRotation(new Rotation3f((float) c.giro, (float) yaw, (float) c.roll));
            }
        }
        ponerMarcas(p, st);
        for (Object[] a : astillas) {
            if (cuerpos.size() >= MAX_CUERPOS - 8) {
                break;
            }
            Vector3d q = (Vector3d) a[1], w = (Vector3d) a[2];
            Cuerpo s = bloque((String) a[0], 0.4f, new Vector3d(q).add(0, -0.2, 0), st);
            if (s != null) {
                s.vel.set(w);
                s.vGiro = (r().nextBoolean() ? 1 : -1) * r().nextDouble(8, 18);
                s.vida = 1.6 + r().nextDouble(0.8);
                s.rebote = 0.45;
                s.gancho = false;
            }
        }
        astillas.clear();
        if (rotoAhora > 0 && temCool <= 0) {
            temCool = 0.4;
            if (rotoAhora >= 8) {
                temblor("Impact_Strong", st);
                Efectos.fx(j.mundo, "Explosion_Small", rotoPos, 2f);
                sonido3d(S + "Derrumbe_Trozo", rotoPos, st, 1f, 0.85f);
            } else {
                temblor(rotoAhora >= 2.5 ? "Impact" : "Impact_Light", st);
            }
        }
    }

    private boolean choca(Cuerpo c, Vector3d p, Fases.Fase f, Store<EntityStore> st) {
        double abajo = c.pos.y - c.radio, rx = c.pos.x - p.x, rz = c.pos.z - p.z;
        double v = j.tren.velocidad, hx = 4.5 + c.radio;
        if (rx > f.x0 - c.radio && rx < f.x1 + 1 + c.radio && Math.abs(rz) < hx && abajo < p.y + 0.6 && c.pos.y + c.radio > p.y - 3) {
            if (c.bomba) {
                reventar(c, p, st, true);
                return true;
            }
            double penArriba = p.y + 0.6 - abajo, penLado = hx - Math.abs(rz), penFrente = f.x1 + 1 + c.radio - rx, penAtras = rx - (f.x0 - c.radio);
            double min = Math.min(penLado, Math.min(penFrente, penAtras));
            if (c.vel.y < 0 && penArriba < 2.2 && penArriba <= min + 0.6) {
                double entra = -c.vel.y;
                c.pos.y += penArriba;
                c.vel.y = Math.max(3.5, entra * 0.5);
                kickGiro(c, c.vel.x - v + (c.vel.z == 0 ? 1 : c.vel.z) * 0.5);
                c.vel.x += (v - c.vel.x) * 0.35;
                golpeo(c, st, entra);
            } else if (penLado <= penFrente && penLado <= penAtras) {
                double lado = rz == 0 ? (r().nextBoolean() ? 1 : -1) : Math.signum(rz);
                c.pos.z += lado * penLado;
                if (c.vel.z * lado < 0) {
                    double entra = -c.vel.z * lado;
                    c.vel.z = -c.vel.z * 0.45;
                    c.vel.y = Math.max(c.vel.y, 4 + Math.min(5, entra * 0.25));
                    c.vel.x += (v * 0.8 - c.vel.x) * 0.3;
                    kickGiro(c, lado * entra);
                    golpeo(c, st, entra);
                }
            } else if (penFrente <= penAtras) {
                c.pos.x += penFrente;
                if (c.vel.x < v * 1.15 + 2) {
                    double entra = v * 1.15 + 2 - c.vel.x;
                    c.vel.x = v * 1.15 + 2;
                    c.vel.y = Math.max(c.vel.y, 4 + Math.min(5, entra * 0.2));
                    kickGiro(c, (c.pos.z - p.z == 0 ? 1 : c.pos.z - p.z) * entra);
                    golpeo(c, st, entra);
                }
            } else {
                c.pos.x -= penAtras;
                if (c.vel.x > v * 0.6) {
                    double entra = c.vel.x - v * 0.6;
                    c.vel.x = v * 0.6;
                    golpeo(c, st, entra);
                }
            }
        }
        int bx = (int) Math.floor(c.pos.x), by = (int) Math.floor(abajo), bz = (int) Math.floor(c.pos.z);
        if (c.vel.y < 0 && solido(bx, by, bz)) {
            if (c.bomba) {
                reventar(c, p, st, false);
                return true;
            }
            int arriba = by + 1;
            for (int i = 0; i < 3 && solido(bx, arriba, bz); i++) {
                arriba++;
            }
            c.pos.y += arriba - abajo;
            double entra = -c.vel.y;
            c.suelo = true;
            if (entra > 6) {
                Efectos.fx(j.mundo, "Block_Land_Hard_Stone", new Vector3d(c.pos.x, arriba, c.pos.z), (float) Math.max(1, c.radio * 1.5));
                impacto(c, st, entra);
                if (c.radio > 0.9 && entra > 12 && temCool <= 0) {
                    temCool = 0.4;
                    temblor("Impact_Light", st);
                }
            }
            double e = c.rebote * (1 - Math.min(0.5, entra / 40));
            c.vel.y = entra > 2 ? entra * e : 0;
            if (c.orbY >= 0) {
                double roce = entra > 2 ? 0.93 : 0.985;
                c.vel.x *= roce;
                c.vel.z *= Math.min(0.995, roce + 0.015);
                double marcha = Math.hypot(c.vel.x, c.vel.z) / Math.max(0.5, c.radio);
                c.vGiro = entra > 2 ? c.vGiro * 0.7 + Math.signum(c.vGiro == 0 ? c.vel.x : c.vGiro) * Math.min(6, marcha * 0.3 * (1 - e)) : c.vGiro * 0.97;
            }
        }
        return false;
    }

    private void golpeo(Cuerpo c, Store<EntityStore> st, double fuerza) {
        choques++;
        if (c.oleada > 0 && !c.llego) {
            c.llego = true;
            c.gancho = false;
            c.vida = Math.min(c.vida, 3);
            olLlega[Math.min(c.oleada, olLlega.length - 1)]++;
            troncosLlegan++;
            Efectos.fx(j.mundo, "Block_Break_Wood", c.pos, 2.2f);
            Efectos.fx(j.mundo, Efectos.P_POLVAREDA, c.pos, 1.2f);
            if (temCool <= 0) {
                temCool = 0.3;
                temblor("Impact", st);
            }
            boolean aviso1 = frenazoCool <= 0;
            racha = 0;
            frenar();
            if (aviso1) {
                j.titularTodosPeq(T.r("hstren.troncos.golpe"), T.r("hstren.troncos.golpe.sub"));
            }
        }
        if (fuerza < 2.5) {
            return;
        }
        Efectos.fx(j.mundo, "Block_Land_Hard_Stone", c.pos, (float) Math.min(2.2, 1 + fuerza * 0.08));
        impacto(c, st, fuerza);
        if (c.radio > 0.8 && fuerza > 6 && temCool <= 0) {
            temCool = 0.4;
            temblor("Impact_Light", st);
        }
    }

    private boolean solido(int x, int y, int z) {
        int id = Bloques.get(j.mundo, x, y, z);
        BlockType bt = id <= 0 ? null : BlockType.getAssetMap().getAsset(id);
        return bt != null && bt.getMaterial() == BlockMaterial.Solid;
    }

    private void reventar(Cuerpo c, Vector3d p, Store<EntityStore> st, boolean enTren) {
        choques++;
        Efectos.fx(j.mundo, "Explosion_Medium", c.pos, 1.6f);
        sonido3d(S + "Estallido", c.pos, st);
        if (!enTren) {
            return;
        }
        temblor("Impact", st);
        for (PlayerRef pr : j.mundo.getPlayerRefs()) {
            Vector3d q = sitio(pr, st);
            double d = q == null ? 99 : q.distance(c.pos);
            if (d < 3.6) {
                empujar(pr.getReference(), st, new Vector3d(0, 7, q.z > c.pos.z ? 3 : -3));
                DamageSystems.executeDamage(pr.getReference(), st,
                        new Damage(new Damage.EnvironmentSource("hs_tren"), DamageCause.ENVIRONMENT, 8f));
            }
        }
    }

    static Object[] enganchar(World w, Vector3d q, double alcance) {
        Juego j = w == null ? null : Juego.PARTIDAS.get(w);
        if (j == null || j.retirado || j.momentos.cuerpos.isEmpty()) {
            return null;
        }
        Momentos m = j.momentos;
        Cuerpo mejor = null;
        double md = Double.MAX_VALUE;
        for (Cuerpo c : m.cuerpos) {
            double d = c.gancho ? c.pos.distance(q) - c.radio : Double.MAX_VALUE;
            if (d < alcance && d < md) {
                md = d;
                mejor = c;
            }
        }
        if (mejor == null) {
            return null;
        }
        m.cuerpos.remove(mejor);
        mejor.fin = true;
        quitar(mejor);
        m.pescados++;
        Store<EntityStore> st = w.getEntityStore().getStore();
        if (mejor.oleada > 0 && !mejor.llego) {
            int o = Math.min(mejor.oleada, m.olPesca.length - 1);
            m.olPesca[o]++;
            Efectos.fx(w, "Block_Break_Wood", mejor.pos, 1.6f);
            Aros.a2(j, Aros.S_ARO, 1f, (float) Math.min(1.12, 0.92 + m.olPesca[o] * 0.03));
            m.pescadosT++;
            Object[] pend = m.pendiente("Wood_Oak_Trunk");
            String item = pend == null ? "Wood_Oak_Trunk" : (String) pend[0];
            int n = pend == null ? 2 : Math.max(1, Math.min(2, (Integer) pend[1]));
            m.matTroncos += pend == null ? 0 : n;
            j.titularTodosPeq(T.r("hstren.troncos.premio", "n", n, "item", Tramos.item(item)),
                    T.r("hstren.troncos.pescados", "n", m.olPesca[o], "total", m.olTotal[o]));
            return new Object[]{item, n, false};
        }
        if (mejor.bomba) {
            Efectos.fx(w, "Explosion_Medium", mejor.pos, 2f);
            sonido3d(S + "Estallido", mejor.pos, st);
        }
        if (mejor.saco) {
            j.faenas.sacoPescado(mejor.pos);
        }
        if (mejor.regalo) {
            Object[] pend = m.pendiente(null);
            if (pend != null) {
                int n = Math.max(1, Math.min(mejor.saco ? 3 : 2, (Integer) pend[1]));
                m.matSaltos += n;
                j.titularTodosPeq(T.r("hstren.salto.premio", "n", n, "item", Tramos.item((String) pend[0])), "");
                return new Object[]{pend[0], n, false};
            }
        }
        Tramos.Botin b = Tramos.TRAMOS[Math.min(j.tramo, Tramos.TRAMOS.length - 1)].tirar();
        return new Object[]{b.item(), mejor.regalo ? b.max() * 3 : b.max() + (mejor.bomba ? 2 : 1), mejor.bomba};
    }

    static List<Vector3d> aTiro(World w) {
        Juego j = w == null ? null : Juego.PARTIDAS.get(w);
        List<Vector3d> l = new ArrayList<>();
        if (j != null) {
            for (Cuerpo c : j.momentos.cuerpos) {
                if (c.gancho) {
                    l.add(new Vector3d(c.pos));
                }
            }
        }
        return l;
    }
}

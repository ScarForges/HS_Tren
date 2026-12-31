package com.hubsocial.tren.gancho;

import com.hypixel.hytale.component.ArchetypeChunk;
import com.hypixel.hytale.component.CommandBuffer;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.component.query.Query;
import com.hypixel.hytale.component.system.EntityEventSystem;
import com.hypixel.hytale.protocol.AttachedToType;
import com.hypixel.hytale.protocol.CanMoveType;
import com.hypixel.hytale.protocol.ClientCameraView;
import com.hypixel.hytale.protocol.Direction;
import com.hypixel.hytale.protocol.MouseButtonEvent;
import com.hypixel.hytale.protocol.MouseButtonState;
import com.hypixel.hytale.protocol.MouseButtonType;
import com.hypixel.hytale.protocol.MouseInputTargetType;
import com.hypixel.hytale.protocol.Position;
import com.hypixel.hytale.protocol.PositionDistanceOffsetType;
import com.hypixel.hytale.protocol.PositionType;
import com.hypixel.hytale.protocol.RotationType;
import com.hypixel.hytale.protocol.ServerCameraSettings;
import com.hypixel.hytale.protocol.packets.camera.SetServerCamera;
import com.hypixel.hytale.server.core.HytaleServer;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.event.events.ecs.UseBlockEvent;
import com.hypixel.hytale.server.core.event.events.player.PlayerMouseButtonEvent;
import com.hypixel.hytale.server.core.event.events.player.PlayerMouseMotionEvent;
import com.hypixel.hytale.server.core.inventory.InventoryComponent;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.inventory.container.CombinedItemContainer;
import com.hypixel.hytale.server.core.modules.entity.component.HeadRotation;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.chunk.section.BlockSection;
import com.hypixel.hytale.server.core.universe.world.storage.ChunkStore;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import org.joml.Vector2fc;
import org.joml.Vector3d;
import org.joml.Vector3i;

final class Mesa {
    static final String BLOQUE = "HS_Gancho_Mesa";
    static final String MODELO_GANCHO = "HS_Gancho_Pieza_Gancho";

    static final int IDA_MS = 900, VUELTA_MS = 700, PASO_MS = 50;
    static final float LERP = 0.3f;
    static final double ALTURA_CAM = 2.15, FOV = 70.0, ASPECTO = 16.0 / 9.0;
    static final double TABLERO = 0.95, X_GANCHO = -0.2, F_GANCHO = -0.05, X_MATERIAL = 0.75, CENTRO_VISTA = 0.1;
    static final double[] F_MATERIAL = {-0.3, -0.1, 0.1, 0.3};
    static final double X_SIG = 0.6, Y_SIG = 0.12, F_FILA = 0.47, A_FILA = -0.55, PASO_FILA = 0.4, X_ROTULO = -1.15;
    static final int AUTO_ESPERA_MS = 250, AUTO_VUELO_MS = 420, AUTO_ESCALON_MS = 110, ESTELA_MS = 260;
    static final double GIRO_LENTO = 0.5;
    static final double RADIO_COGER = 0.35, RADIO_ENTREGA = 0.6, ALEJARSE = 4.0;
    static final double MOVERSE = 1.0;
    static java.util.function.LongSupplier AHORA = System::currentTimeMillis;
    static final int GRACIA_MS = 1200, SALTO_MS = 1500;
    static final double RETRASO_S = 0.5;
    static final int PASOS_FUERA = 3;
    static final float ESCALA_GANCHO = 0.85f, ESCALA_PIEZA = 0.8f;
    static final String SONIDO_MEJORA = "HS_Tren_SFX_Mejora";
    static final String PARTICULAS_MEJORA = "Upgrade_Celebration";

    enum Fase { IDA, FIJA, VUELTA }

    interface Inventario {
        boolean tiene(List<Mejoras.Material> coste);

        boolean gastar(List<Mejoras.Material> coste);
    }

    static final class Pieza {
        final Mejoras.Material mat;
        final Ref<EntityStore> ref;
        final Vector3d hueco;
        boolean entregada;

        Pieza(Mejoras.Material mat, Ref<EntityStore> ref, Vector3d hueco) {
            this.mat = mat;
            this.ref = ref;
            this.hueco = hueco;
        }
    }

    static final class Arma {
        final String antes, sig, modelo, modeloSig;
        final float escala, escalaSig;
        final short ranura;
        final List<Mejoras.Material> coste = new ArrayList<>();
        final Map<String, Float> escalas = new ConcurrentHashMap<>();

        Arma(Object[] d, short ranura) {
            this.antes = (String) d[0];
            this.sig = (String) d[1];
            String[] items = (String[]) d[2];
            int[] cant = (int[]) d[3];
            String[] mods = (String[]) d[4];
            double[] esc = (double[]) d[5];
            for (int k = 0; k < items.length; k++) {
                if (items[k] == null) {
                    continue;
                }
                String propio = piezaPropia(items[k]);
                String mod = propio != null ? propio : mods[k] != null ? mods[k] : Mejoras.LINGOTE;
                coste.add(new Mejoras.Material(items[k], cant[k], mod));
                escalas.put(items[k], propio != null || mods[k] == null ? ESCALA_PIEZA : (float) esc[k]);
            }
            this.modelo = (String) d[6];
            this.escala = (float) ((Double) d[7]).doubleValue();
            this.modeloSig = (String) d[8];
            this.escalaSig = (float) ((Double) d[9]).doubleValue();
            this.ranura = ranura;
        }

        static String piezaPropia(String item) {
            if ("Ingredient_Stick".equals(item)) {
                return Mejoras.PALO;
            }
            if ("Rubble_Stone".equals(item)) {
                return Mejoras.ROCA;
            }
            return item.startsWith("Ingredient_Bar_") ? Mejoras.LINGOTE : null;
        }
    }

    static final float PITCH_ARMA = (float) (-Math.PI / 2), ROLL_ARMA = (float) (Math.PI / 2);

    static final class Sesion {
        final UUID dueno;
        Arma arma;
        float escGancho = ESCALA_GANCHO, pitchGancho, rollGancho;
        double yawModelo = Double.NaN;
        Ref<EntityStore> sig;
        float escSig = 1f, rollSig;
        double yawSig;
        long autoDesde, estelaUlt;
        int estelaPaso;
        boolean primera = true;
        final PlayerRef pr;
        final Ref<EntityStore> jugador;
        final World mundo;
        final Inventario inv;
        final Vector3i bloque;
        final double yawMesa;
        final Vector3d centro;
        final Vector3d ojos;
        final Vector3d inicio;
        java.util.function.Supplier<Vector3d> seguir;
        Vector3d esquina;
        Vector3d pies;
        java.util.function.Supplier<Ref<EntityStore>> portador;
        boolean fijaEnviada;
        final Map<Ref<EntityStore>, Vector3d> rel = new ConcurrentHashMap<>();
        java.util.function.Supplier<Vector3d> posSimulada;
        double velTren;
        long ultimoArrastre;
        int pasosFuera;
        long abierta = AHORA.getAsLong();
        final double yawJugador, pitchJugador;
        Ref<EntityStore> gancho;
        Ref<EntityStore> rotulo;
        String rotuloTexto;
        boolean ganchoResaltado;
        long rotuloDesde;
        boolean rotuloNuevo;
        long pulsoDesde;
        double pulsoFuerza;
        long ceremoniaDesde;
        double ceremoniaY = Double.NaN;
        final List<Pieza> piezas = new ArrayList<>();
        Pieza cogida;
        Fase fase = Fase.IDA;
        long t0 = AHORA.getAsLong();
        ScheduledFuture<?> reloj;
        int trazas;
        long ultSegTraza = -1;
        boolean completo;
        boolean devuelto;
        long devolviendoHasta;
        java.util.function.Consumer<Vector3d> alDevolver;

        Sesion(UUID dueno, PlayerRef pr, Ref<EntityStore> jugador, World mundo, Inventario inv, Vector3i bloque, double yawMesa,
               Vector3d ojos, double yawJugador, double pitchJugador) {
            this.dueno = dueno;
            this.pr = pr;
            this.jugador = jugador;
            this.mundo = mundo;
            this.inv = inv;
            this.bloque = bloque;
            this.yawMesa = yawMesa;
            Vector3d a = ejeA(yawMesa);
            this.centro = new Vector3d(bloque.x + 0.5, bloque.y + TABLERO, bloque.z + 0.5).sub(a.mul(0.5, new Vector3d()));
            this.ojos = ojos;
            this.inicio = new Vector3d(ojos);
            this.yawJugador = yawJugador;
            this.pitchJugador = pitchJugador;
        }

        Vector3d puntoMesa(double a, double f, double alto) {
            return new Vector3d(centro).add(ejeA(yawMesa).mul(a)).add(ejeF(yawMesa).mul(f)).add(0, alto, 0);
        }

        boolean caldera;

        double alturaCam() {
            return caldera ? Caldera.ALTURA_CAM : ALTURA_CAM;
        }

        double yawCam() {
            return caldera ? yawMesa - Math.PI / 2 : yawMesa;
        }

        double pitchCam() {
            return caldera ? Caldera.PITCH_CAM : -90;
        }

        Vector3d boca() {
            return puntoMesa(0, 0, 0.5 - TABLERO);
        }

        Vector3d camaraFin() {
            if (caldera) {
                double p = Math.toRadians(-Caldera.PITCH_CAM);
                return puntoMesa(-Caldera.ALTO_CAM / Math.tan(p), 0, 0.5 - TABLERO + Caldera.ALTO_CAM);
            }
            return puntoMesa(CENTRO_VISTA, 0, alturaCam());
        }

        Vector3d posGancho() {
            return caldera ? puntoMesa(Caldera.X_BOCA, 0, -0.6) : puntoMesa(X_GANCHO, F_GANCHO, 0.02);
        }

        Vector3d posSig() {
            return puntoMesa(X_SIG, F_GANCHO, Y_SIG);
        }

        Vector3d huecoFila(int i) {
            return puntoMesa(A_FILA + PASO_FILA * i, F_FILA, 0.05);
        }
    }

    static final Map<UUID, Sesion> SESIONES = new ConcurrentHashMap<>();
    static volatile int abiertas, entregadas, subidas;

    private Mesa() {
    }

    static Vector3d ejeA(double yaw) {
        return new Vector3d(Math.cos(yaw), 0, -Math.sin(yaw));
    }

    static Vector3d ejeF(double yaw) {
        return new Vector3d(-Math.sin(yaw), 0, -Math.cos(yaw));
    }

    static double suave(double t) {
        t = Math.max(0, Math.min(1, t));
        return t * t * t * (t * (t * 6 - 15) + 10);
    }

    static double yawCorto(double desde, double hasta, double t) {
        double d = Math.atan2(Math.sin(hasta - desde), Math.cos(hasta - desde));
        return desde + d * t;
    }

    static Vector3d curva(Vector3d ojos, Vector3d fin, double t) {
        Vector3d c1 = new Vector3d(ojos.x, ojos.y + (fin.y - ojos.y) * 0.9, ojos.z);
        double u = 1 - t;
        return new Vector3d(ojos).mul(u * u).add(new Vector3d(c1).mul(2 * u * t)).add(new Vector3d(fin).mul(t * t));
    }

    static Vector3d proyectar(Sesion s, float sx, float sy) {
        double nx = sx, ny = -sy;
        if (Math.abs(sx) > 1.5 || Math.abs(sy) > 1.5) {
            nx = sx / 960.0 - 1.0;
            ny = 1.0 - sy / 540.0;
        }
        double p = Math.toRadians(s.pitchCam()), th = Math.tan(Math.toRadians(FOV) / 2);
        Vector3d fF = ejeF(s.yawCam()), fA = ejeA(s.yawCam());
        Vector3d dir = new Vector3d(fF).mul(Math.cos(p)).add(0, Math.sin(p), 0)
                .add(new Vector3d(fA).mul(nx * th * ASPECTO))
                .add(new Vector3d(fF).mul(-Math.sin(p) * ny * th)).add(0, Math.cos(p) * ny * th, 0);
        Vector3d c = s.camaraFin();
        double y0 = s.centro.y + 0.05;
        double k = (y0 - c.y) / Math.min(dir.y, -0.05);
        return new Vector3d(c).add(dir.mul(k));
    }

    static double yawDeBloque(World w, int x, int y, int z) {
        try {
            ChunkStore cs = w.getChunkStore();
            Ref<ChunkStore> sec = cs.getChunkSectionReferenceAtBlock(x, y, z);
            if (sec == null || !sec.isValid()) {
                return 0;
            }
            BlockSection bs = cs.getStore().getComponent(sec, BlockSection.getComponentType());
            int idx = bs == null ? 0 : bs.getRotationIndex(x, y, z);
            return (((idx % 4) + 4) % 4) * Math.PI / 2;
        } catch (Throwable t) {
            return 0;
        }
    }

    static Vector3i origen(World w, int x, int y, int z) {
        try {
            ChunkStore cs = w.getChunkStore();
            Ref<ChunkStore> sec = cs.getChunkSectionReferenceAtBlock(x, y, z);
            BlockSection bs = sec == null || !sec.isValid() ? null : cs.getStore().getComponent(sec, BlockSection.getComponentType());
            int f = bs == null ? 0 : bs.getFiller(x, y, z);
            if (f != 0) {
                return new Vector3i(x - com.hypixel.hytale.server.core.util.FillerBlockUtil.unpackX(f),
                        y - com.hypixel.hytale.server.core.util.FillerBlockUtil.unpackY(f),
                        z - com.hypixel.hytale.server.core.util.FillerBlockUtil.unpackZ(f));
            }
        } catch (Throwable ignorado) {
        }
        return new Vector3i(x, y, z);
    }

    static SetServerCamera paquete(Vector3d c, double yaw, double pitchGrados) {
        ServerCameraSettings cs = new ServerCameraSettings();
        cs.isFirstPerson = false;
        cs.displayCursor = true;
        cs.displayReticle = false;
        cs.allowPitchControls = false;
        cs.sendMouseMotion = true;
        cs.mouseInputTargetType = MouseInputTargetType.Any;
        cs.hideHeldItem = true;
        cs.attachedToType = AttachedToType.None;
        cs.followAttachedEntity = false;
        cs.eyeOffset = false;
        cs.positionType = PositionType.Custom;
        cs.positionDistanceOffsetType = PositionDistanceOffsetType.None;
        cs.position = new Position(c.x, c.y, c.z);
        cs.rotationType = RotationType.Custom;
        cs.rotation = new Direction((float) yaw, (float) Math.toRadians(pitchGrados), 0f);
        cs.canMoveType = CanMoveType.Always;
        cs.baseFov = (float) FOV;
        cs.positionLerpSpeed = LERP;
        cs.rotationLerpSpeed = LERP;
        return new SetServerCamera(ClientCameraView.Custom, true, cs);
    }

    static SetServerCamera paqueteJugador(Vector3d desplazamiento, double yaw, double pitchGrados) {
        SetServerCamera p = paquete(new Vector3d(), yaw, pitchGrados);
        ServerCameraSettings cs = p.cameraSettings;
        cs.attachedToType = AttachedToType.LocalPlayer;
        cs.followAttachedEntity = true;
        cs.positionType = PositionType.AttachedToPlusOffset;
        cs.position = null;
        cs.positionOffset = new Position(desplazamiento.x, desplazamiento.y, desplazamiento.z);
        return p;
    }

    static Vector3d posJugador(Sesion s, Store<EntityStore> st) {
        if (s.posSimulada != null) {
            Vector3d p = s.posSimulada.get();
            return p == null ? null : new Vector3d(p);
        }
        if (s.jugador == null || !s.jugador.isValid()) {
            return null;
        }
        TransformComponent tc = st.getComponent(s.jugador, TransformComponent.getComponentType());
        return tc == null ? null : new Vector3d(tc.getPosition());
    }

    static SetServerCamera paqueteEntidad(int idRed, Vector3d desplazamiento, double yaw, double pitchGrados) {
        SetServerCamera p = paquete(new Vector3d(), yaw, pitchGrados);
        ServerCameraSettings cs = p.cameraSettings;
        cs.attachedToType = AttachedToType.EntityId;
        cs.attachedToEntityId = idRed;
        cs.followAttachedEntity = false;
        cs.positionType = PositionType.AttachedToPlusOffset;
        cs.position = null;
        cs.positionOffset = new Position(desplazamiento.x, desplazamiento.y, desplazamiento.z);
        cs.positionLerpSpeed = 1f;
        cs.rotationLerpSpeed = 1f;
        return p;
    }

    static Object[] respectoPortador(Sesion s, Store<EntityStore> st, Vector3d c) {
        Ref<EntityStore> r = s.portador == null ? null : s.portador.get();
        if (r == null || !r.isValid()) {
            return null;
        }
        TransformComponent tc = st.getComponent(r, TransformComponent.getComponentType());
        com.hypixel.hytale.server.core.modules.entity.tracker.NetworkId id =
                st.getComponent(r, com.hypixel.hytale.server.core.modules.entity.tracker.NetworkId.getComponentType());
        if (tc == null || id == null) {
            return null;
        }
        return new Object[] {id.getId(), new Vector3d(c).sub(tc.getPosition())};
    }

    static void camara(Sesion s, Store<EntityStore> st, Vector3d c, double yaw, double pitch) {
        Object[] rp = s.seguir != null ? respectoPortador(s, st, c) : null;
        if (rp != null) {
            SetServerCamera p = paqueteEntidad((Integer) rp[0], (Vector3d) rp[1], yaw, pitch);
            if (s.fase != Fase.FIJA) {
                p.cameraSettings.positionLerpSpeed = LERP;
                p.cameraSettings.rotationLerpSpeed = LERP;
            }
            enviar(s, p);
            return;
        }
        if (s.seguir != null && s.pies != null) {
            Vector3d pj = posJugador(s, st);
            if (pj != null) {
                enviar(s, paqueteJugador(new Vector3d(c).sub(s.pies), yaw, pitch));
                return;
            }
        }
        enviar(s, paquete(c, yaw, pitch));
    }

    private static void enviar(Sesion s, SetServerCamera p) {
        if (s.pr == null) {
            return;
        }
        try {
            s.pr.getPacketHandler().writeNoCache(p);
        } catch (Throwable t) {
            Bloques.aviso("[HS_TrenGancho] No se pudo mandar la camara", t);
        }
    }

    static boolean enGracia(Sesion s) {
        return AHORA.getAsLong() - s.abierta < GRACIA_MS;
    }

    static void paso(Sesion s) {
        if (SESIONES.get(s.dueno) != s) {
            return;
        }
        long ms = AHORA.getAsLong() - s.t0;
        Store<EntityStore> st = s.mundo.getEntityStore().getStore();
        arrastrarConTren(s, st);
        if (s.pr != null || s.posSimulada != null) {
            if (s.pr != null && (s.jugador == null || !s.jugador.isValid())) {
                cerrar(s, false, "jugador invalido");
                return;
            }
            Vector3d pj = posJugador(s, st);
            if (pj != null && ms / 1000 != s.ultSegTraza) {
                s.ultSegTraza = ms / 1000;
                trz(s, "abierta fase=" + s.fase + " t=" + ms + "ms", pj);
            }
            if (pj != null && !s.devuelto && s.fase != Fase.VUELTA && AHORA.getAsLong() - s.abierta < SALTO_MS && s.pies != null) {
                Vector3d pp = posPortador(s, st);
                if (pp != null && Math.hypot(pj.x - pp.x, pj.z - pp.z) < 1.5 && Math.hypot(pj.x - s.pies.x, pj.z - s.pies.z) > 1.5) {
                    s.devuelto = true;
                    s.devolviendoHasta = AHORA.getAsLong() + 1500;
                    trz(s, "salto al portador (" + p3(pp) + "): no se cierra, se le devuelve a sus pies " + p3(s.pies), pj);
                    devolver(s, st, s.pies);
                    return;
                }
            }
            boolean llegando = AHORA.getAsLong() < s.devolviendoHasta;
            if (pj != null && s.fase != Fase.VUELTA && !llegando
                    && new Vector3d(pj).add(0, 1.6, 0).distance(s.inicio) > ALEJARSE) {
                cerrar(s, true, String.format(java.util.Locale.ROOT, "alejarse dist=%.2f>%.1f pj=%s",
                        new Vector3d(pj).add(0, 1.6, 0).distance(s.inicio), ALEJARSE, p3(pj)));
                return;
            }
            if (pj != null && s.pies != null && s.fase != Fase.VUELTA && !enGracia(s) && !llegando) {
                double umbral = MOVERSE + s.velTren * RETRASO_S;
                if (Math.hypot(pj.x - s.pies.x, pj.z - s.pies.z) > umbral) {
                    if (++s.pasosFuera >= PASOS_FUERA) {
                        cerrar(s, true, String.format(java.util.Locale.ROOT, "moverse desp=%.2f>umbral %.2f pj=%s",
                                Math.hypot(pj.x - s.pies.x, pj.z - s.pies.z), umbral, p3(pj)));
                        return;
                    }
                } else {
                    s.pasosFuera = 0;
                }
            }
        }
        if (s.fase != Fase.VUELTA) {
            latir(s, st);
        }
        switch (s.fase) {
            case IDA -> {
                double t = suave(ms / (double) IDA_MS);
                camara(s, st, curva(s.ojos, s.camaraFin(), t), yawCorto(s.yawJugador, s.yawCam(), t),
                        s.pitchJugador + (s.pitchCam() - s.pitchJugador) * t);
                if (ms >= IDA_MS) {
                    s.fase = Fase.FIJA;
                }
            }
            case FIJA -> {
                if (s.seguir != null && !s.fijaEnviada) {
                    camara(s, st, s.camaraFin(), s.yawCam(), s.pitchCam());
                    s.fijaEnviada = true;
                }
            }
            case VUELTA -> {
                double t = 1 - suave(ms / (double) VUELTA_MS);
                camara(s, st, curva(s.ojos, s.camaraFin(), t), yawCorto(s.yawJugador, s.yawCam(), t),
                        s.pitchJugador + (s.pitchCam() - s.pitchJugador) * t);
                if (ms >= VUELTA_MS + 100) {
                    trz(s, "vuelta acabada, camara devuelta al jugador; ojos=" + p3(s.ojos), null);
                    enviar(s, new SetServerCamera(ClientCameraView.Custom, false, null));
                    terminar(s);
                }
            }
        }
    }

    static final float ESCALA_ROTULO = 0.4f;
    static final int PULSO_MS = 380;

    static void latir(Sesion s, Store<EntityStore> st) {
        long ahora = AHORA.getAsLong();
        if (s.rotulo != null && s.rotulo.isValid() && s.rotuloDesde > 0) {
            long ms = ahora - s.rotuloDesde;
            Pulido.escala(st, s.rotulo, ESCALA_ROTULO * Pulido.pop(ms, s.rotuloNuevo));
            if (ms > 260) {
                s.rotuloDesde = 0;
            }
        }
        if (s.pulsoDesde > 0 && !s.caldera && s.gancho != null && s.gancho.isValid()) {
            long ms = ahora - s.pulsoDesde;
            double k = Math.min(1.0, ms / (double) PULSO_MS);
            Pulido.escala(st, s.gancho, (float) (s.escGancho * (1 + s.pulsoFuerza * Math.sin(Math.PI * k) * (1 - 0.4 * k))));
            if (ms >= PULSO_MS) {
                s.pulsoDesde = 0;
            }
        }
        ceremonia(s, st, ahora);
        if (!s.caldera) {
            girar(s, st, ahora);
            auto(s, st, ahora);
            estela(s, st, ahora);
        }
    }

    static double giroLento(long ahora) {
        return (ahora % 3_600_000L) / 1000.0 * GIRO_LENTO;
    }

    static void girar(Sesion s, Store<EntityStore> st, long ahora) {
        try {
            if (s.ceremoniaDesde <= 0 && s.gancho != null && s.gancho.isValid()) {
                TransformComponent tc = st.getComponent(s.gancho, TransformComponent.getComponentType());
                double yaw0 = Double.isNaN(s.yawModelo) ? s.yawMesa + Math.PI / 2 : s.yawModelo;
                if (tc != null) {
                    tc.setRotation(new com.hypixel.hytale.math.vector.Rotation3f(s.pitchGancho, (float) (yaw0 + giroLento(ahora)), s.rollGancho));
                }
            }
            if (s.sig != null && s.sig.isValid()) {
                TransformComponent tc = st.getComponent(s.sig, TransformComponent.getComponentType());
                if (tc != null) {
                    tc.setRotation(new com.hypixel.hytale.math.vector.Rotation3f(0f, (float) (s.yawSig - giroLento(ahora) * 1.3), s.rollSig));
                }
                Pulido.escala(st, s.sig, (float) (s.escSig * (s.completo ? 1 + 0.05 * Math.sin(ahora / 160.0) : 0.92)));
            }
        } catch (Throwable ignorado) {
        }
    }

    static void estela(Sesion s, Store<EntityStore> st, long ahora) {
        if (!s.completo || s.sig == null || s.fase != Fase.FIJA || ahora - s.estelaUlt < ESTELA_MS || s.autoDesde > 0) {
            return;
        }
        s.estelaUlt = ahora;
        int k = s.estelaPaso++ % 3;
        double a = X_GANCHO + 0.35 + k * (X_SIG - X_GANCHO - 0.7) / 2.0;
        Pulido.particulas(st, Pulido.FX_CHISPAS, s.puntoMesa(a, F_GANCHO, 0.18));
    }

    static void auto(Sesion s, Store<EntityStore> st, long ahora) {
        if (s.autoDesde <= 0 || ahora < s.autoDesde || s.fase == Fase.VUELTA) {
            return;
        }
        Vector3d g = s.posGancho().add(0, 0.15, 0);
        boolean todas = true;
        for (int i = 0; i < s.piezas.size(); i++) {
            Pieza p = s.piezas.get(i);
            if (p.entregada) {
                continue;
            }
            double k = (ahora - s.autoDesde - AUTO_ESCALON_MS * (double) i) / AUTO_VUELO_MS;
            if (k >= 1) {
                p.entregada = true;
                entregadas++;
                s.rel.remove(p.ref);
                Modelos.quitar(st, p.ref);
                Pulido.particulas(st, Pulido.FX_CHISPAS, g);
                Pulido.sonido2d(s.pr, Pulido.SND_ENTREGA, (float) (0.95 + 0.02 * i));
                s.pulsoDesde = ahora;
                s.pulsoFuerza = 0.12;
                continue;
            }
            todas = false;
            if (k > 0) {
                double e = suave(k);
                colocar(s, st, p.ref, new Vector3d(p.hueco).lerp(g, e).add(0, 0.35 * Math.sin(Math.PI * k), 0));
            }
        }
        if (todas) {
            s.autoDesde = 0;
            subir(s, st);
        }
    }

    static void tocar(Sesion s, Store<EntityStore> st) {
        if (s.caldera || s.fase != Fase.FIJA || s.autoDesde > 0 || s.ceremoniaDesde > 0) {
            return;
        }
        List<Mejoras.Material> coste = costeActual(s);
        if (coste == null) {
            Pulido.sonido2d(s.pr, Pulido.SND_ERROR, 1f);
            return;
        }
        s.completo = s.inv.tiene(coste);
        if (!s.completo) {
            Pulido.sonido2d(s.pr, Pulido.SND_ERROR, 1f);
            for (Pieza p : s.piezas) {
                if (!s.inv.tiene(List.of(p.mat))) {
                    Pulido.tinte(st, p.ref, Pulido.ERROR, true);
                }
            }
            faltan(s, coste);
            return;
        }
        Pulido.sonido2d(s.pr, Pulido.SND_COMPRA, 1f);
        s.autoDesde = AHORA.getAsLong();
    }

    static List<Mejoras.Material> costeActual(Sesion s) {
        if (s.arma != null) {
            return s.arma.sig == null || s.arma.coste.isEmpty() ? null : s.arma.coste;
        }
        Mejoras.Nivel sig = Mejoras.siguiente(s.dueno);
        return sig == null ? null : sig.coste();
    }

    static void faltan(Sesion s, List<Mejoras.Material> coste) {
        if (s.pr == null || coste == null) {
            return;
        }
        Store<EntityStore> st = s.mundo.getEntityStore().getStore();
        List<Taller.Coste> l = new ArrayList<>();
        for (Mejoras.Material m : coste) {
            int t = s.jugador == null || !s.jugador.isValid() ? 0 : MejoraHud.cuenta(st, s.jugador, m.item());
            l.add(new Taller.Coste(m.item(), Pulido.corto(m.item()), t, m.cantidad()));
        }
        String que = s.arma != null ? T.r("server.items." + s.arma.sig + ".name") : T.r("hsgancho.rotulo.mesaGancho");
        decirLista(s.pr, T.r("hsgancho.mesa.teFalta", "que", que), l);
    }

    static void decir(PlayerRef pr, String txt) {
        if (pr != null) {
            pr.sendMessage(T.msg(pr, txt));
        }
    }

    static void decirLista(PlayerRef pr, String cabecera, List<Taller.Coste> coste) {
        if (pr == null) {
            return;
        }
        try {
            String idi = T.idiomaDe(pr);
            Message m = Message.raw(T.resolver(cabecera, idi)).color("#FFD24A");
            for (Taller.Coste c : coste) {
                m = m.insert(Message.raw("  " + T.resolver(c.nombre(), idi) + " " + Math.min(c.tiene(), 999) + "/" + c.pide())
                        .color(c.llega() ? "#5FD36A" : "#FF5A5A"));
            }
            pr.sendMessage(m);
        } catch (Throwable t) {
            Pulido.aviso1("lista-color", "Lista de materiales: " + t);
            decir(pr, cabecera);
        }
    }

    static void ponerSiguiente(Sesion s, Store<EntityStore> st, String modelo, float escala, double yaw, float roll) {
        if (s.sig != null) {
            s.rel.remove(s.sig);
            Modelos.quitar(st, s.sig);
            s.sig = null;
        }
        if (modelo == null || com.hypixel.hytale.server.core.asset.type.model.config.ModelAsset.getAssetMap().getAsset(modelo) == null) {
            return;
        }
        s.escSig = escala;
        s.rollSig = roll;
        s.yawSig = yaw;
        s.sig = Modelos.crear(st, modelo, s.posSig(), 0f, (float) yaw, escala, true);
        Pulido.tinte(st, s.sig, Pulido.HECHO, true);
    }

    static void ponerFila(Sesion s, Store<EntityStore> st, List<Mejoras.Material> coste, java.util.function.Function<Mejoras.Material, Float> esc) {
        int i = 0;
        for (Mejoras.Material m : coste) {
            Vector3d hueco = s.huecoFila(i++);
            Ref<EntityStore> r = Modelos.crear(st, m.modelo(), hueco, 0f, (float) s.yawMesa, esc.apply(m), true);
            if (r != null) {
                Pulido.tinte(st, r, s.inv.tiene(List.of(m)) ? Pulido.HECHO : Pulido.ERROR, true);
                s.piezas.add(new Pieza(m, r, hueco));
            }
        }
        if (s.primera && s.pr != null) {
            if (s.completo) {
                s.autoDesde = AHORA.getAsLong() + IDA_MS + AUTO_ESPERA_MS;
            } else {
                faltan(s, coste);
            }
        }
        s.primera = false;
    }

    static final int CEREMONIA_MS = 1100;
    static volatile int ceremonias;

    private static void ceremonia(Sesion s, Store<EntityStore> st, long ahora) {
        if (s.ceremoniaDesde <= 0 || s.caldera || s.gancho == null || !s.gancho.isValid()) {
            return;
        }
        double k = Math.min(1.0, (ahora - s.ceremoniaDesde) / (double) CEREMONIA_MS);
        double dy = k < 0.25 ? 0.6 * Math.sin(k / 0.25 * Math.PI / 2) : k < 0.75 ? 0.6 + 0.05 * Math.sin((k - 0.25) * 4 * Math.PI)
                : 0.6 * (1 - Math.pow((k - 0.75) / 0.25, 2));
        double giro = 2 * Math.PI * (k < 0.75 ? 1 - Math.pow(1 - k / 0.75, 3) : 1);
        if (k >= 1) {
            dy = 0;
            giro = 0;
        }
        Vector3d rel = s.rel.get(s.gancho);
        if (rel != null) {
            if (Double.isNaN(s.ceremoniaY)) {
                s.ceremoniaY = rel.y;
            }
            rel.y = s.ceremoniaY + dy;
        } else {
            Modelos.mover(st, s.gancho, s.posGancho().add(0, dy, 0));
        }
        try {
            TransformComponent tc = st.getComponent(s.gancho, TransformComponent.getComponentType());
            if (tc != null) {
                double yaw0 = Double.isNaN(s.yawModelo) ? s.yawMesa + Math.PI / 2 : s.yawModelo;
                tc.setRotation(new com.hypixel.hytale.math.vector.Rotation3f(s.pitchGancho, (float) (yaw0 + giro + giroLento(ahora)), s.rollGancho));
            }
        } catch (Throwable ignorado) {
        }
        if (k >= 1) {
            s.ceremoniaDesde = 0;
            s.ceremoniaY = Double.NaN;
            ceremonias++;
            Vector3d g = s.posGancho().add(0, 0.12, 0);
            Pulido.particulas(st, Pulido.FX_CHISPAS, g);
            Pulido.particulas(st, Pulido.FX_ENCAJE, g);
            Pulido.sonido2d(s.pr, Pulido.SND_ENTREGA, 0.8f);
            s.pulsoDesde = ahora;
            s.pulsoFuerza = 0.2;
        }
    }

    static void sonidoMesa(Sesion s, boolean abrir) {
        String id = s.caldera ? (abrir ? Pulido.SND_ABRIR_CALDERA : Pulido.SND_CERRAR_CALDERA)
                : (abrir ? Pulido.SND_ABRIR_GANCHO : Pulido.SND_CERRAR_GANCHO);
        Pulido.sonido2d(s.pr, id, 1f);
    }

    static void arrastrarConTren(Sesion s, Store<EntityStore> st) {
        if (s.seguir == null || s.esquina == null) {
            return;
        }
        Vector3d ahora = s.seguir.get();
        if (ahora == null) {
            return;
        }
        Vector3d d = new Vector3d(ahora).sub(s.esquina);
        long ms = AHORA.getAsLong();
        double dt = s.ultimoArrastre == 0 ? 0 : (ms - s.ultimoArrastre) / 1000.0;
        s.ultimoArrastre = ms;
        if (dt > 0) {
            s.velTren = Math.max(Math.hypot(d.x, d.z) / dt, s.velTren * Math.pow(0.5, dt));
        }
        if (d.lengthSquared() < 1e-8) {
            return;
        }
        s.esquina = ahora;
        s.centro.add(d);
        s.ojos.add(d);
        s.inicio.add(d);
        if (s.pies != null) {
            s.pies.add(d);
        }
        boolean anclado = !s.rel.isEmpty() && posPortador(s, st) != null;
        Vector3d pg = anclado ? null : Modelos.posicion(st, s.gancho);
        if (pg != null) {
            Modelos.mover(st, s.gancho, pg.add(d));
        }
        Vector3d psg = anclado ? null : Modelos.posicion(st, s.sig);
        if (psg != null) {
            Modelos.mover(st, s.sig, psg.add(d));
        }
        for (Pieza p : s.piezas) {
            p.hueco.add(d);
            Vector3d pp = anclado ? null : Modelos.posicion(st, p.ref);
            if (pp != null && !p.entregada) {
                Modelos.mover(st, p.ref, pp.add(d));
            }
        }
    }

    static void devolver(Sesion s, Store<EntityStore> st, Vector3d p) {
        if (s.alDevolver != null) {
            s.alDevolver.accept(new Vector3d(p));
            return;
        }
        if (s.jugador == null || !s.jugador.isValid()) {
            return;
        }
        try {
            TransformComponent tc = st.getComponent(s.jugador, TransformComponent.getComponentType());
            st.putComponent(s.jugador, com.hypixel.hytale.server.core.modules.entity.teleport.Teleport.getComponentType(),
                    com.hypixel.hytale.server.core.modules.entity.teleport.Teleport.createForPlayer(s.mundo, new Vector3d(p),
                            tc != null ? tc.getRotation() : new com.hypixel.hytale.math.vector.Rotation3f(0f, 0f, 0f)));
        } catch (Throwable t) {
            Bloques.aviso("[HS_TrenGancho] No se pudo devolver al jugador", t);
        }
    }

    static Vector3d posPortador(Sesion s, Store<EntityStore> st) {
        Ref<EntityStore> r = s.portador == null ? null : s.portador.get();
        return r == null || !r.isValid() ? null : Modelos.posicion(st, r);
    }

    static void anclar(Sesion s, Store<EntityStore> st) {
        Vector3d pp = posPortador(s, st);
        if (pp == null) {
            return;
        }
        s.rel.clear();
        Vector3d g = Modelos.posicion(st, s.gancho);
        if (g != null) {
            s.rel.put(s.gancho, g.sub(pp));
        }
        Vector3d ro = Modelos.posicion(st, s.rotulo);
        if (ro != null) {
            s.rel.put(s.rotulo, ro.sub(pp));
        }
        Vector3d sg = Modelos.posicion(st, s.sig);
        if (sg != null) {
            s.rel.put(s.sig, sg.sub(pp));
        }
        for (Pieza p : s.piezas) {
            Vector3d q = p.entregada ? null : Modelos.posicion(st, p.ref);
            if (q != null) {
                s.rel.put(p.ref, q.sub(pp));
            }
        }
    }

    static void colocar(Sesion s, Store<EntityStore> st, Ref<EntityStore> r, Vector3d p) {
        Vector3d relG = s.gancho == null ? null : s.rel.get(s.gancho);
        if (r != null && relG != null && s.rel.containsKey(r) && posPortador(s, st) != null) {
            s.rel.put(r, new Vector3d(relG).add(new Vector3d(p).sub(s.posGancho())));
            return;
        }
        Modelos.mover(st, r, p);
        Vector3d pp = posPortador(s, st);
        if (pp != null && r != null && s.rel.containsKey(r)) {
            s.rel.put(r, new Vector3d(p).sub(pp));
        }
    }

    static void seguirPortadores(Store<EntityStore> st) {
        for (Sesion s : SESIONES.values()) {
            if (s.rel.isEmpty() || s.mundo.getEntityStore().getStore() != st) {
                continue;
            }
            Vector3d pp = posPortador(s, st);
            if (pp == null) {
                continue;
            }
            for (Map.Entry<Ref<EntityStore>, Vector3d> e : s.rel.entrySet()) {
                if (e.getKey().isValid()) {
                    Modelos.mover(st, e.getKey(), new Vector3d(pp).add(e.getValue()));
                }
            }
        }
    }

    static Sesion abrir(UUID dueno, PlayerRef pr, Ref<EntityStore> jugador, World w, Inventario inv, Vector3i b) {
        return abrir(dueno, pr, jugador, w, inv, b, null);
    }

    static Sesion abrir(UUID dueno, PlayerRef pr, Ref<EntityStore> jugador, World w, Inventario inv, Vector3i b,
                        java.util.function.Supplier<Vector3d> seguir) {
        return abrir(dueno, pr, jugador, w, inv, b, seguir, false);
    }

    static Sesion abrir(UUID dueno, PlayerRef pr, Ref<EntityStore> jugador, World w, Inventario inv, Vector3i b,
                        java.util.function.Supplier<Vector3d> seguir, boolean caldera) {
        return abrir(dueno, pr, jugador, w, inv, b, seguir, caldera, null);
    }

    static Sesion abrir(UUID dueno, PlayerRef pr, Ref<EntityStore> jugador, World w, Inventario inv, Vector3i b,
                        java.util.function.Supplier<Vector3d> seguir, boolean caldera, Arma arma) {
        Sesion vieja = SESIONES.get(dueno);
        if (vieja != null) {
            if (enGracia(vieja)) {
                trz(vieja, "abrir: F repetida en la gracia, sigue abierta", null);
                return vieja;
            }
            cerrar(vieja, true, "F otra vez con la mesa abierta");
            return null;
        }
        Store<EntityStore> st = w.getEntityStore().getStore();
        Vector3d ojos = new Vector3d(b.x + 0.5, b.y + 1.6, b.z + 2.0);
        double yawJ = 0, pitchJ = 0;
        if (jugador != null && jugador.isValid()) {
            TransformComponent tc = st.getComponent(jugador, TransformComponent.getComponentType());
            HeadRotation hr = st.getComponent(jugador, HeadRotation.getComponentType());
            if (tc != null) {
                ojos = new Vector3d(tc.getPosition()).add(0, 1.6, 0);
                yawJ = tc.getRotation().y;
            }
            if (hr != null) {
                yawJ = hr.getRotation().y;
                pitchJ = Math.toDegrees(hr.getRotation().x);
                if (!(pitchJ >= -90 && pitchJ <= 90)) {
                    pitchJ = 0;
                }
            }
        }
        Sesion s = new Sesion(dueno, pr, jugador, w, inv, b, seguir == null ? yawDeBloque(w, b.x, b.y, b.z)
                : caldera ? 0 : TrenMesa.yawGancho, ojos, yawJ, pitchJ);
        s.caldera = caldera;
        s.arma = caldera ? null : arma;
        if (seguir != null) {
            s.seguir = seguir;
            s.esquina = new Vector3d(b.x, b.y, b.z);
            arrastrarConTren(s, st);
        }
        s.pies = posJugador(s, st);
        SESIONES.put(dueno, s);
        abiertas++;
        if (seguir != null && pr != null) {
            RotulosTren.alSegundo();
        }
        trz(s, "abrir (" + (seguir != null ? "mesa del tren" : "mesa suelta") + ") bloque=" + b, null);
        if (caldera) {
            s.gancho = Modelos.crear(st, Mejoras.PALO, s.posGancho(), 0f, 0f, 0.01f, true);
            Caldera.ponerPalos(s, st);
        } else if (s.arma != null) {
            ponerModeloArma(s, st, s.arma.modelo, s.arma.escala);
            ponerPiezas(s, st);
        } else {
            s.gancho = Modelos.crear(st, Variante.modeloMesa(), s.posGancho(), 0f, (float) (s.yawMesa + Math.PI / 2), ESCALA_GANCHO, true);
            ponerPiezas(s, st);
        }
        if (s.pr != null) {
            try {
                com.hubsocial.tren.Avisos.mostrar(s.pr, null, T.resolver(caldera ? T.r("hsgancho.mesa.caldera") : s.arma != null
                                ? T.r("hsgancho.mesa.armaTitulo", "nombre", T.r("server.items." + s.arma.antes + ".name"))
                                : T.r("hsgancho.rotulo.mesaGancho"), s.pr), T.resolver(T.r("hsgancho.mesa.salir"), s.pr), false);
            } catch (Throwable t) {
                Bloques.aviso("[HS_TrenGancho] Aviso de salida", t);
            }
            sonidoMesa(s, true);
            s.reloj = HytaleServer.get().getTaskScheduler().scheduleAtFixedRate(() -> w.execute(() -> {
                try {
                    paso(s);
                } catch (Throwable t) {
                    Bloques.aviso("[HS_TrenGancho] Fallo en la camara de la mesa", t);
                    terminar(s);
                }
            }), 0, PASO_MS, TimeUnit.MILLISECONDS);
        } else {
            s.fase = Fase.FIJA;
        }
        return s;
    }

    static void ponerPiezas(Sesion s, Store<EntityStore> st) {
        if (s.arma != null) {
            ponerPiezasArma(s, st);
            return;
        }
        Mejoras.Nivel sig = Mejoras.siguiente(s.dueno);
        int n = Mejoras.nivel(s.dueno);
        if (sig == null) {
            rotulo(s, st, T.r("hsgancho.mesa.maximo", "n", n, "max", Mejoras.MAXIMO));
            ponerSiguiente(s, st, null, 1f, 0, 0f);
            anclar(s, st);
            return;
        }
        s.completo = s.inv.tiene(sig.coste());
        rotulo(s, st, textoGancho(s, n, sig));
        trz(s, "piezas: completo=" + s.completo, null);
        ponerSiguiente(s, st, Variante.modeloMesa(), ESCALA_GANCHO * 0.8f, s.yawMesa + Math.PI / 2, 0f);
        ponerFila(s, st, sig.coste(), m -> ESCALA_PIEZA * 0.75f);
        anclar(s, st);
    }

    static Arma armaEnMano(Store<EntityStore> st, Ref<EntityStore> jugador) {
        try {
            InventoryComponent.Hotbar hb = jugador == null || !jugador.isValid() ? null
                    : st.getComponent(jugador, InventoryComponent.Hotbar.getComponentType());
            byte slot = hb == null ? -1 : hb.getActiveSlot();
            ItemStack mano = hb == null || slot < 0 ? null : hb.getInventory().getItemStack((short) slot);
            if (ItemStack.isEmpty(mano)) {
                return null;
            }
            Object[] d = AccesoTren.armaGancho(mano.getItemId());
            return d == null ? null : new Arma(d, slot);
        } catch (Throwable t) {
            Bloques.aviso("[HS_TrenGancho] Arma en la mano", t);
            return null;
        }
    }

    static void ponerModeloArma(Sesion s, Store<EntityStore> st, String modelo, float escala) {
        s.pitchGancho = 0f;
        s.rollGancho = ROLL_ARMA;
        s.yawModelo = s.yawMesa;
        s.escGancho = escala;
        if (s.gancho != null && s.gancho.isValid() && modelo != null && Modelos.cambiarModelo(st, s.gancho, modelo)) {
            Pulido.escala(st, s.gancho, escala);
            return;
        }
        if (s.gancho == null || !s.gancho.isValid()) {
            s.gancho = Modelos.crear(st, modelo != null ? modelo : Mejoras.PALO, s.posGancho(), 0f, (float) s.yawMesa,
                    modelo != null ? escala : 0.01f, true);
        }
    }

    static void ponerPiezasArma(Sesion s, Store<EntityStore> st) {
        Arma a = s.arma;
        String nombre = T.r("server.items." + a.antes + ".name");
        if (a.sig == null || a.coste.isEmpty()) {
            rotulo(s, st, T.r("hstren.vitrina.tope", "nombre", nombre));
            ponerSiguiente(s, st, null, 1f, 0, 0f);
            anclar(s, st);
            return;
        }
        s.completo = s.inv.tiene(a.coste);
        rotulo(s, st, textoArma(s, a));
        trz(s, "piezas (arma " + a.antes + " -> " + a.sig + "): completo=" + s.completo, null);
        ponerSiguiente(s, st, a.modeloSig, a.escalaSig, s.yawMesa, ROLL_ARMA);
        ponerFila(s, st, a.coste, m -> a.escalas.getOrDefault(m.item(), ESCALA_PIEZA) * 0.85f);
        anclar(s, st);
    }

    static String textoArma(Sesion s, Arma a) {
        StringBuilder sb = new StringBuilder(T.r("hsgancho.mesa.arma", "antes", T.r("server.items." + a.antes + ".name"),
                "sig", T.r("server.items." + a.sig + ".name")));
        Store<EntityStore> st = s.mundo.getEntityStore().getStore();
        for (Mejoras.Material m : a.coste) {
            int t = s.jugador == null || !s.jugador.isValid() ? 0 : Math.min(MejoraHud.cuenta(st, s.jugador, m.item()), 999);
            sb.append(' ').append(Pulido.corto(m.item())).append(' ').append(t).append('/').append(m.cantidad());
        }
        sb.append(". ").append(T.r(s.completo ? "hsgancho.mesa.arrastra" : "hsgancho.mesa.falta"));
        return sb.toString();
    }

    static void completarArma(Sesion s, Store<EntityStore> st) {
        Arma a = s.arma;
        s.piezas.clear();
        InventoryComponent.Hotbar hb = s.jugador == null || !s.jugador.isValid() ? null
                : st.getComponent(s.jugador, InventoryComponent.Hotbar.getComponentType());
        ItemStack viejo = null;
        try {
            viejo = hb == null ? null : hb.getInventory().getItemStack(a.ranura);
        } catch (Throwable ignorado) {
            viejo = null;
        }
        if (ItemStack.isEmpty(viejo) || viejo.getItemId() == null || !viejo.getItemId().endsWith(a.antes)) {
            decir(s, T.r("hsgancho.chat.armaFuera", "nombre", T.r("server.items." + a.antes + ".name")));
            Pulido.sonido2d(s.pr, Pulido.SND_ERROR, 1f);
            ponerPiezas(s, st);
            return;
        }
        boolean cambiada = false;
        try {
            var tx = hb.getInventory().setItemStackForSlot(a.ranura, new ItemStack(a.sig, 1));
            cambiada = tx != null && tx.succeeded();
        } catch (Throwable t) {
            Bloques.aviso("[HS_TrenGancho] No se pudo cambiar el arma", t);
        }
        if (!cambiada) {
            decir(s, T.r("hsgancho.chat.sinMateriales"));
            ponerPiezas(s, st);
            return;
        }
        if (Ajustes.sabotaje() || !s.inv.gastar(a.coste)) {
            try {
                hb.getInventory().setItemStackForSlot(a.ranura, viejo);
            } catch (Throwable t) {
                Bloques.aviso("[HS_TrenGancho] No se pudo devolver el arma", t);
            }
            decir(s, T.r("hsgancho.chat.sinMateriales"));
            ponerPiezas(s, st);
            return;
        }
        subidas++;
        String antes = a.antes, sig = a.sig;
        Bloques.log("[HS_TrenGancho] mesa: " + (s.pr == null ? "?" : s.pr.getUsername()) + " mejora " + antes + " -> " + sig);
        s.ceremoniaDesde = AHORA.getAsLong();
        ponerModeloArma(s, st, a.modeloSig, a.escalaSig);
        efectoMejora(s, st);
        s.pulsoFuerza = 0.35;
        if (s.pr != null) {
            try {
                com.hubsocial.tren.Avisos.mostrar(s.pr, null, T.resolver(T.r("hstren.vitrina.mejorado"), s.pr), T.resolver(T.r("hstren.vitrina.mejorado.sub", "antes", T.r("server.items." + antes + ".name"),
                                "sig", T.r("server.items." + sig + ".name")), s.pr), true);
            } catch (Throwable ignorado) {
            }
        }
        AccesoTren.armaMejorada(s.mundo, s.pr, antes, sig);
        TrenCubi.evento(s.mundo, "mesa_gancho");
        Object[] d = AccesoTren.armaGancho(sig);
        if (d != null) {
            s.arma = new Arma(d, a.ranura);
        } else {
            s.arma = new Arma(new Object[]{sig, null, new String[0], new int[0], new String[0], new double[0], a.modeloSig,
                    (double) a.escalaSig, null, 1.0}, a.ranura);
        }
        ponerPiezas(s, st);
    }

    static String textoGancho(Sesion s, int n, Mejoras.Nivel sig) {
        StringBuilder sb = new StringBuilder(T.r("hsgancho.mesa.gancho", "n", n, "max", Mejoras.MAXIMO, "nivel", Mejoras.nombreT(sig)));
        Store<EntityStore> st = s.mundo.getEntityStore().getStore();
        for (Mejoras.Material m : sig.coste()) {
            int t = s.jugador == null || !s.jugador.isValid() ? 0 : Math.min(MejoraHud.cuenta(st, s.jugador, m.item()), 999);
            sb.append(' ').append(Pulido.corto(m.item())).append(' ').append(t).append('/').append(m.cantidad());
        }
        sb.append(". ").append(T.r("hsgancho.mesa.oro", "a", Math.round(100 * (Gancho.ORO_BASE + Gancho.ORO_NIVEL * n)),
                "b", Math.round(100 * (Gancho.ORO_BASE + Gancho.ORO_NIVEL * (n + 1)))));
        sb.append(". ").append(T.r(s.completo ? "hsgancho.mesa.arrastra" : "hsgancho.mesa.falta"));
        return sb.toString();
    }

    static String idioma(Sesion s) {
        return s.pr != null ? T.idiomaDe(s.pr) : T.idiomaMundo(s.mundo);
    }

    static void rotulo(Sesion s, Store<EntityStore> st, String texto) {
        texto = T.resolver(texto, idioma(s));
        if (texto.equals(s.rotuloTexto) && s.rotulo != null && s.rotulo.isValid()) {
            return;
        }
        s.rotuloTexto = texto;
        if (s.rotulo == null || !s.rotulo.isValid()) {
            s.rotulo = Pulido.crearRotulo(st, texto, s.puntoMesa(s.caldera ? -0.6 : X_ROTULO, 0, 0.03), s.yawMesa, ESCALA_ROTULO);
            s.rotuloNuevo = true;
            if (s.pr != null) {
                Pulido.escala(st, s.rotulo, ESCALA_ROTULO * Pulido.pop(0, true));
            }
        } else {
            Pulido.cambiarRotulo(st, s.rotulo, texto);
            s.rotuloNuevo = false;
        }
        s.rotuloDesde = s.pr != null ? AHORA.getAsLong() : 0;
    }

    static volatile int efectos;
    static volatile String falloEfecto = "";

    static void efectoMejora(Sesion s, Store<EntityStore> st) {
        Vector3d g = s.posGancho().add(0, 0.2, 0);
        try {
            int i = com.hypixel.hytale.server.core.asset.type.soundevent.config.SoundEvent.getAssetMap().getIndex(SONIDO_MEJORA);
            if (i < 0) {
                falloEfecto = "falta el sonido " + SONIDO_MEJORA;
            } else {
                com.hypixel.hytale.server.core.universe.world.SoundUtil.playSoundEvent3d(i,
                        com.hypixel.hytale.protocol.SoundCategory.SFX, g, st);
            }
            com.hypixel.hytale.server.core.universe.world.ParticleUtil.spawnParticleEffect(PARTICULAS_MEJORA, g, st);
            efectos++;
        } catch (Throwable t) {
            falloEfecto = String.valueOf(t);
            Bloques.aviso("[HS_TrenGancho] Efecto de mejora", t);
        }
    }

    static void decir(Sesion s, String txt) {
        if (s.pr != null) {
            s.pr.sendMessage(T.msg(s.pr, txt));
        }
    }

    static void cerrar(Sesion s, boolean conCamara) {
        cerrar(s, conCamara, "sin motivo");
    }

    static void cerrar(Sesion s, boolean conCamara, String motivo) {
        trz(s, "cerrar (" + motivo + ") conCamara=" + conCamara + " fase=" + s.fase, null);
        if (s.pr == null) {
            terminar(s);
            return;
        }
        if (!conCamara) {
            enviar(s, new SetServerCamera(ClientCameraView.Custom, false, null));
            terminar(s);
            return;
        }
        if (s.fase == Fase.VUELTA) {
            return;
        }
        soltarCogida(s);
        quitarEntidades(s);
        sonidoMesa(s, false);
        s.fase = Fase.VUELTA;
        s.t0 = AHORA.getAsLong();
        if (s.seguir != null) {
            RotulosTren.alSegundo();
        }
    }

    static void terminar(Sesion s) {
        trz(s, "terminar (mesa cerrada del todo)", null);
        if (s.reloj != null) {
            s.reloj.cancel(false);
        }
        quitarEntidades(s);
        SESIONES.remove(s.dueno, s);
    }

    private static void quitarEntidades(Sesion s) {
        Store<EntityStore> st = s.mundo.getEntityStore().getStore();
        s.rel.clear();
        Modelos.quitar(st, s.gancho);
        s.gancho = null;
        Modelos.quitar(st, s.rotulo);
        s.rotulo = null;
        Modelos.quitar(st, s.sig);
        s.sig = null;
        s.autoDesde = 0;
        s.rotuloTexto = null;
        s.ganchoResaltado = false;
        for (Pieza p : s.piezas) {
            Modelos.quitar(st, p.ref);
        }
        s.piezas.clear();
        s.cogida = null;
    }

    static void pulsar(Sesion s, Ref<EntityStore> apuntada, Vector3d punto) {
        if (s.fase != Fase.FIJA) {
            return;
        }
        if (!s.caldera) {
            tocar(s, s.mundo.getEntityStore().getStore());
            return;
        }
        Pieza mejor = null;
        double mejorD = RADIO_COGER;
        for (Pieza p : s.piezas) {
            if (p.entregada) {
                continue;
            }
            if (apuntada != null && apuntada.equals(p.ref)) {
                mejor = p;
                break;
            }
            Vector3d pp = Modelos.posicion(s.mundo.getEntityStore().getStore(), p.ref);
            if (pp != null && punto != null) {
                double d = Math.hypot(pp.x - punto.x, pp.z - punto.z);
                if (d <= mejorD) {
                    mejorD = d;
                    mejor = p;
                }
            }
        }
        s.cogida = mejor;
        if (mejor != null) {
            Pulido.tinte(s.mundo.getEntityStore().getStore(), mejor.ref, Pulido.RESALTADO, true);
            Pulido.sonido2d(s.pr, Pulido.SND_TIC, 1f);
        }
    }

    static void mover(Sesion s, Vector3d punto) {
        if (s.cogida == null || punto == null) {
            return;
        }
        Store<EntityStore> st = s.mundo.getEntityStore().getStore();
        colocar(s, st, s.cogida.ref, new Vector3d(punto.x, s.centro.y + 0.12, punto.z));
        Vector3d g = s.posGancho();
        boolean cerca = Math.hypot(punto.x - g.x, punto.z - g.z) <= RADIO_ENTREGA;
        if (cerca != s.ganchoResaltado) {
            s.ganchoResaltado = cerca;
            Pulido.tinte(st, s.gancho, Pulido.RESALTADO, cerca);
        }
    }

    private static void sinResaltar(Sesion s, Pieza p) {
        Store<EntityStore> st = s.mundo.getEntityStore().getStore();
        if (p != null) {
            Pulido.tinte(st, p.ref, Pulido.RESALTADO, false);
        }
        if (s.ganchoResaltado) {
            s.ganchoResaltado = false;
            Pulido.tinte(st, s.gancho, Pulido.RESALTADO, false);
        }
    }

    static void soltar(Sesion s, Ref<EntityStore> apuntada, Vector3d punto) {
        Pieza p = s.cogida;
        s.cogida = null;
        if (p == null) {
            return;
        }
        sinResaltar(s, p);
        if (s.caldera) {
            Caldera.soltar(s, p, apuntada, punto);
            return;
        }
        Store<EntityStore> st = s.mundo.getEntityStore().getStore();
        Vector3d g = s.posGancho();
        Vector3d donde = punto != null ? punto : Modelos.posicion(st, p.ref);
        boolean enGancho = (apuntada != null && apuntada.equals(s.gancho))
                || (donde != null && Math.hypot(donde.x - g.x, donde.z - g.z) <= RADIO_ENTREGA);
        if (!enGancho || !s.completo) {
            colocar(s, st, p.ref, p.hueco);
            if (enGancho) {
                decir(s, T.r("hsgancho.chat.faltaMaterial"));
                Pulido.tinte(st, p.ref, Pulido.ERROR, true);
                Pulido.sonido2d(s.pr, Pulido.SND_ERROR, 1f);
            }
            return;
        }
        p.entregada = true;
        entregadas++;
        Pulido.sonido2d(s.pr, Pulido.SND_ENTREGA, 1.1f);
        Pulido.tinte(st, s.gancho, Pulido.HECHO, true);
        Pulido.particulas(st, Pulido.FX_CHISPAS, new Vector3d(g).add(0, 0.12, 0));
        s.pulsoDesde = AHORA.getAsLong();
        s.pulsoFuerza = 0.12;
        s.rel.remove(p.ref);
        Modelos.quitar(st, p.ref);
        for (Pieza o : s.piezas) {
            if (!o.entregada) {
                return;
            }
        }
        subir(s, st);
    }

    static void subir(Sesion s, Store<EntityStore> st) {
        for (Pieza o : s.piezas) {
            if (!o.entregada) {
                s.rel.remove(o.ref);
                Modelos.quitar(st, o.ref);
            }
        }
        if (s.arma != null) {
            completarArma(s, st);
            return;
        }
        Mejoras.Nivel sig = Mejoras.siguiente(s.dueno);
        s.piezas.clear();
        if (sig == null || !s.inv.gastar(sig.coste())) {
            decir(s, T.r("hsgancho.chat.sinMateriales"));
            ponerPiezas(s, st);
            return;
        }
        if (!Ajustes.sabotaje()) {
            Mejoras.fijar(s.dueno, Mejoras.nivel(s.dueno) + 1);
            subidas++;
            Gancho.estrenar(s.dueno);
            s.ceremoniaDesde = AHORA.getAsLong();
        }
        decir(s, T.r("hsgancho.chat.mejorado", "nivel", Mejoras.nombreT(sig)));
        tituloMejora(s.pr, sig);
        efectoMejora(s, st);
        s.pulsoFuerza = 0.35;
        TrenCubi.evento(s.mundo, "mesa_gancho");
        ponerPiezas(s, st);
    }

    private static void tituloMejora(PlayerRef pr, Mejoras.Nivel sig) {
        if (pr == null) {
            return;
        }
        try {
            int nv = Mejoras.nivel(pr.getUuid());
            String recarga = T.dec(String.format(java.util.Locale.ROOT, "%.2f", Gancho.enfriamientoMs(pr.getUuid()) / 1000.0));
            String sub = T.r("hsgancho.mesa.mejoraSub", "a", Math.round(sig.multAlcance() * 100), "v", Math.round(sig.multVelocidad() * 100),
                    "objetos", sig.items() == 1 ? T.r("hsgancho.mesa.objeto") : T.r("hsgancho.mesa.objetos", "n", sig.items()), "r", recarga)
                    + (Gancho.maxActivos(pr.getUuid()) > 1 ? " · " + T.r("hsgancho.mesa.doble") : "");
            com.hubsocial.tren.Avisos.mostrar(pr, null, T.resolver(T.r("hsgancho.mesa.mejora", "n", nv, "nivel", Mejoras.nombreT(sig)), pr), T.resolver(sub, pr), true);
        } catch (Throwable ignorado) {
        }
    }

    static boolean mejorarGancho(PlayerRef pr, Inventario inv) {
        Mejoras.Nivel sig = Mejoras.siguiente(pr.getUuid());
        if (sig == null || Ajustes.sabotaje() || !inv.gastar(sig.coste())) {
            return false;
        }
        Mejoras.fijar(pr.getUuid(), Mejoras.nivel(pr.getUuid()) + 1);
        subidas++;
        Gancho.estrenar(pr.getUuid());
        tituloMejora(pr, sig);
        return true;
    }

    static Arma armaDe(Store<EntityStore> st, Ref<EntityStore> jugador, String familia) {
        try {
            CombinedItemContainer inv = jugador == null || !jugador.isValid() ? null
                    : InventoryComponent.getCombined(st, jugador, InventoryComponent.HOTBAR_STORAGE_BACKPACK);
            Arma mejor = null;
            int tier = -1;
            for (short k = 0; inv != null && k < inv.getCapacity(); k++) {
                ItemStack it = inv.getItemStack(k);
                if (ItemStack.isEmpty(it) || it.getItemId() == null || !it.getItemId().contains(familia)) {
                    continue;
                }
                String id = it.getItemId();
                int t = id.endsWith("_Adamantite") ? 3 : id.endsWith("_Iron") ? 2 : id.endsWith("_Copper") ? 1 : 0;
                Object[] d = t > tier ? AccesoTren.armaGancho(id) : null;
                if (d != null) {
                    tier = t;
                    mejor = new Arma(d, k);
                }
            }
            return mejor;
        } catch (Throwable t) {
            Pulido.aviso1("arma-de", "Arma del jugador: " + t);
            return null;
        }
    }

    static boolean mejorarArma(World w, Store<EntityStore> st, PlayerRef pr, Ref<EntityStore> ref, String familia) {
        Arma a = armaDe(st, ref, familia);
        Inventario inv = inventarioDe(st, ref);
        if (a == null || a.sig == null || a.coste.isEmpty() || Ajustes.sabotaje() || !inv.tiene(a.coste)) {
            return false;
        }
        try {
            CombinedItemContainer c = InventoryComponent.getCombined(st, ref, InventoryComponent.HOTBAR_STORAGE_BACKPACK);
            ItemStack viejo = c.getItemStack(a.ranura);
            var tx = c.setItemStackForSlot(a.ranura, new ItemStack(a.sig, 1));
            if (tx == null || !tx.succeeded()) {
                return false;
            }
            if (!inv.gastar(a.coste)) {
                c.setItemStackForSlot(a.ranura, viejo);
                return false;
            }
        } catch (Throwable t) {
            Bloques.aviso("[HS_TrenGancho] No se pudo cambiar el arma", t);
            return false;
        }
        subidas++;
        try {
            com.hubsocial.tren.Avisos.mostrar(pr, null, T.resolver(T.r("hstren.vitrina.mejorado"), pr), T.resolver(T.r("hstren.vitrina.mejorado.sub", "antes", T.r("server.items." + a.antes + ".name"), "sig", T.r("server.items." + a.sig + ".name")), pr), true);
        } catch (Throwable ignorado) {
        }
        AccesoTren.armaMejorada(w, pr, a.antes, a.sig);
        return true;
    }

    private static void soltarCogida(Sesion s) {
        if (s.cogida != null) {
            colocar(s, s.mundo.getEntityStore().getStore(), s.cogida.ref, s.cogida.hueco);
            s.cogida = null;
        }
    }

    static Sesion porRef(Ref<EntityStore> r) {
        if (r == null) {
            return null;
        }
        for (Sesion s : SESIONES.values()) {
            if (r.equals(s.jugador)) {
                return s;
            }
        }
        return null;
    }

    static void alBoton(PlayerMouseButtonEvent ev) {
        Sesion s = porRef(ev.getPlayerRef());
        if (s == null) {
            return;
        }
        ev.setCancelled(true);
        MouseButtonEvent mb = ev.getMouseButton();
        if (mb == null) {
            return;
        }
        Ref<EntityStore> apuntada = ev.getTargetEntityRef();
        Vector2fc sp = ev.getScreenPoint();
        traza(s, "boton " + mb.mouseButtonType + " " + mb.state + " pantalla=" + sp + " entidad=" + (apuntada != null));
        s.mundo.execute(() -> {
            Vector3d punto = sp == null ? null : proyectar(s, sp.x(), sp.y());
            if (mb.mouseButtonType == MouseButtonType.Right && mb.state == MouseButtonState.Pressed) {
                clicDerecho(s);
            } else if (mb.mouseButtonType == MouseButtonType.Left && mb.state == MouseButtonState.Pressed) {
                pulsar(s, apuntada, punto);
            } else if (mb.mouseButtonType == MouseButtonType.Left && mb.state == MouseButtonState.Released) {
                soltar(s, apuntada, punto);
            }
        });
    }

    static boolean clicDerecho(Sesion s) {
        if (enGracia(s) || s.fase == Fase.VUELTA) {
            return false;
        }
        cerrar(s, true, "clic derecho");
        return true;
    }

    static void alMover(PlayerMouseMotionEvent ev) {
        Sesion s = porRef(ev.getPlayerRef());
        if (s == null || s.cogida == null) {
            return;
        }
        Vector2fc sp = ev.getScreenPoint();
        var mm = ev.getMouseMotion();
        traza(s, "mover pantalla=" + sp + " rel=" + (mm == null || mm.relativeMotion == null ? "-"
                : mm.relativeMotion.x + "," + mm.relativeMotion.y));
        s.mundo.execute(() -> {
            if (s.cogida == null) {
                return;
            }
            Vector3d punto;
            if (sp != null) {
                punto = proyectar(s, sp.x(), sp.y());
            } else if (mm != null && mm.relativeMotion != null) {
                Vector3d act = Modelos.posicion(s.mundo.getEntityStore().getStore(), s.cogida.ref);
                if (act == null) {
                    return;
                }
                punto = act.add(ejeA(s.yawCam()).mul(mm.relativeMotion.x * 0.004))
                        .add(ejeF(s.yawCam()).mul(-mm.relativeMotion.y * 0.004));
            } else {
                return;
            }
            mover(s, punto);
        });
    }

    static void trz(Sesion s, String txt, Vector3d pj) {
        try {
            if (pj == null && s.jugador != null && s.jugador.isValid()) {
                TransformComponent tc = s.mundo.getEntityStore().getStore().getComponent(s.jugador,
                        TransformComponent.getComponentType());
                pj = tc == null ? null : new Vector3d(tc.getPosition());
            }
        } catch (Throwable ignorado) {
        }
        Bloques.log("[Gancho][traza] " + txt + " | jugador=" + p3(pj) + " inicio=" + p3(s.inicio) + " pies=" + p3(s.pies)
                + " esquina=" + p3(s.esquina) + " velTren=" + String.format(java.util.Locale.ROOT, "%.2f", s.velTren)
                + " tren=" + (s.seguir != null));
    }

    static String p3(Vector3d v) {
        return v == null ? "-" : String.format(java.util.Locale.ROOT, "(%.2f, %.2f, %.2f)", v.x, v.y, v.z);
    }

    private static void traza(Sesion s, String txt) {
        if (Ajustes.traza || s.trazas < 6 || txt.contains("Right")) {
            s.trazas++;
            Bloques.log("[HS_TrenGancho] mesa: " + txt);
        }
    }

    static Inventario inventarioDe(Store<EntityStore> st, Ref<EntityStore> jugador) {
        return new Inventario() {
            private CombinedItemContainer c() {
                return InventoryComponent.getCombined(st, jugador, InventoryComponent.HOTBAR_STORAGE_BACKPACK);
            }

            private List<ItemStack> pila(List<Mejoras.Material> coste) {
                List<ItemStack> l = new ArrayList<>();
                for (Mejoras.Material m : coste) {
                    l.add(new ItemStack(m.item(), m.cantidad()));
                }
                return l;
            }

            @Override
            public boolean tiene(List<Mejoras.Material> coste) {
                try {
                    CombinedItemContainer inv = jugador.isValid() ? c() : null;
                    return inv != null && inv.canRemoveItemStacks(pila(coste));
                } catch (Throwable t) {
                    return false;
                }
            }

            @Override
            public boolean gastar(List<Mejoras.Material> coste) {
                try {
                    if (!tiene(coste)) {
                        return false;
                    }
                    CombinedItemContainer inv = c();
                    return inv != null && inv.removeItemStacks(pila(coste)).succeeded();
                } catch (Throwable t) {
                    Bloques.aviso("[HS_TrenGancho] No se pudieron gastar los materiales", t);
                    return false;
                }
            }
        };
    }

    static final class Uso extends EntityEventSystem<EntityStore, UseBlockEvent.Pre> {
        Uso() {
            super(UseBlockEvent.Pre.class);
        }

        @Override
        public Query<EntityStore> getQuery() {
            return Query.and(new Query[]{Player.getComponentType()});
        }

        @Override
        public void handle(int i, ArchetypeChunk<EntityStore> ch, Store<EntityStore> st, CommandBuffer<EntityStore> cb,
                           UseBlockEvent.Pre ev) {
            try {
                if (ev.getBlockType() != null && (Mapa.BLOQUE.equals(ev.getBlockType().getId()) || Mapa.LADO.equals(ev.getBlockType().getId()))) {
                    Mapa.alUsar(st, ev);
                    return;
                }
                if (ev.getBlockType() != null && (MesaTren.BLOQUE.equals(ev.getBlockType().getId()) || MesaTren.LADO.equals(ev.getBlockType().getId()))) {
                    MesaTren.alUsar(ch, i, st, ev);
                    return;
                }
                if (ev.getBlockType() != null && (Caldera.BLOQUE.equals(ev.getBlockType().getId()) || Caldera.LADO.equals(ev.getBlockType().getId()))) {
                    Caldera.alUsar(ch, i, st, ev);
                    return;
                }
                if (ev.getBlockType() == null || !BLOQUE.equals(ev.getBlockType().getId())) {
                    return;
                }
                ev.setCancelled(true);
                PlayerRef pr = ch.getComponent(i, PlayerRef.getComponentType());
                Ref<EntityStore> ref = ch.getReferenceTo(i);
                Vector3i b = ev.getTargetBlock();
                if (pr == null || b == null) {
                    return;
                }
                World w = st.getExternalData().getWorld();
                w.execute(() -> {
                    Store<EntityStore> es = w.getEntityStore().getStore();
                    if (!es.isProcessing() && AccesoTren.mejoraGancho(w, pr)) {
                        return;
                    }
                    Arma arma = es.isProcessing() || SESIONES.containsKey(pr.getUuid()) ? null : armaEnMano(es, ref);
                    Vector3d enTren = TrenMesa.cambiada ? TrenMesa.esquina(w) : null;
                    TransformComponent tc = es.getComponent(ref, TransformComponent.getComponentType());
                    if (enTren != null && tc != null && tc.getPosition().distance(enTren.x + 0.5, enTren.y, enTren.z + 0.5) < 8) {
                        Vector3i celda = new Vector3i((int) Math.floor(enTren.x), (int) Math.floor(enTren.y), (int) Math.floor(enTren.z));
                        Sesion ns = abrir(pr.getUuid(), pr, ref, w, inventarioDe(es, ref), celda, () -> TrenMesa.esquina(w), false, arma);
                        if (ns != null && ns.portador == null) {
                            ns.portador = () -> TrenMesa.portadorDe(w);
                            anclar(ns, es);
                        }
                    } else {
                        abrir(pr.getUuid(), pr, ref, w, inventarioDe(es, ref), origen(w, b.x, b.y, b.z), null, false, arma);
                    }
                });
            } catch (Throwable t) {
                Bloques.aviso("[HS_TrenGancho] Fallo al usar la mesa", t);
            }
        }
    }
}

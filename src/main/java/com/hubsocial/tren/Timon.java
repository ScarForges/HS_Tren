package com.hubsocial.tren;

import com.hypixel.hytale.protocol.ApplyLookType;
import com.hypixel.hytale.protocol.AttachedToType;
import com.hypixel.hytale.protocol.CanMoveType;
import com.hypixel.hytale.protocol.ClientCameraView;
import com.hypixel.hytale.protocol.Direction;
import com.hypixel.hytale.protocol.MovementForceRotationType;
import com.hypixel.hytale.protocol.PositionDistanceOffsetType;
import com.hypixel.hytale.protocol.RotationType;
import com.hypixel.hytale.protocol.ServerCameraSettings;
import com.hypixel.hytale.protocol.packets.camera.SetServerCamera;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import java.util.Locale;
import java.util.logging.Level;
import org.joml.Vector3d;

final class Timon {
    static final int ORBITA = 1, CUERPO = 2;
    static final double LAT_MAX = Math.toRadians(50), SUBE_MAX = Math.toRadians(26), BAJA_MAX = Math.toRadians(26);
    private static final double ATRAS_DESDE = Math.toRadians(100), ATRAS_HASTA = Math.toRadians(140);
    static final double NEUTRO = -0.24;
    private static final long CALIBRA_NS = 200_000_000L, CALIBRA_YA_NS = 600_000_000L;
    private static final double QUIETA = 0.004;
    private static final int VIVA = 6;
    private static final long CABEZA_NS = 4_000_000_000L;

    private final PlayerRef pr;
    private boolean viva, suelta;
    private int entidad = -1;
    private long desde;
    private volatile SetServerCamera mia;
    private volatile boolean robada, robadaLibre;
    private volatile long robadaEn;
    private double yaw = Nave.YAW_ADELANTE, pitch = Nave.CAM_PITCH;
    private double crudoYaw, crudoPitch, baseYaw, basePitch;
    private boolean hay, porRed, calibrada, vuelta, alReves, movida;
    private int vista;
    private boolean cautiva;
    private int llegadas, cambios;

    Timon(PlayerRef pr, boolean cautiva) {
        this.pr = pr;
        this.cautiva = cautiva;
    }

    synchronized boolean cautiva() {
        return cautiva;
    }

    synchronized void cautivar() {
        cautiva = true;
        if (viva) {
            mandar(entidad);
        }
    }

    synchronized void liberar() {
        cautiva = false;
    }

    synchronized void mirar(double y, double p, boolean red) {
        long va = System.nanoTime() - desde;
        if (!viva || !Double.isFinite(y) || !Double.isFinite(p) || (!red && (porRed || va < CABEZA_NS))) {
            return;
        }
        porRed |= red;
        llegadas += red ? 1 : 0;
        crudoYaw = y;
        crudoPitch = p;
        hay = true;
        if (calibrada || va >= CALIBRA_NS) {
            aplicar();
        }
    }

    synchronized boolean movida() {
        return movida;
    }

    synchronized double yaw() {
        return yaw;
    }

    synchronized void pulso() {
        if (viva && !calibrada && hay && System.nanoTime() - desde >= CALIBRA_YA_NS) {
            aplicar();
        }
    }

    private void aplicar() {
        if (!calibrada) {
            calibrar();
        }
        if (Math.abs(Nave.angulo(crudoYaw - baseYaw)) + Math.abs(crudoPitch - basePitch) > QUIETA) {
            baseYaw = crudoYaw;
            basePitch = crudoPitch;
            movida |= ++cambios >= VIVA;
        }
        yaw = Nave.angulo(vuelta ? crudoYaw + Math.PI : crudoYaw);
        pitch = alReves ? -crudoPitch : crudoPitch;
    }

    private void calibrar() {
        calibrada = true;
        baseYaw = crudoYaw;
        basePitch = crudoPitch;
        vuelta = Math.abs(Nave.angulo(crudoYaw - yaw)) > Math.PI / 2;
        alReves = vuelta && Math.abs(-crudoPitch - pitch) < Math.abs(crudoPitch - pitch);
        Registro.R.log(Level.INFO, String.format(Locale.ROOT, "[HS_Tren] Timon de %s: camara %d a %.2f/%.2f, la mirada llega %.2f/%.2f por %s%s%s",
                pr.getUsername(), vista, yaw, pitch, crudoYaw, crudoPitch, porRed ? "la red" : "la cabeza", vuelta ? ", dada la vuelta" : "",
                alReves ? " y al reves" : ""));
    }

    private double cuenta() {
        double a = Math.abs(Nave.angulo(yaw - Nave.YAW_ADELANTE));
        return Math.max(0, Math.min(1, (ATRAS_HASTA - a) / (ATRAS_HASTA - ATRAS_DESDE)));
    }

    synchronized double lat() {
        return viva ? cuenta() * Math.max(-LAT_MAX, Math.min(LAT_MAX, -Nave.angulo(yaw - Nave.YAW_ADELANTE))) : 0;
    }

    synchronized double pit() {
        return viva ? cuenta() * Math.max(-BAJA_MAX, Math.min(SUBE_MAX, pitch - NEUTRO)) : 0;
    }

    synchronized Vector3d[] rayo(Vector3d piv) {
        double y = viva ? yaw : Nave.YAW_ADELANTE, p = viva ? pitch : Nave.CAM_PITCH, c = Math.cos(p);
        Vector3d dir = new Vector3d(-Math.sin(y) * c, Math.sin(p), -Math.cos(y) * c);
        return new Vector3d[]{new Vector3d(dir).mul(-Nave.CAM_ATRAS).add(piv.x + Nave.CAM_FOCO_X, piv.y + Nave.CAM_FOCO_Y, piv.z), dir};
    }

    synchronized boolean empezar(int ent, double cabeceo) {
        if (suelta) {
            return false;
        }
        yaw = Nave.YAW_ADELANTE;
        pitch = cabeceo;
        calibrada = false;
        movida = false;
        cambios = 0;
        hay = false;
        porRed = false;
        llegadas = 0;
        viva = mandar(ent);
        return viva;
    }

    synchronized void seguir(int ent) {
        if (viva && (ent != entidad || (robada && (robadaLibre || System.nanoTime() - robadaEn > 3_000_000_000L)))) {
            mandar(ent);
        }
    }

    void sale(SetServerCamera p) {
        if (p != mia) {
            robadaLibre = !p.isLocked;
            robadaEn = System.nanoTime();
            robada = true;
        }
    }

    synchronized void parar() {
        viva = false;
    }

    synchronized void soltar() {
        suelta = true;
        viva = false;
        if (Planos.enToma(pr.getUuid())) {
            return;
        }
        try {
            pr.getPacketHandler().writeNoCache(new SetServerCamera(ClientCameraView.Custom, false, null));
        } catch (Throwable desconectado) {
        }
    }

    private boolean mandar(int ent) {
        vista = Nave.vista;
        if (vista == ORBITA && ent < 0) {
            return false;
        }
        try {
            SetServerCamera p = vista == CUERPO ? new SetServerCamera(ClientCameraView.ThirdPerson, true, null)
                    : new SetServerCamera(ClientCameraView.Custom, true, orbita(ent));
            mia = p;
            robada = false;
            pr.getPacketHandler().writeNoCache(p);
            Planos.relevado(pr.getUuid());
            entidad = ent;
            desde = System.nanoTime();
            return true;
        } catch (Throwable fallo) {
            return false;
        }
    }

    private ServerCameraSettings orbita(int ent) {
        ServerCameraSettings cs = new ServerCameraSettings();
        cs.attachedToType = AttachedToType.EntityId;
        cs.attachedToEntityId = ent;
        cs.followAttachedEntity = cautiva;
        cs.eyeOffset = true;
        cs.isFirstPerson = false;
        cs.positionDistanceOffsetType = PositionDistanceOffsetType.DistanceOffset;
        cs.distance = (float) Nave.CAM_ATRAS;
        cs.rotationType = RotationType.Custom;
        cs.applyLookType = ApplyLookType.Rotation;
        cs.rotation = new Direction((float) yaw, (float) pitch, 0f);
        cs.displayReticle = true;
        cs.hideHeldItem = true;
        cs.baseFov = Nave.CAM_FOV;
        cs.canMoveType = CanMoveType.Always;
        cs.movementForceRotationType = MovementForceRotationType.Custom;
        cs.movementForceRotation = new Direction((float) (Nave.invertir ? -Nave.YAW_ADELANTE : Nave.YAW_ADELANTE), 0f, 0f);
        return cs;
    }

    synchronized String resumen() {
        return String.format(Locale.ROOT, "camara %d%s, mirada %.2f/%.2f (llega %.2f/%.2f, %d por la red%s%s%s)", vista, vista != ORBITA ? "" : cautiva ? " via B" : " via A", yaw, pitch, crudoYaw, crudoPitch,
                llegadas, movida ? ", se mueve" : ", QUIETA", vuelta ? ", dada la vuelta" : "", alReves ? " y al reves" : "");
    }
}

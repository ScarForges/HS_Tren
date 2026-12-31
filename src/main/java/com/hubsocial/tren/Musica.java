package com.hubsocial.tren;

import com.hypixel.hytale.builtin.audio.components.AudioStateComponent;
import com.hypixel.hytale.builtin.audio.components.ForcedMusicTracker;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.server.core.asset.type.audiostate.config.AudioState;
import com.hypixel.hytale.server.core.asset.type.musiccontainer.config.MusicContainer;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

final class Musica {
    static final String SALTO = "Track_Void_Tension", ESPACIO = "Track_Void_Escalation", JEFE = "Track_Z1D_Goblin_Boss";
    static final String FASE = "AudioState_Goblin_Boss_Phase";
    static final double REMATE_S = 12;
    private static final Set<UUID> CON = ConcurrentHashMap.newKeySet();
    private static double sig, remate;
    private static boolean aviso;

    private Musica() {
    }

    static void paso(Juego j, float dt) {
        RuidoTren.paso(j, dt);
        sig -= dt;
        remate -= dt;
        if (sig > 0) {
            return;
        }
        sig = 0.25;
        String pista = null, fase = null;
        if (Despegue.enCurso(j.tren)) {
            pista = Despegue.enVuelo(j.tren) ? null : SALTO;
        } else if (j.estado == Juego.Estado.JEFE && j.jefe.activo()) {
            pista = JEFE;
            fase = "Phase" + j.jefe.fase;
        } else if (remate > 0) {
            pista = JEFE;
            fase = "Ending";
        } else if (Nave.modo(j) && j.estado == Juego.Estado.MARCHA) {
            pista = ESPACIO;
        }
        if (pista == null && CON.isEmpty()) {
            return;
        }
        poner(j.mundo, pista, fase);
    }

    static boolean rematando() {
        return remate > 0;
    }

    static void rematar() {
        remate = REMATE_S;
        sig = 0;
    }

    private static void poner(World w, String pista, String fase) {
        try {
            Store<EntityStore> st = w.getEntityStore().getStore();
            int idx = pista == null ? 0 : Math.max(0, MusicContainer.getAssetMap().getIndex(pista));
            int eje = -1, valor = -1;
            if (fase != null) {
                eje = AudioState.getAssetMap().getIndex(FASE);
                AudioState a = eje < 0 ? null : AudioState.getAssetMap().getAsset(eje);
                String[] v = a == null ? new String[0] : a.getValues();
                for (int i = 0; i < v.length; i++) {
                    if (v[i].equals(fase)) {
                        valor = i;
                    }
                }
            }
            for (PlayerRef pr : w.getPlayerRefs()) {
                UUID u = pr.getUuid();
                Ref<EntityStore> ref = pr.getReference();
                if (u == null || ref == null || !ref.isValid() || ref.getStore() != st) {
                    continue;
                }
                boolean si = idx > 0 && !Antesala.dentro(u);
                if (!si && !CON.contains(u)) {
                    continue;
                }
                ForcedMusicTracker m = st.getComponent(ref, ForcedMusicTracker.getComponentType());
                if (m == null) {
                    continue;
                }
                if (si && eje >= 0 && valor >= 0) {
                    AudioStateComponent s = st.getComponent(ref, AudioStateComponent.getComponentType());
                    int[] ahora = s == null ? null : s.getCurrentValueIndices();
                    if (s != null && (ahora == null || eje >= ahora.length || ahora[eje] != valor)) {
                        s.setValue(eje, valor, null);
                    }
                }
                if (m.getCurrentContainerIndex() != (si ? idx : 0)) {
                    m.setCurrentContainerIndex(si ? idx : 0);
                }
                if (si) {
                    CON.add(u);
                } else {
                    CON.remove(u);
                }
            }
        } catch (Throwable fallo) {
            if (!aviso) {
                aviso = true;
                Registro.R.log(Level.WARNING, "[OffTheRails] Musica: no se pudo poner (sigue la del juego)", fallo);
            }
        }
    }

    static void olvidar(World w) {
        RuidoTren.olvidar();
        remate = 0;
        sig = 0;
        if (w != null && !CON.isEmpty()) {
            poner(w, null, null);
        }
        CON.clear();
    }
}

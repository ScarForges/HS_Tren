package com.hubsocial.tren;

import com.hypixel.hytale.protocol.Objective;
import com.hypixel.hytale.protocol.ObjectiveTask;
import com.hypixel.hytale.protocol.packets.assets.TrackOrUpdateObjective;
import com.hypixel.hytale.protocol.packets.assets.UntrackObjective;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

final class Objetivos {
    private static final UUID ENCARGO = UUID.fromString("6b0a2f0e-3a55-4b0e-9d11-485354524531");
    private static final UUID BOTIN = UUID.fromString("6b0a2f0e-3a55-4b0e-9d11-485354524532");
    private static final Map<UUID, String[]> ULTIMO = new ConcurrentHashMap<>();

    private Objetivos() {
    }

    record Fila(String texto, int hecho, int total) {
    }

    static void refrescar(World w, String titulo, List<Fila> filas, String botin) {
        for (PlayerRef pr : w.getPlayerRefs()) {
            UUID u = pr.getUuid();
            if (u == null) {
                continue;
            }
            if (Antesala.dentro(u) || Planos.enToma(u)) {
                soltar(pr);
                continue;
            }
            try {
                String tit = T.resolver(titulo, pr), bot = botin.isEmpty() ? null : T.resolver(botin, pr);
                List<String> textos = new ArrayList<>(filas.size());
                StringBuilder k = new StringBuilder(tit);
                for (Fila f : filas) {
                    String t = T.resolver(f.texto(), pr);
                    textos.add(t);
                    k.append('|').append(t).append(' ').append(f.hecho()).append('/').append(f.total());
                }
                String[] antes = ULTIMO.computeIfAbsent(u, x -> new String[2]);
                String clave = k.toString();
                if (!clave.equals(antes[0])) {
                    ObjectiveTask[] tareas = new ObjectiveTask[filas.size()];
                    for (int i = 0; i < tareas.length; i++) {
                        tareas[i] = new ObjectiveTask(Message.raw(textos.get(i)).getFormattedMessage(), filas.get(i).hecho(),
                                filas.get(i).total());
                    }
                    mandar(pr, ENCARGO, tit, tareas);
                    antes[0] = clave;
                }
                if (bot == null ? antes[1] != null : !bot.equals(antes[1])) {
                    if (bot == null) {
                        pr.getPacketHandler().writeNoCache(new UntrackObjective(BOTIN));
                    } else {
                        mandar(pr, BOTIN, bot, new ObjectiveTask[0]);
                    }
                    antes[1] = bot;
                }
            } catch (Throwable fallo) {
                Registro.R.log(Level.WARNING, "[OffTheRails] Panel de objetivos: no se pudo actualizar", fallo);
            }
        }
    }

    private static void mandar(PlayerRef pr, UUID id, String titulo, ObjectiveTask[] tareas) {
        pr.getPacketHandler().writeNoCache(new TrackOrUpdateObjective(new Objective(id, Message.raw(titulo).getFormattedMessage(),
                Message.raw("").getFormattedMessage(), null, tareas)));
    }

    static void soltar(PlayerRef pr) {
        String[] antes = pr == null || pr.getUuid() == null ? null : ULTIMO.remove(pr.getUuid());
        if (antes == null) {
            return;
        }
        try {
            if (antes[0] != null) {
                pr.getPacketHandler().writeNoCache(new UntrackObjective(ENCARGO));
            }
            if (antes[1] != null) {
                pr.getPacketHandler().writeNoCache(new UntrackObjective(BOTIN));
            }
        } catch (Throwable desconectado) {
        }
    }

    static void quitar(World w) {
        if (w == null || ULTIMO.isEmpty()) {
            return;
        }
        for (PlayerRef pr : w.getPlayerRefs()) {
            soltar(pr);
        }
    }

    static void olvidar(UUID u) {
        if (u != null) {
            ULTIMO.remove(u);
        }
    }
}

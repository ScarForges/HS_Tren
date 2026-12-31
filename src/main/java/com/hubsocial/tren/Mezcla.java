package com.hubsocial.tren;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

final class Mezcla {
    private record Voz(int pri, long enfria, long ocupa) {
    }

    private static final Voz COMUN = new Voz(1, 0, 0);
    private static final int A_LA_VEZ = 4;
    private static final long VENTANA = 250;
    private static final Map<String, Voz> VOCES = new HashMap<>();

    static {
        cine(3, 150, 450, "Golpe");
        cine(3, 500, 2200, "Cae_Vida", "Jefe_Fase");
        cine(3, 500, 3200, "Jefe_Llega", "Jefe_Muere");
        cine(3, 800, 900, "Alarma");
        cine(3, 500, 1500, "Duelo_Gana");
        cine(0, 70, 0, "Empuja");
        cine(2, 400, 700, "Hecho", "Rayo", "Laser");
        cine(1, 200, 450, "Boost");
        cine(1, 200, 250, "Boost_Fin", "Tonel");
        cine(1, 90, 300, "Derribo");
        cine(1, 200, 350, "Combo", "Aro_Oro");
        cine(0, 60, 0, "Canon");
        cine(0, 90, 0, "Acierto");
        cine(0, 120, 0, "Aro");
        cine(0, 700, 0, "Falla", "Listo");
        voz(3, 400, 1200, "SFX_Gobliterator_Phase_Transition_1_A", "SFX_Gobliterator_Death");
        voz(3, 400, 900, "SFX_Gobliterator_Saw_Charge_Launch");
        voz(2, 400, 700, "SFX_Gobliterator_Rocket_Barrage_Pre", "SFX_Ability_Charged_Shot_Charge",
                "SFX_Gobliterator_Arena_Horn", "SFX_Gobliterator_Control_Loss_A", "SFX_Gobliterator_Flamethrower_Charging");
        voz(2, 150, 450, "SFX_Gobliterator_Rocket_Barrage_Fire", "SFX_Ability_Charged_Shot_Launch");
        voz(2, 130, 350, "SFX_Gobliterator_Rocket_Barrage_Explosion", "SFX_Gobliterator_Barrel_Explosion");
        voz(1, 600, 300, "SFX_Goblin_Lobber_VO_Cackle", "SFX_Goblin_Lobber_VO_Taunt", "SFX_Goblin_Pilot_Fall_Scream");
        voz(0, 120, 0, "SFX_Gobliterator_Hit", "SFX_Metal_Hit", "HS_Tren_SFX_Hierro");
        voz(1, 500, 0, "SFX_Spirit_Root_Alerted", "SFX_Scarak_Seeker_Alerted");
    }

    private static final Map<String, Long> ULTIMO = new HashMap<>();
    private static final ArrayDeque<Long> PEQUENOS = new ArrayDeque<>();
    private static int manda;
    private static long mandaHasta;

    private Mezcla() {
    }

    private static void cine(int pri, long enfria, long ocupa, String... cuales) {
        for (String c : cuales) {
            VOCES.put(Escena.CINE + c, new Voz(pri, enfria, ocupa));
        }
    }

    private static void voz(int pri, long enfria, long ocupa, String... cuales) {
        for (String c : cuales) {
            VOCES.put(c, new Voz(pri, enfria, ocupa));
        }
    }

    static synchronized float deja(String id, UUID quien) {
        if (!Nave.enEspacio) {
            return 1f;
        }
        Voz v = VOCES.getOrDefault(id, COMUN);
        long ahora = System.currentTimeMillis();
        String clave = quien == null ? id : id + quien;
        Long antes = ULTIMO.get(clave);
        if (v.enfria() > 0 && antes != null && ahora - antes < v.enfria()) {
            return 0f;
        }
        if (v.pri() == 0) {
            while (!PEQUENOS.isEmpty() && ahora - PEQUENOS.peekFirst() > VENTANA) {
                PEQUENOS.pollFirst();
            }
            if (PEQUENOS.size() >= A_LA_VEZ) {
                return 0f;
            }
            PEQUENOS.addLast(ahora);
        }
        if (v.enfria() > 0) {
            ULTIMO.put(clave, ahora);
        }
        int debajo = ahora < mandaHasta ? manda - v.pri() : 0;
        if (v.ocupa() > 0 && debajo <= 0) {
            manda = v.pri();
            mandaHasta = Math.max(ahora < mandaHasta && debajo == 0 ? mandaHasta : 0, ahora + v.ocupa());
        }
        return debajo <= 0 ? 1f : debajo == 1 ? 0.7f : debajo == 2 ? 0.5f : 0.38f;
    }

    static synchronized void olvidar() {
        ULTIMO.clear();
        PEQUENOS.clear();
        mandaHasta = 0;
    }
}

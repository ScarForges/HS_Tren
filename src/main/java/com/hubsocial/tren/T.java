package com.hubsocial.tren;

import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.modules.i18n.I18nModule;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import java.util.List;

final class T {
    private T() {
    }

    static Message t(String clave, Object... pares) {
        Message mensaje = Message.translation(clave);
        if (pares == null) {
            return mensaje;
        }
        for (int i = 0; i + 1 < pares.length; i += 2) {
            String nombre = String.valueOf(pares[i]);
            Object valor = pares[i + 1];
            if (valor instanceof Integer numero) {
                mensaje = mensaje.param(nombre, (int) numero);
            } else if (valor instanceof Long numero) {
                mensaje = mensaje.param(nombre, (long) numero);
            } else if (valor instanceof Double numero) {
                mensaje = mensaje.param(nombre, (double) numero);
            } else if (valor instanceof Float numero) {
                mensaje = mensaje.param(nombre, (float) numero);
            } else if (valor instanceof Boolean valorLogico) {
                mensaje = mensaje.param(nombre, (boolean) valorLogico);
            } else if (valor instanceof Message anidado) {
                mensaje = mensaje.param(nombre, anidado);
            } else if (valor instanceof String s && esPlantilla(s)) {
                mensaje = mensaje.param(nombre, mensajeDe(s));
            } else {
                mensaje = mensaje.param(nombre, String.valueOf(valor));
            }
        }
        return mensaje;
    }

    static Message msg(PlayerRef jugador, String plantilla) {
        return Message.raw(resolver(plantilla, jugador));
    }

    static String enPantalla(PlayerRef jugador, String clave, Object... pares) {
        return enIdioma(jugador == null ? null : jugador.getLanguage(), clave, pares);
    }

    static String enIdioma(String idiomaPedido, String clave, Object... pares) {
        String texto = null;
        try {
            I18nModule i18n = I18nModule.get();
            if (i18n != null) {
                String idioma = idiomaPedido;
                if (idioma == null || idioma.isBlank()) {
                    idioma = RESPALDO;
                }
                texto = i18n.getMessage(idioma, clave);
            }
        } catch (Throwable ignorado) {
        }
        if (texto == null) {
            texto = clave;
        }
        if (pares != null) {
            for (int i = 0; i + 1 < pares.length; i += 2) {
                texto = texto.replace("{" + pares[i] + "}", String.valueOf(pares[i + 1]));
            }
        }
        if (texto.contains("||")) {
            texto = texto.replace("||", "\n");
        }
        return texto;
    }

    static final String[] IDIOMAS = {"es-ES", "en-US", "pt-BR", "de-DE", "fr-FR", "it-IT", "tr-TR"};
    static final String RESPALDO = "en-US", ES = "es-ES";
    private static final java.util.Map<String, String> CANON = new java.util.concurrent.ConcurrentHashMap<>();

    static String canon(String idioma) {
        if (idioma == null || idioma.isBlank()) {
            return RESPALDO;
        }
        String c = CANON.get(idioma);
        if (c != null) {
            return c;
        }
        c = RESPALDO;
        String corto = idioma.length() >= 2 ? idioma.substring(0, 2).toLowerCase(java.util.Locale.ROOT) : "";
        for (String i : IDIOMAS) {
            if (i.equalsIgnoreCase(idioma)) {
                c = i;
                corto = null;
                break;
            }
        }
        if (corto != null) {
            for (String i : IDIOMAS) {
                if (i.startsWith(corto + "-")) {
                    c = i;
                    break;
                }
            }
        }
        if (CANON.size() < 256) {
            CANON.put(idioma, c);
        }
        return c;
    }

    static int indice(String canonico) {
        for (int i = 0; i < IDIOMAS.length; i++) {
            if (IDIOMAS[i].equals(canonico)) {
                return i;
            }
        }
        return 1;
    }

    static String idiomaDe(PlayerRef jugador) {
        return canon(jugador == null ? null : jugador.getLanguage());
    }

    static String idiomaMundo(World w) {
        if (w == null) {
            return ES;
        }
        int[] n = new int[IDIOMAS.length];
        try {
            for (PlayerRef pr : w.getPlayerRefs()) {
                n[indice(idiomaDe(pr))]++;
            }
        } catch (Throwable ignorado) {
            return ES;
        }
        int mejor = -1, max = 0;
        boolean empate = false;
        for (int i = 0; i < n.length; i++) {
            if (n[i] > max) {
                max = n[i];
                mejor = i;
                empate = false;
            } else if (n[i] == max && max > 0) {
                empate = true;
            }
        }
        return mejor < 0 || empate ? ES : IDIOMAS[mejor];
    }

    private static final char M_INI = '', M_ARG = '', M_VAL = '', M_FIN = '';

    static String r(String clave, Object... pares) {
        StringBuilder sb = new StringBuilder().append(M_INI).append(clave);
        if (pares != null) {
            for (int i = 0; i + 1 < pares.length; i += 2) {
                sb.append(M_ARG).append(pares[i]).append(M_VAL).append(pares[i + 1]);
            }
        }
        return sb.append(M_FIN).toString();
    }

    static String lista(List<String> partes) {
        if (partes == null || partes.isEmpty()) {
            return "";
        }
        if (partes.size() == 1) {
            return partes.get(0);
        }
        return r("hstren.lista.y", "a", String.join(", ", partes.subList(0, partes.size() - 1)), "b", partes.get(partes.size() - 1));
    }

    static Message mensajeDe(String s) {
        int n = s.length();
        if (n < 2 || s.charAt(0) != M_INI || cierre(s, 0, n) != n - 1) {
            return Message.raw(resolver(s, RESPALDO));
        }
        int j = 1;
        while (j < n - 1 && s.charAt(j) != M_ARG) {
            j++;
        }
        String clave = s.substring(1, j);
        java.util.List<Object> pares = new java.util.ArrayList<>();
        while (j < n - 1) {
            int k = j + 1;
            while (k < n - 1 && s.charAt(k) != M_VAL) {
                k++;
            }
            int v0 = Math.min(k + 1, n - 1), v1 = v0, prof = 0;
            while (v1 < n - 1) {
                char d = s.charAt(v1);
                if (d == M_INI) {
                    prof++;
                } else if (d == M_FIN) {
                    prof--;
                } else if (d == M_ARG && prof == 0) {
                    break;
                }
                v1++;
            }
            pares.add(s.substring(j + 1, Math.min(k, n - 1)));
            pares.add(s.substring(v0, v1));
            j = v1;
        }
        return t(clave, pares.toArray());
    }

    static String clave(String s) {
        if (s == null || s.length() < 2 || s.charAt(0) != M_INI) {
            return null;
        }
        int j = 1;
        while (j < s.length() && s.charAt(j) != M_ARG && s.charAt(j) != M_FIN) {
            j++;
        }
        return s.substring(1, j);
    }

    static boolean esPlantilla(String texto) {
        return texto != null && texto.indexOf(M_INI) >= 0;
    }

    static String resolver(String plantilla, String idioma) {
        if (plantilla == null || plantilla.indexOf(M_INI) < 0) {
            return plantilla;
        }
        StringBuilder out = new StringBuilder(plantilla.length());
        resolver(plantilla, 0, plantilla.length(), canon(idioma), out);
        return out.toString();
    }

    static String resolver(String plantilla, PlayerRef jugador) {
        return resolver(plantilla, jugador == null ? null : jugador.getLanguage());
    }

    static String paraMundo(String plantilla, World w) {
        return esPlantilla(plantilla) ? resolver(plantilla, idiomaMundo(w)) : plantilla;
    }

    static String es(String plantilla) {
        return resolver(plantilla, ES);
    }

    private static void resolver(String s, int a, int b, String idioma, StringBuilder out) {
        int i = a;
        while (i < b) {
            char c = s.charAt(i);
            if (c != M_INI) {
                if (c != M_ARG && c != M_VAL && c != M_FIN) {
                    out.append(c);
                }
                i++;
                continue;
            }
            int fin = cierre(s, i, b);
            if (fin < 0) {
                i++;
                continue;
            }
            int j = i + 1;
            while (j < fin && s.charAt(j) != M_ARG) {
                j++;
            }
            String clave = s.substring(i + 1, j);
            java.util.List<Object> pares = new java.util.ArrayList<>();
            while (j < fin) {
                int k = j + 1;
                while (k < fin && s.charAt(k) != M_VAL) {
                    k++;
                }
                String nombre = s.substring(j + 1, Math.min(k, fin));
                int v0 = Math.min(k + 1, fin);
                int v1 = v0;
                int prof = 0;
                while (v1 < fin) {
                    char d = s.charAt(v1);
                    if (d == M_INI) {
                        prof++;
                    } else if (d == M_FIN) {
                        prof--;
                    } else if (d == M_ARG && prof == 0) {
                        break;
                    }
                    v1++;
                }
                StringBuilder valor = new StringBuilder();
                resolver(s, v0, v1, idioma, valor);
                pares.add(nombre);
                pares.add(valor.toString());
                j = v1;
            }
            out.append(enIdioma(idioma, clave, pares.toArray()));
            i = fin + 1;
        }
    }

    private static int cierre(String s, int ini, int b) {
        int prof = 0;
        for (int i = ini; i < b; i++) {
            char c = s.charAt(i);
            if (c == M_INI) {
                prof++;
            } else if (c == M_FIN && --prof == 0) {
                return i;
            }
        }
        return -1;
    }
}

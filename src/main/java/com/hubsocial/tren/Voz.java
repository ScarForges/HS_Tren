package com.hubsocial.tren;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

final class Voz {
    private Voz() {
    }

    static final int PASO_LETRAS = 2;
    static final int PASO_MS = 100;
    static final String FIN = ".!?";

    public static final class Paso {
        public final long tMs;
        public final int hasta;
        public final char son;
        public final double semi;
        public final double vol;

        Paso(long tMs, int hasta, char son, double semi, double vol) {
            this.tMs = tMs;
            this.hasta = hasta;
            this.son = son;
            this.semi = semi;
            this.vol = vol;
        }
    }

    public static final class Plan {
        public final List<Paso> pasos;
        public final long total;

        Plan(List<Paso> pasos, long total) {
            this.pasos = pasos;
            this.total = total;
        }
    }

    static int pausa(char c) {
        switch (c) {
            case ',':
                return 160;
            case ';':
                return 200;
            case ':':
                return 260;
            case '.':
            case '!':
            case '?':
                return 320;
            default:
                return -1;
        }
    }

    static double semiVocal(char v) {
        switch (v) {
            case 'a':
                return 0.0;
            case 'e':
                return 2.0;
            case 'i':
                return 5.0;
            case 'o':
                return -2.0;
            case 'u':
                return -4.0;
            default:
                return 0.0;
        }
    }

    static char sinTilde(char c) {
        if ("áàâäã".indexOf(c) >= 0) {
            return 'a';
        }
        if ("éèêë".indexOf(c) >= 0) {
            return 'e';
        }
        if ("íìîïıİ".indexOf(c) >= 0) {
            return 'i';
        }
        if ("óòôöõ".indexOf(c) >= 0) {
            return 'o';
        }
        if ("úùûü".indexOf(c) >= 0) {
            return 'u';
        }
        return c;
    }

    static boolean alnum(char c) {
        if (Character.isLetter(c) || Character.isDigit(c)) {
            return true;
        }
        int t = Character.getType(c);
        return t == Character.OTHER_NUMBER || t == Character.LETTER_NUMBER;
    }

    static char vocal(String trozo) {
        String lo = trozo.toLowerCase(Locale.ROOT);
        for (int k = 0; k < lo.length(); k++) {
            char c = sinTilde(lo.charAt(k));
            if ("aeiou".indexOf(c) >= 0) {
                return c;
            }
        }
        return 0;
    }

    static double r2(double x) {
        return new BigDecimal(x).setScale(2, RoundingMode.HALF_EVEN).doubleValue();
    }

    public static Plan plan(String texto) {
        if (texto == null) {
            texto = "";
        }
        int n = texto.length();
        List<int[]> frases = new ArrayList<>();
        int ini = 0;
        for (int i = 0; i < n; i++) {
            char c = texto.charAt(i);
            if (FIN.indexOf(c) >= 0 && (i + 1 == n || texto.charAt(i + 1) != '.')) {
                frases.add(new int[]{ini, i + 1, c});
                ini = i + 1;
            }
        }
        if (ini < n) {
            frases.add(new int[]{ini, n, '.'});
        }
        List<Paso> pasos = new ArrayList<>();
        long t = 0;
        int i = 0;
        char previa = 'a';
        while (i < n) {
            int j = i;
            int letras = 0;
            int pausa = 0;
            while (j < n && letras < PASO_LETRAS) {
                char c = texto.charAt(j);
                j++;
                if (alnum(c)) {
                    letras++;
                } else if (pausa(c) >= 0) {
                    pausa = pausa(c);
                    while (j < n && ".!?".indexOf(texto.charAt(j)) >= 0) {
                        j++;
                        pausa = Math.min(480, pausa + 80);
                    }
                    break;
                }
            }
            String trozo = texto.substring(i, j);
            char v = vocal(trozo);
            boolean suena = false;
            for (int k = 0; k < trozo.length(); k++) {
                if (alnum(trozo.charAt(k))) {
                    suena = true;
                    break;
                }
            }
            char son = 0;
            double semi = 0.0;
            double vol = 0.0;
            if (suena) {
                double baja;
                if (v == 0) {
                    v = previa;
                    baja = -1.0;
                } else {
                    baja = 0.0;
                }
                previa = v;
                int a = 0;
                int b = n;
                char term = '.';
                for (int[] f : frases) {
                    if (f[0] <= i && i < f[1]) {
                        a = f[0];
                        b = f[1];
                        term = (char) f[2];
                        break;
                    }
                }
                double p = (double) (i - a) / (double) Math.max(1, b - a - 1);
                double cont;
                if (term == '?') {
                    cont = p < 0.7 ? 0.0 : (p - 0.7) / 0.3 * 5.0;
                } else if (term == '!') {
                    cont = 2.0 + (p > 0.8 ? 1.5 : 0.0);
                } else {
                    cont = 1.0 - 3.0 * p;
                }
                int k = pasos.size();
                double jitter = ((k * 37) % 5 - 2) * 0.4;
                semi = Math.max(-7.0, Math.min(7.0, semiVocal(v) + baja + cont + jitter));
                son = "aei".indexOf(v) >= 0 ? 'A' : 'B';
                vol = 0.9 + ((k * 13) % 3) * 0.05;
            }
            pasos.add(new Paso(t, j, son, r2(semi), r2(vol)));
            t += PASO_MS + pausa;
            i = j;
        }
        return new Plan(pasos, t);
    }

    static float pitch(double semi) {
        return (float) Math.pow(2.0, semi / 12.0);
    }
}

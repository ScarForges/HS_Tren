package com.hubsocial.tren.gancho;

final class RotulosTren {
    private static String ultCaldera;
    private static int ultCx = Integer.MIN_VALUE;

    private RotulosTren() {
    }

    static void alSegundo() {
        if (!TrenMesa.disenoParcheado) {
            return;
        }
        boolean usoCaldera = false;
        for (Mesa.Sesion s : Mesa.SESIONES.values()) {
            if (s.seguir == null || s.pr == null || s.fase == Mesa.Fase.VUELTA) {
                continue;
            }
            usoCaldera |= s.caldera;
        }
        int cx = usoCaldera ? -1 : TrenMesa.cx;
        if (cx >= 0) {
            Object encargo = Combustible.encendida ? Inventos.tren("encargoTexto") : null;
            String t = T.r(Combustible.encendida ? "hsgancho.rotulo.calderaEncendida" : "hsgancho.rotulo.calderaApagada")
                    + (encargo == null ? "" : " \n " + encargo)
                    + (Inventos.rotulo().isEmpty() ? "" : " \n " + Inventos.rotulo());
            if (!t.equals(ultCaldera) || cx != ultCx) {
                ultCaldera = t;
                ultCx = cx;
                TrenCubi.rotulo("gancho:caldera", t, cx - 1, TrenMesa.cz, 1.9);
            }
        } else if (ultCx != -1) {
            ultCx = -1;
            ultCaldera = null;
            TrenCubi.rotulo("gancho:caldera", null, 0, 0, 0);
        }
        rotulo("gancho:mapa", T.r("hsgancho.rotulo.mapa"), Mapa.activa() ? -1 : Mapa.CELDA_X, Mapa.CELDA_Z, 1.8);
        rotulo("gancho:mesatren", T.r(Yunque.hayMejora ? "hsgancho.rotulo.mejoraLista" : "hsgancho.rotulo.mesaTren"),
                Yunque.activa() ? -1 : MesaTren.CELDA_X, MesaTren.CELDA_Z, 1.7);
    }

    private static void rotulo(String clave, String texto, int x, int z, double alto) {
        TrenCubi.rotulo(clave, x < 0 ? null : texto, x, z, alto);
    }
}

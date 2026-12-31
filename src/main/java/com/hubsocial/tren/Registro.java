package com.hubsocial.tren;

import com.hypixel.hytale.logger.HytaleLogger;
import java.util.logging.Level;

final class Registro {
    static final Registro R = new Registro();
    private static final HytaleLogger H = HytaleLogger.get("OffTheRails");

    private Registro() {
    }

    void log(Level nivel, String msg) {
        H.at(nivel).log(msg);
    }

    void log(Level nivel, String msg, Throwable causa) {
        H.at(nivel).withCause(causa).log(msg);
    }

    void info(String msg) {
        log(Level.INFO, msg);
    }
}

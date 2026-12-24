package com.cameo.client.ui;

import com.cameo.common.model.GameModeType;

/** Nombres de modo para mostrar al usuario. */
final class ModeNames {
    private ModeNames() { }

    static String of(GameModeType mode) {
        if (mode == null) return "";
        return switch (mode) {
            case MATCH -> "CineMatch";
            case CINEPHILE -> "Cinephile Challenge";
            case IMPOSTOR -> "Impostor de Cine";
        };
    }
}

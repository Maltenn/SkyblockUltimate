package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.MapColors.*;

import io.github.maltenn.skyblockultimate.api.ui.ColorRef;

/** Semantic fills for the modern card. State and text use theme tones. */
final class MapPalette {
    static final ColorRef EMPTY = ColorRef.argb(0);
    static ColorRef fill(Kind kind) {
        return ColorRef.rgb(switch (kind) {
            case ENTRANCE -> 0x28735F;
            case NORMAL -> 0x795640;
            case PUZZLE -> 0x774CAC;
            case TRAP -> 0xB65A29;
            case MINIBOSS -> 0xAC852C;
            case FAIRY -> 0xBB618D;
            case BLOOD -> 0xA53648;
            case UNOPENED -> 0x35435A;
        });
    }

    /** Stands for the colour with the player's colour-blind safe colours. No letters: those are the players' classes. */
    static String symbol(Kind kind) {
        return switch (kind) {
            case PUZZLE -> "#";
            case TRAP -> "▲";
            case MINIBOSS -> "★";
            case FAIRY -> "♥";
            case BLOOD -> "☠";
            case ENTRANCE, NORMAL, UNOPENED -> "";
        };
    }

    static ColorRef door(Edge edge) {
        return switch (edge) {
            case WITHER -> ColorRef.rgb(0x080C14);
            case BLOOD -> ColorRef.rgb(0xF34D56);
            case FAIRY -> fill(Kind.FAIRY);
            default -> ColorRef.rgb(0x91ABCB);
        };
    }
}

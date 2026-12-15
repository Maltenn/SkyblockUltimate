package io.github.maltenn.skyblockultimate.core.ui;

import io.github.maltenn.skyblockultimate.api.Id;

/**
 * The server colour table (design-language.md 2.7): every {@code §} colour code in tooltip lore,
 * chat, the action bar, the tab list and the scoreboard keeps its meaning but draws in a tuned
 * value, so a tooltip never mixes our rarity names with vanilla's neon {@code #5555FF} or
 * {@code #FFFF55}, and {@code §8} stays readable on our dark surfaces. The setting
 * <em>Original server colours</em> skips the table. Hex colours sent as RGB are left alone (the
 * caller only asks for the 16 named colours).
 */
public final class ServerColors {
    private ServerColors() {
    }

    /** Where the text sits; only {@code §8} differs between them. */
    public enum Where {
        /** Tooltip boxes, the tab list sheet: {@code §8} is {@code text_muted}. */
        TOOLTIP,
        /** HUD cards (the scoreboard card): {@code §8} is {@code hud_label}. */
        HUD,
        /** The chat backing and the action bar: {@code §8} is {@code text_secondary}. */
        CHAT
    }

    /** Vanilla's values of {@code §0} to {@code §f}, in code order. */
    private static final int[] VANILLA = {
        0x000000, 0x0000AA, 0x00AA00, 0x00AAAA, 0xAA0000, 0xAA00AA, 0xFFAA00, 0xAAAAAA,
        0x555555, 0x5555FF, 0x55FF55, 0x55FFFF, 0xFF5555, 0xFF55FF, 0xFFFF55, 0xFFFFFF,
    };

    /** The token each code draws in, in code order ({@code §8} depends on {@link Where}). */
    private static final Id[] TOKENS = {
        Id.of("text_secondary"), Id.of("mc_dark_blue"), Id.of("mc_dark_green"),
        Id.of("mc_dark_aqua"), Id.of("rarity_ultimate"), Id.of("rarity_epic"),
        Id.of("rarity_legendary"), Id.of("text_secondary"), Id.of("text_muted"),
        Id.of("rarity_rare"), Id.of("rarity_uncommon"), Id.of("rarity_divine"),
        Id.of("rarity_special"), Id.of("rarity_mythic"), Id.of("mc_yellow"),
        Id.of("text"),
    };

    /** The code (0 to 15) whose vanilla value is {@code rgb}, or -1. */
    public static int code(int rgb) {
        int value = rgb & 0xFFFFFF;
        for (int i = 0; i < VANILLA.length; i++) {
            if (VANILLA[i] == value) {
                return i;
            }
        }
        return -1;
    }

    /** Vanilla's value (0xRRGGBB) of a code from 0 to 15. */
    public static int vanilla(int code) {
        return VANILLA[code];
    }

    /**
     * The tuned colour (0xRRGGBB) for a named colour whose vanilla value is {@code rgb}, or
     * {@code rgb} itself when it is not one of the 16 or the theme does not define the token
     * (the vanilla theme keeps the game's colours).
     */
    public static int map(int rgb, Theme theme, Where where) {
        int code = code(rgb);
        if (code < 0) {
            return rgb & 0xFFFFFF;
        }
        Id token = TOKENS[code];
        if (code == 8) {
            token = switch (where) {
                case TOOLTIP -> Id.of("text_muted");
                case HUD -> Id.of("hud_label");
                case CHAT -> Id.of("text_secondary");
            };
        }
        if (!theme.defines(token)) {
            return rgb & 0xFFFFFF;
        }
        return theme.color(token) & 0xFFFFFF;
    }
}

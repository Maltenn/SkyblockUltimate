package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.Locale;
import java.util.Optional;

/** SkyBlock item rarity, lowest first, with the colour the game uses for it. */
@Experimental
public enum Rarity {
    COMMON(0xFFFFFF),
    UNCOMMON(0x55FF55),
    RARE(0x5555FF),
    EPIC(0xAA00AA),
    LEGENDARY(0xFFAA00),
    MYTHIC(0xFF55FF),
    DIVINE(0x55FFFF),
    SPECIAL(0xFF5555),
    VERY_SPECIAL(0xFF5555),
    ULTIMATE(0xAA0000),
    ADMIN(0xAA0000);

    private final int rgb;

    Rarity(int rgb) {
        this.rgb = rgb;
    }

    /** 0xRRGGBB. */
    public int rgb() {
        return rgb;
    }

    /** The rarity a name in this colour code has ({@code '6'} is legendary); empty for other colours. */
    public static Optional<Rarity> ofColour(char code) {
        return Optional.ofNullable(switch (code) {
            case 'f' -> COMMON;
            case 'a' -> UNCOMMON;
            case '9' -> RARE;
            case '5' -> EPIC;
            case '6' -> LEGENDARY;
            case 'd' -> MYTHIC;
            case 'b' -> DIVINE;
            case 'c' -> SPECIAL;
            case '4' -> ULTIMATE;
            default -> null;
        });
    }

    /** {@code "VERY SPECIAL"} or {@code "very_special"} to the rarity. Hypixel's item list says SUPREME for divine. */
    public static Optional<Rarity> parse(String text) {
        try {
            String name = text.strip().toUpperCase(Locale.ROOT).replace(' ', '_');
            return Optional.of(name.equals("SUPREME") ? DIVINE : valueOf(name));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    /** As the game writes it, {@code "VERY SPECIAL"}. */
    public String display() {
        return name().replace('_', ' ');
    }
}

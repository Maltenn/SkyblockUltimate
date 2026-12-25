package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** The strong mob that keeps coming back in each slayer area. Needs no quest and no summoning. */
enum AreaMiniboss {
    GOLDEN_GHOUL("Golden Ghoul"),
    OLD_WOLF("Old Wolf"),
    SOUL_OF_THE_ALPHA("Soul of the Alpha"),
    VOIDLING_EXTREMIST("Voidling Extremist"),
    MILLENNIA_AGED_BLAZE("Millennia-Aged Blaze");

    /** Source: SkyHanni AreaMiniBossFeatures.kt; Golden Ghoul and Voidling Extremist also in our live recordings; OBSERVED */
    static final TextPattern NAME = TextPattern.of("mob.combat.area_miniboss",
            "Golden Ghoul|Old Wolf|Soul of the Alpha|Voidling Extremist|Millennia-Aged Blaze",
            "Golden Ghoul", "Old Wolf", "Soul of the Alpha", "Voidling Extremist", "Millennia-Aged Blaze");

    final String shown;

    AreaMiniboss(String shown) {
        this.shown = shown;
    }

    String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** By a mob's name, also a corrupted or runic one. */
    static Optional<AreaMiniboss> of(String mob) {
        var plain = exact(mob);
        if (plain.isPresent()) return plain;
        for (TextPattern prefix : List.of(SpecialPatterns.CORRUPTED, HighlightPatterns.MODIFIER)) {
            var match = prefix.compiled().matcher(mob);
            if (match.matches()) return exact(match.group("name"));
        }
        return Optional.empty();
    }

    private static Optional<AreaMiniboss> exact(String mob) {
        if (!NAME.compiled().matcher(mob).matches()) return Optional.empty();
        for (var kind : values()) {
            if (kind.shown.equals(mob)) return Optional.of(kind);
        }
        return Optional.empty();
    }
}

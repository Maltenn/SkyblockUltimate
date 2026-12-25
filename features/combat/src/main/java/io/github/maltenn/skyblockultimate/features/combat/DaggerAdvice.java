package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;

/** Decides from observed item data only. A missing mode never implies a successful flip. */
final class DaggerAdvice {
    /**
     * Source: SkyHanni BlazeSlayerDaggerHelper.kt readFromInventory ("§7Attuned: " lore line); lore lines
     * "§7Attuned: §8Ashen" and "§7Attuned: §fSpirit" in the Skysoft item list; OBSERVED
     */
    static final TextPattern ATTUNED = TextPattern.of("item.combat.dagger_attuned",
            "(?i).*\\bAttuned: (?<attunement>Ashen|Auric|Spirit|Crystal)\\b.*", "Attuned: Spirit", "Attuned: Ashen");

    enum Attunement {
        /** The game writes Ashen in dark grey, which is lost against the isle's ground: ours is lighter. */
        ASHEN(DaggerLine.FIREDUST, 0xFF8A8A8A), AURIC(DaggerLine.FIREDUST, 0xFFFFFF55),
        SPIRIT(DaggerLine.TWILIGHT, 0xFFFFFFFF), CRYSTAL(DaggerLine.TWILIGHT, 0xFF55FFFF);

        final DaggerLine line;
        final int argb;

        Attunement(DaggerLine line, int argb) {
            this.line = line;
            this.argb = argb;
        }

        String key() {
            return name().toLowerCase(Locale.ROOT);
        }

        String label() {
            return name().charAt(0) + key().substring(1);
        }

        /** Close to the colour of the word above the boss, but Ashen light enough to see in the dark. */
        int color() {
            return switch (this) {
                case ASHEN -> 0xFF8C8C8C;
                case AURIC -> 0xFFFFD84A;
                case SPIRIT -> 0xFFFFFFFF;
                case CRYSTAL -> 0xFF55FFFF;
            };
        }

        Attunement other() {
            return switch (this) {
                case ASHEN -> AURIC;
                case AURIC -> ASHEN;
                case SPIRIT -> CRYSTAL;
                case CRYSTAL -> SPIRIT;
            };
        }
    }

    record Tier(String id, String name) {}

    enum DaggerLine {
        FIREDUST(new Tier("FIREDUST_DAGGER", "Firedust"), new Tier("BURSTFIRE_DAGGER", "Kindlebane"),
                new Tier("HEARTFIRE_DAGGER", "Pyrochaos")),
        TWILIGHT(new Tier("MAWDUST_DAGGER", "Twilight"), new Tier("BURSTMAW_DAGGER", "Mawdredge"),
                new Tier("HEARTMAW_DAGGER", "Deathripper"));

        final List<Tier> tiers;

        DaggerLine(Tier... tiers) {
            this.tiers = List.of(tiers);
        }

        static DaggerLine of(String id) {
            for (DaggerLine line : values()) {
                for (Tier tier : line.tiers) {
                    if (tier.id().equals(id)) {
                        return line;
                    }
                }
            }
            return null;
        }
    }

    record Dagger(DaggerLine line, String name, Attunement mode) {}

    static Dagger held(SkyblockItem item) {
        DaggerLine line = item == null ? null : DaggerLine.of(item.id());
        return line == null ? null : new Dagger(line, item.name(), mode(item));
    }

    static Attunement mode(SkyblockItem item) {
        for (String text : item.lore()) {
            Matcher match = ATTUNED.compiled().matcher(text.strip());
            if (match.matches()) {
                Attunement mode = Attunement.valueOf(match.group("attunement").toUpperCase(Locale.ROOT));
                return mode.line == DaggerLine.of(item.id()) ? mode : null;
            }
        }
        return null;
    }

    record Advice(String action, String text) {
        static Tone tone(String action) {
            return switch (action) {
                case "hit" -> Tone.SUCCESS;
                case "missing" -> Tone.DANGER;
                case "wait" -> Tone.INFO;
                default -> Tone.WARNING;
            };
        }
    }

    /** A null need means immune. A null dagger or mode means absent or unreadable. */
    static Advice advise(Attunement need, Long hits, Dagger held, Dagger best) {
        if (need == null) {
            return new Advice("wait", "Immune");
        }
        if (held != null && held.line() == need.line) {
            if (held.mode() == need) {
                return new Advice("hit", hits != null && hits <= 2 ? "Hit · next soon" : "Hit");
            }
            return new Advice("switch", held.mode() == null ? need.line.tiers.getFirst().name()
                    : "Right-click: " + need.label());
        }
        if (best == null || best.line() != need.line) {
            return new Advice("missing", "No " + need.label() + " dagger");
        }
        String flip = best.mode() != null && best.mode() != need ? " then right-click" : "";
        return new Advice("swap", best.name() + " · " + need.label() + flip);
    }
}

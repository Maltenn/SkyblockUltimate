package io.github.maltenn.skyblockultimate.features.mining;

import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;

/** Keep the player's actual roll (including its numbers) separate from the key used by rules. */
final class SkyMallBuff {
    private SkyMallBuff() {}

    enum Kind {
        SPEED("Mining Speed"), FORTUNE("Mining Fortune"), POWDER("Powder"),
        COOLDOWN("Ability cooldown"), GOBLINS("Goblins"), TITANIUM("Titanium"), UNKNOWN("Unknown");

        final String fallback;

        Kind(String fallback) {
            this.fallback = fallback;
        }

        String key() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    static Kind classify(String text) {
        String words = text.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
        var match = MiningPatterns.BUFF_KIND.compiled().matcher(words);
        if (!match.matches()) return Kind.UNKNOWN;
        return switch (match.group("kind")) {
            case "goblin" -> Kind.GOBLINS;
            case "titanium" -> Kind.TITANIUM;
            case "cooldown" -> Kind.COOLDOWN;
            case "powder" -> Kind.POWDER;
            case "mining fortune" -> Kind.FORTUNE;
            case "mining speed" -> Kind.SPEED;
            default -> Kind.UNKNOWN;
        };
    }

    static String label(String text) {
        String tidy = text.strip().replaceAll("\\s+", " ").replaceFirst("(?i)^Gain ", "")
                .replaceFirst("(?i) chance to find ", " ").replaceFirst("\\.$", "").strip();
        if (tidy.length() <= 32) return tidy;
        int end = Character.isHighSurrogate(tidy.charAt(30)) ? 30 : 31;
        return tidy.substring(0, end).stripTrailing() + "…";
    }

    static Set<Kind> parseList(String list) {
        var kinds = EnumSet.noneOf(Kind.class);
        if (list != null) {
            for (String key : list.split("[,\\s]+")) {
                for (Kind kind : Kind.values()) {
                    if (kind.key().equalsIgnoreCase(key)) kinds.add(kind);
                }
            }
        }
        return kinds;
    }
}

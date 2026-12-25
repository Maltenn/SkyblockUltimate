package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.*;

final class RodParts {
    // Source: Skyblocker StackingEnchantProgressTooltip.java, Feesh ExpertiseTooltip.kt (15,000 max); same ladder as features/items EnchantTable
    private static final int[] THRESHOLDS = {0, 50, 100, 250, 500, 1000, 2500, 5500, 10000, 15000};
    static final int MAX = THRESHOLDS[THRESHOLDS.length - 1];
    private static final List<String> LEVELS = List.of("I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X");

    private RodParts() {}

    enum Slot { HOOK, LINE, SINKER }
    record Part(Slot slot, String id, String name) {}
    record Reading(Map<Slot, Optional<Part>> parts, OptionalInt expertiseLevel, OptionalLong expertiseKills) {}
    record Block(int from, int to, List<Integer> partLines) {}

    static Optional<Reading> read(SkyblockItem item) {
        if (!BaitReadings.rod(item) || RodKind.of(Optional.of(item), TextPattern::compiled) == RodKind.Kind.SKIP)
            return Optional.empty();

        var parts = new EnumMap<Slot, Optional<Part>>(Slot.class);
        for (Slot slot : Slot.values()) {
            Object data = item.attribute(slot.name().toLowerCase(Locale.ROOT)).orElse(null);
            if (data instanceof Map<?, ?> map && map.get("part") instanceof String raw && !raw.isBlank()) {
                String id = raw.strip().toUpperCase(Locale.ROOT);
                var name = new StringJoiner(" ");
                for (String word : id.split("_")) {
                    if (!word.isEmpty()) name.add(word.substring(0, 1) + word.substring(1).toLowerCase(Locale.ROOT));
                }
                if (name.length() > 0) parts.put(slot, Optional.of(new Part(slot, id, name.toString())));
            }
        }
        for (String line : item.lore()) {
            if (parts.size() == 3) break;
            var match = RodPartPatterns.PART.compiled().matcher(line.strip());
            if (!match.matches()) continue;
            String name = match.group("name");
            String type = match.group(name == null ? "empty" : "type");
            Slot slot = Slot.valueOf(type.toUpperCase(Locale.ROOT));
            parts.putIfAbsent(slot, name == null ? Optional.empty() : Optional.of(new Part(slot, "", name.strip())));
        }
        if (parts.isEmpty()) return Optional.empty();
        for (Slot slot : Slot.values()) parts.putIfAbsent(slot, Optional.empty());
        int level = item.enchantments().getOrDefault("expertise", 0);
        return Optional.of(new Reading(Map.copyOf(parts), level > 0 ? OptionalInt.of(level) : OptionalInt.empty(),
                level > 0 ? OptionalLong.of(item.number("expertise_kills").map(Number::longValue).orElse(0L))
                        : OptionalLong.empty()));
    }

    static String label(Part part) {
        String word = part.name().split(" ", 2)[0];
        return word.substring(0, Math.min(4, word.length()));
    }

    /** Two letters where parts of the same kind share the first one: Speedy and Shredded, Sponge and Stingy. */
    private static String initial(Part part) {
        return part.name().substring(0, part.name().matches("(?:Speedy|Shredded|Sponge|Stingy)\\b.*") ? 2 : 1);
    }

    static String initials(Reading reading) {
        var text = new StringBuilder();
        for (Slot slot : Slot.values()) {
            text.append(reading.parts().get(slot).map(RodParts::initial).orElse("-"));
        }
        return text.toString().equals("---") ? "" : text.toString();
    }

    static Optional<Block> block(List<String> lore) {
        var lines = new ArrayList<Integer>();
        for (int i = 0; i < lore.size(); i++) {
            if (RodPartPatterns.PART.compiled().matcher(lore.get(i).strip()).matches()) lines.add(i);
        }
        if (lines.isEmpty()) return Optional.empty();
        int from = lines.getFirst();
        int to = lines.getLast() + 1;
        for (int i = to; i < lore.size(); i++) {
            if (lore.get(i).isBlank()) {
                to = i;
                break;
            }
        }
        if (to - from > 40 || lore.subList(from, to).stream().anyMatch(BaitReadings.ROD.compiled().asMatchPredicate()))
            return Optional.empty();
        return Optional.of(new Block(from, to, List.copyOf(lines)));
    }

    static boolean maxed(int level, long kills) {
        return level >= THRESHOLDS.length || kills >= MAX;
    }

    static String expertiseLine(int level, long kills) {
        if (maxed(level, kills)) return String.format(Locale.US, "Expertise maxed · %,d kills", kills);
        String text = String.format(Locale.US, "Expertise %,d/%,d kills to max", kills, MAX);
        if (level >= THRESHOLDS.length - 1) return text;
        return text + String.format(Locale.US, " · next %s at %,d", LEVELS.get(level), THRESHOLDS[level]);
    }
}

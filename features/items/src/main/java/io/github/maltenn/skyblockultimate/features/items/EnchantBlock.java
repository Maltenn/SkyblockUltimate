package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.ProductNames;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.*;
import java.util.stream.Stream;

record EnchantBlock(int from, int to, List<Entry> entries, boolean packed) {
    // The comma in a number is never followed by a space.
    private static final String ENTRY_REGEX = "([A-Za-z][A-Za-z'-]*(?: [A-Za-z'-]+)*) "
            + "(X(?:II?)?|IX|IV|VI{0,3}|I{1,3}|[0-9]{1,4})"
            + "(?: ([0-9]+(?:,[0-9]{3})*(?:[.][0-9]+)?[kKmMbB]?))?";
    /** Source: SkyHanni EnchantParser.kt; OBSERVED */
    static final TextPattern ENTRY = TextPattern.of("items.enchant_entry", ENTRY_REGEX,
            "Toxophilite VIII 2.1M", "Cultivating VII 1,625,381",
            "Sharpness VI", "Ultimate Wise V", "Bane of Arthropods 7", "Compact VII 152,004",
            "Champion IV 612.3k", "Bobbin' Time III", "Triple-Strike V");
    /** Source: SkyHanni EnchantParser.kt; OBSERVED */
    static final TextPattern LINE = TextPattern.of("items.enchant_line",
            ENTRY_REGEX + "(?:, " + ENTRY_REGEX + ")*,?",
            "Ultimate Wise V, Champion X, Cleave V", "Fatal Tempo I, Chance IV, Cubism V",
            "Drain IV, Ender Slayer VI, Execute V", "Toxophilite VIII 2.1M", "Cultivating VII 1,625,381",
            "Ultimate Wise V, Champion VI, Cleave V", "Critical VI, Ender Slayer VI, Execute V", "Sharpness VII");

    record Entry(String name, int level, String levelText, String count, String id, int line,
                 List<Integer> descriptions) {
        String label() { return name + " " + levelText; }
    }

    static int level(String numeral) {
        if (Character.isDigit(numeral.charAt(0))) return Integer.parseInt(numeral);
        for (int level = 1; level <= 12; level++) {
            if (Format.roman(level).equals(numeral)) return level;
        }
        return -1;
    }

    static Optional<EnchantBlock> find(List<String> lore, Map<String, Integer> enchants) {
        if (enchants.isEmpty()) return Optional.empty();
        List<Entry> candidates = new ArrayList<>();
        Set<String> unused = new HashSet<>(enchants.keySet());
        // Reserve exact matches before matching legacy names by level.
        for (int i = 0; i < lore.size() - 1; i++) {
            String text = lore.get(i);
            if (text.isBlank() || !LINE.compiled().matcher(text).matches()) continue;
            if (text.endsWith(",")) text = text.substring(0, text.length() - 1);
            for (String part : text.split(", ")) {
                var match = ENTRY.compiled().matcher(part);
                if (!match.matches()) return Optional.empty();
                String name = match.group(1);
                String key = name.toLowerCase(Locale.ROOT).replace("'", "").replace(' ', '_').replace('-', '_');
                // Drain is kept as syphon, Looting as looting_new, Prosecute as PROSECUTE and Karma as Karma.
                if (!enchants.containsKey(key)) key = Stream.of(ProductNames.enchantment(name),
                                key.toUpperCase(Locale.ROOT), name)
                        .filter(enchants::containsKey).findFirst().orElse("ultimate_" + key);
                String id = enchants.containsKey(key) ? key : "";
                unused.remove(id);
                String numeral = match.group(2);
                int level = level(numeral);
                candidates.add(new Entry(name, level, numeral, Objects.toString(match.group(3), ""),
                        id, i, List.of()));
            }
        }
        int from = -1;
        int to = -1;
        boolean packed = false;
        List<Entry> entries = new ArrayList<>();
        for (int i = 0; i < candidates.size(); i++) {
            Entry e = candidates.get(i);
            if (from >= 0 && e.line >= to) break;
            String id = e.id;
            if (id.isEmpty()) {
                var matches = unused.stream().filter(key -> enchants.get(key) == e.level).limit(2).toList();
                if (matches.size() == 1) {
                    id = matches.getFirst();
                    unused.remove(id);
                }
            }
            if (from < 0) {
                if (id.isEmpty()) continue;
                from = e.line;
                to = from + 1;
                while (to < lore.size() - 1 && !lore.get(to).isBlank() && to - from <= 60) to++;
                if (to - from > 60 || !lore.get(to).isBlank()) return Optional.empty();
                // Include unresolved entries preceding the first match on the same packed line.
                int first = i;
                while (first > 0 && candidates.get(first - 1).line == from) first--;
                entries.addAll(candidates.subList(first, i));
            }
            int next = i + 1 < candidates.size() ? Math.min(to, candidates.get(i + 1).line) : to;
            packed |= next == e.line || (!entries.isEmpty() && entries.getLast().line == e.line);
            entries.add(new Entry(e.name, e.level, e.levelText, e.count, id, e.line,
                    java.util.stream.IntStream.range(e.line + 1, next).boxed().toList()));
        }
        return entries.isEmpty() ? Optional.empty() : Optional.of(new EnchantBlock(from, to, List.copyOf(entries), packed));
    }
}

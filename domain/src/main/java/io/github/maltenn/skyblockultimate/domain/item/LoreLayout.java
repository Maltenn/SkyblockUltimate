package io.github.maltenn.skyblockultimate.domain.item;

import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.function.Function;
import java.util.function.IntPredicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * An item's lore as ordered sections for our tooltip. Sections hold line numbers, never copies of
 * the text, and every line of the lore is in exactly one section, in the game's order. The one
 * exception is the rarity line, which the tooltip shows under the name ({@link #rarityLine}).
 *
 * @param rarityLine number of the rarity line, or empty when the text is not an item's
 * @param type the item type from that line ({@code DUNGEON SWORD}), or empty
 */
public record LoreLayout(OptionalInt rarityLine, Optional<Rarity> rarity, String type, List<Section> sections) {
    /** The rarity line is one of the last lines; only the menu's and the game's own lines follow it. */
    private static final int RARITY_SEARCH = 14;

    public enum Kind {
        /** Plain lines. */
        TEXT,
        /** Statistics, one per line. */
        STATS,
        /** The row of gem slots. */
        GEMS,
        /** Enchantments our own lore layout marked. */
        ENCHANTS,
        /** An ability or a set bonus with its description: {@link Section#title}. */
        ABILITY,
        /** A fuel tank or a pet's level progress: {@link Section#fraction}. */
        PROGRESS,
        /** An empty line. */
        GAP,
        /** A drawn rule. */
        RULE
    }

    /**
     * Lines {@code from} (inclusive) to {@code to} (exclusive).
     *
     * @param title an ability's or bonus's name, or empty
     * @param side what belongs beside the title: the click, the mana, the cooldown or the pieces worn
     * @param costs line numbers inside the section that {@code side} already says
     * @param fraction how full a progress section is, 0 to 1, or -1
     */
    public record Section(Kind kind, int from, int to, String title, String side, List<Integer> costs, double fraction) {
        public Section {
            costs = List.copyOf(costs);
        }

        static Section of(Kind kind, int from, int to) {
            return new Section(kind, from, to, "", "", List.of(), -1);
        }
    }

    /** A name without its star marks: {@code Hyperion ✪✪✪✪✪➎} is five stars and five master stars. */
    public record Name(String text, int stars, int masterStars) {
    }

    public static Name name(String name, Function<TextPattern, Pattern> patterns) {
        Matcher matcher = patterns.apply(LorePatterns.NAME_STARS).matcher(name.strip());
        if (!matcher.matches()) {
            return new Name(name, 0, 0);
        }
        String master = matcher.group("master");
        return new Name(matcher.group("name"), matcher.group("stars").length(),
                master == null ? 0 : master.charAt(0) - '➊' + 1);
    }

    /**
     * @param lines the lines under the name, without colour codes
     * @param enchant whether a line was marked as enchantments
     */
    public static LoreLayout of(List<String> lines, IntPredicate enchant, Function<TextPattern, Pattern> patterns) {
        return new Reader(lines, enchant, patterns).read();
    }

    private record Reader(List<String> lines, IntPredicate enchant, Function<TextPattern, Pattern> patterns) {
        LoreLayout read() {
            int rarity = -1;
            Matcher found = null;
            for (int i = lines.size() - 1, seen = 0; i >= 0 && seen < RARITY_SEARCH && rarity < 0; i--) {
                if (text(i).isEmpty()) continue;
                seen++;
                found = match(ItemReader.RARITY_LINE, i);
                if (found != null) rarity = i;
            }
            List<Section> sections = new ArrayList<>();
            int i = 0;
            while (i < lines.size()) {
                if (i == rarity) {
                    i++;
                    continue;
                }
                Section next = section(i, rarity);
                sections.add(next);
                i = next.to();
            }
            return new LoreLayout(rarity < 0 ? OptionalInt.empty() : OptionalInt.of(rarity),
                    rarity < 0 ? Optional.empty() : Rarity.parse(found.group("rarity")),
                    rarity < 0 || found.group("type") == null ? "" : found.group("type").strip(), List.copyOf(sections));
        }

        private Section section(int i, int rarity) {
            if (text(i).isEmpty()) {
                return Section.of(Kind.GAP, i, i + 1);
            }
            if (enchant.test(i)) {
                int to = i + 1;
                while (to < lines.size() && to != rarity && enchant.test(to)) to++;
                return Section.of(Kind.ENCHANTS, i, to);
            }
            if (stat(i)) {
                int to = i + 1;
                while (to < lines.size() && to != rarity && stat(to)) to++;
                return Section.of(Kind.STATS, i, to);
            }
            if (match(LorePatterns.GEM_SLOTS, i) != null) {
                return Section.of(Kind.GEMS, i, i + 1);
            }
            if (match(LorePatterns.SEPARATOR, i) != null) {
                return Section.of(Kind.RULE, i, i + 1);
            }
            Matcher title = match(LorePatterns.ABILITY, i);
            if (title != null) {
                return ability(i, rarity, title.group("name"), title.group("key"));
            }
            title = match(LorePatterns.SET_BONUS, i);
            if (title != null) {
                String worn = title.group("worn") == null ? ""
                        : title.group("worn") + "/" + title.group("total") + " worn";
                return new Section(Kind.ABILITY, i, paragraph(i, rarity), title.group("name"), worn, List.of(), -1);
            }
            Section progress = progress(i, rarity);
            if (progress != null) {
                return progress;
            }
            int to = i + 1;
            while (to < lines.size() && to != rarity && plain(to)) to++;
            return Section.of(Kind.TEXT, i, to);
        }

        private Section ability(int i, int rarity, String name, String key) {
            int to = paragraph(i, rarity);
            List<String> side = new ArrayList<>();
            List<Integer> costs = new ArrayList<>();
            if (key != null) {
                side.add(key.equals("RIGHT CLICK") ? "RIGHT" : key.equals("LEFT CLICK") ? "LEFT" : key);
            }
            for (int line = i + 1; line < to; line++) {
                Matcher mana = match(LorePatterns.MANA_COST, line);
                if (mana != null) {
                    side.add(mana.group("mana") + " Mana");
                    costs.add(line);
                    continue;
                }
                Matcher cooldown = match(LorePatterns.COOLDOWN, line);
                if (cooldown != null) {
                    side.add(cooldown.group("seconds") + "s");
                    costs.add(line);
                }
            }
            return new Section(Kind.ABILITY, i, to, name, String.join(" · ", side), costs, -1);
        }

        private Section progress(int i, int rarity) {
            Matcher fuel = match(LorePatterns.FUEL, i);
            if (fuel != null) {
                double max = amount(fuel.group("max") + fuel.group("unit"));
                return new Section(Kind.PROGRESS, i, i + 1, "", "", List.of(),
                        max <= 0 ? 0 : Math.clamp(amount(fuel.group("current")) / max, 0, 1));
            }
            Matcher pet = match(LorePatterns.PET_PROGRESS, i);
            boolean full = pet == null && match(LorePatterns.PET_MAX, i) != null;
            if (pet == null && !full) {
                return null;
            }
            int to = i + 1;
            if (to < lines.size() && to != rarity && match(LorePatterns.PET_XP, to) != null) to++;
            return new Section(Kind.PROGRESS, i, to, "", "", List.of(),
                    full ? 1 : Math.clamp(Double.parseDouble(pet.group("percent")) / 100, 0, 1));
        }

        /** Where the paragraph that starts at {@code i} ends: at an empty, marked or ruled line or the rarity. */
        private int paragraph(int i, int rarity) {
            int to = i + 1;
            while (to < lines.size() && to != rarity && !text(to).isEmpty() && !enchant.test(to)
                    && match(LorePatterns.ABILITY, to) == null && match(LorePatterns.SET_BONUS, to) == null
                    && match(LorePatterns.SEPARATOR, to) == null) {
                to++;
            }
            return to;
        }

        private boolean plain(int i) {
            return !text(i).isEmpty() && !enchant.test(i) && !stat(i) && match(LorePatterns.GEM_SLOTS, i) == null
                    && match(LorePatterns.ABILITY, i) == null && match(LorePatterns.SET_BONUS, i) == null
                    && match(LorePatterns.SEPARATOR, i) == null && match(LorePatterns.FUEL, i) == null
                    && match(LorePatterns.PET_PROGRESS, i) == null && match(LorePatterns.PET_MAX, i) == null;
        }

        private boolean stat(int i) {
            return match(LorePatterns.STAT, i) != null || match(LorePatterns.GEAR_SCORE, i) != null;
        }

        private Matcher match(TextPattern pattern, int i) {
            Matcher matcher = patterns.apply(pattern).matcher(text(i));
            return matcher.matches() ? matcher : null;
        }

        private String text(int i) {
            return lines.get(i).strip();
        }
    }

    /** {@code 10k} is 10,000; {@code 5,395} is 5,395. */
    private static double amount(String text) {
        String digits = text.replace(",", "");
        char unit = digits.isEmpty() ? '0' : Character.toLowerCase(digits.charAt(digits.length() - 1));
        double scale = unit == 'k' ? 1_000 : unit == 'm' ? 1_000_000 : 1;
        try {
            return Double.parseDouble(scale == 1 ? digits : digits.substring(0, digits.length() - 1)) * scale;
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}

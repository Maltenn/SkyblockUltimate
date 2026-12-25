package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.TuningPatterns.*;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.*;
import java.util.regex.Matcher;

final class TuningReading {
    private TuningReading() {}

    record Stat(String key, String name, String icon, OptionalLong points, OptionalDouble bonus) {}
    record TemplateLine(String key, String name, OptionalLong points) {}
    record Template(int slot, boolean selected, List<TemplateLine> lines) {}

    // Keep the source and actual Load slots even when a block has no readable lines.
    record Reading(Map<String, Stat> stats, OptionalLong unassigned, List<Template> templates,
                   Map<String, Double> current, boolean statsMenu, Set<Integer> loads, Map<String, Stat> rounded) {}

    static String key(String name) {
        return name.toLowerCase(Locale.ROOT).replaceAll("^[^a-z]+|[^a-z]+$", "").replaceAll("[^a-z]+", "_");
    }

    static boolean matches(TextPattern pattern, String text) {
        return pattern.compiled().matcher(text.strip()).matches();
    }

    static Optional<Matcher> find(MenuItem item, TextPattern pattern) {
        for (String line : item.lore()) {
            Matcher match = pattern.compiled().matcher(line.strip());
            if (match.matches()) return Optional.of(match);
        }
        return Optional.empty();
    }

    private static OptionalLong points(String text) {
        try {
            return OptionalLong.of(Long.parseLong(text.replace(",", "")));
        } catch (NumberFormatException ignored) {
            return OptionalLong.empty();
        }
    }

    private static OptionalDouble amount(String text) {
        try {
            double value = Double.parseDouble(text.replace(",", ""));
            if (Double.isFinite(value)) return OptionalDouble.of(value);
        } catch (NumberFormatException ignored) {
            // A malformed amount must not turn into a zero bonus.
        }
        return OptionalDouble.empty();
    }

    private static OptionalLong firstNumber(String text) {
        int start = 0;
        while (start < text.length() && !Character.isDigit(text.charAt(start))) start++;
        int end = start;
        while (end < text.length() && (Character.isDigit(text.charAt(end)) || text.charAt(end) == ',')) end++;
        return start == end ? OptionalLong.empty() : points(text.substring(start, end));
    }

    private static List<TemplateLine> lines(MenuItem item) {
        List<TemplateLine> result = new ArrayList<>();
        boolean loading = false;
        for (String line : item.lore()) {
            if (!loading) {
                loading = matches(TEMPLATE_LOADING, line);
                continue;
            }
            if (line.isBlank()) break;
            Matcher match = TEMPLATE_LINE.compiled().matcher(line.strip());
            if (match.matches()) {
                String name = match.group("name");
                result.add(new TemplateLine(key(name), name, firstNumber(match.group("rest"))));
            }
        }
        return List.copyOf(result);
    }

    static Optional<Reading> read(Menu menu) {
        boolean tuning = menu.type().equals("stats_tuning");
        if (menu.items().isEmpty() || (!tuning && !menu.type().equals("thaumaturgy")
                && !menu.type().equals("loadouts"))) return Optional.empty();
        Map<String, Stat> stats = new TreeMap<>();
        Map<String, Stat> rounded = new TreeMap<>();
        Map<String, Double> current = new TreeMap<>();
        List<Template> templates = new ArrayList<>();
        Set<Integer> loads = new HashSet<>();
        OptionalLong free = OptionalLong.empty();
        boolean found = false;
        for (MenuItem item : menu.items()) {
            if (matches(BUTTON, item.name())) {
                free = find(item, SlotLabelPatterns.TUNING_UNASSIGNED)
                        .map(m -> points(m.group("points"))).orElseGet(OptionalLong::empty);
            }
            if (!tuning) {
                if (found) continue;
                for (String line : item.lore()) {
                    if (!found) {
                        found = matches(YOUR_TUNING, line);
                        continue;
                    }
                    Matcher m = TUNING_LINE.compiled().matcher(line.strip());
                    if (!m.matches()) break;
                    String name = m.group("name");
                    var bonus = amount(m.group("amount"));
                    if (bonus.isEmpty()) break;
                    current.put(key(name), bonus.getAsDouble());
                    rounded.put(key(name), new Stat(key(name), name, Objects.requireNonNullElse(m.group("icon"), ""), OptionalLong.empty(), bonus));
                }
                continue;
            }
            boolean load = matches(LOAD_BUTTON, item.name());
            boolean selected = find(item, TEMPLATE_SELECTED).isPresent();
            if (load) loads.add(item.slot());
            if (load || selected) templates.add(new Template(item.slot(), selected, load ? lines(item) : List.of()));
            Matcher title = STAT_NAME.compiled().matcher(item.name().strip());
            if (!title.matches()) continue;
            var count = find(item, SlotLabelPatterns.TUNING_STAT);
            var bonus = find(item, STAT_BONUS);
            if (count.isEmpty() && bonus.isEmpty()) continue;
            String name = title.group("name");
            stats.put(key(name), new Stat(key(name), name, Objects.requireNonNullElse(title.group("icon"), ""),
                    count.map(m -> points(m.group("points"))).orElseGet(OptionalLong::empty),
                    bonus.map(m -> amount(m.group("bonus"))).orElseGet(OptionalDouble::empty)));
        }
        return Optional.of(new Reading(stats, free, templates, current, tuning, loads, rounded));
    }

    /** The template a loadout's own page uses, and what it gives: "+334 Intelligence". */
    static Optional<Map.Entry<Integer, List<String>>> loadout(Menu menu) {
        for (MenuItem item : menu.items()) {
            if (item.slot() >= menu.slots() || !matches(LOADOUT_BUTTON, item.name())) continue;
            var number = find(item, LOADOUT_CURRENT);
            if (number.isEmpty()) return Optional.empty();
            List<String> lines = new ArrayList<>();
            for (String line : item.lore()) {
                Matcher stat = TUNING_LINE.compiled().matcher(line.strip());
                if (stat.matches()) lines.add("+" + stat.group("amount") + " " + stat.group("name").strip());
            }
            return lines.isEmpty() ? Optional.empty()
                    : Optional.of(Map.entry(Integer.valueOf(number.get().group("number")), List.copyOf(lines)));
        }
        return Optional.empty();
    }
}

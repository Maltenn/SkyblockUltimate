package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.skyblock.PetPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;

/**
 * The rules on the Autopet page, as it was last shown.
 *
 * @param used how many rules the page says there are; the list can hold fewer
 * @param limit how many the player bought
 */
record AutopetRules(List<Rule> rules, int used, int limit) {
    /**
     * @param pet empty when its line could not be read
     * @param trigger Hypixel's own words
     * @param open it has exceptions, or a line we do not know: nobody can say when it fires
     * @param never its exceptions leave no island over
     */
    record Rule(int number, boolean off, String pet, String trigger, boolean open, boolean never) {
        /** Whether a recording has this trigger. */
        boolean known() {
            return List.of(AutopetPatterns.HOOK, AutopetPatterns.ENTER, AutopetPatterns.QUEST, AutopetPatterns.BOSS).stream()
                    .anyMatch(pattern -> is(pattern, trigger));
        }

        /** Whether it should have swapped by the time {@link PetCheck} speaks about this activity. */
        boolean startsWith(String activity) {
            return switch (activity) {
                case "Fishing" -> is(AutopetPatterns.HOOK, trigger);
                case "Slayer" -> is(AutopetPatterns.QUEST, trigger);
                default -> false;
            };
        }
    }

    /**
     * Islands a player can be on one at a time. Glacite Tunnels is not here: it lies in the Dwarven Mines, so "not in"
     * both can be true at once.
     */
    private static final Set<String> ISLANDS = Set.of("hub", "private island", "garden", "park", "galatea", "torrhus canyon",
            "farming islands", "gold mine", "deep caverns", "dwarven mines", "crystal hollows", "spider's den", "end",
            "crimson isle", "backwater bayou", "lotus atoll", "jerry's workshop", "rift", "dungeon hub");

    AutopetRules {
        rules = List.copyOf(rules);
    }

    /** Every rule is here, with a pet we could read. */
    boolean complete() {
        return rules.size() == used && rules.stream().noneMatch(rule -> rule.pet().isEmpty());
    }

    /** Empty for every other menu, also for the page that edits one rule. */
    static Optional<AutopetRules> read(Menu menu) {
        if (!menu.title().contains("Autopet") || !is(AutopetPatterns.TITLE, menu.title().strip())) return Optional.empty();
        var rules = new ArrayList<Rule>();
        int used = -1, limit = 0;
        for (var item : menu.items()) {
            for (String raw : item.lore()) {
                Matcher count = AutopetPatterns.USED.compiled().matcher(raw.strip());
                if (!count.matches()) continue;
                used = Integer.parseInt(count.group("used"));
                limit = Integer.parseInt(count.group("limit"));
            }
            rule(item).ifPresent(rules::add);
        }
        return used < 0 ? Optional.empty() : Optional.of(new AutopetRules(rules, used, limit));
    }

    private static Optional<Rule> rule(MenuItem item) {
        int number = 0;
        boolean off = false, open = false, except = false;
        String pet = "", trigger = "";
        Set<String> in = new HashSet<>(), out = new HashSet<>();
        var lines = item.lore().stream().map(String::strip).toList();
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            if (line.isEmpty() || is(AutopetPatterns.EDIT, line) || is(AutopetPatterns.HELD, line)) continue;
            Matcher head = AutopetPatterns.NUMBER.compiled().matcher(line);
            Matcher equip = AutopetPatterns.EQUIP.compiled().matcher(line);
            if (head.matches()) {
                number = Integer.parseInt(head.group("number"));
            } else if (is(AutopetPatterns.OFF, line)) {
                off = true;
            } else if (is(AutopetPatterns.WHEN, line)) {
                var words = new ArrayList<String>();
                while (i + 1 < lines.size() && !is(AutopetPatterns.EQUIP, lines.get(i + 1)) && !is(AutopetPatterns.EXCEPT, lines.get(i + 1))) {
                    String next = lines.get(++i);
                    if (!next.isEmpty()) words.add(next);
                    else if (!words.isEmpty()) break;
                }
                trigger = String.join(" ", words);
            } else if (equip.matches()) {
                Matcher label = PetPatterns.LABEL.compiled().matcher(equip.group("pet"));
                if (label.matches()) pet = label.group("name");
            } else if (is(AutopetPatterns.EXCEPT, line)) {
                open = except = true;
            } else {
                open = true;
                Matcher place = AutopetPatterns.PLACE.compiled().matcher(line);
                if (except && place.matches()) (place.group("not") == null ? in : out).add(place.group("place").toLowerCase(Locale.ROOT));
            }
        }
        // Two "not in" ask for two islands at once. "In" and "not in" the same one leave nothing over either.
        boolean never = out.stream().filter(ISLANDS::contains).count() > 1 || out.stream().anyMatch(in::contains);
        return number == 0 ? Optional.empty() : Optional.of(new Rule(number, off, pet, trigger, open, never));
    }

    private static boolean is(TextPattern pattern, String line) {
        return pattern.compiled().matcher(line).matches();
    }

    String encode() {
        var text = new StringBuilder(used + "/" + limit);
        for (var rule : rules) {
            text.append('\n').append(rule.number).append('\t').append(rule.off ? "off" : "").append('\t').append(rule.pet)
                    .append('\t').append(rule.trigger).append('\t').append(rule.never ? "never" : rule.open ? "open" : "");
        }
        return text.toString();
    }

    static Optional<AutopetRules> decode(String text) {
        try {
            String[] lines = text.split("\n");
            String[] count = lines[0].split("/");
            var rules = new ArrayList<Rule>();
            for (int i = 1; i < lines.length; i++) {
                String[] part = lines[i].split("\t", -1);
                rules.add(new Rule(Integer.parseInt(part[0]), part[1].equals("off"), part[2], part[3], !part[4].isEmpty(),
                        part[4].equals("never")));
            }
            return Optional.of(new AutopetRules(rules, Integer.parseInt(count[0]), Integer.parseInt(count[1])));
        } catch (RuntimeException damaged) {
            // The next look at the page repairs it.
            return Optional.empty();
        }
    }
}

package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.world.Mob;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

/** Commission names are data. The widget syntax belongs to Commissions. */
final class CommissionTargets {
    private CommissionTargets() {}

    private record Rule(String label, List<String> parts, String exclude) {
        boolean mob() {
            return !parts.isEmpty();
        }

        boolean matches(String name) {
            if (!exclude.isEmpty() && name.contains(exclude)) {
                return false;
            }
            for (String part : parts) {
                if (name.contains(part)) {
                    return true;
                }
            }
            return false;
        }
    }

    private static Rule mob(String label, String exclude, String... aliases) {
        List<String> parts = new ArrayList<>();
        parts.add(label.toLowerCase(Locale.ROOT));
        Collections.addAll(parts, aliases);
        return new Rule(label, List.copyOf(parts), exclude);
    }

    private static final Map<String, Rule> TABLE = rules();
    private static final Rule UNKNOWN = new Rule("unknown", List.of(), "");

    private static Map<String, Rule> rules() {
        Map<String, Rule> rules = new LinkedHashMap<>();
        // Commission names and aliases from SkyHanni HighlightMiningCommissionMobs.kt.
        rules.put("goblin slayer", mob("Goblin", "golden goblin", "weakling"));
        rules.put("golden goblin slayer", mob("Golden Goblin", ""));
        // Its name since 0.24.3 (2026-03-31), and Diamond Goblins count too: docs/game/guides/commissions.md.
        rules.put("elusive goblin slayer", new Rule("Golden or Diamond Goblin",
                List.of("golden goblin", "diamond goblin"), ""));
        rules.put("glacite walker slayer", mob("Glacite Walker", "", "ice walker"));
        rules.put("ice walker slayer", mob("Ice Walker", "", "glacite walker"));
        rules.put("star sentry puncher", mob("Star Sentry", "", "crystal sentry"));
        // Keep the misspelling seen on the server.
        rules.put("treasure hoarder puncher", mob("Treasure Hoarder", "", "treasuer hunter"));
        rules.put("automaton slayer", mob("Automaton", ""));
        rules.put("team treasurite member slayer", mob("Team Treasurite", "corleone"));
        var corleone = mob("Corleone", "");
        rules.put("corleone slayer", corleone);
        rules.put("boss corleone slayer", corleone);
        rules.put("yog slayer", mob("Yog", ""));
        rules.put("thyst slayer", mob("Thyst", ""));
        rules.put("sludge slayer", mob("Sludge", ""));
        rules.put("raid", mob("Goblin", ""));
        // Powder, not Mithril blocks in an area called "2x".
        rules.put("2x mithril powder collector", new Rule("Mithril Powder", List.of(), ""));
        // Collector names from SkyHanni MiningCommissionsBlocksColor.kt. Prefer a named gem to generic Gemstone.
        for (String block : List.of("Ruby", "Amber", "Sapphire", "Jade", "Amethyst", "Topaz", "Jasper",
                "Opal", "Aquamarine", "Citrine", "Onyx", "Peridot", "Gemstone", "Mithril", "Titanium",
                "Glacite", "Umber", "Tungsten")) {
            rules.put(block.toLowerCase(Locale.ROOT), new Rule(block, List.of(), ""));
        }
        return Collections.unmodifiableMap(rules);
    }

    record Target(String commission, String progress, Rule rule, String area) {
        String material() { return rule.label(); }

        String label() {
            return area.isEmpty() ? rule.label() : rule.label() + " (" + area + ")";
        }

        boolean unknown() {
            return rule == UNKNOWN;
        }

        String kind() {
            return unknown() ? "unknown" : rule.mob() ? "mob" : "block";
        }
    }

    private record Read(List<String> lines, Pattern pattern, List<Target> targets) {}

    /** The widget last read. Five features ask for the same lines, one after the other. */
    private static volatile Read last;

    static List<Target> open(List<String> lines) {
        var pattern = MiningPatterns.COMMISSION.compiled();
        var before = last;
        if (before != null && before.pattern == pattern && before.lines.equals(lines)) return before.targets;
        var targets = read(lines);
        last = new Read(List.copyOf(lines), pattern, targets);
        return targets;
    }

    private static List<Target> read(List<String> lines) {
        var commission = new LineMatcher(MiningPatterns.COMMISSION);
        List<Target> targets = new ArrayList<>();
        for (String line : lines) {
            var match = commission.match(line.strip());
            if (match == null) {
                continue;
            }
            String state = match.group("state");
            if (state.equals("DONE")) {
                continue;
            }
            try {
                if (Double.parseDouble(state.substring(0, state.length() - 1)) < 100) {
                    targets.add(resolve(match.group("name").strip(), state));
                }
            } catch (NumberFormatException ignored) {
                // A malformed percentage is not evidence of an open commission.
            }
        }
        return List.copyOf(targets);
    }

    private static Target resolve(String name, String progress) {
        String key = name.toLowerCase(Locale.ROOT);
        Rule exact = TABLE.get(key);
        if (exact != null || key.contains("raid")) {
            return new Target(name, progress, exact != null ? exact : TABLE.get("raid"), "");
        }
        for (var entry : TABLE.entrySet()) {
            if (entry.getValue().mob() || entry.getKey().equals("glacite") && key.contains("walker")) {
                continue;
            }
            int index = key.indexOf(entry.getKey());
            if (index >= 0) {
                return new Target(name, progress, entry.getValue(), name.substring(0, index).strip());
            }
        }
        return new Target(name, progress, UNKNOWN, "");
    }

    static Optional<Target> match(List<Target> targets, Mob mob) {
        if (mob.ownedByPlayer()) {
            return Optional.empty();
        }
        return match(targets, mob.name(), mob.maxHealth().orElse(0) == 1_000_000);
    }

    static Optional<Target> match(List<Target> targets, String raw, boolean millionHealth) {
        String name = raw.toLowerCase(Locale.ROOT);
        boolean corleone = millionHealth && name.strip().equals("team treasurite");
        for (Target target : targets) {
            // The boss can share a plain Team Treasurite tag with members.
            if (corleone) {
                if (target.rule() == TABLE.get("corleone slayer")) return Optional.of(target);
                continue;
            }
            if (target.rule().matches(name)) {
                return Optional.of(target);
            }
        }
        return Optional.empty();
    }
}

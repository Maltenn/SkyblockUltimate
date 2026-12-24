package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

final class AliasBook {
    // names our own code treats as Hypixel commands; extend after a recording
    private static final Set<String> RESERVED = Set.of("sbu", "warp", "travel", "hub", "is", "warpforge",
            "savethejerrys", "bz", "bazaar", "gfs", "getfromsacks", "recipe", "viewrecipe", "msg", "w",
            "tell", "message", "p", "party", "g", "guild", "f", "friend", "visit", "pv", "invite",
            "trade", "duel", "call", "coopadd", "gift", "give", "r", "reply", "pc", "gc", "oc", "ac",
            "cc", "chat", "lobby", "l", "skyblock", "sb", "tp", "plottp", "tptoplot");
    static final int LIMIT = 64;
    private final Map<String, AliasDefaults.Row> rows = new LinkedHashMap<>();

    AliasBook(boolean builtIn, String saved, String off) {
        if (builtIn) rows.putAll(AliasDefaults.ROWS);
        custom(saved).forEach((name, target) -> {
            var original = AliasDefaults.ROWS.get(name);
            rows.put(name, new AliasDefaults.Row(target, original == null ? Set.of() : original.excluded()));
        });
        disabled(off).forEach(rows::remove);
    }

    static boolean allowed(String name) {
        return name.matches("[a-z][a-z0-9_]{0,23}") && !RESERVED.contains(name);
    }

    static String target(String raw) {
        String text = raw.startsWith("/") ? raw.substring(1) : raw;
        if (text.isBlank() || text.length() > 256 || !text.equals(text.strip()) || text.startsWith("/")
                || text.contains(";") || text.contains("&&") || text.contains("§")
                || text.chars().anyMatch(c -> Character.isISOControl(c) || c == 0x2028 || c == 0x2029)) {
            throw new IllegalArgumentException("Use one plain command, without ; or &&, up to 256 characters.");
        }
        return text;
    }

    /**
     * One name and its command per line. A line that cannot be used (damaged, or a name reserved since) is left out
     * alone: the next change saves what this returns, so dropping the rest with it would delete the player's list.
     */
    static Map<String, String> custom(String saved) {
        var result = new LinkedHashMap<String, String>();
        for (String row : saved.split("\n", -1)) {
            int space = row.indexOf(' ');
            if (space < 1 || result.size() >= LIMIT || !allowed(row.substring(0, space))) continue;
            try {
                result.putIfAbsent(row.substring(0, space), target(row.substring(space + 1)));
            } catch (IllegalArgumentException damaged) {
                // this line only
            }
        }
        return result;
    }

    static Set<String> disabled(String off) {
        var names = new LinkedHashSet<String>();
        for (String name : off.split(" ")) if (allowed(name)) names.add(name);
        return names;
    }

    Optional<String> lookup(String name, String rest, String island) {
        if (!rest.isEmpty()) return Optional.empty();
        var row = rows.get(name.toLowerCase(Locale.ROOT));
        return row == null || row.excluded().contains(Islands.id(island))
                ? Optional.empty() : Optional.of(row.command());
    }

    Map<String, String> names(String island) {
        var result = new LinkedHashMap<String, String>();
        String id = Islands.id(island);
        rows.forEach((name, row) -> {
            if (!row.excluded().contains(id)) result.put(name, row.command());
        });
        return result;
    }
}

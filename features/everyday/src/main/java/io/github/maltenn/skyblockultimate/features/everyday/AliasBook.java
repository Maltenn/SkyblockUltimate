package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

final class AliasBook {
    // names our own code treats as Hypixel commands; extend after a recording
    private static final Set<String> RESERVED = Set.of("sbu", "warp", "travel", "hub", "is", "warpforge",
            "savethejerrys", "bz", "bazaar", "gfs", "getfromsacks", "recipe", "viewrecipe", "msg", "w",
            "tell", "message", "p", "party", "g", "guild", "f", "friend", "visit", "pv", "invite",
            "trade", "duel", "call", "coopadd", "gift", "give", "r", "reply", "pc", "gc", "oc", "ac",
            "cc", "chat", "lobby", "l", "skyblock", "sb", "tp", "plottp", "tptoplot");
    /** On the Garden these mean something nearer than on other islands. */
    private static final Map<String, String> GARDEN = Map.of("home", "warp garden", "barn", "tptoplot barn");
    private static final Pattern PLOT = Pattern.compile("[A-Za-z0-9][A-Za-z0-9_' -]{0,31}");
    static final int LIMIT = 64;
    /** The part of a command the player types behind the short word, or the short word itself when that is a number. */
    static final String NUMBER = "{number}";
    static final String TEXT = "{text}";
    private final Map<String, AliasDefaults.Row> rows = new LinkedHashMap<>();
    private final Map<String, String> garden = new LinkedHashMap<>();
    private final boolean plots;

    AliasBook(boolean builtIn, String saved, String off) {
        plots = builtIn;
        if (builtIn) {
            rows.putAll(AliasDefaults.ROWS);
            garden.putAll(GARDEN);
        }
        custom(saved).forEach((name, target) -> {
            var original = AliasDefaults.ROWS.get(name);
            garden.remove(name);
            rows.put(name, new AliasDefaults.Row(target, original == null ? Set.of() : original.excluded()));
        });
        disabled(off).forEach(name -> {
            rows.remove(name);
            garden.remove(name);
        });
    }

    static boolean allowed(String name) {
        return name.equals(NUMBER) || name.matches("[a-z][a-z0-9_]{0,23}") && !RESERVED.contains(name);
    }

    /** What the player saves now. Older lines are read more kindly, so nothing saved is lost. */
    static String checked(String name, String raw) {
        String target = target(raw);
        String rest = target.replaceFirst("\\{(number|text)}", "");
        if (rest.contains("{") || rest.contains("}")) {
            throw new IllegalArgumentException("Use {number} or {text} once, such as backpack {number}");
        }
        if (target.startsWith("{")) throw new IllegalArgumentException("Start with the command, such as backpack {number}");
        if (name.equals(NUMBER) && !target.contains(NUMBER)) {
            throw new IllegalArgumentException("Say where the number goes, such as backpack {number}");
        }
        return target;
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

    /** The name in the list that a typed word belongs to: {@code 18} is a {@code {number}}. */
    static String entry(String word) {
        return number(word) ? NUMBER : word.toLowerCase(Locale.ROOT);
    }

    private static boolean number(String text) {
        return text.matches("[0-9]{1,9}");
    }

    Optional<String> lookup(String word, String rest, String island) {
        boolean onGarden = Islands.id(island).equals("garden");
        String plot = rest.strip();
        if (onGarden && plots && word.equalsIgnoreCase("tp") && PLOT.matcher(plot).matches()) {
            return Optional.of("tptoplot " + plot);
        }
        String name = entry(word);
        String near = onGarden && plot.isEmpty() ? garden.get(name) : null;
        if (near != null) return Optional.of(near);
        var row = rows.get(name);
        if (row == null || word.equals(NUMBER) || row.excluded().contains(Islands.id(island))) return Optional.empty();
        String command = row.command();
        if (name.equals(NUMBER)) {
            return rest.isBlank() && command.contains(NUMBER) ? Optional.of(command.replace(NUMBER, word)) : Optional.empty();
        }
        String typed = rest.strip();
        if (command.contains(NUMBER)) return number(typed) ? Optional.of(command.replace(NUMBER, typed)) : Optional.empty();
        if (command.contains(TEXT)) return typed.isEmpty() ? Optional.empty() : Optional.of(command.replace(TEXT, typed));
        return rest.isEmpty() ? Optional.of(command) : Optional.empty();
    }

    Map<String, String> names(String island) {
        var result = new LinkedHashMap<String, String>();
        String id = Islands.id(island);
        rows.forEach((name, row) -> {
            if (!row.excluded().contains(id)) result.put(name, row.command());
        });
        if (id.equals("garden")) result.putAll(garden);
        return result;
    }
}

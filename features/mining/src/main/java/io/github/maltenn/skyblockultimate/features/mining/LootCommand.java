package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.command.ModCommands;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** {@code /sbu corpses [umber|last]}: what one kind of container gave on this profile, read from its log. */
final class LootCommand implements ModCommands.Command {
    private final String word;
    private final String one;
    private final LootLog all;
    private final Map<String, LootLog> kinds;

    /**
     * @param word the command and the plural, such as {@code corpses}
     * @param kinds the kinds to ask for by name, empty when there is only one
     */
    LootCommand(String word, String one, LootLog all, Map<String, LootLog> kinds) {
        this.word = word;
        this.one = one;
        this.all = all;
        this.kinds = new LinkedHashMap<>(kinds);
    }

    @Override
    public String run(String input) {
        String query = input.strip().toLowerCase(Locale.ROOT);
        var kind = kinds.entrySet().stream().filter(e -> e.getKey().equalsIgnoreCase(query)).findFirst();
        if (!query.isEmpty() && !query.equals("last") && kind.isEmpty()) {
            throw new IllegalArgumentException("Use /sbu " + word + " [" + String.join("|", choices()) + "]");
        }
        if (all.opened() == 0) return "No " + one + " looted yet on this profile";
        if (query.equals("last")) return String.join("\n", all.lastLines());
        if (kind.isPresent()) return sheet(kind.get().getKey(), kind.get().getValue());
        if (kinds.isEmpty()) return sheet(Character.toUpperCase(word.charAt(0)) + word.substring(1), all);
        var lines = new ArrayList<String>();
        kinds.forEach((name, log) -> {
            if (log.opened() > 0) lines.add(title(name, log));
        });
        return String.join("\n", lines);
    }

    private static String title(String name, LootLog log) {
        return name + " \u00d7" + log.opened() + " \u00b7 " + log.average();
    }

    private static String sheet(String name, LootLog log) {
        if (log.opened() == 0) return name + ": none yet";
        var lines = new ArrayList<String>();
        lines.add(title(name, log));
        lines.addAll(log.odds());
        return String.join("\n", lines);
    }

    private List<String> choices() {
        var words = new ArrayList<>(kinds.keySet().stream().map(name -> name.toLowerCase(Locale.ROOT)).toList());
        words.add("last");
        return words;
    }

    @Override
    public List<String> suggest(String typed) {
        return choices();
    }
}

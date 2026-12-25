package io.github.maltenn.skyblockultimate.features.everyday;

import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Reads {@code /sbu log [search | kc <source> <n> | add <item> | remove <item>]}. Kept apart from
 * the platform's command tree so it is tested here; the platform fires {@link CollectionLog#EDIT}
 * with {@code edit} or opens the screen searching for {@code search}.
 */
public final class CollectionCommand {
    public record Result(Map<String, Object> edit, String search, String message) {}

    private CollectionCommand() {}

    /** A boss by its short name, or by words from its full name when only one has them. */
    private static Optional<CollectionCatalog.Source> source(String text) {
        String wanted = text.toLowerCase(Locale.ROOT);
        var all = CollectionCatalog.bundled().tabs().stream().flatMap(tab -> tab.sources().stream())
                .filter(source -> source.count().isPresent()).toList();
        var exact = all.stream().filter(source -> source.id().equals(wanted)).findFirst();
        if (exact.isPresent()) return exact;
        var named = all.stream().filter(source -> source.name().toLowerCase(Locale.ROOT).contains(wanted)).toList();
        return named.size() == 1 ? Optional.of(named.getFirst()) : Optional.empty();
    }

    public static Result run(String input) {
        String text = input == null ? "" : input.strip();
        String[] words = text.split("\\s+", 2);
        String rest = words.length > 1 ? words[1].strip() : "";
        switch (words[0].toLowerCase(Locale.ROOT)) {
            case "kc" -> {
                int last = rest.lastIndexOf(' ');
                if (last < 0) return new Result(null, null, "Name a boss and your kills: /sbu log kc revenant 1532");
                String boss = rest.substring(0, last).strip();
                var source = source(boss);
                if (source.isEmpty()) {
                    return new Result(null, null, "No boss called \"" + boss + "\" in the log. Try revenant, f7 or kuudra");
                }
                try {
                    long kills = Long.parseLong(rest.substring(last + 1).replace(",", ""));
                    if (kills < 0) throw new NumberFormatException();
                    return new Result(Map.of("action", "kc", "source", source.get().id(), "value", kills), null,
                            "Kill count for " + source.get().name() + " is now "
                                    + String.format(Locale.US, "%,d", kills));
                } catch (NumberFormatException e) {
                    return new Result(null, null, "End with your kills as a whole number: /sbu log kc revenant 1532");
                }
            }
            case "add", "remove" -> {
                if (rest.isEmpty()) return new Result(null, null, "Name the item: /sbu log " + words[0] + " Warden Heart");
                var slots = CollectionCatalog.bundled().find(rest, "");
                if (slots.isEmpty()) {
                    return new Result(null, null, "No item called \"" + rest + "\" in the log. Look it up with /sbu log");
                }
                return new Result(Map.of("action", words[0].toLowerCase(Locale.ROOT), "item", rest), null,
                        (words[0].equalsIgnoreCase("add") ? "Added to your log: " : "Taken out of your log: ")
                                + slots.getFirst().item().name());
            }
            default -> {
                return new Result(null, text, null);
            }
        }
    }
}

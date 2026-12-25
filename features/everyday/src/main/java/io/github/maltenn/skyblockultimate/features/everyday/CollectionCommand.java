package io.github.maltenn.skyblockultimate.features.everyday;

import java.util.Map;

/**
 * Reads {@code /sbu log [search | kc <source> <n> | add <item> | remove <item>]}. Kept apart from
 * the platform's command tree so it is tested here; the platform fires {@link CollectionLog#EDIT}
 * with {@code edit} or opens the screen searching for {@code search}.
 */
public final class CollectionCommand {
    public record Result(Map<String, Object> edit, String search, String message) {}

    private CollectionCommand() {}

    public static Result run(String input) {
        String text = input == null ? "" : input.strip();
        String[] words = text.split("\\s+", 2);
        String rest = words.length > 1 ? words[1].strip() : "";
        switch (words[0].toLowerCase(java.util.Locale.ROOT)) {
            case "kc" -> {
                String[] parts = rest.split("\\s+");
                if (parts.length != 2) return new Result(null, null, "Usage: /sbu log kc <source id> <kills>");
                try {
                    long kills = Long.parseLong(parts[1].replace(",", ""));
                    if (kills < 0) throw new NumberFormatException();
                    if (CollectionCatalog.bundled().source(parts[0]).isEmpty()) {
                        return new Result(null, null, "Unknown source " + parts[0]);
                    }
                    return new Result(Map.of("action", "kc", "source", parts[0], "value", kills), null,
                            "Kill count for " + parts[0] + " set to " + kills);
                } catch (NumberFormatException e) {
                    return new Result(null, null, "Kills must be a whole number");
                }
            }
            case "add", "remove" -> {
                if (rest.isEmpty()) return new Result(null, null, "Usage: /sbu log " + words[0] + " <item name>");
                if (CollectionCatalog.bundled().find(rest, "").isEmpty()) {
                    return new Result(null, null, "Not in the log: " + rest);
                }
                return new Result(Map.of("action", words[0].toLowerCase(java.util.Locale.ROOT), "item", rest), null,
                        (words[0].equalsIgnoreCase("add") ? "Marked " : "Cleared ") + rest);
            }
            default -> {
                return new Result(null, text, null);
            }
        }
    }
}

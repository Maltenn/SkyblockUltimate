package io.github.maltenn.skyblockultimate.domain.command;

import java.util.Locale;
import java.util.function.Function;
import java.util.function.Predicate;

/** {@code /viewrecipe} only takes an id in capitals. This one takes what a player types. */
public final class RecipeCommand {
    private static final String COMMAND = "viewrecipe ";

    private RecipeCommand() {}

    /**
     * @param known whether this is an item's id
     * @param byName an item's name in any case to its id, or null
     * @return the command to send: {@code viewrecipe enchanted diamond 2} becomes {@code viewrecipe ENCHANTED_DIAMOND 2}
     */
    public static String repair(String command, Predicate<String> known, Function<String, String> byName) {
        if (!command.regionMatches(true, 0, COMMAND, 0, COMMAND.length())) return command;
        String typed = command.substring(COMMAND.length()).strip();
        String id = id(typed, known, byName);
        String page = "";
        if (id == null) {
            int space = typed.lastIndexOf(' ');
            // The last number is a page, unless it belongs to the name.
            if (space > 0 && typed.substring(space + 1).matches("[0-9]{1,3}")) {
                id = id(typed.substring(0, space).strip(), known, byName);
                page = typed.substring(space);
            }
        }
        // Nothing we know: the game answers as it always does.
        return id == null ? command : COMMAND + id + page;
    }

    private static String id(String typed, Predicate<String> known, Function<String, String> byName) {
        String id = typed.toUpperCase(Locale.ROOT).replace(' ', '_');
        return known.test(id) ? id : byName.apply(typed);
    }
}

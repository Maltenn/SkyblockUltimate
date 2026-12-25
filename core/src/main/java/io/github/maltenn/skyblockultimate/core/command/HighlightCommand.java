package io.github.maltenn.skyblockultimate.core.command;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/** {@code /sbu highlight}: names between commas. A name in quotes was picked in the Bestiary. */
public final class HighlightCommand {
    /** @param saved the new list, or null when nothing changes */
    public record Result(String message, String saved) {
    }

    private HighlightCommand() {
    }

    public static Result run(String saved, String input) {
        List<String> names = split(saved);
        String text = input.strip();
        String[] words = text.split("\\s+", 2);
        String rest = words.length > 1 ? words[1].strip() : "";
        switch (words[0].toLowerCase(java.util.Locale.ROOT)) {
            case "", "list" -> {
                if (!rest.isEmpty()) break;
                return new Result(names.isEmpty() ? "No mobs highlighted. Add one: /sbu highlight add zealot"
                        : "Highlighted: " + shown(names), null);
            }
            case "off", "clear" -> {
                if (!rest.isEmpty()) {
                    return new Result("To take one off: /sbu highlight remove " + rest + ". To mark none: /sbu highlight clear", null);
                }
                return names.isEmpty() ? new Result("No mobs highlighted", null)
                        : new Result("Highlights cleared: " + shown(names), "");
            }
            case "add" -> {
                if (rest.isEmpty()) return new Result("Which mob? For example /sbu highlight add zealot", null);
                List<String> added = split(rest).stream().filter(n -> find(names, n) == null).toList();
                if (added.isEmpty()) return new Result(rest + " is highlighted already", null);
                names.addAll(added);
                return new Result("Highlighting " + shown(added), String.join(", ", names));
            }
            case "remove" -> {
                if (rest.isEmpty()) return new Result("Which mob? For example /sbu highlight remove zealot", null);
                String name = find(names, rest);
                if (name == null) return new Result("No highlight called \"" + rest + "\". See /sbu highlight list", null);
                names.remove(name);
                return new Result("Removed " + shown(List.of(name)), String.join(", ", names));
            }
            default -> {
            }
        }
        String meant = meant(words[0].toLowerCase(java.util.Locale.ROOT), !rest.isEmpty());
        if (meant != null) {
            return new Result("Did you mean /sbu highlight " + (meant + " " + rest).strip() + "? For a mob of that name: /sbu highlight add "
                    + text, null);
        }
        return split(text).isEmpty() ? new Result("Which mob? For example /sbu highlight add zealot", null)
                : new Result("Highlighting only " + shown(split(text)), text);
    }

    /** The verb behind a typo: taken as a mob it would replace the whole list. */
    private static String meant(String word, boolean more) {
        if (more && (word.equals("delete") || word.equals("del"))) return "remove";
        for (String verb : more ? List.of("add", "remove") : List.of("add", "remove", "list", "clear")) {
            if (word.length() > 1 && word.charAt(0) == verb.charAt(0) && !word.equals(verb)
                    && Nearest.typos(word, verb) <= (verb.length() > 5 ? 2 : 1)) return verb;
        }
        return null;
    }

    /** The names a player can take off again. */
    public static List<String> names(String saved) {
        return split(saved).stream().map(HighlightCommand::name).toList();
    }

    private static List<String> split(String text) {
        return Arrays.stream(text.split(",")).map(String::strip).filter(s -> !s.isEmpty())
                .collect(Collectors.toCollection(ArrayList::new));
    }

    private static String find(List<String> names, String wanted) {
        return names.stream().filter(n -> n.equalsIgnoreCase(wanted) || name(n).equalsIgnoreCase(wanted))
                .findFirst().orElse(null);
    }

    private static String name(String entry) {
        return entry.replace("\"", "").split("\\|", 2)[0].strip();
    }

    private static String shown(List<String> names) {
        return names.stream().map(HighlightCommand::name).collect(Collectors.joining(", "));
    }
}

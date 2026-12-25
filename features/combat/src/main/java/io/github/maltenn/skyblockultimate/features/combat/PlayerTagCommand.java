package io.github.maltenn.skyblockultimate.features.combat;

import java.util.StringJoiner;

public final class PlayerTagCommand {
    private PlayerTagCommand() {}

    /** Null saved text means no settings write. */
    public record Result(String message, String saved) {}

    public static Result run(String saved, String input) {
        var book = PlayerTagBook.parse(saved);
        String[] parts = input.strip().split("\\s+", 2);
        String name = parts[0];
        if (name.isEmpty() || name.equalsIgnoreCase("list")) {
            if (parts.length > 1) throw new IllegalArgumentException("To see all tags: /sbu tag list. To add one: /sbu tag Steve carry");
            var lines = new StringJoiner("\n");
            if (book.size() == 0 && book.problems().isEmpty()) lines.add("No player tags yet. Add one: /sbu tag Steve carry");
            for (var tag : book.entries()) lines.add(tag.label());
            for (String problem : book.problems()) lines.add(problem);
            return new Result(lines.toString(), null);
        }
        if (name.equals("*") && parts.length == 2) {
            // Notes the player wrote cannot be brought back, so removing all of them takes a second command.
            if (parts[1].equalsIgnoreCase("off confirm")) return new Result("Removed all player tags", "");
            if (parts[1].equalsIgnoreCase("off")) {
                int tags = book.size() + book.problems().size();
                return new Result(tags == 0 ? "No player tags to remove" : "This deletes " + (tags == 1 ? "your 1 player tag"
                        : "all " + tags + " player tags") + " for good. To do it: /sbu tag clear confirm", null);
            }
        }
        if (name.equals("*")) throw new IllegalArgumentException(
                "To remove all tags: /sbu tag clear. To remove one: /sbu tag remove Steve");
        PlayerTagBook.checkName(name);
        var old = book.named(name);
        if (parts.length == 1) return new Result(old == null ? noTag(name) + ". Add one: /sbu tag " + name + " carry"
                : old.label(), null);
        if (old != null) name = old.name();
        String note = parts[1];
        if (note.equalsIgnoreCase("off")) {
            if (old == null) return new Result(noTag(name), null);
            book.replace(old, null);
            return new Result("Removed the tag of " + name, book.saveAll());
        }
        String colour = old == null ? PlayerTagColours.DEFAULT : old.colour();
        String[] action = note.split("\\s+", 2);
        if (action[0].equalsIgnoreCase("colour") || action[0].equalsIgnoreCase("color")) {
            colour = action.length == 2 ? action[1] : "";
            note = old == null ? "" : old.note();
        }
        if (colour.isEmpty()) throw new IllegalArgumentException("Which color? Example: /sbu tag " + name + " color aqua");
        book.replace(old, new PlayerTagBook.Entry(name, old == null ? "" : old.uuid(), note, colour));
        return new Result("Tagged " + name, book.saveAll());
    }

    private static String noTag(String name) {
        return name + " has no tag";
    }
}

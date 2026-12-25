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
            if (parts.length > 1) throw new IllegalArgumentException("list is reserved");
            var lines = new StringJoiner("\n");
            if (book.size() == 0) lines.add("No tagged players. /sbu tag <player> <note>");
            for (var tag : book.entries()) lines.add(tag.label());
            for (String problem : book.problems()) lines.add(problem);
            return new Result(lines.toString(), null);
        }
        if (name.equals("*") && parts.length == 2 && parts[1].equalsIgnoreCase("off")) {
            return new Result("Removed all tags", "");
        }
        PlayerTagBook.checkName(name);
        var old = book.named(name);
        if (parts.length == 1) return new Result(old == null ? "Not tagged" : old.label(), null);
        if (old != null) name = old.name();
        String note = parts[1];
        if (note.equalsIgnoreCase("off")) {
            if (old == null) return new Result("Not tagged", null);
            book.replace(old, null);
            return new Result("Removed " + name, book.saveAll());
        }
        String colour = old == null ? PlayerTagColours.DEFAULT : old.colour();
        String[] action = note.split("\\s+", 2);
        if (action[0].equalsIgnoreCase("colour") || action[0].equalsIgnoreCase("color")) {
            colour = action.length == 2 ? action[1] : "";
            note = old == null ? "" : old.note();
        }
        book.replace(old, new PlayerTagBook.Entry(name, old == null ? "" : old.uuid(), note, colour));
        return new Result("Tagged " + name, book.saveAll());
    }
}

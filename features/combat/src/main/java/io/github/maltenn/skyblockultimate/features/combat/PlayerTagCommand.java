package io.github.maltenn.skyblockultimate.features.combat;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.StringJoiner;
import java.util.TreeSet;

public final class PlayerTagCommand {
    private PlayerTagCommand() {}

    /** Null saved text means no settings write. */
    public record Result(String message, String saved) {}

    /**
     * Adds the tags in a text: lines copied with export, a name with a note, or names alone, also with
     * commas between them. A tag you have keeps what the text does not say.
     */
    public static Result read(String saved, String text) {
        var book = PlayerTagBook.parse(saved);
        int added = 0, changed = 0, skipped = 0;
        for (String row : text.split("\\R")) {
            String line = row.strip();
            if (line.isEmpty()) continue;
            for (String part : names(line)) {
                try {
                    var next = entry(part);
                    var old = next.uuid().isEmpty() ? null : book.byUuid(next.uuid());
                    if (old == null) old = book.named(next.name());
                    if (old != null) {
                        // A tag learned for one player never moves to another through a list.
                        if (!old.uuid().isEmpty() && !next.uuid().isEmpty() && !old.uuid().equals(next.uuid())) {
                            skipped++;
                            continue;
                        }
                        boolean plain = part.indexOf('|') < 0;
                        next = new PlayerTagBook.Entry(old.name(), old.uuid().isEmpty() ? next.uuid() : old.uuid(),
                                next.note().isEmpty() ? old.note() : next.note(), plain ? old.colour() : next.colour());
                        if (next.equals(old)) continue;
                    }
                    book.replace(old, next);
                    if (old == null) added++;
                    else changed++;
                } catch (IllegalArgumentException wrong) {
                    skipped++;
                }
            }
        }
        var message = new StringJoiner(" · ");
        if (added > 0) message.add("Added " + added);
        if (changed > 0) message.add("changed " + changed);
        if (skipped > 0) message.add(skipped + " not read");
        if (message.length() == 0) return new Result("Nothing new in the clipboard", null);
        return new Result(message.toString(), added + changed > 0 ? book.save() : null);
    }

    /** The names of a list with commas, or the line itself. No expression: a clipboard can hold thousands of names. */
    private static List<String> names(String line) {
        if (line.indexOf('|') >= 0 || line.indexOf(',') < 0) return List.of(line);
        var names = java.util.Arrays.stream(line.split(",")).map(String::strip).toList();
        try {
            names.forEach(PlayerTagBook::checkName);
        } catch (IllegalArgumentException sentence) {
            return List.of(line);
        }
        return names.size() > 1 ? names : List.of(line);
    }

    private static PlayerTagBook.Entry entry(String line) {
        if (line.indexOf('|') >= 0) {
            String[] parts = line.split("\\|", 4);
            if (parts.length != 4) throw new IllegalArgumentException("Expected name|uuid|colour|note");
            return new PlayerTagBook.Entry(parts[0], parts[1], parts[3], parts[2]);
        }
        String[] parts = line.split("[\\s:]+", 2);
        return new PlayerTagBook.Entry(parts[0], "", parts.length == 2 ? parts[1] : "", PlayerTagColours.DEFAULT);
    }

    /** What to offer after {@code /sbu tag }: your tags, the lobby, then what can be done with a tag. */
    public static List<String> suggest(String saved, List<String> tabRows, String input) {
        int space = input.indexOf(' ');
        var all = new LinkedHashSet<String>();
        var book = PlayerTagBook.parse(saved);
        if (space < 0) {
            for (var tag : book.entries()) all.add(tag.name());
            var names = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
            for (String row : tabRows) {
                var match = PlayerTagPatterns.PLAYER.compiled().matcher(row);
                if (match.matches()) names.add(match.group("name"));
            }
            all.addAll(names);
            all.addAll(List.of("edit", "list", "import", "export"));
        } else if (book.named(input.substring(0, space)) != null) {
            String name = input.substring(0, space + 1);
            all.add(name + "off");
            for (String colour : PlayerTagColours.names()) all.add(name + "colour " + colour);
        }
        String prefix = input.toLowerCase(Locale.ROOT);
        return all.stream().filter(s -> s.toLowerCase(Locale.ROOT).startsWith(prefix)).toList();
    }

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

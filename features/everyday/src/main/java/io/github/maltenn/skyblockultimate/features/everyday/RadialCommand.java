package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.features.everyday.RadialBook.Entry;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Function;

/** The platform supplies the same import check used by Command keys. */
public final class RadialCommand {
    public record Result(String message, String saved, String share) {}

    private static final String EXAMPLE = "/sbu radial add forge minecraft:compass warp forge";

    private RadialCommand() {}

    public static Result run(String saved, String edit, Function<String, Optional<String>> risk) {
        var book = new RadialBook(saved);
        String[] args = edit.strip().split("\\s+", 3);
        String id = args.length > 1 ? args[1] : "";
        String value = args.length > 2 ? args[2] : "";
        String op = args[0].toLowerCase(Locale.ROOT);
        switch (op) {
            case "", "list" -> {
                var text = new StringBuilder(book.entries.isEmpty()
                        ? "The wheel is empty. Add one: " + EXAMPLE : "Shortcut wheel, change it with /sbu radial edit");
                for (var e : book.entries) {
                    text.append('\n').append(e.id()).append(" (").append(e.label()).append(") /").append(e.command());
                    if (!e.islands().isEmpty()) text.append(" only ").append(e.islands());
                    if (!e.hide().isEmpty()) text.append(" hide ").append(e.hide());
                }
                return new Result(text + notes(book), null, null);
            }
            case "share" -> { return new Result("Click to copy your wheel", null, book.share()); }
            case "import" -> {
                if (args.length != 2) throw new IllegalArgumentException("Copy a shared code, then /sbu radial import");
                book = RadialBook.read(id, risk);
                if (book.entries.isEmpty() && !book.problems.isEmpty())
                    return new Result("Nothing changed" + notes(book), null, null);
            }
            case "reset" -> {
                // What the player made cannot be brought back, so it takes a second command.
                if (args.length == 1 && !saved.isBlank()) return new Result(
                        "This deletes your own wheel and brings back the first set. To do it: /sbu radial reset confirm", null, null);
                if (args.length > 1 && !id.equals("confirm")) throw new IllegalArgumentException(
                        "This brings back the built-in wheel: /sbu radial reset. To take one away: /sbu radial remove " + id);
                return new Result("The wheel is back to the first set", "", null);
            }
            case "add" -> {
                String[] parts = value.split("\\s+", 2);
                if (parts.length != 2) throw new IllegalArgumentException("Try " + EXAMPLE);
                String tail = parts[1];
                int end;
                if (tail.startsWith("\"")) {
                    end = tail.indexOf('"', 1);
                    if (end < 0) throw new IllegalArgumentException("Put a second \" after the command");
                    book.append(new Entry(id, label(tail.substring(end + 1), id), parts[0],
                            tail.substring(1, end), null, null));
                } else {
                    end = tail.indexOf(' ');
                    if (end > 0 && tail.substring(0, end).matches("/?(warp|sbu)"))
                        end = tail.indexOf(' ', end + 1);
                    if (end < 0) end = tail.length();
                    book.append(new Entry(id, label(tail.substring(end), id), parts[0],
                            tail.substring(0, end), null, null));
                }
            }
            case "remove", "move", "label", "icon", "only", "hide" -> {
                int i = 0;
                while (i < book.entries.size() && !book.entries.get(i).id().equals(id)) i++;
                if (i == book.entries.size()) throw new IllegalArgumentException("No shortcut called \"" + id + "\". See /sbu radial list");
                var old = book.entries.remove(i);
                switch (op) {
                    case "remove" -> { }
                    case "move" -> {
                        int pos;
                        try { pos = Integer.parseInt(value); }
                        catch (NumberFormatException bad) { throw new IllegalArgumentException("Use a place from 1 to 8"); }
                        if (pos < 1 || pos > book.entries.size() + 1) throw new IllegalArgumentException("Use a place from 1 to " + (book.entries.size() + 1));
                        book.entries.add(pos - 1, old);
                    }
                    default -> {
                        List<String> names = value.isEmpty() ? List.of() : List.of(value.split("[,\\s]+"));
                        book.entries.add(i, new Entry(id, op.equals("label") ? value : old.label(),
                                op.equals("icon") ? value : old.icon(), old.command(),
                                op.equals("only") ? names : old.islands(),
                                op.equals("hide") ? names : old.hide()));
                    }
                }
            }
            default -> throw new IllegalArgumentException("Change the wheel with /sbu radial edit, or see /sbu radial list");
        }
        return new Result("Wheel saved" + notes(book), book.format(), null);
    }

    private static String label(String text, String id) { return text.isBlank() ? id : text.strip(); }

    private static String notes(RadialBook book) {
        return book.problems.isEmpty() ? "" : "\n" + String.join("\n", book.problems);
    }
}

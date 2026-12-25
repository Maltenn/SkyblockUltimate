package io.github.maltenn.skyblockultimate.features.everyday;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Platform handles clipboard I/O, supplies the import check of the command keys and commits the result only after validation. */
public final class NavCommand {
    public record Result(String message, String saved, String share) {}

    private NavCommand() {}

    public static Result run(String saved, String input, Function<String, Optional<String>> risk) {
        var book = new NavBook(saved);
        String[] args = input.strip().split("\\s+", 3);
        String id = args.length > 1 ? args[1] : "";
        String value = args.length > 2 ? args[2] : "";
        switch (args[0]) {
            case "", "list" -> {
                String list = book.buttons().stream().map(b -> b.id() + " (" + b.label() + ") /" + b.command()
                        + (b.confirm() ? " [confirm]" : "")).collect(Collectors.joining("\n"));
                return new Result("Navigation\n" + list + "\n" + String.join("\n", book.problems()), null, null);
            }
            case "share" -> { return new Result("Click to copy navigation", null, book.share()); }
            case "import" -> {
                if (args.length != 2) throw new IllegalArgumentException("Use import <string> or import clipboard");
                book = NavBook.importShare(id, risk);
                String skipped = book.problems().isEmpty() ? "" : "\n" + String.join("\n", book.problems());
                if (book.buttons().isEmpty() && !skipped.isEmpty()) return new Result("Navigation unchanged" + skipped, null, null);
                return new Result("Navigation updated" + skipped, book.json(), null);
            }
            case "reset" -> { return new Result("Navigation reset", "", null); }
            case "remove" -> book.remove(id);
            case "move" -> book.move(id, position(value));
            case "add" -> {
                String[] parts = value.split("\\s+", 3);
                if (parts.length < 2) throw new IllegalArgumentException("add <id> <icon> <command> [label]");
                String command = parts[1];
                String label = parts.length == 3 ? parts[2] : id;
                if (command.matches("/?warp") && parts.length == 3) {
                    var warp = label.split("\\s+", 2);
                    command += " " + warp[0];
                    label = warp.length == 2 ? warp[1] : id;
                }
                book.add(button(id, label, parts[0], command));
            }
            case "label", "icon", "confirm", "only", "hide" -> {
                var b = book.find(id);
                String op = args[0];
                if (op.equals("confirm") && !List.of("on", "off").contains(value))
                    throw new IllegalArgumentException("Use on or off");
                Set<String> places = value.isEmpty() ? Set.of() : Set.copyOf(Arrays.asList(value.split("\\s+")));
                book.replace(new NavButton(id, op.equals("label") ? value : b.label(),
                        op.equals("icon") ? value : b.icon(), b.command(),
                        op.equals("confirm") ? value.equals("on") : b.confirm(), b.currentTypes(), b.currentKeys(),
                        b.island(), op.equals("only") ? places : b.islands(), op.equals("hide") ? places : b.hideIslands()));
            }
            default -> throw new IllegalArgumentException("Use edit, list, add, remove, move, label, icon, confirm, only, hide, reset, share or import");
        }
        return new Result("Navigation updated", book.json(), null);
    }

    private static int position(String text) {
        if (!text.matches("[0-9]{1,4}")) throw new IllegalArgumentException("Use move <id> <position>");
        return Integer.parseInt(text);
    }

    /** A button of the player's own: it knows its menu or island when the command is one of ours or a warp. */
    static NavButton button(String id, String label, String icon, String command) {
        String normalized = command.startsWith("/") ? command.substring(1) : command;
        var preset = NavDefaults.ALL.stream().filter(b -> b.command().equals(normalized)).findFirst();
        String island = preset.map(NavButton::island).orElse(normalized.startsWith("warp ")
                ? normalized.substring(5) : "");
        return new NavButton(id, label, icon, command, !island.isEmpty(),
                preset.map(NavButton::currentTypes).orElse(Set.of()),
                preset.map(NavButton::currentKeys).orElse(Set.of()), island, Set.of(), Set.of());
    }
}

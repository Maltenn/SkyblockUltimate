package io.github.maltenn.skyblockultimate.features.everyday;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Platform handles clipboard I/O, supplies the import check of the command keys and commits the result only after validation. */
public final class NavCommand {
    public record Result(String message, String saved, String share) {}

    private static final String EXAMPLE = "/sbu nav add forge minecraft:compass warp forge";

    private NavCommand() {}

    public static Result run(String saved, String input, Function<String, Optional<String>> risk) {
        var book = new NavBook(saved);
        String[] args = input.strip().split("\\s+", 3);
        String id = args.length > 1 ? args[1] : "";
        String value = args.length > 2 ? args[2] : "";
        String op = args[0].toLowerCase(Locale.ROOT);
        switch (op) {
            case "", "list" -> {
                String list = book.buttons().stream().map(b -> b.id() + " (" + b.label() + ") /" + b.command()
                        + (b.confirm() ? " [confirm]" : "")).collect(Collectors.joining("\n"));
                String head = book.buttons().isEmpty() ? "No menu buttons. Add one: " + EXAMPLE
                        : "Menu buttons, change them with /sbu nav edit";
                return new Result((head + "\n" + list + "\n" + String.join("\n", book.problems())).strip(), null, null);
            }
            case "share" -> { return new Result("Click to copy your menu buttons", null, book.share()); }
            case "import" -> {
                if (args.length != 2) throw new IllegalArgumentException("Copy a shared code, then /sbu nav import");
                book = NavBook.importShare(id, risk);
                String skipped = book.problems().isEmpty() ? "" : "\n" + String.join("\n", book.problems());
                if (book.buttons().isEmpty() && !skipped.isEmpty()) return new Result("Nothing changed" + skipped, null, null);
                return new Result("Menu buttons saved" + skipped, book.json(), null);
            }
            case "reset" -> {
                // What the player made cannot be brought back, so it takes a second command.
                if (args.length == 1 && !saved.isBlank()) return new Result(
                        "This deletes your own menu buttons and brings back the first set. To do it: /sbu nav reset confirm", null, null);
                if (args.length > 1 && !id.equals("confirm")) throw new IllegalArgumentException(
                        "This brings back all built-in buttons: /sbu nav reset. To take one away: /sbu nav remove " + id);
                return new Result("Menu buttons are back to the first set", "", null);
            }
            case "remove" -> book.remove(id);
            case "move" -> book.move(id, position(value));
            case "add" -> {
                String[] parts = value.split("\\s+", 3);
                if (parts.length < 2) throw new IllegalArgumentException("Try " + EXAMPLE);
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
                if (op.equals("confirm") && !List.of("on", "off").contains(value))
                    throw new IllegalArgumentException("End with on or off: /sbu nav confirm " + id + " on");
                Set<String> places = value.isEmpty() ? Set.of() : Set.copyOf(Arrays.asList(value.split("\\s+")));
                book.replace(new NavButton(id, op.equals("label") ? value : b.label(),
                        op.equals("icon") ? value : b.icon(), b.command(),
                        op.equals("confirm") ? value.equals("on") : b.confirm(), b.currentTypes(), b.currentKeys(),
                        b.island(), op.equals("only") ? places : b.islands(), op.equals("hide") ? places : b.hideIslands()));
            }
            default -> throw new IllegalArgumentException("Change your menu buttons with /sbu nav edit, or see /sbu nav list");
        }
        return new Result("Menu buttons saved", book.json(), null);
    }

    private static int position(String text) {
        if (!text.matches("[0-9]{1,4}")) throw new IllegalArgumentException("Say which place: /sbu nav move pets 1");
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

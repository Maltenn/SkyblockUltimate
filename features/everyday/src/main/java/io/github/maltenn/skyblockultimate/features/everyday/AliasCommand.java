package io.github.maltenn.skyblockultimate.features.everyday;

import java.util.Locale;
import java.util.StringJoiner;
import java.util.function.Predicate;

public final class AliasCommand {
    private AliasCommand() {}

    public record Result(String message, String custom, String off, String added, String target) {}

    public static Result run(String custom, String off, String input) {
        return run(custom, off, input, _ -> false);
    }

    public static Result run(String custom, String off, String input, Predicate<String> declared) {
        if (input.chars().anyMatch(c -> Character.isISOControl(c) || c == 0x2028 || c == 0x2029)) {
            throw new IllegalArgumentException("Write it on one line.");
        }
        String[] parts = input.strip().split(" +", 3);
        String action = parts[0].toLowerCase(Locale.ROOT);
        var own = AliasBook.custom(custom);
        var disabled = AliasBook.disabled(off);
        if (parts.length == 1 && (action.isEmpty() || action.equals("list"))) {
            var lines = new StringJoiner("\n");
            own.forEach((name, target) -> lines.add("Yours: " + describe(name, target, disabled.contains(name), declared)));
            AliasDefaults.ROWS.forEach((name, row) -> {
                if (!own.containsKey(name)) lines.add(describe(name, row.command(), disabled.contains(name), declared));
            });
            return new Result(lines.toString(), null, null, null, null);
        }
        // What the player made cannot be brought back, so it takes a second command.
        if (parts.length == 1 && action.equals("reset") && !own.isEmpty()) return new Result("This deletes " + (own.size() == 1
                ? "your 1 short command" : "all " + own.size() + " of your short commands") + ". To do it: /sbu alias reset confirm",
                null, null, null, null);
        if (action.equals("reset") && (parts.length == 1 || parts.length == 2 && parts[1].equalsIgnoreCase("confirm"))) return new Result("Your own short commands are gone, the built-in ones are on.", "", "", null, null);
        if (parts.length != (action.equals("add") ? 3 : 2)) throw usage();
        String name = parts[1].toLowerCase(Locale.ROOT);
        if (name.startsWith("/")) name = name.substring(1);
        if (!AliasBook.allowed(name)) throw new IllegalArgumentException("/" + name + " cannot be used: use 1 to 24 letters, digits or _, start with a letter, and no game command");
        boolean builtIn = AliasDefaults.ROWS.containsKey(name);
        switch (action) {
            case "add" -> {
                if (!own.containsKey(name) && own.size() >= AliasBook.LIMIT) {
                    throw new IllegalArgumentException("The list is full: 64 short commands. Remove one first.");
                }
                String target = AliasBook.checked(name, parts[2]);
                own.put(name, target);
                return new Result(describe(name, target, disabled.contains(name), _ -> false),
                        save(own), null, name, target);
            }
            case "remove" -> {
                if (own.remove(name) == null) throw new IllegalArgumentException("You have no short command /" + name + ". See /sbu alias");
                if (!builtIn) disabled.remove(name);
                return new Result("Removed /" + name, save(own), String.join(" ", disabled), null, null);
            }
            case "on", "off" -> {
                if (!builtIn && !own.containsKey(name)) throw new IllegalArgumentException("No short command /" + name + ". See /sbu alias");
                if (action.equals("on")) disabled.remove(name);
                else disabled.add(name);
                return new Result("/" + name + " is " + action, null, String.join(" ", disabled), null, null);
            }
            default -> throw usage();
        }
    }

    static String save(java.util.Map<String, String> own) {
        var saved = new StringJoiner("\n");
        own.forEach((key, command) -> saved.add(key + " " + command));
        return saved.toString();
    }

    private static String describe(String name, String target, boolean off, Predicate<String> declared) {
        return "/" + name + " runs /" + target + (off ? " (off)" : "")
                + (declared.test(name) ? " (not used here: server command)" : "");
    }

    private static IllegalArgumentException usage() {
        return new IllegalArgumentException(
                "Try /sbu alias add cry warp crypt, or change them with /sbu alias edit");
    }
}

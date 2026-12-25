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
            throw new IllegalArgumentException("Use one line.");
        }
        String[] parts = input.strip().split(" +", 3);
        String action = parts[0].toLowerCase(Locale.ROOT);
        var own = AliasBook.custom(custom);
        var disabled = AliasBook.disabled(off);
        if (parts.length == 1 && (action.isEmpty() || action.equals("list"))) {
            var lines = new StringJoiner("\n");
            own.forEach((name, target) -> lines.add("Own " + describe(name, target, disabled.contains(name), declared)));
            AliasDefaults.ROWS.forEach((name, row) -> {
                if (!own.containsKey(name)) lines.add(describe(name, row.command(), disabled.contains(name), declared));
            });
            return new Result(lines.toString(), null, null, null, null);
        }
        if (parts.length == 1 && action.equals("reset")) return new Result("Aliases reset.", "", "", null, null);
        if (parts.length != (action.equals("add") ? 3 : 2)) throw usage();
        String name = parts[1].toLowerCase(Locale.ROOT);
        if (!AliasBook.allowed(name)) throw new IllegalArgumentException("Invalid or reserved alias: " + name);
        boolean builtIn = AliasDefaults.ROWS.containsKey(name);
        switch (action) {
            case "add" -> {
                if (!own.containsKey(name) && own.size() >= AliasBook.LIMIT) {
                    throw new IllegalArgumentException("At most 64 custom aliases.");
                }
                String target = AliasBook.target(parts[2]);
                own.put(name, target);
                return new Result(describe(name, target, disabled.contains(name), _ -> false),
                        save(own), null, name, target);
            }
            case "remove" -> {
                if (own.remove(name) == null) throw new IllegalArgumentException("No custom alias /" + name);
                if (!builtIn) disabled.remove(name);
                return new Result("Removed /" + name, save(own), String.join(" ", disabled), null, null);
            }
            case "on", "off" -> {
                if (!builtIn && !own.containsKey(name)) throw new IllegalArgumentException("Unknown alias /" + name);
                if (action.equals("on")) disabled.remove(name);
                else disabled.add(name);
                return new Result("/" + name + " " + action, null, String.join(" ", disabled), null, null);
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
        return new IllegalArgumentException("/sbu alias edit | list | add <name> <command> | remove/on/off <name> | reset");
    }
}

package io.github.maltenn.skyblockultimate.domain.command;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

public record CommandLine(String command, int argIndex, int start, String prefix, List<String> previousArgs) {
    public static Optional<CommandLine> parse(String input, int cursor) {
        String line = input.substring(0, cursor);
        int space = line.indexOf(' ');
        if (!line.startsWith("/") || space < 2) return Optional.empty();
        String command = line.substring(1, space).toLowerCase(Locale.ROOT);
        int start = space + 1;
        while (start < cursor && line.charAt(start) == ' ') start++;
        String rest = line.substring(start);
        int last = line.lastIndexOf(' ');
        List<String> previous = List.of();
        if (last > start) {
            String tail = line.substring(last + 1);
            switch (command) {
                case "bz", "bazaar", "call", "recipe", "viewrecipe" -> { }
                case "gfs", "getfromsacks" -> {
                    if (tail.chars().allMatch(Character::isDigit)) {
                        previous = List.of(line.substring(start, last).stripTrailing());
                    }
                }
                default -> previous = List.of(line.substring(start, last).split(" +"));
            }
            if (!previous.isEmpty()) {
                start = last + 1;
                rest = tail;
            }
        }
        return Optional.of(new CommandLine(command, previous.size(), start, rest, previous));
    }
}

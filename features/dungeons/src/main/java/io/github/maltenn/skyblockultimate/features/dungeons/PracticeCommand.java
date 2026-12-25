package io.github.maltenn.skyblockultimate.features.dungeons;

import java.util.List;
import java.util.Locale;

/** Parses the text following /sbu practice, without touching the client. */
public final class PracticeCommand {
    public static final List<String> WORDS = List.of("order", "panes", "starts_with", "color", "same_color",
            "melody", "random", "section");

    private PracticeCommand() {}

    public record Result(String terminal, Integer ping, String error) {}

    public static Result run(String input) {
        String[] args = input.strip().toLowerCase(Locale.ROOT).split("\\s+");
        if (!args[0].isEmpty() && !WORDS.contains(args[0])) {
            return new Result("", null, "No terminal called \"" + args[0] + "\". Type /sbu practice to pick one");
        }
        if (args.length == 1) return new Result(args[0], null, "");
        if (args.length == 2) {
            try {
                int ping = Integer.parseInt(args[1]);
                if (ping >= 0 && ping <= 500) return new Result(args[0], ping, "");
            } catch (NumberFormatException ignored) {
                // Use the same range message for malformed numbers.
            }
        }
        return new Result("", null, "Ping goes from 0 to 500 ms, for example /sbu practice order 80");
    }
}

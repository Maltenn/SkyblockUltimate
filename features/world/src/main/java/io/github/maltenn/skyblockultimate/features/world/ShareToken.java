package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

final class ShareToken {
    // These expressions read the player's editable input only.
    private static final Pattern COMMAND = Pattern.compile(
            "(?i)^/(pc|p +chat|party +chat|ac|gc|oc|cc|msg +\\S+|w +\\S+|r) +");
    final String token;
    private final Pattern word;

    ShareToken(String setting) {
        this(setting, "!inq");
    }

    ShareToken(String setting, String fallback) {
        token = setting.length() >= 2 && setting.length() <= 8 && setting.chars().noneMatch(
                c -> c == '§' || Character.isWhitespace(c) || Character.isSpaceChar(c) || Character.isISOControl(c))
                ? setting : fallback;
        word = Pattern.compile("(?iU)(?<!\\w)" + Pattern.quote(token) + "(?!\\w)");
    }

    record Match(String input, String channel, int start, int end) {
        Optional<String> apply(String fill) {
            String line = input.substring(0, start) + fill + input.substring(end);
            return line.length() <= 256 && line.indexOf('§') < 0 && line.indexOf('\n') < 0
                    && line.indexOf('\r') < 0 ? Optional.of(line) : Optional.empty();
        }
    }

    Optional<Match> find(String input) {
        int body = 0;
        String channel = "current channel";
        if (input.stripLeading().startsWith("/")) {
            var command = COMMAND.matcher(input);
            if (!command.find()) return Optional.empty();
            body = command.end();
            channel = switch (command.group(1).split(" ", 2)[0].toLowerCase(Locale.ROOT)) {
                case "pc", "party", "p" -> "party";
                case "ac" -> "all chat";
                case "gc" -> "guild";
                case "oc" -> "officer";
                case "cc" -> "co-op";
                default -> "private";
            };
        }
        var hit = word.matcher(input);
        return hit.find(body) ? Optional.of(new Match(input, channel, hit.start(), hit.end())) : Optional.empty();
    }

    static String fill(RareKind kind, Vec3 point) {
        return String.format(Locale.ROOT, "x: %d, y: %d, z: %d | %s", (long) Math.floor(point.x()),
                (long) Math.floor(point.y()), (long) Math.floor(point.z()), kind.word);
    }
}

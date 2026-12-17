package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

/** Only message bodies are editable. Leave command names and private recipients intact. */
final class ShareText {
    private final String token;
    private final Pattern word;

    ShareText(String setting) {
        token = setting.length() >= 2 && setting.length() <= 8 && setting.indexOf('§') < 0
                && setting.chars().noneMatch(c -> Character.isWhitespace(c) || Character.isSpaceChar(c))
                ? setting : "!vq";
        word = Pattern.compile("(?<!\\w)" + Pattern.quote(token) + "(?!\\w)",
                Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CHARACTER_CLASS);
    }

    String token() {
        return token;
    }

    static Optional<String> channel(String input) {
        if (!input.startsWith("/") && input.stripLeading().startsWith("/")) return Optional.empty();
        if (!input.startsWith("/")) return Optional.of("current channel");
        String command = input.split(" ", 2)[0].toLowerCase(Locale.ROOT);
        return Optional.ofNullable(switch (command) {
            case "/pc" -> "party";
            case "/p", "/party" -> input.regionMatches(true, command.length(), " chat ", 0, 6)
                    ? "party" : null;
            case "/gc" -> "guild";
            case "/oc" -> "officer";
            case "/cc" -> "co-op";
            case "/ac" -> "all chat";
            case "/msg", "/w", "/r" -> "private";
            default -> null;
        });
    }

    private int body(String input) {
        if (!input.startsWith("/")) return 0;
        int space = input.indexOf(' ');
        if (space < 0) return input.length();
        return switch (input.substring(0, space).toLowerCase(Locale.ROOT)) {
            case "/p", "/party" -> space + 6;
            case "/msg", "/w" -> {
                int start = space + 1;
                while (start < input.length() && input.charAt(start) == ' ') start++;
                int end = input.indexOf(' ', start);
                yield end < 0 ? input.length() : end + 1;
            }
            default -> space + 1;
        };
    }

    record Match(String input, String channel, int start, int end) {
        Optional<String> apply(String target) {
            String result = input.substring(0, start) + target + input.substring(end);
            if (result.length() > 256 || result.indexOf('§') >= 0 || result.indexOf('\n') >= 0
                    || result.indexOf('\r') >= 0) return Optional.empty();
            return Optional.of(result);
        }
    }

    Optional<Match> find(String input) {
        if (!input.toLowerCase(Locale.ROOT).contains(token.toLowerCase(Locale.ROOT))) return Optional.empty();
        var destination = channel(input);
        if (destination.isEmpty()) return Optional.empty();
        var match = word.matcher(input);
        if (!match.find(body(input))) return Optional.empty();
        return Optional.of(new Match(input, destination.get(), match.start(), match.end()));
    }

    static String fill(Vec3 point, String server) {
        return "x: " + (long) Math.floor(point.x()) + ", y: " + (long) Math.floor(point.y())
                + ", z: " + (long) Math.floor(point.z()) + " | Vanquisher"
                + (server.isBlank() ? "" : " " + server);
    }

    Optional<String> apply(String input, String target) {
        return find(input).flatMap(match -> match.apply(target));
    }
}

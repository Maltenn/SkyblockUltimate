package io.github.maltenn.skyblockultimate.features.everyday;

import java.util.HashSet;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.StringTokenizer;

final class BridgeRewrite {
    private BridgeRewrite() {}

    /**
     * @param labelAt where the label starts in {@code text}
     * @param nameAt where the author starts in {@code text}
     */
    record Bridged(String channel, String bot, String name, String message, String text, String label,
                   int labelAt, int nameAt) {}

    record Rules(Set<String> botsLower, boolean officer, String style, String label) {
        static Rules parse(String bots, boolean officer, String style, String label) {
            var names = new HashSet<String>();
            var tokens = new StringTokenizer(bots, ", ");
            while (tokens.hasMoreTokens()) names.add(tokens.nextToken().toLowerCase(Locale.ROOT));
            String trimmed = label.strip();
            boolean valid = !trimmed.isEmpty() && trimmed.length() <= 16 && trimmed.chars().allMatch(c ->
                    c >= 'A' && c <= 'Z' || c >= 'a' && c <= 'z' || c >= '0' && c <= '9' || c == '_');
            return new Rules(Set.copyOf(names), officer, style, valid ? trimmed : "Discord");
        }
    }

    static Optional<Bridged> rewrite(String line, Rules rules) {
        if (rules.botsLower().isEmpty()) return Optional.empty();
        var guild = BridgePatterns.GUILD_LINE.compiled().matcher(line);
        if (!guild.matches()) return Optional.empty();
        String channel = guild.group("channel");
        String bot = guild.group("bot");
        if (channel.equals("Officer") && !rules.officer()
                || !rules.botsLower().contains(bot.toLowerCase(Locale.ROOT))) return Optional.empty();

        String body = guild.group("body");
        String label = rules.label();
        String plain = label + " > ";
        String bracketed = "[" + label + "] ";
        if (body.startsWith(plain)) body = body.substring(plain.length());
        else if (body.startsWith(bracketed)) body = body.substring(bracketed.length());

        var split = BridgePatterns.BODY.compiled().matcher(body);
        if (!split.matches()) return Optional.empty();
        String name = split.group("name").strip();
        String message = split.group("message");
        if (name.isEmpty() || message.isBlank()) return Optional.empty();
        boolean brief = rules.style().equals("short");
        int labelAt = brief ? 0 : channel.length() + 3;
        int nameAt = labelAt + label.length() + (brief ? 3 : 2);
        String text = brief
                ? label + " > " + name + ": " + message
                : channel + " > " + label + " [" + name.replace(']', ')') + "]: " + message;
        return Optional.of(new Bridged(channel.toLowerCase(Locale.ROOT), bot, name, message, text,
                label, labelAt, nameAt));
    }
}

package io.github.maltenn.skyblockultimate.core.alert;

import java.util.Objects;

/**
 * One line the mod writes into the player's own chat, with who wrote it. A line without a feature and a rule
 * comes from the mod itself, such as the answer to a command.
 *
 * @param feature the id of the feature that speaks, or empty
 * @param rule the name of the player's own rule that speaks, or empty
 * @param text the words, without the mod's prefix
 * @param hover more about the words, or empty
 * @param button the label of a button after the words, or empty
 * @param command what the button runs, one of the mod's own client commands
 */
public record ChatLine(String feature, String rule, String text, String hover, String button, String command) {
    public ChatLine {
        Objects.requireNonNull(feature);
        Objects.requireNonNull(rule);
        Objects.requireNonNull(text);
        Objects.requireNonNull(hover);
        Objects.requireNonNull(button);
        Objects.requireNonNull(command);
    }

    /** A line of the mod itself. */
    public static ChatLine mod(String text) {
        return new ChatLine("", "", text, "", "", "");
    }

    /** The whole line as plain text, without its button. */
    public String plain() {
        return AlertCenter.CHAT_PREFIX + text;
    }
}

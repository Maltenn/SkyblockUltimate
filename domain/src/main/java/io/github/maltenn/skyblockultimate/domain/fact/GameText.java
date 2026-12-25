package io.github.maltenn.skyblockultimate.domain.fact;

import java.util.Objects;

/**
 * A piece of game text in two forms.
 *
 * @param plain the text as the player reads it, without any formatting. Parsers match on this.
 * @param formatted the same text with legacy section-sign codes ({@code §6} for gold, {@code §l}
 *     for bold, {@code §r} for reset), for the rare parser that needs colours. Colours that have
 *     no legacy code are left out.
 */
public record GameText(String plain, String formatted) {
    public static final GameText EMPTY = new GameText("", "");

    public GameText {
        Objects.requireNonNull(plain, "plain");
        Objects.requireNonNull(formatted, "formatted");
        if (formatted.equals(plain)) {
            formatted = plain; // most text has no codes: keep it once
        }
    }

    /** Text without formatting, for tests and fixtures. */
    public static GameText of(String plain) {
        return new GameText(plain, plain);
    }
}

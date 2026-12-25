package io.github.maltenn.skyblockultimate.api.ui;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.Objects;

/**
 * A colour, either fixed or named by a theme token. Built-in widgets use tokens so that themes and
 * packs can restyle them; a fixed colour is for content whose colour carries meaning (rarity).
 */
@Experimental
public sealed interface ColorRef {
    /** A fixed colour, packed as {@code 0xAARRGGBB}. */
    record Fixed(int argb) implements ColorRef {
    }

    /** A colour looked up in the active theme, for example {@code text} or {@code accent}. */
    record Token(Id token) implements ColorRef {
        public Token {
            Objects.requireNonNull(token);
        }
    }

    /** A theme colour at a strength of its own, whatever the theme's alpha is. Make one with {@link #withOpacity}. */
    record Clear(Token of, int percent) implements ColorRef {
        public Clear {
            Objects.requireNonNull(of);
            percent = Math.clamp(percent, 0, 100);
        }
    }

    /** This colour at {@code percent} opacity, 0 (not drawn) to 100 (solid). */
    default ColorRef withOpacity(int percent) {
        return switch (this) {
            case Fixed fixed -> new Fixed(Math.round(Math.clamp(percent, 0, 100) * 2.55f) << 24 | fixed.argb & 0xFFFFFF);
            case Token token -> new Clear(token, percent);
            case Clear clear -> new Clear(clear.of, percent);
        };
    }

    static ColorRef argb(int argb) {
        return new Fixed(argb);
    }

    /** An opaque colour from {@code 0xRRGGBB}. */
    static ColorRef rgb(int rgb) {
        return new Fixed(0xFF000000 | rgb);
    }

    static ColorRef token(String token) {
        return new Token(Id.of(token));
    }
}

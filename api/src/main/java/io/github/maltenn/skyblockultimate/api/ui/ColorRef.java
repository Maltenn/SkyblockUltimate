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

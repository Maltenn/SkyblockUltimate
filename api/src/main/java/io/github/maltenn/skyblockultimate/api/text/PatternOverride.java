package io.github.maltenn.skyblockultimate.api.text;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.List;
import java.util.Objects;

/**
 * A replacement expression for a {@link TextPattern}, as the data repository delivers it when
 * Hypixel changes a message's wording.
 *
 * @param regex the new expression; must keep the declared pattern's named groups
 * @param examples real lines in the new wording that the expression must match. Empty means the
 *     override only fixes the expression and must still match the declared examples.
 */
@Experimental
public record PatternOverride(String regex, List<String> examples) {
    public PatternOverride {
        Objects.requireNonNull(regex, "regex");
        examples = List.copyOf(examples);
    }

    /** An override that must still match the declared examples. */
    public static PatternOverride of(String regex) {
        return new PatternOverride(regex, List.of());
    }
}

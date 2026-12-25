package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.OptionalDouble;

/** Bazaar text that more than one part of the mod relies on. */
@Experimental
public final class BazaarPatterns {
    private BazaarPatterns() {}

    /** Source: SkyHanni BazaarApi.kt (inventory.bazaar instantsell.tax), Skysoft BazaarTrackerParsing.kt; VERIFIED
     * 2026-12-17_15-08-49.jsonl */
    public static final TextPattern TAX = TextPattern.of("items.bazaar_tax",
            "^Current tax: (?<tax>[0-9]+(?:[.][0-9]+)?)%$",
            "Current tax: 1%", "Current tax: 1.25%", "Current tax: 1.1%");

    /** The tax rate a Bazaar page shows, as a fraction. */
    public static OptionalDouble tax(Menu menu) {
        var match = TAX.compiled().matcher(""); // one for the page: a matcher per line was 12 KB each time a page changed
        for (var item : menu.items()) {
            for (String line : item.lore()) {
                if (match.reset(line.strip()).matches()) {
                    double percent = Double.parseDouble(match.group("tax"));
                    if (percent > 0 && percent <= 10) return OptionalDouble.of(percent / 100);
                }
            }
        }
        return OptionalDouble.empty();
    }
}

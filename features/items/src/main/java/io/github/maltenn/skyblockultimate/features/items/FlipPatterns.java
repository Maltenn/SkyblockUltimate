package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.OptionalDouble;

final class FlipPatterns {
    private FlipPatterns() {}

    /** Source: SkyHanni BazaarApi.kt (inventory.bazaar instantsell.tax), Skysoft BazaarTrackerParsing.kt; VERIFIED
     * 2026-12-17_15-08-49.jsonl */
    static final TextPattern TAX = TextPattern.of("items.bazaar_tax", "^Current tax: (?<tax>[0-9]+(?:[.][0-9]+)?)%$",
            "Current tax: 1%", "Current tax: 1.25%", "Current tax: 1.1%");

    static OptionalDouble tax(Menu menu) {
        for (var item : menu.items()) {
            for (String line : item.lore()) {
                var match = TAX.compiled().matcher(line.strip());
                if (match.matches()) {
                    double percent = OrderPatterns.number(match.group("tax"));
                    if (percent > 0 && percent <= 10) return OptionalDouble.of(percent / 100);
                }
            }
        }
        return OptionalDouble.empty();
    }
}

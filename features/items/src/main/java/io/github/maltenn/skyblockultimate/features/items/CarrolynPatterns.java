package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

/** The page of the SkyBlock Level guide that lists what Carrolyn was given: {@code Tasks ➜ Miscellaneous}. */
final class CarrolynPatterns {
    /** Source: a live recording of the menu; VERIFIED */
    static final TextPattern TASK = TextPattern.of("menu.items.carrolyn_task",
            "Carrolyn's Exportable Crops", "Carrolyn's Exportable Crops");
    /** Source: a live recording of the menu ("✖"); the tick is on other finished steps of these pages. OBSERVED */
    static final TextPattern CROP = TextPattern.of("lore.items.carrolyn_crop",
            "(?<mark>[✔✖]) Export 3,000x (?<crop>.+)", "✖ Export 3,000x Half-Eaten Mushroom", "✔ Export 3,000x Fine Flour");

    private CarrolynPatterns() {}
}

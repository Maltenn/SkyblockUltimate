package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class RareCropPatterns {
    /** Source: SkyHanni RareCropTracker.kt and GardenBurrowingSporesNotifier.kt,
     * Skyblocker RareCropFilter.java and SkyBlockIcons.java, Skysoft ProfitDropMessages.kt; OBSERVED */
    static final TextPattern CROP = TextPattern.anchored("chat.garden.rare_crop", "RARE CROP! ",
            "(?<very>VERY )?RARE CROP! ++(?<item>[^()]+?)"
                    + "(?: +\\(\\+(?<bonus>\\d[\\d,]*(?:\\.\\d+)?) *[☘\\p{Co}]?\\))?"
                    + "(?<donated> +\\(automatically donated\\))?(?: +\\([^()]*\\))*",
            "RARE CROP! Cropie (+97)", "RARE CROP! Cane Knot (+137.6)",
            "RARE CROP! Seasoning (+115) (automatically donated)",
            "VERY RARE CROP! Burrowing Spores", "RARE CROP! Cropie (+97\uE02B)",
            "RARE CROP! Cane Knot (+137.6\uE02B)",
            "RARE CROP! Seasoning (+115\uE02B) (automatically donated)");

    static final List<TextPattern> ALL = List.of(CROP);

    private RareCropPatterns() {}
}

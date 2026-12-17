package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

/** Synthetic examples pending a Grubber and orb recording. */
public final class MotesPatterns {
    private MotesPatterns() {}

    private static final String AMOUNT = "(?<amount>\\d+(?:,\\d{3})*(?:\\.\\d+)?)";
    public static final TextPattern SELL = TextPattern.of("lore.rift.motes_sell",
            "(?i)(?:Sell price:|(?:Click to )?Sell for:?|Motes Grubber pays:?) +" + AMOUNT + " Motes[!.]?",
            "Sell price: 1,284.5 Motes", "Click to sell for 230 Motes!");
    public static final TextPattern ORB = TextPattern.anchored("chat.rift.motes_orb", "Motes",
            "(?:You picked up |You gained |Orb! )?\\+?" + AMOUNT
                    + " Motes(?: and |, | )\\+?\\d+(?:\\.\\d+)?(?:s| seconds?) (?:of )?Rift Time[!.]?",
            "You picked up 25 Motes and 2s of Rift Time!", "+28.5 Motes, +3s Rift Time");
    public static final TextPattern GRUBBER = TextPattern.of("menu.rift.motes_grubber",
            "(?:The )?Motes Grubber", "Motes Grubber", "The Motes Grubber");
    public static final TextPattern LIFETIME = TextPattern.of("tab.rift.lifetime_motes",
            "(?i)(?:Lifetime Motes|(?:Total )?Motes (?:Earned|Gained)): +" + AMOUNT,
            "Lifetime Motes: 1,208,480.5", "Motes Earned: 48,160");
    public static final List<TextPattern> ALL = List.of(SELL, ORB, GRUBBER, LIFETIME);

    static double amount(String text) {
        return Double.parseDouble(text.replace(",", ""));
    }
}

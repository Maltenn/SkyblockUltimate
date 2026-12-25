package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

public final class MotesPatterns {
    private MotesPatterns() {}

    private static final String AMOUNT = "(?<amount>\\d+(?:,\\d{3})*(?:\\.\\d+)?)";
    /** Source: Skyblocker McGrubberUpdater.java; OBSERVED */
    public static final TextPattern SELL = TextPattern.of("lore.rift.motes_sell",
            "(?i)(?:(?:Sell price:|(?:Click to )?Sell for:?|Motes Grubber pays:?) +)?" + AMOUNT + " Motes[!.]?",
            "1,284.5 Motes", "Sell price: 1,284.5 Motes", "Click to sell for 230 Motes!");
    /** Source: SkyHanni RiftMotesOrb.kt, Skyblocker McGrubberUpdater.java; OBSERVED */
    public static final TextPattern ORB = TextPattern.anchored("chat.rift.motes_orb", "Motes",
            "(?:(?=ORB! Picked up )|(?=.*Rift Time))(?:ORB! Picked up |You picked up |You gained |Orb! )?\\+?" + AMOUNT
                    + " Motes(?:(?: and |, (?:recovered )?| )\\+?\\d+(?:\\.\\d+)?"
                    + "(?:s| seconds?|ф|\\x{e020}) (?:of )?Rift Time)?[!.]?",
            "ORB! Picked up +10 Motes!", "ORB! Picked up +25 Motes, recovered +2ф Rift Time!",
            "ORB! Picked up +25 Motes, recovered +2\uE020 Rift Time!",
            "You picked up 25 Motes and 2s of Rift Time!", "+28.5 Motes, +3s Rift Time");
    /** Source: Skyblocker McGrubberUpdater.java; OBSERVED */
    public static final TextPattern GRUBBER = TextPattern.of("menu.rift.motes_grubber",
            "(?:The )?Motes Grubber", "Motes Grubber", "The Motes Grubber");
    /** Source: SkyHanni MotesSession.kt; OBSERVED */
    public static final TextPattern LIFETIME = TextPattern.of("tab.rift.lifetime_motes",
            "(?i)\\s*(?:Lifetime Motes|(?:Total )?Motes (?:Earned|Gained)): +" + AMOUNT,
            " Lifetime Motes: 593,922", "Lifetime Motes: 1,208,480.5", "Motes Earned: 48,160");
    /** Source: SkyHanni TabWidget.kt; OBSERVED */
    public static final TextPattern WIDGET = TextPattern.of("tab.rift.motes_widget",
            "(?i)(?:Good to know|Rift Info):?", "Good to know:", "Good to know", "Rift Info");
    /** Source: SkyHanni 9.8.0 ScoreboardPattern.kt; OBSERVED */
    public static final TextPattern BALANCE = TextPattern.of("sidebar.rift.motes_present",
            "Motes:.*", "Motes: 137,242", "Motes: 2,868,062.5 (+10)");
    public static final List<TextPattern> ALL = List.of(SELL, ORB, GRUBBER, LIFETIME, WIDGET, BALANCE);

    static double amount(String text) {
        return Double.parseDouble(text.replace(",", ""));
    }
}

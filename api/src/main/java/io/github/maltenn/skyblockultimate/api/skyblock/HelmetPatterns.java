package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

/** What the High Class Archfiend Helmet says right after a drop it doubled or deleted. Read through {@link HelmetDrops}. */
@Experimental
public final class HelmetPatterns {
    private HelmetPatterns() {
    }

    private static final String ITEM = "(?:an? )?(?<item>.+?)(?: x(?<count>\\d[\\d,]{0,11}))?!";
    private static final String YOU = "You(?:r High Class Archfiend Helmet)? just ";

    /** Source: Feesh RareDropsPublisher.kt (DROP_DOUBLED_PATTERN and its comments), SBO ArchfiendHelmet.kt (both ways to begin); OBSERVED */
    public static final TextPattern DOUBLED = TextPattern.anchored("chat.drop.helmet_doubled", "JACKPOT!",
            "JACKPOT! " + YOU + "DOUBLED " + ITEM,
            "JACKPOT! You just DOUBLED a [Lvl 1] Flying Fish!", "JACKPOT! You just DOUBLED a Enchanted Raw Cod x8!",
            "JACKPOT! You just DOUBLED a Enchanted Book (Prosperity I)!",
            "JACKPOT! You just DOUBLED a Enchanted Book (Piscary VI)!",
            "JACKPOT! Your High Class Archfiend Helmet just DOUBLED a Isopod Husk!");
    /** Source: Feesh RareDropsPublisher.kt (DROP_DELETED_PATTERN and its comments), SBO ArchfiendHelmet.kt (both ways to begin); OBSERVED */
    public static final TextPattern DELETED = TextPattern.anchored("chat.drop.helmet_deleted", "WOMP WOMP!",
            "WOMP WOMP! " + YOU + "DELETED " + ITEM,
            "WOMP WOMP! You just DELETED a Isopod Husk!", "WOMP WOMP! You just DELETED a Prismarine Crystals x32!",
            "WOMP WOMP! You just DELETED a Enchanted Book (Flash I)!",
            "WOMP WOMP! Your High Class Archfiend Helmet just DELETED a Isopod Husk!");
    /** Some lines after a dye's own line. Source: Feesh RareDropsPublisher.kt (DYE_DOUBLED_MESSAGE, DYE_DELETED_MESSAGE), SBO ArchfiendHelmet.kt; OBSERVED */
    public static final TextPattern DYE = TextPattern.anchored("chat.drop.helmet_dye", "High Class Archfiend Helmet!",
            "(?:Miraculously|Tragically), this item was (?<outcome>DOUBLED|DELETED) by their High Class Archfiend Helmet!",
            "Miraculously, this item was DOUBLED by their High Class Archfiend Helmet!",
            "Tragically, this item was DELETED by their High Class Archfiend Helmet!");

    public static final List<TextPattern> ALL = List.of(DOUBLED, DELETED, DYE);
}

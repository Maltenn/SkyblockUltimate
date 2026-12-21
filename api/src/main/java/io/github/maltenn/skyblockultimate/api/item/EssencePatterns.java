package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

/** Shop and widget lines registered by the domain session. */
@Experimental
public final class EssencePatterns {
    private EssencePatterns() {}

    private static final String TYPE = "(?<type>\\w+(?: \\w+)*)";
    private static final String AMOUNT = "(?<amount>\\d{1,12}|\\d{1,3}(?:,\\d{3}){1,3})";
    /** Source: SkyHanni EssenceShopHelper.kt, Skyblocker EssenceShopAdder.java; OBSERVED */
    public static final TextPattern TITLE = TextPattern.of("items.essence_shop_title", TYPE + " Essence Shop",
            "Gold Essence Shop", "Wither Essence Shop", "Crimson Essence Shop");
    /** Source: SkyHanni EssenceShopHelper.kt, CurrencyApi.kt; OBSERVED */
    public static final TextPattern HEADER = TextPattern.of("items.essence_shop_owned",
            "Your " + TYPE + " Essence: " + AMOUNT, "Your Undead Essence: 12,664", "Your Wither Essence: 2,275",
            "Your Undead Essence: 28,439", "Your Wither Essence: 1,204");
    /** The tab widget exists (Skyblocker EssenceWidget.java) but no mod shows its line form. Source: no reference; UNVERIFIED */
    public static final TextPattern TAB = TextPattern.of("items.essence_tab",
            TYPE + ": " + AMOUNT, "Wither: 1,234");
    /** Source: Skyblocker EssenceShopPrice.java; OBSERVED */
    public static final TextPattern COST = TextPattern.of("items.essence_cost",
            "(?:Cost:?\\s+)?" + AMOUNT + " " + TYPE + " Essence",
            "Cost 1,500 Wither Essence", "1,500 Wither Essence", "Cost: 100 Forest Essence");
    /**
     * The lore header above the cost lines, singular or plural, with or without a colon. Prefixes
     * are listed one by one so ability lines like "Mana Cost: 100" stay out.
     * Source: SkyHanni LoreCostUtils.kt; OBSERVED
     */
    public static final TextPattern LABEL = TextPattern.of("items.essence_cost_label",
            "(?:Donation )?Costs?(?: to unlock)?:?", "Cost", "Cost:", "Costs", "Cost to unlock:", "Donation Cost:");
    /** Source: SkyHanni EssenceShopHelper.kt, Skyblocker EssenceShopAdder.java ("UNLOCKED"); OBSERVED. Maxed forms unverified. */
    public static final TextPattern DONE = TextPattern.of("items.essence_perk_done",
            "(?i)(?:.* UNLOCKED|(?:already )?(?:unlocked|maxed(?: out)?|max level))(?:[!.])?", "UNLOCKED", "Maxed out!");

    public static final List<TextPattern> ALL = List.of(TITLE, HEADER, TAB, COST, LABEL, DONE);
}

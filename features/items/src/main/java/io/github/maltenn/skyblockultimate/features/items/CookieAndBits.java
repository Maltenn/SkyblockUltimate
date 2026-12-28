package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.EssencePatterns;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.item.Tooltips;
import io.github.maltenn.skyblockultimate.api.price.AuctionFees;
import io.github.maltenn.skyblockultimate.api.price.BazaarTax;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.skyblock.CookieBuff;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.regex.Matcher;


/**
 * Booster Cookie and Bits (roadmap M2, economy 6): a HUD line with the Bits on hand and the time
 * left on the Cookie Buff (from the tab list's Cookie Buff widget, else the tab footer), and in the Bits shop a tooltip
 * line with coins per Bit, so the best thing to buy with Bits is easy to see.
 *
 * <p>Whole months in tab text use a 30-day estimate.
 */
@RegisterFeature(id = "items.cookie_bits")
public final class CookieAndBits implements Feature {
    private static final ValueKey<Long> COOKIE_SECONDS = CookieBuff.SECONDS;

    @Override
    public void activate(FeatureContext context) {
        CookieBuff.READING.join(context);
        Prices prices = context.service(Prices.class);
        Values values = context.service(Values.class);
        context.own(context.service(Tooltips.class).add(context.featureId(), item -> coinsPerBit(item, prices,
                BazaarTax.points(values), AuctionFees.claimRate(values))));
        context.own(context.service(Hud.class).add(HudWidget.builder("items.cookie_bits")
                .name("hud.items.cookie_bits")
                .placement(Placement.below(Id.of("everyday.coin_tracker"), 4))
                .content(CookieAndBits::content)
                .hiddenByDefault() // density first: the player adds it in the editor
                .rows(1) // the buff; Bits (on the sidebar) wait for the details key
                .preview(SkyblockValues.BITS, 12_500L)
                .preview(COOKIE_SECONDS, 3L * 86_400 + 4 * 3_600)
                .build()));
    }

    /** The Booster Cookie's symbol: the catalog's cookie, else the vanilla one. */
    static final String COOKIE_ICON = "cookie";
    /** Bits' symbol: the diamond the Booster Cookie menu shows them with. */
    static final String BITS_ICON = "diamond";

    static Element content(ValueReader values) {
        Optional<Long> bits = values.get(SkyblockValues.BITS);
        Optional<Long> cookie = values.get(COOKIE_SECONDS);
        if (bits.isEmpty() && cookie.isEmpty()) {
            return Element.EMPTY;
        }
        // One row; Bits are on the sidebar already, so they wait for the details key (density first).
        // Round 5: symbols instead of words, the cookie and the diamond the Booster Cookie menu shows Bits with.
        Element buff = cookie.map(s -> s <= 0 ? Ui.itemRow(COOKIE_ICON, "Booster Cookie", "Off", Tone.WARNING)
                : Ui.itemRow(COOKIE_ICON, "Booster Cookie", duration(s) + " left", Tone.NEUTRAL)).orElse(Element.EMPTY);
        return Ui.card(Element.EMPTY, List.of(buff,
                Ui.itemRow(BITS_ICON, "Bits", bits.map(Format::shortNumber).orElse("Not read yet"), Tone.NEUTRAL)));
    }

    /** What is left of the sale after tax and fees. Nothing on Ironman, where an item from the shop is not for sale. */
    static List<TooltipLine> coinsPerBit(SkyblockItem item, Prices prices, long tax, double claim) {
        if (prices.valuation() == Valuation.NPC) return List.of();
        List<String> lore = item.lore();
        for (int i = 0; i + 1 < lore.size(); i++) {
            if (!ItemMatches.matches(EssencePatterns.LABEL, lore.get(i).strip(), "Cost")) {
                continue;
            }
            Matcher cost = ItemPatterns.BITS_COST.compiled().matcher(lore.get(i + 1).strip());
            if (!cost.matches()) {
                return List.of();
            }
            long bits = Long.parseLong(cost.group(1).replace(",", ""));
            OptionalDouble value = prices.value(item);
            if (bits <= 0 || value.isEmpty()) {
                return List.of();
            }
            int count = Math.max(1, item.count());
            double sale = CraftCost.sale(prices, tax, claim, prices.priceKey(item), count);
            // Without a market an NPC still buys it, without a fee.
            double stack = sale > 0 ? sale : value.getAsDouble() * count;
            return List.of(new TooltipLine("Coins per Bit: " + Format.coins(stack / bits),
                    TooltipLine.AQUA));
        }
        return List.of();
    }

    static String duration(long seconds) {
        long days = seconds / 86_400;
        long hours = seconds % 86_400 / 3_600;
        long minutes = seconds % 3_600 / 60;
        if (days > 0) {
            return days + "d " + hours + "h";
        }
        if (hours > 0) {
            return hours + "h " + minutes + "m";
        }
        return minutes + "m";
    }
}

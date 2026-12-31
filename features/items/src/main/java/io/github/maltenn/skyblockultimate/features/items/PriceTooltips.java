package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.PetSkills;
import io.github.maltenn.skyblockultimate.api.item.ProductNames;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.item.Tooltips;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;

/**
 * Prices under every SkyBlock item's tooltip (roadmap M2, economy 1): Bazaar instant buy and sell,
 * lowest BIN and the NPC price, for one item and, for stacks, for the whole stack. Each line can be
 * switched off; a price nobody knows is left out rather than shown as zero.
 */
@RegisterFeature(id = "items.price_tooltips")
public final class PriceTooltips implements Feature {
    public static final Setting<Boolean> BAZAAR = Setting.toggle("items.price_tooltips.bazaar", true);
    public static final Setting<Boolean> LOWEST_BIN = Setting.toggle("items.price_tooltips.lowest_bin", true);
    public static final Setting<Boolean> NPC = Setting.toggle("items.price_tooltips.npc", true);
    /** For stacks, show the price of the whole stack beside the price of one. */
    public static final Setting<Boolean> STACK = Setting.toggle("items.price_tooltips.stack", true);

    /** The hovered drop of the RNG meter: a tooltip is made again on every frame. */
    private MenuItem rngItem;
    private List<Tooltips.MenuLine> rngLines = List.of();

    @Override
    public void activate(FeatureContext context) {
        Prices prices = context.service(Prices.class);
        Settings settings = context.service(Settings.class);
        Tooltips tooltips = context.service(Tooltips.class);
        context.own(tooltips.add(context.featureId(), item -> lines(item, prices, settings)));
        var cards = new PriceCards(prices, settings, context.service(InstantSource.class));
        rngItem = null;
        context.on(PricesUpdated.class, event -> {
            cards.refresh();
            rngItem = null;
        });
        for (Setting<Boolean> option : List.of(BAZAAR, LOWEST_BIN, NPC, STACK)) {
            context.own(settings.onChange(option, ignored -> {
                cards.refresh();
                rngItem = null;
            }));
        }
        context.own(tooltips.addPrice(context.featureId(), cards));
        context.own(tooltips.addMenu(context.featureId(), (menu, item) -> item.skyblockId().isEmpty()
                && ExperimentPatterns.RNG_METER.compiled().matcher(menu.title()).matches()
                ? rngDrop(item, prices, settings) : List.of()));
    }

    static List<TooltipLine> lines(SkyblockItem item, Prices prices, Settings settings) {
        if (MenuPicture.is(item, prices)) return List.of();
        int count = settings.get(STACK) ? Math.max(1, item.count()) : 1;
        String key = prices.exactKey(item);
        var lines = lines(key, item.id(), count, prices, settings);
        String like = prices.upgradedKey(item);
        if (settings.get(LOWEST_BIN) && !like.equals(key)) {
            lines.add(new TooltipLine("Lowest BIN, " + ListingPrice.words(like).orElse("") + ": "
                    + price(prices.lowestBin(like), count), TooltipLine.GOLD));
        }
        return lines;
    }

    /** The Experimentation Table's RNG meter shows drops without an id: only the name says what they are. */
    private List<Tooltips.MenuLine> rngDrop(MenuItem item, Prices prices, Settings settings) {
        if (item != rngItem) {
            rngLines = findRngDrop(item, prices, settings);
            rngItem = item;
        }
        return rngLines;
    }

    private static List<Tooltips.MenuLine> findRngDrop(MenuItem item, Prices prices, Settings settings) {
        String key = switch (RewardLine.parse(item.name().strip(), Optional.empty())) {
            case RewardLine.Bottle bottle -> bottle.id();
            case RewardLine.Book book -> ProductNames.book(book.enchant(), book.level());
            case RewardLine.Pet pet -> Rarity.ofColour(item.nameColor()).map(rarity -> PetSkills.typeOf(pet.type())
                    + ";" + rarity.ordinal()).orElse("");
            case RewardLine.Item other -> new RewardPricer(prices).id(other.name());
            case RewardLine.Xp ignored -> "";
            case RewardLine.Clicks ignored -> "";
        };
        if (key.isEmpty()) return List.of();
        int after = item.lore().size() - 1;
        return lines(key, key, 1, prices, settings).stream().map(line -> new Tooltips.MenuLine(after, line)).toList();
    }

    private static List<TooltipLine> lines(String key, String id, int count, Prices prices, Settings settings) {
        List<TooltipLine> lines = new ArrayList<>();
        if (settings.get(BAZAAR)) {
            OptionalDouble buy = prices.bazaarBuy(key);
            OptionalDouble sell = prices.bazaarSell(key);
            if (buy.isPresent() || sell.isPresent()) {
                lines.add(new TooltipLine("Bazaar" + (count > 1 ? " (×" + count + ")" : "") + ": Buy "
                        + price(buy, count) + " / Sell " + price(sell, count), TooltipLine.GOLD));
            }
        }
        if (settings.get(LOWEST_BIN)) {
            OptionalDouble bin = prices.lowestBin(key);
            if (bin.isPresent()) {
                lines.add(new TooltipLine("Lowest BIN: " + price(bin, count) + trend(prices, key, count),
                        TooltipLine.GOLD));
            }
        }
        if (settings.get(NPC)) {
            OptionalDouble npc = prices.npcSell(id);
            if (npc.isPresent()) {
                lines.add(new TooltipLine("NPC sell: " + price(npc, count), TooltipLine.YELLOW));
            }
        }
        return lines;
    }

    /** The 1-day and 3-day typical lowest BIN of one item, on the same line: {@code  · usual 1d 940M · 3d 930M}. */
    static String trend(Prices prices, String key, int count) {
        StringBuilder out = new StringBuilder();
        for (int days : new int[] {1, 3}) {
            OptionalDouble average = prices.averageBin(key, days);
            if (average.isPresent()) {
                out.append(out.isEmpty() ? " · usual " : " · ").append(days).append("d ").append(Format.coins(average.getAsDouble()));
            }
        }
        return out.length() > 0 && count > 1 ? out.append(" each").toString() : out.toString();
    }

    private static String price(OptionalDouble each, int count) {
        if (each.isEmpty()) {
            return "-";
        }
        String one = Format.coins(each.getAsDouble());
        return count > 1 ? Format.coins(each.getAsDouble() * count) + " (" + one + " each)" : one;
    }
}

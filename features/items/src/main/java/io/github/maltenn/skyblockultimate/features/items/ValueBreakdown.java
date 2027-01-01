package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.estimate.ItemEstimate;
import io.github.maltenn.skyblockultimate.api.estimate.Part;
import io.github.maltenn.skyblockultimate.api.item.ItemUpgrades;
import io.github.maltenn.skyblockultimate.api.item.PriceCard;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.item.Tooltips;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * The estimate of the hovered item, worked out once per item and price update: as the price card of
 * our tooltip, and as lines for the game's own.
 */
final class ValueBreakdown implements Tooltips.ShiftProvider, Tooltips.PriceProvider {
    private final Prices prices;
    private final Settings settings;
    private final ItemUpgrades upgrades;
    private boolean stale = true;
    private SkyblockItem last;
    private boolean npc;
    private boolean stars;
    private boolean cosmetics;
    private Optional<ItemEstimate> estimate = Optional.empty();
    private Optional<PriceCard> card = Optional.empty();
    private List<TooltipLine> summary = List.of();
    private List<TooltipLine> expanded;
    private int limit;

    ValueBreakdown(Prices prices, Settings settings, ItemUpgrades upgrades) {
        this.prices = prices;
        this.settings = settings;
        this.upgrades = upgrades;
    }

    void refresh() {
        stale = true;
    }

    @Override
    public Optional<PriceCard> card(SkyblockItem item) {
        update(item);
        return card;
    }

    @Override
    public List<TooltipLine> lines(SkyblockItem item, boolean shiftDown) {
        update(item);
        if (!shiftDown || !settings.get(ItemValue.BREAKDOWN) || estimate.isEmpty()) return summary;
        int rows = settings.get(ItemValue.ROWS).intValue();
        if (expanded == null || rows != limit) {
            limit = rows;
            expanded = expand(estimate.get());
        }
        return expanded;
    }

    private void update(SkyblockItem item) {
        boolean includeStars = settings.get(ItemValue.STARS);
        boolean showCosmetics = settings.get(ItemValue.COSMETICS);
        boolean npcOnly = prices.valuation() == Valuation.NPC;
        if (!stale && npc == npcOnly && stars == includeStars && cosmetics == showCosmetics && item.equals(last)) return;
        stale = false;
        stars = includeStars;
        cosmetics = showCosmetics;
        last = item;
        expanded = null;
        npc = npcOnly;
        if (MenuPicture.is(item, prices)) {
            estimate = Optional.empty();
            card = Optional.empty();
            summary = List.of();
            return;
        }
        if (npc) {
            estimate = Optional.empty();
            var each = prices.worth(item);
            // The estimate slot wins over the general price card. Show only the NPC stack on Shift.
            int count = Math.max(1, item.count());
            if (each.isPresent()) {
                double total = each.getAsDouble() * count;
                var row = new PriceCard.Row("NPC sell", count > 1 ? "×" + count : "", total, false);
                card = Optional.of(new PriceCard("Value", total, "NPC", true, List.of(row), List.of(), List.of()));
            } else {
                card = Optional.empty();
            }
            summary = List.of(new TooltipLine("NPC value: " + card.map(c -> Format.coins(c.coins())).orElse("no price"),
                    TooltipLine.GOLD));
            return;
        }
        estimate = ItemEstimate.of(item, prices, ItemValue.counted(upgrades, includeStars));
        card = estimate.flatMap(e -> e.card(showCosmetics));
        summary = estimate.map(ItemValue::lines).orElse(List.of());
    }

    private List<TooltipLine> expand(ItemEstimate value) {
        List<TooltipLine> rows = new ArrayList<>();
        // The largest first: they are what the limit keeps.
        for (var line : value.lines().stream().sorted(Comparator.comparingDouble(ItemEstimate.Line::coins).reversed()).toList()) {
            rows.add(new TooltipLine(line.label() + (line.detail().isEmpty() ? "" : " (" + line.detail() + ")")
                    + ": +" + Format.coins(line.coins()), TooltipLine.GOLD));
        }
        if (cosmetics && !value.cosmetics().isEmpty()) {
            double coins = value.cosmetics().stream().mapToDouble(Part::coins).sum();
            rows.add(gray("Cosmetic: " + String.join(", ", value.cosmetics().stream().map(Part::label).toList()) + " "
                    + Format.coins(coins) + (value.cosmetics().stream().allMatch(Part::priced) ? "" : "+")
                    + " (not counted)"));
        }
        int hidden = Math.max(0, rows.size() - limit);
        List<TooltipLine> result = new ArrayList<>(summary.subList(0, Math.min(1, summary.size())));
        result.addAll(rows.subList(0, rows.size() - hidden));
        if (hidden > 0) result.add(gray("+" + hidden + " more"));
        if (value.upgraded()) result.add(gray("Cost to build: " + Format.coins(value.raw())));
        if (!value.missing().isEmpty()) {
            result.add(new TooltipLine("No price: " + value.missing().size()
                    + (value.missing().size() == 1 ? " part (" : " parts (") + String.join(", ", value.missing()) + ")",
                    TooltipLine.RED));
        }
        return List.copyOf(result);
    }

    private static TooltipLine gray(String text) {
        return new TooltipLine(text, TooltipLine.GRAY);
    }
}

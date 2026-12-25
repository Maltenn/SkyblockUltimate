package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.ItemUpgrades;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.item.Tooltips;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.features.items.EnchantBooks.Book;
import io.github.maltenn.skyblockultimate.features.items.EnchantBooks.Choice;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalDouble;

/**
 * What an item can still take ({@link MissingUpgrades}), cheapest first, with what each costs today, and the
 * enchantments it has no level of. Only while Shift is held.
 */
@RegisterFeature(id = "items.upgrade_audit")
public final class UpgradeAudit implements Feature {
    public static final Setting<Boolean> ENCHANTS = Setting.toggle("items.upgrade_audit.enchants", true);
    private static final int WRAP = 44;

    private Prices prices;
    private ItemUpgrades upgrades;
    private boolean enchants;
    /** The last tooltip: the game asks again every frame the pointer rests on the item. */
    private SkyblockItem last;
    private long version;
    private Valuation valuation;
    private List<TooltipLine> lines = List.of();

    @Override
    public void activate(FeatureContext context) {
        prices = context.service(Prices.class);
        upgrades = ItemValue.upgrades(context);
        last = null;
        Settings settings = context.service(Settings.class);
        enchants = settings.get(ENCHANTS);
        context.own(settings.onChange(ENCHANTS, on -> {
            enchants = on;
            last = null;
        }));
        context.on(PricesUpdated.class, ignored -> last = null);
        context.own(context.service(Tooltips.class).addWithShift(context.featureId(), (item, shift) ->
                shift ? cached(item) : List.of()));
    }

    private List<TooltipLine> cached(SkyblockItem item) {
        if (item != last || version != prices.catalogVersion() || valuation != prices.valuation()) {
            last = item;
            version = prices.catalogVersion();
            valuation = prices.valuation();
            lines = lines(item, prices, upgrades, enchants);
        }
        return lines;
    }

    static List<TooltipLine> lines(SkyblockItem item, Prices prices, ItemUpgrades upgrades, boolean enchants) {
        String type = MissingUpgrades.type(item);
        if (type.isEmpty()) return List.of();
        // Someone who cannot buy the parts has no use for what they cost on the market.
        boolean coins = prices.valuation() != Valuation.NPC;
        List<TooltipLine> out = new ArrayList<>();
        var missing = MissingUpgrades.of(item, type, prices, upgrades);
        List<Choice> choices = new ArrayList<>(enchants ? EnchantBooks.load().open(item, type) : List.of());
        boolean noUltimate = choices.removeIf(choice -> choice.books().getFirst().ultimate());
        if (!missing.isEmpty()) {
            double total = missing.stream().mapToDouble(part -> part.coins().orElse(0)).sum();
            boolean partial = missing.stream().anyMatch(part -> part.coins().isEmpty());
            out.add(line("Missing upgrades" + (coins && total > 0 ? " · " + Format.coins(total) + (partial ? "+" : "") : ""),
                    TooltipLine.RED));
            for (var part : missing) {
                out.add(line("  " + part.label() + (coins && part.coins().isPresent()
                        ? " · " + Format.coins(part.coins().getAsDouble()) : ""), TooltipLine.GRAY));
            }
        }
        List<String> table = new ArrayList<>();
        List<String> books = new ArrayList<>();
        double cost = 0;
        boolean unpriced = false;
        for (Choice choice : choices) {
            if (choice.books().stream().anyMatch(book -> book.table() > 0)) {
                table.add(choice.label());
                continue;
            }
            books.add(choice.label());
            var price = cheapest(choice, prices);
            cost += price.orElse(0);
            unpriced |= price.isEmpty();
        }
        if (noUltimate) books.add("an ultimate");
        if (!table.isEmpty()) {
            out.add(line("Not enchanted: from the table", TooltipLine.YELLOW));
            wrap(table, out);
        }
        if (!books.isEmpty()) {
            out.add(line("Not enchanted: from books" + (coins && cost > 0 ? " · from " + Format.coins(cost)
                    + (unpriced || noUltimate ? "+" : "") : ""), TooltipLine.YELLOW));
            wrap(books, out);
        }
        return List.copyOf(out);
    }

    /** The first level of the cheapest of them. A book the Bazaar has no order for is left unpriced. */
    private static OptionalDouble cheapest(Choice choice, Prices prices) {
        var source = new EnchantPrices(prices);
        double best = Double.MAX_VALUE;
        for (Book book : choice.books()) {
            for (int level = Math.max(1, book.bazaar()); level <= book.top(); level++) {
                var price = source.book(book.id(), level);
                if (price.isPresent()) {
                    best = Math.min(best, price.getAsDouble());
                    break;
                }
            }
        }
        return best == Double.MAX_VALUE ? OptionalDouble.empty() : OptionalDouble.of(best);
    }

    private static void wrap(List<String> names, List<TooltipLine> out) {
        StringBuilder row = new StringBuilder("  ");
        for (int i = 0; i < names.size(); i++) {
            String word = names.get(i) + (i < names.size() - 1 ? "," : "");
            if (row.length() > 2 && row.length() + word.length() > WRAP) {
                out.add(line(row.toString().stripTrailing(), TooltipLine.GRAY));
                row = new StringBuilder("  ");
            }
            row.append(word).append(' ');
        }
        out.add(line(row.toString().stripTrailing(), TooltipLine.GRAY));
    }

    private static TooltipLine line(String text, int rgb) {
        return new TooltipLine(text, rgb).asDetail();
    }
}

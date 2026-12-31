package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.PriceCard;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.Tooltips;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.OptionalDouble;

/**
 * The one price at the foot of a tooltip, with the others behind Shift: a sell offer for Bazaar
 * products, else the lowest BIN, else what an NPC pays. Stacks show the whole stack.
 */
final class PriceCards implements Tooltips.PriceProvider {
    private final Prices prices;
    private final Settings settings;
    private final InstantSource clock;
    private SkyblockItem last;
    private Optional<PriceCard> card = Optional.empty();

    PriceCards(Prices prices, Settings settings, InstantSource clock) {
        this.prices = prices;
        this.settings = settings;
        this.clock = clock;
    }

    void refresh() {
        last = null;
    }

    @Override
    public Optional<PriceCard> card(SkyblockItem item) {
        if (!item.equals(last)) {
            card = read(item);
            last = item;
        }
        return card;
    }

    private Optional<PriceCard> read(SkyblockItem item) {
        if (MenuPicture.is(item, prices)) return Optional.empty();
        String key = prices.exactKey(item);
        int count = settings.get(PriceTooltips.STACK) ? Math.max(1, item.count()) : 1;
        List<PriceCard.Row> rows = new ArrayList<>();
        if (settings.get(PriceTooltips.BAZAAR)) {
            row(rows, "Sell offer", prices.bazaarBuy(key), count);
            row(rows, "Insta-sell", prices.bazaarSell(key), count);
        }
        if (settings.get(PriceTooltips.LOWEST_BIN)) {
            row(rows, "Lowest BIN", prices.lowestBin(key), count);
            String like = prices.upgradedKey(item);
            if (!like.equals(key)) row(rows, "Lowest BIN", ListingPrice.words(like).orElse(""), prices.lowestBin(like), count);
            for (int days : new int[] {1, 3}) {
                row(rows, days + " day average", prices.averageBin(key, days), count);
            }
        }
        if (settings.get(PriceTooltips.NPC)) {
            row(rows, "NPC sell", prices.npcSell(item.id()), count);
        }
        if (rows.isEmpty()) {
            return Optional.empty();
        }
        var main = rows.removeFirst();
        if (count > 1) {
            rows.addFirst(new PriceCard.Row("Each", "", main.coins() / count, false));
        }
        List<String> notes = new ArrayList<>();
        if (settings.get(PriceTooltips.LOWEST_BIN) && prices.lowestBin(key).isPresent()) {
            FairPrice.ageNote(prices, clock.instant()).ifPresent(notes::add);
        }
        item.pet().ifPresent(pet -> {
            boolean withSkin = key.contains("@");
            int plus = key.lastIndexOf('+');
            String level = plus < 0 ? "any level" : "level " + key.substring(plus + 1) + (key.endsWith("+200") ? "" : " or higher");
            notes.add(withSkin ? "Price with this skin, " + level : "Price for " + level);
            if (!withSkin) pet.skin().ifPresent(skin -> row(rows, "Skin", "not counted",
                    prices.lowestBin("PET_SKIN_" + skin.toUpperCase(Locale.ROOT)), 1));
        });
        if (key.equals("NEW_YEAR_CAKE")) notes.add("Price for any year");
        return Optional.of(new PriceCard(main.label(), main.coins(), count > 1 ? "×" + count : "", false, rows,
                List.of(), notes));
    }

    private static void row(List<PriceCard.Row> rows, String label, OptionalDouble each, int count) {
        row(rows, label, "", each, count);
    }

    private static void row(List<PriceCard.Row> rows, String label, String detail, OptionalDouble each, int count) {
        if (each.isPresent() && each.getAsDouble() > 0) {
            rows.add(new PriceCard.Row(label, detail, each.getAsDouble() * count, false));
        }
    }
}

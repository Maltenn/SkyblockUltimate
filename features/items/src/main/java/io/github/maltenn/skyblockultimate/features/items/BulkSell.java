package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.item.ItemGuard.Action;
import io.github.maltenn.skyblockultimate.api.price.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.*;

/** Shows what the Bazaar's sell-everything buttons give away, and asks once more before a bad sale. */
@RegisterFeature(id = "items.bulk_sell")
public final class BulkSell implements Feature, ItemGuard.Guard {
    public static final Setting<Boolean> TOOLTIP = Setting.toggle("items.bulk_sell.tooltip", true);
    public static final Setting<Boolean> ASK = Setting.toggle("items.bulk_sell.ask", true);
    public static final Setting<Long> MIN_LOSS = Setting.wholeNumber("items.bulk_sell.min_loss", 500_000, 0, 1_000_000_000).onlyIf(ASK);
    public static final Setting<Long> MIN_GAIN_PERCENT = Setting.wholeNumber("items.bulk_sell.min_gain_percent", 5, 0, 100);
    public static final Setting<String> KEEP = Setting.text("items.bulk_sell.keep", "Recombobulator 3000, Booster Cookie").onlyIf(ASK);
    private static final Setting<Boolean> SLOT_LOCK = Setting.toggle("items.slot_lock.enabled", true);
    /** Not worth a line. */
    private static final double SMALL = 10_000;

    private Prices prices;
    private Settings settings;
    private BazaarTax tax;
    private Values values;
    private Map<Integer, SkyblockItem> inventory = Map.of();
    private Set<String> keep = Set.of();
    private Set<String> locks = Set.of();
    private MenuItem shown;
    private List<Tooltips.MenuLine> lines = List.of();

    @Override
    public void activate(FeatureContext context) {
        prices = context.service(Prices.class);
        settings = context.service(Settings.class);
        tax = context.service(BazaarTax.class);
        values = context.service(Values.class);
        inventory = Map.of();
        shown = null;
        keep = NameList.parse(settings.get(KEEP));
        locks = ItemLocks.parse(settings.get(ItemLocks.LOCKED));
        context.own(settings.onChange(KEEP, text -> keep = NameList.parse(text)));
        context.own(settings.onChange(ItemLocks.LOCKED, text -> locks = ItemLocks.parse(text)));
        context.own(settings.onChange(MIN_GAIN_PERCENT, ignored -> shown = null));
        context.own(values.observe(BazaarTax.PERCENT, ignored -> shown = null));
        context.on(PricesUpdated.class, ignored -> shown = null);
        context.on(MenuChanged.class, ignored -> shown = null);
        context.on(InventorySnapshot.class, snapshot -> {
            inventory = snapshot.slots();
            shown = null;
        });
        context.own(context.service(Tooltips.class).addMenu(context.featureId(), (menu, item) -> {
            if (!settings.get(TOOLTIP)) return List.of();
            if (!item.equals(shown)) {
                shown = item;
                lines = BulkSale.read(item.name(), item.lore()).map(this::lines).orElse(List.of());
            }
            return lines;
        }));
        context.own(context.service(ItemGuard.class).add(context.featureId(), this));
    }

    private BulkSale.Check check(BulkSale.Reading reading) {
        var stock = new HashMap<String, Long>();
        if (reading.rest() > 0 && reading.sacks()) {
            values.get(SackStock.STOCK).ifPresent(sacks -> sacks.entries().forEach(entry ->
                    entry.itemId().ifPresent(id -> stock.merge(id, entry.amount(), Long::sum))));
        } else if (reading.rest() > 0) {
            inventory.values().forEach(item -> stock.merge(prices.priceKey(item), (long) item.count(), Long::sum));
        }
        return BulkSale.check(reading, stock, prices, 1 - tax.rate());
    }

    private List<Tooltips.MenuLine> lines(BulkSale.Reading reading) {
        var check = check(reading);
        var texts = new ArrayList<TooltipLine>();
        double offers = check.offerGain();
        if (offers >= SMALL && offers * 100 >= reading.earn() * settings.get(MIN_GAIN_PERCENT)) {
            texts.add(new TooltipLine("As sell offers: " + Format.coins(reading.earn() + offers) + " (+"
                    + Format.coins(offers) + (check.whole() ? ")" : " or more)"), TooltipLine.GREEN));
        }
        double npc = check.npcGain();
        if (npc >= SMALL) {
            var better = check.rows().stream().filter(row -> row.npc() > row.now()).toList();
            texts.add(new TooltipLine((better.size() == 1 ? better.getFirst().name() + ": an NPC pays"
                    : better.size() + " items: an NPC pays") + " +" + Format.coins(npc), TooltipLine.YELLOW));
        }
        var bad = check.bad();
        if (!bad.isEmpty() && bad.getFirst().loss() >= SMALL) {
            var worst = bad.getFirst();
            texts.add(new TooltipLine("Bad price: " + worst.name() + ", " + Format.coins(worst.now()) + " of "
                    + Format.coins(worst.now() + worst.loss()), TooltipLine.RED));
        }
        return texts.stream().map(line -> new Tooltips.MenuLine(reading.earnLine(), line)).toList();
    }

    @Override
    public Optional<String> reason(SkyblockItem item, Action action) {
        if (action != Action.MENU || !settings.get(ASK)) return Optional.empty();
        return BulkSale.read(item.name(), item.lore()).flatMap(reading -> {
            var check = check(reading);
            for (var row : check.rows()) {
                if (locks.contains(row.id())) return Optional.of(row.name() + " is locked");
                if (keep.contains(row.name().toLowerCase(Locale.ROOT)) || keep.contains(row.id().toLowerCase(Locale.ROOT))) {
                    return Optional.of("it sells your " + row.name());
                }
            }
            if (!reading.sacks() && settings.get(SLOT_LOCK) && settings.get(SlotLock.SELL)) {
                var slots = SlotSet.parse(settings.get(SlotLock.SLOTS));
                for (var stack : inventory.entrySet()) {
                    if (slots.contains(stack.getKey()) && check.rows().stream()
                            .anyMatch(row -> row.id().equals(prices.priceKey(stack.getValue())))) {
                        return Optional.of(stack.getValue().name() + " is in a locked slot");
                    }
                }
            }
            var bad = check.bad();
            double loss = bad.stream().mapToDouble(BulkSale.Row::loss).sum();
            if (bad.isEmpty() || loss < settings.get(MIN_LOSS)) return Optional.empty();
            return Optional.of(bad.getFirst().name() + (bad.size() > 1 ? " and " + (bad.size() - 1) + " more sell" : " sells")
                    + " for under half, " + Format.coins(loss) + " lost");
        });
    }
}

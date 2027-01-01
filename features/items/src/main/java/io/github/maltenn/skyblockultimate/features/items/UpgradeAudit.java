package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.ItemUpgrades;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.item.Tooltips;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.items.MissingUpgrades.Kind;
import io.github.maltenn.skyblockultimate.features.items.MissingUpgrades.Missing;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;

/**
 * What an item can still take ({@link MissingUpgrades}, {@link EnchantSteps}), the most gain per coin first, with
 * what each does and costs today and how far the purse goes. Only while Shift is held. {@link GearUpgrades} is the same for all
 * gear at once.
 */
@RegisterFeature(id = "items.upgrade_audit")
public final class UpgradeAudit implements Feature {
    public static final Setting<Boolean> ENCHANTS = Setting.toggle("items.upgrade_audit.enchants", true);
    public static final Setting<Boolean> PANEL = Setting.toggle("items.upgrade_audit.panel", true);
    static final String UNREAD = "Open /equipment to count the stat caps";
    private static final int WRAP = 44;
    private static final int ROWS = 5;
    private static final int TABLE_ROWS = 1;
    private static final int LAST_ROWS = 1;

    private Prices prices;
    private ItemUpgrades upgrades;
    private Values values;
    private boolean enchants;
    private long purse;
    private StatReading stats;
    private long read;
    /** The last tooltip: the game asks again every frame the pointer rests on the item. */
    private SkyblockItem last;
    private Collection<SkyblockItem> carried = List.of();
    private long version;
    private Valuation valuation;
    private List<TooltipLine> lines = List.of();

    @Override
    public void activate(FeatureContext context) {
        prices = context.service(Prices.class);
        upgrades = ItemValue.upgrades(context);
        last = null;
        values = context.service(Values.class);
        Settings settings = context.service(Settings.class);
        enchants = settings.get(ENCHANTS);
        context.own(settings.onChange(ENCHANTS, on -> {
            enchants = on;
            last = null;
        }));
        carried = List.of();
        context.on(InventorySnapshot.class, event -> {
            carried = event.slots().values();
            if (last != null && last.type().equals("DRILL")) last = null;
        });
        context.on(PricesUpdated.class, ignored -> last = null);
        context.own(context.service(Tooltips.class).addWithShift(context.featureId(), (item, shift) ->
                shift ? cached(item) : List.of()));
        stats = StatReading.join(context);
        new GearUpgrades(context, prices, upgrades, stats);
    }

    private List<TooltipLine> cached(SkyblockItem item) {
        long coins = values.get(SkyblockValues.PURSE).orElse(0L);
        if (item != last || purse != coins || version != prices.catalogVersion() || valuation != prices.valuation()
                || read != stats.version()) {
            last = item;
            purse = coins;
            version = prices.catalogVersion();
            valuation = prices.valuation();
            read = stats.version();
            lines = lines(item, prices, upgrades, enchants, purse, mining(values), stats.caps(item), carried);
        }
        return lines;
    }

    /** The player's Mining level, which reforge stones ask for. */
    static OptionalLong mining(Values values) {
        return values.get(ReforgeHelper.MINING).stream().mapToLong(Long::longValue).findFirst();
    }

    static List<TooltipLine> lines(SkyblockItem item, Prices prices, ItemUpgrades upgrades, boolean enchants, long purse) {
        return lines(item, prices, upgrades, enchants, purse, OptionalLong.empty());
    }

    static List<TooltipLine> lines(SkyblockItem item, Prices prices, ItemUpgrades upgrades, boolean enchants, long purse,
                                   OptionalLong mining) {
        return lines(item, prices, upgrades, enchants, purse, mining, StatCaps.NONE);
    }

    static List<TooltipLine> lines(SkyblockItem item, Prices prices, ItemUpgrades upgrades, boolean enchants, long purse,
                                   OptionalLong mining, StatCaps caps) {
        return lines(item, prices, upgrades, enchants, purse, mining, caps, List.of());
    }

    private static List<TooltipLine> lines(SkyblockItem item, Prices prices, ItemUpgrades upgrades, boolean enchants,
                                           long purse, OptionalLong mining, StatCaps caps, Collection<SkyblockItem> carried) {
        String type = MissingUpgrades.type(item);
        if (type.isEmpty()) return List.of();
        // Someone who cannot buy the parts has no use for what they cost on the market.
        boolean market = prices.valuation() != Valuation.NPC;
        var worth = UpgradeWorth.of(item, type, caps);
        var missing = MissingUpgrades.unsorted(item, type, prices, upgrades, mining, worth, carried);
        List<String> table = List.of();
        if (enchants) {
            var enchanting = EnchantSteps.of(item, type, prices, worth);
            table = enchanting.table();
            missing.addAll(enchanting.steps());
        }
        int all = missing.size();
        missing = MissingUpgrades.sorted(missing, prices);
        int poor = all - missing.size();
        if (missing.isEmpty() && table.isEmpty()) return List.of();
        List<Missing> steps = missing.stream().filter(step -> !step.last()).toList();
        List<TooltipLine> out = new ArrayList<>();
        double total = sum(steps);
        boolean partial = steps.stream().anyMatch(step -> step.coins().isEmpty() || step.kind() == Kind.FROM);
        String covered = market ? purse(steps, purse).map(text -> " · purse: " + text).orElse("") : "";
        out.add(line("Missing upgrades" + (market && total > 0 ? " · " + Format.coins(total) + (partial ? "+" : "") : "")
                + covered, TooltipLine.GOLD));
        if (!table.isEmpty()) wrap("From the table: ", table, TABLE_ROWS, out);
        int shown = steps.size() > ROWS + 1 ? ROWS : steps.size();
        for (Missing step : steps.subList(0, shown)) {
            String price = step.price(market);
            String does = step.does();
            out.add(line("  " + step.text(market) + (does.isEmpty() ? "" : " · " + does) + (price.isEmpty() ? "" : " · " + price),
                    TooltipLine.GRAY));
        }
        if (shown < steps.size()) {
            double rest = sum(steps.subList(shown, steps.size()));
            out.add(line("  +" + (steps.size() - shown) + " more" + (market && rest > 0 ? " · " + Format.coins(rest) : ""),
                    TooltipLine.GRAY));
        }
        List<String> last = missing.stream().filter(Missing::last).map(step -> step.label()
                + (market && step.coins().isPresent() ? " " + Format.coins(step.coins().getAsDouble()) : "")).toList();
        if (!last.isEmpty()) wrap("Last: ", last, LAST_ROWS, out);
        if (poor > 0) out.add(line("  " + poor + " of little use left out", TooltipLine.GRAY));
        worth.capped().forEach(text -> out.add(line("  " + text, TooltipLine.GRAY)));
        if (worth.unread()) out.add(line("  " + UNREAD, TooltipLine.GRAY));
        return List.copyOf(out);
    }

    private static double sum(List<Missing> steps) {
        return steps.stream().mapToDouble(step -> step.coins().orElse(0)).sum();
    }

    /** How far the purse goes down the priced steps, one after the other. Empty when not even to the first. */
    static Optional<String> purse(List<Missing> steps, long purse) {
        double left = purse;
        int paid = 0;
        int priced = 0;
        boolean goes = true;
        for (Missing step : steps) {
            if (step.coins().isEmpty()) continue;
            priced++;
            left -= step.coins().getAsDouble();
            goes &= left >= 0;
            if (goes) paid++;
        }
        if (paid == 0) return Optional.empty();
        return Optional.of(paid < priced ? "first " + paid + " of " + priced : priced == 1 ? "enough" : "all " + priced);
    }

    private static void wrap(String title, List<String> names, int rows, List<TooltipLine> out) {
        StringBuilder row = new StringBuilder("  ").append(title);
        int written = 0;
        boolean empty = true;
        for (int i = 0; i < names.size(); i++) {
            String word = names.get(i) + (i < names.size() - 1 ? "," : "");
            boolean ends = written == rows - 1;
            String more = "+" + (names.size() - i) + " more";
            // The last row keeps room to say how many are left.
            int room = ends && i < names.size() - 1 ? WRAP - more.length() - 1 : WRAP;
            if (!empty && row.length() + word.length() > room) {
                if (ends) {
                    row.append(more);
                    break;
                }
                out.add(line(row.toString().stripTrailing(), TooltipLine.GRAY));
                written++;
                row = new StringBuilder("  ");
                i--;
                empty = true;
                continue;
            }
            row.append(word).append(' ');
            empty = false;
        }
        out.add(line(row.toString().stripTrailing(), TooltipLine.GRAY));
    }

    private static TooltipLine line(String text, int rgb) {
        return new TooltipLine(text, rgb).asDetail();
    }
}

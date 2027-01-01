package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.Kept;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.ItemUpgrades;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.item.PanelPart;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.WornSnapshot;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.items.MissingUpgrades.Kind;
import io.github.maltenn.skyblockultimate.features.items.MissingUpgrades.Missing;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalLong;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;

/**
 * One list of what the worn armor and equipment and the weapon can still take, the most gain per coin first. A button
 * beside the player's own inventory opens it; a click on a row puts the part on the shopping list.
 */
final class GearUpgrades {
    private static final int ROWS = 8;
    private static final Set<String> HAND = Set.of("SWORD", "LONGSWORD", "BOW", "GAUNTLET", "PICKAXE", "DRILL", "AXE",
            "SHOVEL", "FARMING TOOL", "FISHING ROD", "WAND", "VACUUM");
    private static final Set<String> WEAPONS = Set.of("SWORD", "LONGSWORD", "BOW");
    private static final Setting<Boolean> BUY_LIST = Setting.toggle("items.shopping_list.enabled", true);

    /** @param order the least gain per coin of it and everything the piece needs before it */
    record Row(SkyblockItem piece, String slot, Missing step, double order) {
        String label() {
            return slot + ": " + step.label();
        }
    }

    /**
     * @param table the slots whose piece the Enchantment Table can still improve
     * @param poor how many steps do too little for what they cost
     * @param capped the stats that stopped at their cap
     * @param unread whether the stats menu would say how much of a stat still counts
     */
    record Plan(List<Row> rows, List<String> table, int poor, List<String> capped, boolean unread) {
        static final Plan NONE = new Plan(List.of(), List.of(), 0, List.of(), false);

        boolean empty() {
            return rows.isEmpty() && table.isEmpty();
        }
    }

    /** What the player did with the list, over a warp. */
    private static final class State {
        private boolean open;
        private int start;
        /** Rows whose part this list put on the shopping list. Gone with a restart: {@link #allot} finds them again. */
        private final Set<String> bought = new HashSet<>();
    }

    private static final Kept<State> STATES = new Kept<>(State::new);

    private enum Button { OPEN, MORE }

    private final Prices prices;
    private final ItemUpgrades upgrades;
    private final StatReading stats;
    private long read;
    private final Settings settings;
    private final Values values;
    private final MenuPanels panels;
    private final Map<Element, Object> parts = new IdentityHashMap<>();
    private Map<Integer, SkyblockItem> worn = Map.of();
    private Map<Integer, SkyblockItem> inventory = Map.of();
    private SkyblockItem weapon;
    private WornFacts.Gear equipment = new WornFacts.Gear(List.of(), 0);
    private State state;
    private Plan plan;
    /** The rows whose part the shopping list holds, as of the last drawing. */
    private Set<String> onList = Set.of();
    private Element card;
    private Valuation valuation;
    private String list;
    private long purse;
    private boolean full;

    GearUpgrades(FeatureContext context, Prices prices, ItemUpgrades upgrades, StatReading stats) {
        this.stats = stats;
        this.prices = prices;
        this.upgrades = upgrades;
        EquipmentReading.READING.join(context);
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        panels = context.service(MenuPanels.class);
        state = STATES.open(context);
        context.on(WornSnapshot.class, event -> {
            worn = event.slots();
            plan = null;
        });
        context.on(InventorySnapshot.class, event -> {
            inventory = event.slots();
            if (weapon != null && weapon.type().equals("DRILL")) plan = null;
        });
        context.on(PricesUpdated.class, event -> plan = null);
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> {
            state = STATES.of(values);
            card = null;
        }));
        context.own(values.observe(WornFacts.Gear.KEY, this::equipment));
        equipment(values.get(WornFacts.Gear.KEY));
        context.own(settings.onChange(UpgradeAudit.PANEL, on -> panels.refresh()));
        context.own(settings.onChange(UpgradeAudit.ENCHANTS, on -> plan = null));
        context.own(panels.add(context.featureId(), this::panel, this::part));
    }

    private void equipment(Optional<WornFacts.Gear> gear) {
        equipment = gear.orElse(new WornFacts.Gear(List.of(), 0));
        plan = null;
    }

    Element panel(MenuContents contents) {
        // Everything is worked out when somebody looks, never while playing.
        if (contents.menu().isPresent() && settings.get(UpgradeAudit.PANEL)) {
            EquipmentReading.READING.running(values).ifPresent(reading -> reading.note(contents));
        }
        if (contents.menu().isPresent() || !settings.get(UpgradeAudit.PANEL)) return Element.EMPTY;
        var hand = hand();
        if (plan == null || valuation != prices.valuation() || !Objects.equals(hand, weapon) || read != stats.version()) {
            read = stats.version();
            weapon = hand;
            valuation = prices.valuation();
            plan = plan(pieces(), prices, upgrades, settings.get(UpgradeAudit.ENCHANTS), UpgradeAudit.mining(values),
                    stats::caps, inventory.values());
            card = null;
        }
        String listed = settings.get(ShoppingList.ITEMS);
        long coins = values.get(SkyblockValues.PURSE).orElse(0L);
        if (card == null || !listed.equals(list) || coins != purse) {
            list = listed;
            purse = coins;
            card = draw();
        }
        return card;
    }

    private List<SkyblockItem> pieces() {
        List<SkyblockItem> pieces = new ArrayList<>();
        for (int slot = 39; slot >= 36; slot--) if (worn.get(slot) != null) pieces.add(worn.get(slot));
        pieces.addAll(equipment.pieces());
        if (weapon != null) pieces.add(weapon);
        return pieces;
    }

    /** The tool or weapon in the hand, else the first weapon of the hotbar. */
    private SkyblockItem hand() {
        var held = values.get(SkyblockValues.HELD_ITEM).filter(item -> HAND.contains(MissingUpgrades.type(item)));
        if (held.isPresent()) return held.get();
        for (int slot = 0; slot < 9; slot++) {
            var item = inventory.get(slot);
            if (item != null && WEAPONS.contains(MissingUpgrades.type(item))) return item;
        }
        return null;
    }

    static Plan plan(List<SkyblockItem> pieces, Prices prices, ItemUpgrades upgrades, boolean enchants) {
        return plan(pieces, prices, upgrades, enchants, OptionalLong.empty());
    }

    static Plan plan(List<SkyblockItem> pieces, Prices prices, ItemUpgrades upgrades, boolean enchants, OptionalLong mining) {
        return plan(pieces, prices, upgrades, enchants, mining, piece -> StatCaps.NONE);
    }

    static Plan plan(List<SkyblockItem> pieces, Prices prices, ItemUpgrades upgrades, boolean enchants, OptionalLong mining,
                     Function<SkyblockItem, StatCaps> caps) {
        return plan(pieces, prices, upgrades, enchants, mining, caps, List.of());
    }

    static Plan plan(List<SkyblockItem> pieces, Prices prices, ItemUpgrades upgrades, boolean enchants, OptionalLong mining,
                     Function<SkyblockItem, StatCaps> caps, Collection<SkyblockItem> carried) {
        var capped = new TreeSet<String>();
        boolean unread = false;
        boolean market = prices.valuation() == Valuation.MARKET;
        int poor = 0;
        List<Row> rows = new ArrayList<>();
        List<String> table = new ArrayList<>();
        for (SkyblockItem piece : pieces) {
            String type = MissingUpgrades.type(piece);
            // Nobody invests in what is replaced within the hour.
            if (type.isEmpty() || piece.rarity().orElse(Rarity.COMMON).compareTo(Rarity.RARE) < 0) continue;
            String slot = type.charAt(0) + type.substring(1).toLowerCase(Locale.ROOT);
            var worth = UpgradeWorth.of(piece, type, caps.apply(piece));
            List<Missing> steps = MissingUpgrades.unsorted(piece, type, prices, upgrades, mining, worth, carried);
            if (enchants) {
                var enchanting = EnchantSteps.of(piece, type, prices, worth);
                if (!enchanting.table().isEmpty()) table.add(slot);
                steps.addAll(enchanting.steps());
            }
            double order = Double.MAX_VALUE;
            var sorted = MissingUpgrades.sorted(steps, prices);
            capped.addAll(worth.capped());
            unread |= worth.unread();
            poor += steps.size() - sorted.size();
            for (Missing step : sorted) {
                if (step.last() || step.kind() == Kind.CHOICE) continue;
                if (step.kind() != Kind.FEE) order = Math.min(order, order(step, market));
                rows.add(new Row(piece, slot, step, order));
            }
        }
        rows.sort(Comparator.comparingDouble(row -> -row.order()));
        return rows.isEmpty() && table.isEmpty() ? Plan.NONE : new Plan(rows, table, poor, List.copyOf(capped), unread);
    }

    /** Rated and priced, then the priced rest from the cheapest up, then rated without a price, in one falling number. */
    private static double order(Missing step, boolean market) {
        boolean rated = step.gain().isPresent();
        if (rated && (!market || step.coins().isPresent())) return step.value(market);
        if (step.coins().isPresent()) return -step.coins().getAsDouble() / (1 + step.coins().getAsDouble());
        return rated ? -1 - 1 / (1 + step.value(false)) : -3;
    }

    private Element draw() {
        parts.clear();
        if (plan.empty()) return Element.EMPTY;
        var chip = Ui.chip(state.open ? "Hide" : "Gear upgrades", Tone.ACCENT);
        parts.put(chip, Button.OPEN);
        if (!state.open) return chip;
        boolean market = valuation == Valuation.MARKET;
        List<Element> body = new ArrayList<>();
        var rows = plan.rows();
        onList = allot(rows);
        if (state.start >= rows.size()) state.start = 0;
        int end = Math.min(state.start + ROWS, rows.size());
        for (Row row : rows.subList(state.start, end)) {
            String value = row.step().price(market);
            if (value.isEmpty()) value = source(row.step()).orElse("");
            String number = row.step().gain().map(UpgradeWorth.Gain::number).orElse("");
            if (!number.isEmpty()) value = value.isEmpty() ? number : number + " · " + value;
            var line = Ui.itemRow(row.piece().iconId(), row.label() + (listed(row) ? " ✓" : ""),
                    value.replace("no price", "No price"));
            body.add(line);
            parts.put(line, row);
        }
        if (rows.size() > ROWS) {
            var more = Ui.hint((state.start + 1) + "–" + end + " of " + rows.size() + " · more");
            body.add(more);
            parts.put(more, Button.MORE);
        }
        if (market) {
            UpgradeAudit.purse(rows.stream().map(Row::step).toList(), purse)
                    .ifPresent(text -> body.add(Ui.row("With your purse", text)));
        }
        if (!plan.table().isEmpty()) body.add(Ui.row("From the table", String.join(", ", plan.table())));
        if (plan.poor() > 0) body.add(Ui.hint(plan.poor() + " of little use left out"));
        plan.capped().forEach(text -> body.add(Ui.hint(text)));
        // One visit does both. Only while a slot is unread: with no equipment worn, it adds nothing.
        if (plan.unread()) body.add(Ui.hint(UpgradeAudit.UNREAD));
        else if (equipment.unread() > 0) body.add(Ui.hint("Open /equipment to add yours"));
        if (full) body.add(Ui.hint("The shopping list holds " + ShoppingListBook.MOST + " items"));
        return Ui.card(Ui.header("Gear upgrades", chip), body);
    }

    private Optional<PanelPart> part(Element element) {
        return Optional.ofNullable(switch (parts.get(element)) {
            case Button.OPEN -> PanelPart.local(() -> {
                state.open = !state.open;
                state.start = 0;
                redraw();
            });
            case Button.MORE -> PanelPart.local(() -> {
                state.start += ROWS;
                redraw();
            });
            case Row row -> new PanelPart(Optional.empty(), Optional.empty(),
                    buyable(row) ? Optional.of(() -> buy(row)) : Optional.empty(), Optional.of(shift -> detail(row)));
            case null, default -> null;
        });
    }

    private void redraw() {
        full = false;
        card = null;
        panels.refresh();
    }

    private boolean buyable(Row row) {
        return !row.step().parts().isEmpty() && settings.get(BUY_LIST);
    }

    private static String key(Row row) {
        return row.piece().id() + "/" + row.step().label();
    }

    private boolean listed(Row row) {
        return onList.contains(key(row));
    }

    /**
     * The rows whose part is on the shopping list. The rows this list put there come first. What the shopping list holds beyond
     * them goes to the rows that need it, from the top: after a restart the shopping list is all that is left, and a
     * click on such a row has to take the part off, not add it a second time.
     */
    private Set<String> allot(List<Row> rows) {
        String text = settings.get(ShoppingList.ITEMS);
        Map<String, Long> left = new HashMap<>();
        Set<String> found = new HashSet<>();
        for (boolean known : new boolean[] {true, false}) {
            for (Row row : rows) {
                var needs = row.step().parts();
                if (needs.isEmpty() || state.bought.contains(key(row)) != known || found.contains(key(row))) continue;
                boolean complete = true;
                for (var part : needs.entrySet()) {
                    long have = left.computeIfAbsent(part.getKey(),
                            id -> ShoppingListBook.amount(text, id, ShoppingListBook.name(prices, id)));
                    if (have < part.getValue()) {
                        complete = false;
                        break;
                    }
                }
                if (!complete) continue;
                needs.forEach((id, count) -> left.put(id, left.get(id) - count));
                found.add(key(row));
            }
        }
        for (Row row : rows) state.bought.remove(key(row));
        state.bought.addAll(found);
        return found;
    }

    /** On the shopping list or off it again. Two pieces that need the same part add up. */
    private void buy(Row row) {
        boolean off = listed(row);
        var next = Optional.of(settings.get(ShoppingList.ITEMS));
        // Publish once, only if the entire recipe fits.
        for (var part : row.step().parts().entrySet()) {
            next = ShoppingListBook.adjust(next.orElseThrow(), part.getKey(),
                    ShoppingListBook.name(prices, part.getKey()), off ? -part.getValue() : part.getValue());
            if (next.isEmpty()) break;
        }
        if (next.isPresent()) {
            if (off) state.bought.remove(key(row));
            else state.bought.add(key(row));
            settings.set(ShoppingList.ITEMS, next.get());
        }
        redraw();
        full = next.isEmpty();
    }

    private Element detail(Row row) {
        boolean market = valuation == Valuation.MARKET;
        List<Element> body = new ArrayList<>();
        body.add(Ui.line(row.step().text(market)));
        row.step().parts().entrySet().stream().sorted(Map.Entry.comparingByKey()).limit(6).forEach(part ->
                body.add(Ui.itemRow(part.getKey(), partName(part.getKey()), "×" + ShoppingListCard.count(part.getValue()))));
        if (!row.step().does().isEmpty()) body.add(Ui.row("Gives about", row.step().does()));
        OptionalDouble coins = row.step().coins();
        if (market && coins.isPresent()) body.add(Ui.row("Price", row.step().price(true)));
        source(row.step()).ifPresent(from -> body.add(Ui.row("From", from)));
        if (buyable(row)) body.add(Ui.hint(listed(row) ? "Click: take off the shopping list" : "Click: add to the shopping list"));
        return Ui.card(Ui.header(row.piece().iconId(), row.piece().name(), Element.EMPTY), body);
    }

    private String partName(String id) {
        return BookRoutes.parse(id).flatMap(book -> EnchantBooks.load().find(book.enchant())
                .map(known -> known.name() + " " + Format.roman(book.level()))).orElseGet(() -> ShoppingListBook.name(prices, id));
    }

    /** The mob with the best chance for a part, or a trade, as far as the bundled list knows. */
    private static Optional<String> source(Missing step) {
        var sources = ItemSources.bundled();
        for (String part : step.parts().keySet()) {
            var drops = sources.drops(part);
            if (!drops.isEmpty()) return Optional.of(sources.mobs.get(drops.getFirst().mob()).name());
            if (!sources.trades(part).isEmpty()) return Optional.of("Trade");
        }
        return Optional.empty();
    }
}

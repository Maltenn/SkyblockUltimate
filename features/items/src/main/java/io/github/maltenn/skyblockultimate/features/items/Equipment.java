package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.InventoryColumn;
import io.github.maltenn.skyblockultimate.api.item.ItemTip;
import io.github.maltenn.skyblockultimate.api.item.ItemUpgrades;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons.MenuButton;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.item.PanelPart;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.text.Plural;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** The worn equipment in the inventory, between player and crafting grid, or on a card beside it. {@link EquipmentReading} knows it, also for others while this is off. */
@RegisterFeature(id = "items.equipment")
public final class Equipment implements Feature {
    /** Between player and crafting grid. The card stands in where that place is taken. */
    public static final Setting<Boolean> SLOTS = Setting.toggle("items.equipment.slots", true);
    public static final Setting<Boolean> PANEL = Setting.toggle("items.equipment.panel", true);
    public static final Setting<Boolean> FROM_CHAT = Setting.toggle("items.equipment.from_chat", true);
    public static final Setting<Boolean> TOOLTIP = Setting.toggle("items.equipment.tooltip", true);
    public static final Setting<Boolean> CLICK = Setting.toggle("items.equipment.click", true);
    public static final Setting<Boolean> VALUES = Setting.toggle("items.equipment.values", true);
    public static final Setting<Long> STALE_HOURS = Setting.wholeNumber("items.equipment.stale_hours", 24, 1, 720);
    public static final Setting<String> SEPARATE_ISLANDS = Setting.text("items.equipment.separate_islands", "rift");
    public static final ValueKey<Long> KNOWN = ValueKey.of("items.equipment_known", Long.class);

    /** The same command as the Equipment button of quick navigation. */
    private static final Optional<MenuButton> OPEN = Optional.of(new MenuButton("open_equipment", "Equipment menu",
            "minecraft:iron_chestplate", "equipment", MenuButtons.State.NORMAL, false));

    private final WornReader reader = new WornReader();
    private Values values;
    private final Map<Element, WornSlot> parts = new IdentityHashMap<>();
    private InstantSource clock;
    private InventoryColumn column;
    private boolean slots, panel, tooltip, click, worth;
    private Settings settings;
    private Prices prices;
    private ItemUpgrades upgrades;
    private List<SkyblockItem> priced;
    private long staleHours;

    @Override
    public void activate(FeatureContext context) {
        clock = context.service(InstantSource.class);
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        prices = context.service(Prices.class);
        upgrades = ItemValue.upgrades(context);
        worth = settings.get(VALUES);
        slots = settings.get(SLOTS);
        panel = settings.get(PANEL);
        tooltip = settings.get(TOOLTIP);
        click = settings.get(CLICK);
        staleHours = settings.get(STALE_HOURS);
        context.own(settings.onChange(SLOTS, value -> slots = value));
        context.own(settings.onChange(PANEL, value -> panel = value));
        context.own(settings.onChange(TOOLTIP, value -> tooltip = value));
        context.own(settings.onChange(CLICK, value -> click = value));
        context.own(settings.onChange(VALUES, value -> worth = value));
        context.own(settings.onChange(STALE_HOURS, value -> staleHours = value));
        EquipmentReading.READING.join(context);
        column = context.service(InventoryColumn.class);
        context.own(column.show(context.featureId(), this::pieces));
        context.own(context.service(MenuPanels.class).add(context.featureId(), this::panel, this::part));
    }

    private Optional<EquipmentReading> worn() {
        return EquipmentReading.READING.running(values);
    }

    Element panel(MenuContents contents) {
        parts.clear();
        if (contents.menu().isPresent()) {
            value(contents);
            return Element.EMPTY;
        }
        return panel && !(slots && column.available()) ? worn().map(worn -> EquipmentCard.build(worn.book(), worn.active(), clock.millis(), staleHours, parts,
                this::coins)).orElse(Element.EMPTY) : Element.EMPTY;
    }

    /** The four slots between player and crafting grid. A slot never read yet is empty and says how to fill it. */
    List<InventoryColumn.Piece> pieces() {
        var worn = slots ? worn().orElse(null) : null;
        if (worn == null) return List.of();
        double total = 0;
        int priced = 0;
        for (var kind : WornKind.values()) {
            double coins = coins(worn.book().slot(worn.active(), kind));
            total += coins;
            if (coins > 0) priced++;
        }
        // An empty slot, an unseen one or a piece without a price is not in the sum.
        String sum = "\u00a77" + (priced == WornKind.values().length ? "All four" : priced + " " + Plural.of(priced, "piece")) + " \u00a76" + Format.coins(total);
        var pieces = new ArrayList<InventoryColumn.Piece>();
        for (var kind : WornKind.values()) pieces.add(piece(kind, worn.book().slot(worn.active(), kind), priced > 1 ? sum : ""));
        return pieces;
    }

    private InventoryColumn.Piece piece(WornKind kind, WornSlot slot, String sum) {
        var lines = new ArrayList<String>();
        if (slot.state() == WornSlot.State.WORN) {
            if (slot.tip().isEmpty()) lines.add(slot.name());
            else lines.addAll(slot.tip());
            double coins = coins(slot);
            if (coins > 0) lines.addAll(List.of("", "\u00a77Worth about \u00a76" + Format.coins(coins)));
            if (!sum.isEmpty()) lines.add(sum);
        } else {
            lines.add("\u00a7f" + kind.label(slot.typeWord()));
            lines.add(slot.state() == WornSlot.State.EMPTY ? "\u00a77Empty" : "\u00a77Not seen");
        }
        long age = clock.millis() - slot.seenMillis();
        if (slot.state() != WornSlot.State.UNKNOWN && age > staleHours * 3_600_000) {
            lines.add("\u00a7eSeen " + EquipmentCard.age(age));
        }
        return new InventoryColumn.Piece(slot.skyblockId().orElse(""), slot.rarity(), new PanelPart(
                tooltip ? Optional.of(new ItemTip(slot.skyblockId().orElse(""), lines.getFirst(), lines.subList(1, lines.size())))
                        : Optional.empty(), click ? OPEN : Optional.empty()));
    }

    /** Only the menu's own stacks carry upgrades: notes what each worn piece is worth with them. */
    private void value(MenuContents contents) {
        if (contents.items().equals(priced)) return;
        var reading = reader.read(contents.menu().orElseThrow());
        var worn = worn().orElse(null);
        if (reading.isEmpty() || worn == null) return;
        worn.note(contents);
        priced = contents.items();
        var upgraded = new EnumMap<WornKind, Double>(WornKind.class);
        for (var kind : reading.get().slots().keySet()) {
            var slot = reading.get().slots().get(kind);
            // The set list of the Equipment menu holds the same piece in several sets. Then its upgrades are unclear.
            var same = priced.stream().filter(item -> slot.skyblockId().filter(item.id()::equals).isPresent()).toList();
            if (same.size() != 1 || !worn.book().slot(worn.active(), kind).skyblockId().equals(slot.skyblockId())) continue;
            double coins = ItemValue.estimate(same.getFirst(), prices,
                    ItemValue.counted(upgrades, settings.get(ItemValue.STARS))).orElse(0);
            upgraded.put(kind, coins);
        }
        worn.worth(upgraded);
    }

    /** Coins for a remembered piece: with its upgrades when the menu showed them, else a plain copy. 0 when unknown. */
    private double coins(WornSlot slot) {
        if (!worth || slot.state() != WornSlot.State.WORN || prices.valuation() == Valuation.NPC) return 0;
        return slot.coins() > 0 ? slot.coins() : prices.usualBin(slot.skyblockId().orElse("")).orElse(0);
    }

    Optional<PanelPart> part(Element element) {
        var slot = parts.get(element);
        if (slot == null || !tooltip && !click) return Optional.empty();
        var lines = new ArrayList<>(tooltip ? slot.tip() : List.<String>of());
        double coins = coins(slot);
        if (!lines.isEmpty() && coins > 0) lines.addAll(List.of("", "\u00a77Worth about \u00a76" + Format.coins(coins)));
        return Optional.of(new PanelPart(lines.isEmpty() ? Optional.empty()
                : Optional.of(new ItemTip(slot.skyblockId().orElse(""), lines.getFirst(), lines.subList(1, lines.size()))),
                click ? OPEN : Optional.empty()));
    }
}

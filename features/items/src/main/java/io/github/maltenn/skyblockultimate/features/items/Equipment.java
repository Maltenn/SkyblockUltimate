package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.feature.Kept;
import io.github.maltenn.skyblockultimate.api.item.EquipmentSnapshot;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.ItemLost;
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
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@RegisterFeature(id = "items.equipment")
public final class Equipment implements Feature {
    public static final Setting<Boolean> PANEL = Setting.toggle("items.equipment.panel", true);
    public static final Setting<Boolean> FROM_CHAT = Setting.toggle("items.equipment.from_chat", true);
    public static final Setting<Boolean> TOOLTIP = Setting.toggle("items.equipment.tooltip", true);
    public static final Setting<Boolean> CLICK = Setting.toggle("items.equipment.click", true);
    public static final Setting<Boolean> VALUES = Setting.toggle("items.equipment.values", true);
    public static final Setting<Long> STALE_HOURS = Setting.wholeNumber("items.equipment.stale_hours", 24, 1, 720);
    public static final Setting<String> SEPARATE_ISLANDS = Setting.text("items.equipment.separate_islands", "rift");
    public static final ValueKey<Long> KNOWN = ValueKey.of("items.equipment_known", Long.class);
    private static final Id CHANGED = Id.of("items.equipment_changed");

    /** The same command as the Equipment button of quick navigation. */
    private static final Optional<MenuButton> OPEN = Optional.of(new MenuButton("open_equipment", "Equipment menu",
            "minecraft:iron_chestplate", "equipment", MenuButtons.State.NORMAL, false));

    private final WornReader reader = new WornReader();
    private final Map<WornKind, ValuePublisher<String>> names = new EnumMap<>(WornKind.class);
    private final Map<String, EnumSet<WornKind>> observed = new HashMap<>();
    private ValuePublisher<Long> known;
    // The panel can infer pieces from chat. Keep menu evidence separate for read-only HUD consumers.
    private static final Kept<WornBook> MENUS = new Kept<>(WornBook::new);
    private WornBook menus;
    private Values values;
    private boolean menuSeen;
    private ValuePublisher<EquipmentSnapshot> snapshot;
    private ValuePublisher<KeptItems> kept;
    private ValuePublisher<WornFacts.Gear> gear;
    private final Map<WornKind, ValuePublisher<String>> ids = new EnumMap<>(WornKind.class);
    private final Map<WornKind, ValuePublisher<Long>> times = new EnumMap<>(WornKind.class);
    private final Map<Element, WornSlot> parts = new IdentityHashMap<>();
    private SkyblockState game;
    private WornBook book = new WornBook();
    private EquipCatch inventory = new EquipCatch();
    private InstantSource clock;
    private Tracker tracker;
    private Triggers triggers;
    private String profile;
    private String island;
    private String active;
    private Set<String> separate;
    private boolean panel, fromChat, tooltip, click, worth;
    private Settings settings;
    private Prices prices;
    private ItemUpgrades upgrades;
    private List<SkyblockItem> priced;
    private long staleHours;

    @Override
    public void activate(FeatureContext context) {
        clock = context.service(InstantSource.class);
        game = context.service(SkyblockState.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        triggers = context.service(Triggers.class);
        values = context.service(Values.class);
        menus = MENUS.open(context);
        snapshot = context.own(values.publish(EquipmentSnapshot.KEY));
        kept = context.own(values.publish(KeptItems.EQUIPMENT));
        gear = context.own(values.publish(WornFacts.Gear.KEY));
        known = context.own(values.publish(KNOWN));
        for (var kind : WornKind.values()) {
            var key = ValueKey.of("items.equipment_" + kind.name().toLowerCase(Locale.ROOT), String.class);
            names.put(kind, context.own(values.publish(key)));
            String prefix = key.id().value();
            ids.put(kind, context.own(values.publish(ValueKey.of(prefix + "_id", String.class))));
            times.put(kind, context.own(values.publish(ValueKey.of(prefix + "_seen_ms", Long.class))));
        }
        settings = context.service(Settings.class);
        prices = context.service(Prices.class);
        upgrades = ItemValue.upgrades(context);
        worth = settings.get(VALUES);
        panel = settings.get(PANEL);
        tooltip = settings.get(TOOLTIP);
        click = settings.get(CLICK);
        staleHours = settings.get(STALE_HOURS);
        fromChat = settings.get(FROM_CHAT);
        island = values.get(SkyblockValues.ISLAND).orElse("");
        islands(settings.get(SEPARATE_ISLANDS));
        context.own(settings.onChange(PANEL, value -> panel = value));
        context.own(settings.onChange(TOOLTIP, value -> tooltip = value));
        context.own(settings.onChange(CLICK, value -> click = value));
        context.own(settings.onChange(VALUES, value -> worth = value));
        context.own(settings.onChange(STALE_HOURS, value -> staleHours = value));
        context.own(settings.onChange(FROM_CHAT, value -> {
            fromChat = value;
            inventory = new EquipCatch();
        }));
        context.own(settings.onChange(SEPARATE_ISLANDS, this::islands));
        context.own(values.observe(SkyblockValues.ISLAND, value -> {
            island = value.orElse("");
            selectContext();
        }));
        context.own(this::save);
        context.on(ProfileChanged.class, event -> {
            if (event.previous().isPresent()) {
                save();
                profile = null;
                MENUS.forget(values);
                menus = MENUS.of(values);
                menuSeen = false;
                observed.clear();
                book = new WornBook();
                inventory = new EquipCatch();
                publish();
            }
        });
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> id.ifPresent(this::identify)));
        values.get(SkyblockValues.PROFILE_ID).ifPresent(this::identify);
        context.on(MenuChanged.class, event -> event.menu().ifPresent(this::read));
        game.menu().ifPresent(this::read);
        context.on(InventorySnapshot.class, event -> {
            if (fromChat) inventory.snapshot(event, clock.millis());
        });
        context.on(ItemLost.class, event -> {
            if (fromChat) inventory.lost(event, clock.millis());
        });
        context.own(context.service(ChatPatterns.class).on(context.featureId(), EquipmentPatterns.EQUIPPED,
                match -> equipped(match.group("item"))));
        context.own(context.service(MenuPanels.class).add(context.featureId(), this::panel, this::part));
    }

    private void islands(String input) {
        // Islands.id so both the Mod API mode ("rift") and our id ("the_rift") work.
        separate = Arrays.stream(input.toLowerCase(Locale.ROOT).split("[,\\s]+")).filter(word -> !word.isEmpty())
                .map(Islands::id).collect(Collectors.toUnmodifiableSet());
        selectContext();
    }

    private void selectContext() {
        String next = !island.isEmpty() && separate.contains(Islands.id(island)) ? island : "main";
        if (next.equals(active)) return;
        active = next;
        menuSeen = false;
        inventory = new EquipCatch();
        publish();
    }

    private void identify(String id) {
        if (id.equals(profile)) return;
        var stored = WornBook.load(tracker.label("worn").orElse(""));
        if (profile == null) stored.merge(book);
        else {
            observed.clear();
            inventory = new EquipCatch();
        }
        profile = id;
        var current = MENUS.of(values);
        if (current != menus) menuSeen = false;
        menus = current;
        book = stored;
        if (!observed.isEmpty()) save();
        publish();
    }

    private void save() {
        if (profile != null) tracker.setLabel("worn", book.save());
    }

    private void read(Menu menu) {
        reader.read(menu, game::menuTooltip).ifPresent(this::apply);
    }

    private void equipped(String name) {
        if (!fromChat) return;
        inventory.find(name, clock.millis()).ifPresent(item -> {
            var tip = new ArrayList<String>();
            tip.add(item.name());
            tip.addAll(item.lore());
            String word = WornKind.word(item.type().isBlank() ? item.name() : item.type());
            WornKind.ofType(word).ifPresent(kind -> apply(new WornReading("chat",
                    Map.of(kind, WornSlot.worn(item.id(), item.name(), word).withTip(tip).withFacts(WornFacts.of(item))))));
        });
    }

    private void apply(WornReading reading) {
        var seen = observed.computeIfAbsent(active, ignored -> EnumSet.noneOf(WornKind.class));
        long now = clock.millis();
        var changes = book.apply(active, reading, now);
        boolean menu = !reading.source().equals("chat");
        if (menu) menus.apply(active, reading, now);
        save(); // Even an unchanged piece gets a fresh observation time.
        publish();
        if (menu) menuSeen = true;
        for (var change : changes) {
            if (!seen.contains(change.kind())) continue;
            triggers.fire(CHANGED, Map.of("slot", change.kind().name().toLowerCase(Locale.ROOT),
                    "from", change.before().value(), "to", change.after().value(),
                    "item_id", change.after().skyblockId().orElse(""), "source", reading.source(), "context", active));
        }
        seen.addAll(reading.slots().keySet());
    }

    private void publish() {
        long count = 0;
        for (var kind : WornKind.values()) {
            var slot = book.slot(active, kind);
            if (slot.state() == WornSlot.State.UNKNOWN) names.get(kind).clear();
            else {
                names.get(kind).set(slot.value());
                count++;
            }
        }
        known.set(count);
        // Also with no slot read yet: Gear upgrades asks for a visit to the menu only while it knows of unread slots.
        gear.set(WornFacts.Gear.of(book, active));
        if (count == 0) kept.clear();
        else kept.set(KeptItems.of(book, active));
        var pieces = new HashMap<String, String>();
        for (var kind : WornKind.values()) {
            var piece = menus.slot(active, kind);
            if (piece.state() == WornSlot.State.UNKNOWN) {
                ids.get(kind).clear();
                times.get(kind).clear();
                continue;
            }
            pieces.put(kind.name().toLowerCase(Locale.ROOT), piece.skyblockId().orElse(""));
            piece.skyblockId().ifPresentOrElse(ids.get(kind)::set, ids.get(kind)::clear);
            times.get(kind).set(piece.seenMillis());
        }
        if (pieces.isEmpty()) snapshot.clear();
        else snapshot.set(new EquipmentSnapshot(pieces, !menuSeen));
    }

    Element panel(MenuContents contents) {
        parts.clear();
        if (contents.menu().isPresent()) {
            value(contents);
            return Element.EMPTY;
        }
        return panel ? EquipmentCard.build(book, active, clock.millis(), staleHours, parts, this::coins) : Element.EMPTY;
    }

    /** Only the menu's own stacks carry upgrades: notes what each worn piece is worth with them. */
    private void value(MenuContents contents) {
        if (contents.items().equals(priced)) return;
        var reading = reader.read(contents.menu().orElseThrow());
        if (reading.isEmpty()) return;
        priced = contents.items();
        boolean changed = false;
        boolean upgraded = false;
        for (var kind : reading.get().slots().keySet()) {
            var slot = reading.get().slots().get(kind);
            // The set list of the Equipment menu holds the same piece in several sets. Then its upgrades are unclear.
            var same = priced.stream().filter(item -> slot.skyblockId().filter(item.id()::equals).isPresent()).toList();
            if (same.size() != 1 || !book.slot(active, kind).skyblockId().equals(slot.skyblockId())) continue;
            double coins = ItemValue.estimate(same.getFirst(), prices,
                    ItemValue.counted(upgrades, settings.get(ItemValue.STARS))).orElse(0);
            changed |= book.worth(active, kind, coins);
            upgraded |= book.facts(active, kind, WornFacts.of(same.getFirst()));
        }
        if (changed || upgraded) save();
        if (upgraded) gear.set(WornFacts.Gear.of(book, active));
    }

    /** Coins for a remembered piece: with its upgrades when the menu showed them, else a plain copy. 0 when unknown. */
    private double coins(WornSlot slot) {
        if (!worth || slot.state() != WornSlot.State.WORN || prices.valuation() == Valuation.NPC) return 0;
        return slot.coins() > 0 ? slot.coins() : prices.lowestBin(slot.skyblockId().orElse("")).orElse(0);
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

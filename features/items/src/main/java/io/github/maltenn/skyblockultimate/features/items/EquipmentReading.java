package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.Kept;
import io.github.maltenn.skyblockultimate.api.feature.SharedReading;
import io.github.maltenn.skyblockultimate.api.item.EquipmentSnapshot;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.ItemLost;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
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
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Knows which equipment the player wears, from the menus and the chat, and keeps it per profile and world. The
 * inventory card, the farming tool check, the mouse lock and the dungeon ready check ask for it too, so the reading
 * does not end with the {@link Equipment} panel.
 */
final class EquipmentReading implements Feature {
    static final SharedReading<EquipmentReading> READING = new SharedReading<>(EquipmentReading::new);
    private static final Id CHANGED = Id.of("items.equipment_changed");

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
    private List<SkyblockItem> noted = List.of();
    private final Map<WornKind, ValuePublisher<String>> ids = new EnumMap<>(WornKind.class);
    private final Map<WornKind, ValuePublisher<Long>> times = new EnumMap<>(WornKind.class);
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
    private boolean fromChat;

    private EquipmentReading() {}

    @Override
    public void activate(FeatureContext context) {
        clock = context.service(InstantSource.class);
        game = context.service(SkyblockState.class);
        tracker = context.service(Trackers.class).tracker(Id.of("items.equipment"));
        triggers = context.service(Triggers.class);
        values = context.service(Values.class);
        menus = MENUS.open(context);
        snapshot = context.own(values.publish(EquipmentSnapshot.KEY));
        kept = context.own(values.publish(KeptItems.EQUIPMENT));
        gear = context.own(values.publish(WornFacts.Gear.KEY));
        known = context.own(values.publish(Equipment.KNOWN));
        for (var kind : WornKind.values()) {
            var key = ValueKey.of("items.equipment_" + kind.name().toLowerCase(Locale.ROOT), String.class);
            names.put(kind, context.own(values.publish(key)));
            String prefix = key.id().value();
            ids.put(kind, context.own(values.publish(ValueKey.of(prefix + "_id", String.class))));
            times.put(kind, context.own(values.publish(ValueKey.of(prefix + "_seen_ms", Long.class))));
        }
        Settings settings = context.service(Settings.class);
        fromChat = settings.get(Equipment.FROM_CHAT);
        island = values.get(SkyblockValues.ISLAND).orElse("");
        islands(settings.get(Equipment.SEPARATE_ISLANDS));
        context.own(settings.onChange(Equipment.FROM_CHAT, value -> {
            fromChat = value;
            inventory = new EquipCatch();
        }));
        context.own(settings.onChange(Equipment.SEPARATE_ISLANDS, this::islands));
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

    WornBook book() {
        return book;
    }

    /** The world whose equipment is worn now. */
    String active() {
        return active;
    }

    /** Notes the upgrades of each worn piece: only the menu's own stacks carry them. */
    void note(MenuContents contents) {
        if (contents.menu().isEmpty() || contents.items().equals(noted)) return;
        var reading = reader.read(contents.menu().get()).orElse(null);
        if (reading == null) return;
        noted = List.copyOf(contents.items());
        boolean changed = false;
        for (var piece : reading.slots().entrySet()) {
            var id = piece.getValue().skyblockId();
            // The set list holds the same piece in several sets. Then its upgrades are unclear.
            var same = noted.stream().filter(item -> id.filter(item.id()::equals).isPresent()).toList();
            if (same.size() != 1 || !book.slot(active, piece.getKey()).skyblockId().equals(id)) continue;
            changed |= book.facts(active, piece.getKey(), WornFacts.of(same.getFirst()));
        }
        if (!changed) return;
        save();
        gear.set(WornFacts.Gear.of(book, active));
    }

    /** Notes what worn pieces are worth with their upgrades. */
    void worth(Map<WornKind, Double> coins) {
        boolean changed = false;
        for (var piece : coins.entrySet()) changed |= book.worth(active, piece.getKey(), piece.getValue());
        if (changed) save();
    }
}

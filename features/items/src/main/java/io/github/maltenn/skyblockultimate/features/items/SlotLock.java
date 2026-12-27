package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.ItemGuard;
import io.github.maltenn.skyblockultimate.api.item.ItemGuard.Action;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.SlotKeyPressed;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.OptionalInt;
import java.util.Map;
import java.util.Optional;

@RegisterFeature(id = "items.slot_lock")
public final class SlotLock implements Feature, ItemGuard.Guard {
    public static final Setting<String> SLOTS = Setting.text("items.slot_lock.slots", "");
    public static final Setting<Boolean> PER_PROFILE = Setting.toggle("items.slot_lock.per_profile", false).more();
    public static final Setting<Boolean> DROP = Setting.toggle("items.slot_lock.drop", true);
    public static final Setting<Boolean> MOVE = Setting.toggle("items.slot_lock.move", true);
    public static final Setting<Boolean> SELL = Setting.toggle("items.slot_lock.sell", true);
    public static final Setting<Boolean> MARKS = Setting.toggle("items.slot_lock.marks", true);
    public static final Setting<Boolean> TINT = Setting.toggle("items.slot_lock.tint", true);
    public static final Setting<Boolean> FEEDBACK = Setting.toggle("items.slot_lock.feedback", true);
    public static final ValueKey<Long> COUNT = ValueKey.of("items.slot_lock_count", Long.class);
    public static final ValueKey<Long> BLOCKED = ValueKey.of("items.slot_lock_blocked", Long.class);
    public static final Id TOGGLED = Id.of("items.slot_lock_toggled");
    public static final Id STOPPED = Id.of("items.slot_lock_stopped");

    private static final int WARM = 0x30FFAE34;
    private static final Optional<SlotDecoration> MARK = Optional.of(SlotDecoration.text("\u25A0", SlotText.GOLD));
    private static final Optional<SlotDecoration> TINTED = Optional.of(
            new SlotDecoration(Optional.of("\u25A0"), SlotText.GOLD, OptionalInt.of(WARM)));

    private final Map<SkyblockItem, Integer> stopped = new IdentityHashMap<>();
    private SlotSet slots;
    private Settings settings;
    private Values values;
    private Tracker own;
    private ValuePublisher<Long> count;
    /** The set in use, so locks hold in the seconds after a warp when the profile is not known yet. */
    private static final AcrossWarps<String[]> LAST = new AcrossWarps<>(() -> new String[1]);
    /** Slots switched in those seconds and whether they are locked now, for the profile that arrives. */
    private static final AcrossWarps<Map<Integer, Boolean>> WAITING = new AcrossWarps<>(HashMap::new);
    private PlayerPosition player;
    private boolean drop;
    private boolean move;
    private boolean sell;
    private boolean feedback;
    private Optional<SlotDecoration> mark;
    private ValuePublisher<Long> blocked;
    private static final AcrossWarps<GuardCount> COUNTS = new AcrossWarps<>(GuardCount::new);
    private GuardCount session;
    private Triggers triggers;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        player = context.service(PlayerPosition.class);
        Alerts alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        values = context.service(Values.class);
        own = context.service(Trackers.class).tracker(Id.of("items.slot_lock"));
        count = context.own(values.publish(COUNT));
        blocked = context.own(values.publish(BLOCKED));
        session = COUNTS.of(values);
        blocked.set(session.count);
        choose();
        context.own(settings.onChange(SLOTS, ignored -> choose()));
        context.own(settings.onChange(PER_PROFILE, ignored -> choose()));
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> choose()));
        refresh(settings);
        for (var option : List.of(DROP, MOVE, SELL, MARKS, TINT, FEEDBACK)) {
            context.own(settings.onChange(option, ignored -> refresh(settings)));
        }
        context.own(context.service(ItemGuard.class).add(context.featureId(), this));
        context.own(context.service(SlotOverlays.class).addPlayerSlots(context.featureId(),
                (slot, item, surface) -> slots.contains(slot) ? mark : Optional.empty()));
        context.on(SlotKeyPressed.class, key -> {
            int slot = key.slot();
            if (slot < 0 || slot >= 36) return;
            boolean locked = slots.toggle(slot);
            store(slot, locked);
            if (feedback) alerts.urgent((locked ? "Locked " : "Unlocked ") + SlotNames.describe(slot), 1.5);
            triggers.fire(TOGGLED, Map.of("slot", (long) slot, "locked", locked,
                    "item", key.item().map(SkyblockItem::name).orElse("")));
        });
    }

    /** A profile without a set of its own starts with the shared one. */
    private void choose() {
        String[] last = LAST.of(values);
        String text = settings.get(SLOTS);
        var waiting = WAITING.of(values);
        boolean known = values.get(SkyblockValues.PROFILE_ID).isPresent();
        if (!settings.get(PER_PROFILE)) {
            last[0] = null;
            waiting.clear();
        } else if (known) text = own.label("slots").orElse(text);
        else if (last[0] != null) text = last[0];
        slots = SlotSet.parse(text);
        waiting.forEach((slot, locked) -> {
            if (slots.contains(slot) != locked) slots.toggle(slot);
        });
        if (known && settings.get(PER_PROFILE)) {
            if (!waiting.isEmpty()) own.setLabel("slots", slots.format());
            waiting.clear();
            last[0] = slots.format();
        }
        count.set((long) slots.size());
    }

    private void store(int slot, boolean locked) {
        if (!settings.get(PER_PROFILE)) {
            settings.set(SLOTS, slots.format());
            return;
        }
        // Just after a warp the profile's own set comes back in a moment, and the shared one is not meant.
        if (values.get(SkyblockValues.PROFILE_ID).isPresent()) own.setLabel("slots", slots.format());
        else WAITING.of(values).put(slot, locked);
        choose();
    }

    private void refresh(Settings settings) {
        drop = settings.get(DROP);
        move = settings.get(MOVE);
        sell = settings.get(SELL);
        feedback = settings.get(FEEDBACK);
        mark = !settings.get(MARKS) ? Optional.empty() : settings.get(TINT) ? TINTED : MARK;
    }

    @Override
    public Optional<String> reason(SkyblockItem item, Action action) {
        return Optional.empty();
    }

    @Override
    public Optional<String> reason(SkyblockItem item, Action action, int slot) {
        if (!slots.contains(slot)) return Optional.empty();
        // A quest item of the Safari that is there to be thrown into the water, and gone after the visit.
        if (action == Action.DROP && item.id().equals("SHINING_COIN")
                && player.biome().filter("hypixel:haunted"::equals).isPresent()) return Optional.empty();
        boolean protect = switch (action) {
            case DROP, FRAME -> drop;
            case MOVE -> move;
            case SELL, SALVAGE, TRADE -> sell;
            case CRAFT, USE, MENU, CLOSE -> false;
        };
        if (!protect) return Optional.empty();
        stopped.putIfAbsent(item, slot);
        return Optional.of("locked " + SlotNames.describe(slot));
    }

    @Override
    public Runnable blocked(List<SkyblockItem> items, Action action) {
        SkyblockItem first = items.getFirst();
        long slot = stopped.get(first);
        stopped.clear();
        blocked.set(++session.count);
        triggers.fire(STOPPED, Map.of("slot", slot, "action", action.name().toLowerCase(Locale.ROOT),
                "item", first.name()));
        return () -> { };
    }
}

package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.hud.VanillaElement;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.List;
import java.util.Map;

@RegisterFeature(id = "everyday.full_inventory")
public final class FullInventory implements Feature {
    private static final String PREFIX = "everyday.full_inventory.";
    public static final Setting<Long> THRESHOLD = Setting.wholeNumber(PREFIX + "threshold", 3, 0, 35).main();
    public static final Setting<Long> REARM = Setting.wholeNumber(PREFIX + "rearm", 2, 1, 35);
    public static final Setting<Long> SETTLE_TICKS = Setting.wholeNumber(PREFIX + "settle_ticks", 10, 0, 100);
    public static final Setting<Long> COOLDOWN = Setting.wholeNumber(PREFIX + "cooldown", 30, 0, 600);
    public static final Setting<Boolean> FULL_ALERT = Setting.toggle(PREFIX + "full_alert", true);
    public static final Setting<Boolean> TITLE = Setting.toggle(PREFIX + "title", true);
    public static final Setting<Boolean> SOUND = Setting.toggle(PREFIX + "sound", true);
    public static final Setting<Boolean> HUD = Setting.toggle(PREFIX + "hud", true);
    public static final Setting<String> SKIP_ISLANDS = Setting.text(PREFIX + "skip_islands", "");

    private static final int STORAGE = 36;
    private static final ValueKey<Long> EMPTY_SLOTS = ValueKey.of("inventory.empty_slots", Long.class);
    private static final ValueKey<Long> USED_SLOTS = ValueKey.of("inventory.used_slots", Long.class);
    private static final ValueKey<Boolean> LOW = ValueKey.of("inventory.low", Boolean.class);
    private static final ValueKey<Boolean> FULL = ValueKey.of("inventory.full", Boolean.class);
    /** Nothing fits any more, on an island the player wants to hear it on. */
    static final ValueKey<Boolean> NO_ROOM = ValueKey.of("inventory.no_room", Boolean.class);
    private static final ValueKey<Integer> CARD = ValueKey.of(PREFIX + "card", Integer.class);

    private Values values;
    private Settings settings;
    private Alerts alerts;
    private Triggers triggers;
    private Scheduler scheduler;
    private InstantSource clock;
    private ValuePublisher<Long> empty, used;
    private ValuePublisher<Boolean> low, full, noRoom;
    private ValuePublisher<Integer> card;
    private static final class Kept {
        SlotSpace space;
        String profileId;
    }

    private static final AcrossWarps<Kept> KEPT = new AcrossWarps<>(Kept::new);
    private Kept kept;
    private SlotSpace space;
    private boolean skipped;
    private Subscription timer;
    private long due;

    @Override
    public void activate(FeatureContext context) {
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        clock = context.service(InstantSource.class);
        scheduler = context.scheduler();
        kept = KEPT.of(values);
        if (kept.space == null) kept.space = new SlotSpace(config());
        space = kept.space;
        space.reconnect();
        space.configure(config(), clock.millis());
        empty = context.own(values.publish(EMPTY_SLOTS));
        used = context.own(values.publish(USED_SLOTS));
        low = context.own(values.publish(LOW));
        full = context.own(values.publish(FULL));
        noRoom = context.own(values.publish(NO_ROOM));
        card = context.own(values.publish(CARD));
        context.own(context.service(Hud.class).add(HudWidget.builder("everyday.full_inventory")
                .name("Inventory space").hiddenByDefault().rows(1).show(Show.WHEN_ACTIVE).activity(EMPTY_SLOTS)
                .placement(new Placement(new Placement.Target.Vanilla(VanillaElement.HOTBAR),
                        Anchor.TOP_RIGHT, Anchor.BOTTOM_LEFT, 4, -4, 1))
                .content(FullInventory::content).preview(CARD, 0).build()));

        context.on(ProfileChanged.class, change -> {
            // The first name after a warp is not a switch. The ID below tells.
            if (change.previous().isEmpty()) return;
            kept.profileId = null;
            reset();
        });
        context.own(values.observe(SkyblockValues.PROFILE_ID, next -> next.ifPresent(id -> {
            if (kept.profileId != null && !kept.profileId.equals(id)) reset();
            kept.profileId = id;
        })));
        filter();
        context.own(values.observe(SkyblockValues.ISLAND, next -> filter()));
        context.own(settings.onChange(SKIP_ISLANDS, next -> filter()));
        context.own(settings.onChange(HUD, next -> showCard()));
        for (Setting<?> key : List.of(THRESHOLD, REARM, SETTLE_TICKS, COOLDOWN, FULL_ALERT)) {
            context.own(settings.onChange(key, next -> {
                long now = clock.millis();
                space.configure(config(), now);
                if (skipped) space.mutePending();
                publish();
                schedule(now);
            }));
        }
        context.on(InventorySnapshot.class, this::read);
    }

    private SlotSpace.Config config() {
        return new SlotSpace.Config(settings.get(THRESHOLD).intValue(), settings.get(REARM).intValue(),
                settings.get(SETTLE_TICKS) * 50, settings.get(COOLDOWN) * 1000, settings.get(FULL_ALERT));
    }

    private void read(InventorySnapshot snapshot) {
        int free = STORAGE;
        for (int slot = 0; slot < STORAGE; slot++) {
            if (snapshot.slots().containsKey(slot)) free--;
        }
        long now = clock.millis();
        SlotSpace.Alert alert = space.observe(free, now, skipped);
        publish();
        schedule(now);
        if (!skipped && space.cleared()) triggers.fire(Id.of("inventory.cleared"), Map.of("empty", (long) free));
        notifyPlayer(alert);
    }

    private void publish() {
        if (space.empty() < 0) return;
        setIfChanged(EMPTY_SLOTS, empty, (long) space.empty());
        setIfChanged(USED_SLOTS, used, (long) STORAGE - space.empty());
        setIfChanged(LOW, low, space.low());
        setIfChanged(FULL, full, space.full());
        showCard();
    }

    private <T> void setIfChanged(ValueKey<T> key, ValuePublisher<T> publisher, T next) {
        if (!next.equals(values.get(key).orElse(null))) publisher.set(next);
    }

    private void filter() {
        String island = values.get(SkyblockValues.ISLAND).orElse("");
        skipped = false;
        for (String id : settings.get(SKIP_ISLANDS).split(",")) {
            if (!island.isBlank() && !id.isBlank() && Islands.id(island).equals(Islands.id(id))) {
                skipped = true;
                space.mutePending();
                break;
            }
        }
        showCard();
    }

    /** The card waits until nothing fits any more; the early line and sound come before that. */
    private void showCard() {
        if (space.empty() >= 0) setIfChanged(NO_ROOM, noRoom, !skipped && space.full());
        int visible = !skipped && space.full() && settings.get(HUD) ? space.empty() : -1;
        if (values.get(CARD).orElse(-1) == visible) return;
        if (visible < 0) card.clear();
        else card.set(visible);
    }

    static Element content(ValueReader values) {
        int free = values.get(CARD).orElse(-1);
        if (free < 0) return Element.EMPTY;
        return Ui.card(Ui.header("Inventory", Ui.value(free + (free == 1 ? " slot free" : " slots free"), free == 0 ? Tone.WARNING : Tone.NEUTRAL)));
    }

    private void notifyPlayer(SlotSpace.Alert alert) {
        if (skipped || alert == SlotSpace.Alert.NONE) return;
        long count = space.empty();
        boolean strong = alert == SlotSpace.Alert.FULL;
        if (settings.get(TITLE)) alerts.notice("minecraft:chest", strong ? "Inventory full" : count + (count == 1 ? " slot free" : " slots free"), 3);
        if (settings.get(SOUND)) alerts.sound(Alerts.Sound.PING);
        if (strong) triggers.fire(Id.of("inventory.full"), Map.of("empty", count));
        else triggers.fire(Id.of("inventory.low"), Map.of("empty", count, "threshold", settings.get(THRESHOLD)));
    }

    private void schedule(long now) {
        Long start = space.pendingSince();
        if (start == null) {
            cancel();
            return;
        }
        long deadline = start + settings.get(SETTLE_TICKS) * 50;
        if (timer != null && deadline == due) return;
        cancel();
        due = deadline;
        timer = scheduler.after((int) Math.max(1, Math.ceilDiv(due - now, 50)), () -> {
            timer = null;
            long time = clock.millis();
            SlotSpace.Alert alert = space.settle(time);
            schedule(time); // Client ticks can arrive before the wall-clock deadline.
            notifyPlayer(alert);
        });
    }

    private void cancel() {
        if (timer != null) timer.close();
        timer = null;
    }

    private void reset() {
        cancel();
        space.reset();
        empty.clear();
        used.clear();
        low.clear();
        full.clear();
        noRoom.clear();
        card.clear();
    }
}

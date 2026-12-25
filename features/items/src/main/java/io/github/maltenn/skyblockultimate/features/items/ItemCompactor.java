package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.CompactorReading.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.util.*;

/** Shows what compactors and deletors are set to from the item's own data. Nothing is clicked or sent. */
@RegisterFeature(id = "items.compactor")
public final class ItemCompactor implements Feature {
    public static final Setting<Boolean> TOOLTIP = Setting.toggle("items.compactor.tooltip", true);
    public static final Setting<Boolean> SLOT_MARK = Setting.toggle("items.compactor.slot_mark", true);
    public static final Setting<Boolean> WARN_LISTED = Setting.toggle("items.compactor.warn_listed", true);
    public static final Setting<Long> ROWS = Setting.wholeNumber("items.compactor.rows", 8, 1, 30);

    public static final ValueKey<Long> CARRIED = ValueKey.of("compactor.carried", Long.class);
    public static final ValueKey<Long> ACTIVE = ValueKey.of("compactor.active", Long.class);
    public static final ValueKey<Long> LISTED = ValueKey.of("compactor.listed_items", Long.class);
    public static final ValueKey<String> DELETOR = ValueKey.of("compactor.deletor_on", String.class);
    private static final ValueKey<CompactorCard.Contents> CARD =
            ValueKey.of("compactor.contents", CompactorCard.Contents.class);
    private static final Id CHANGED = Id.of("compactor.changed");

    private record Carried(String id, Optional<String> uuid, Device device, Optional<SlotDecoration> mark) {}
    private record State(Map<Integer, Carried> slots, Map<String, Kind> warnings) {}

    private volatile State state;
    private Map<SkyblockItem, Optional<Device>> cache = Map.of();
    private SkyblockItem hovered;
    private Optional<Device> hoverReading;
    private Settings settings;
    private Prices prices;
    private Triggers triggers;
    private ValuePublisher<Long> carried, active, listed;
    private ValuePublisher<String> deletor;
    private ValuePublisher<CompactorCard.Contents> card;
    private SkillCompactors skills;
    private Subscription marks;
    private boolean profileKnown;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        prices = context.service(Prices.class);
        triggers = context.service(Triggers.class);
        Values values = context.service(Values.class);
        carried = context.own(values.publish(CARRIED));
        active = context.own(values.publish(ACTIVE));
        listed = context.own(values.publish(LISTED));
        deletor = context.own(values.publish(DELETOR));
        card = context.own(values.publish(CARD));
        profileKnown = values.get(SkyblockValues.PROFILE_ID).isPresent();
        context.own(values.observe(SkyblockValues.PROFILE_ID, next -> {
            // After a warp the id arrives after the inventory, and the next snapshot only comes with a change.
            boolean switched = profileKnown;
            profileKnown = next.isPresent();
            if (switched) reset();
            else updateCard();
        }));
        skills = new SkillCompactors(context.service(Trackers.class).tracker(Id.of("items.compactor")), prices);
        context.on(InventorySnapshot.class, this::inventory);
        context.on(MenuChanged.class, event -> event.menu().filter(skills::read).ifPresent(ignored -> updateCard()));
        context.own(context.service(Tooltips.class).addWithShift(context.featureId(), this::tooltip));
        refreshMarks(context, settings.get(SLOT_MARK));
        context.own((Subscription) () -> refreshMarks(context, false));
        context.own(settings.onChange(SLOT_MARK, enabled -> refreshMarks(context, enabled)));
        context.own(settings.onChange(ROWS, ignored -> updateCard()));
        context.own(context.service(Hud.class).add(HudWidget.builder("items.compactor")
                .name("hud.items.compactor").hiddenByDefault().preview(CARD, CompactorCard.preview())
                .content(reader -> CompactorCard.content(reader.get(CARD)
                        .orElse(new CompactorCard.Contents(List.of(), 8)), this::name)).build()));
    }

    private void reset() {
        state = null;
        cache = Map.of();
        hovered = null;
        carried.clear();
        active.clear();
        listed.clear();
        deletor.clear();
        card.clear();
    }

    private void refreshMarks(FeatureContext context, boolean enabled) {
        if (marks != null) marks.close();
        marks = enabled ? context.service(SlotOverlays.class).addPlayerSlots(context.featureId(),
                (slot, item, surface) -> {
                    State current = state;
                    if (current == null || item.isEmpty()
                            || (surface != SlotSurface.INVENTORY && surface != SlotSurface.HOTBAR)) {
                        return Optional.empty();
                    }
                    Carried found = current.slots().get(slot);
                    return found != null && found.id().equals(item.get().id()) && found.uuid().equals(item.get().uuid())
                            ? found.mark() : Optional.empty();
                }) : null;
    }

    private String name(String id) {
        return prices.nameForId(id).filter(n -> !n.isBlank()).orElseGet(() -> words(id));
    }

    private Optional<Device> read(SkyblockItem item) {
        if (!CompactorReading.device(item)) return Optional.empty();
        if (item.equals(hovered)) return hoverReading;
        var known = cache.get(item);
        return known == null ? CompactorReading.read(item) : known;
    }

    private List<TooltipLine> tooltip(SkyblockItem item, boolean shift) {
        hoverReading = read(item);
        hovered = item;
        if (hoverReading.isPresent()) {
            return settings.get(TOOLTIP) ? CompactorLines.lines(skills.fill(hoverReading.get()), this::name, shift) : List.of();
        }
        State current = state;
        if (current == null || !settings.get(WARN_LISTED)) return List.of();
        Kind kind = current.warnings().get(item.id());
        if (kind == null) return List.of();
        return List.of(new TooltipLine(kind == Kind.DELETOR
                ? "Personal Deletor removes this when picked up" : "Personal Compactor makes this", 0xDD8888));
    }

    private void inventory(InventorySnapshot snapshot) {
        // Immutable stack keys include both UUID and field values. Retain only the latest inventory.
        var next = new HashMap<SkyblockItem, Optional<Device>>();
        var slots = new TreeMap<Integer, Carried>();
        snapshot.slots().forEach((slot, item) -> {
            // Hashing a stack hashes its lore, so only devices get that far.
            if (!CompactorReading.device(item)) return;
            next.computeIfAbsent(item, this::read).ifPresent(device ->
                    slots.put(slot, new Carried(item.id(), item.uuid(), device, CompactorMarks.mark(device))));
        });
        cache = next;
        State previous = state;
        if (previous != null && previous.slots().equals(slots)) return;

        var warnings = new HashMap<String, Kind>();
        var flags = EnumSet.noneOf(Status.class);
        long on = 0;
        for (Carried stack : slots.values()) {
            Device device = stack.device();
            if (device.status() == Status.ON) on++;
            if (device.kind() == Kind.DELETOR) flags.add(device.status());
            for (Entry entry : device.entries()) {
                if (device.status() != Status.OFF) {
                    warnings.merge(entry.skyblockId(), device.kind(), (a, b) -> a == Kind.DELETOR ? a : b);
                }
            }
        }
        state = new State(Collections.unmodifiableMap(slots), Map.copyOf(warnings));
        carried.set((long) slots.size());
        active.set(on);
        deletor.set(flags.contains(Status.ON) ? "yes" : flags.contains(Status.UNKNOWN) ? "unknown"
                : flags.isEmpty() ? "none" : "no");
        updateCard();
        if (previous != null) changes(previous.slots().values(), slots.values());
    }

    private void updateCard() {
        State current = state;
        if (current == null) return;
        var devices = current.slots().values().stream().map(stack -> skills.fill(stack.device())).toList();
        card.set(new CompactorCard.Contents(devices, settings.get(ROWS).intValue()));
        listed.set(devices.stream().flatMap(device -> device.entries().stream()).map(Entry::skyblockId).distinct().count());
    }

    // Match unchanged devices first so moves and duplicate anonymous devices do not generate alerts.
    private void changes(Collection<Carried> before, Collection<Carried> after) {
        var removed = new ArrayList<>(before);
        var changed = new ArrayList<Carried>();
        for (Carried stack : after) {
            if (!removed.remove(stack)) changed.add(stack);
        }
        for (Carried stack : changed) {
            removed.stream().filter(old -> old.uuid().equals(stack.uuid()) && old.id().equals(stack.id()))
                    .findFirst().ifPresent(removed::remove);
            fire(stack.device());
        }
        for (Carried stack : removed) fire(stack.device());
    }

    private void fire(Device device) {
        triggers.fire(CHANGED, Map.of("kind", device.kind().name().toLowerCase(Locale.ROOT),
                "tier", (long) device.tier(), "items", (long) device.entries().size(),
                "status", device.status().name().toLowerCase(Locale.ROOT)));
    }
}

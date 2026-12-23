package io.github.maltenn.skyblockultimate.features.fishing;

import static io.github.maltenn.skyblockultimate.features.fishing.RodParts.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.*;

/** Display only. Reads the rod's own custom data (SkyHanni) and lore (Feesh). */
@RegisterFeature(id = "fishing.rod_parts")
public final class RodPartsFeature implements Feature {
    private static final String PREFIX = "fishing.rod_parts.";
    public static final Setting<String> SLOT = Setting.choice(PREFIX + "slot", "all", "all", "hook", "line", "sinker", "off");
    public static final Setting<Boolean> COMPACT = Setting.toggle(PREFIX + "compact", true);
    public static final Setting<Boolean> EXPERTISE = Setting.toggle(PREFIX + "expertise", true);

    public static final ValueKey<String> HOOK = ValueKey.of("fishing.rod_hook", String.class);
    public static final ValueKey<String> LINE = ValueKey.of("fishing.rod_line", String.class);
    public static final ValueKey<String> SINKER = ValueKey.of("fishing.rod_sinker", String.class);
    public static final ValueKey<Long> KILLS = ValueKey.of("fishing.rod_expertise_kills", Long.class);

    private Settings settings;
    private Triggers triggers;
    private Map<Slot, ValuePublisher<String>> names;
    private ValuePublisher<Long> kills;
    private Optional<String> belowMax = Optional.empty();
    private record Cached(SkyblockItem item, Optional<SlotDecoration> decoration) {}
    private final Map<Integer, Cached> playerSlots = new HashMap<>();
    private Cached last;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        triggers = context.service(Triggers.class);
        var values = context.service(Values.class);
        names = Map.of(Slot.HOOK, context.own(values.publish(HOOK)), Slot.LINE, context.own(values.publish(LINE)),
                Slot.SINKER, context.own(values.publish(SINKER)));
        kills = context.own(values.publish(KILLS));
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> belowMax = Optional.empty()));
        context.own(values.observe(SkyblockValues.HELD_ITEM, this::held));
        held(values.get(SkyblockValues.HELD_ITEM));

        var owner = context.featureId();
        var slots = context.service(SlotOverlays.class);
        context.own(slots.addPlayerSlots(owner, (slot, item, surface) -> {
            if (item.isEmpty() || (surface != SlotSurface.INVENTORY && surface != SlotSurface.HOTBAR)
                    || settings.get(SLOT).equals("off")) return Optional.empty();
            var cached = playerSlots.get(slot);
            if (cached == null || cached.item() != item.get()) {
                cached = decoration(item.get());
                playerSlots.put(slot, cached);
            }
            return cached.decoration();
        }));

        // Reattach to invalidate cached menu hits and misses on any display change.
        class Link implements Subscription {
            private Subscription active;

            void refresh() {
                close();
                last = null;
                playerSlots.clear();
                if (!settings.get(SLOT).equals("off"))
                    active = slots.add(owner, (item, menu) ->
                            BaitReadings.rod(item) ? decoration(item).decoration() : Optional.empty());
            }

            public void close() {
                if (active != null) active.close();
                active = null;
            }
        }
        var link = context.own(new Link());
        link.refresh();
        context.own(settings.onChange(SLOT, ignored -> link.refresh()));
        context.own(settings.onChange(COMPACT, ignored -> link.refresh()));
        context.own(settings.onChange(EXPERTISE, ignored -> link.refresh()));

        var tips = context.service(Tooltips.class);
        context.own(tips.rewriteLore(owner, (item, shiftDown) -> {
            if (shiftDown || !settings.get(COMPACT) || read(item).isEmpty()) return Optional.empty();
            return block(item.lore()).map(b -> new LoreEdit(b.from(), b.to(),
                    b.partLines().stream().map(LoreLine::original).toList()));
        }));
        context.own(tips.add(owner, this::tooltip));
    }

    private Cached decoration(SkyblockItem item) {
        if (last != null && last.item() == item) return last;
        if (!BaitReadings.rod(item)) return new Cached(item, Optional.empty());
        String mode = settings.get(SLOT);
        last = new Cached(item, read(item).flatMap(r -> {
            String text = mode.equals("all") ? initials(r)
                    : r.parts().get(Slot.valueOf(mode.toUpperCase(Locale.ROOT))).map(RodParts::label).orElse("");
            if (text.isEmpty()) return Optional.empty();
            // Source: SkyHanni FishingApi.kt (Treasure Hook prevents sea creature catches).
            boolean treasure = r.parts().get(Slot.HOOK).map(Part::id).filter("TREASURE_HOOK"::equals).isPresent();
            return Optional.of(SlotDecoration.text(text, treasure ? TooltipLine.GOLD : TooltipLine.AQUA));
        }));
        return last;
    }

    private List<TooltipLine> tooltip(SkyblockItem item) {
        if (!settings.get(EXPERTISE)) return List.of();
        var reading = read(item);
        if (reading.isEmpty() || reading.get().expertiseLevel().isEmpty()) return List.of();
        int level = reading.get().expertiseLevel().getAsInt();
        long count = reading.get().expertiseKills().orElseThrow();
        return List.of(new TooltipLine(expertiseLine(level, count), maxed(level, count) ? TooltipLine.GREEN : TooltipLine.AQUA));
    }

    private void held(Optional<SkyblockItem> item) {
        var previous = belowMax;
        belowMax = Optional.empty();
        var reading = item.flatMap(RodParts::read);
        if (reading.isEmpty()) {
            names.values().forEach(ValuePublisher::clear);
            kills.clear();
            return;
        }
        var rod = reading.get();
        names.forEach((slot, publisher) -> publisher.set(rod.parts().get(slot).map(Part::name).orElse("none")));
        if (rod.expertiseKills().isEmpty()) {
            kills.clear();
            return;
        }
        long count = rod.expertiseKills().getAsLong();
        kills.set(count);
        var held = item.orElseThrow();
        if (count < MAX) belowMax = held.uuid().filter(uuid -> !uuid.isBlank());
        else if (previous.isPresent() && previous.equals(held.uuid()))
            triggers.fire(Id.of("fishing.expertise_maxed"), Map.of("rod", held.id(), "kills", count));
    }
}

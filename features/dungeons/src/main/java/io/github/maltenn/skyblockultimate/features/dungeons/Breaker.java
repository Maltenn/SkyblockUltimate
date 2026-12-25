package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.*;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.features.dungeons.BreakerReading.Charges;
import java.time.InstantSource;
import java.util.*;

@RegisterFeature(id = "dungeons.breaker", islands = {"dungeon"})
public final class Breaker implements Feature {
    private static final String ID = "dungeons.breaker";
    public static final Setting<Boolean> CARD = Setting.toggle(ID + ".card", true);
    public static final Setting<Boolean> SLOT = Setting.toggle(ID + ".slot", true);
    public static final Setting<Boolean> SLOT_EVERYWHERE = Setting.toggle(ID + ".slot_everywhere", false);
    public static final Setting<Boolean> SHOW_FULL = Setting.toggle(ID + ".show_full", false);
    public static final Setting<Boolean> EMPTY_LINE = Setting.toggle(ID + ".empty_line", false);

    public static final Setting<Boolean> HIDE_LINES = Setting.toggle(ID + ".hide_lines", false);

    public static final ValueKey<Long> CHARGES = ValueKey.of("dungeons.breaker_charges", Long.class);
    public static final ValueKey<Long> MAX = ValueKey.of("dungeons.breaker_max", Long.class);
    public static final ValueKey<Long> FULL_SECONDS = ValueKey.of("dungeons.breaker_full_seconds", Long.class);
    static final ValueKey<BreakerCard> DISPLAY = ValueKey.of("dungeons.breaker_card", BreakerCard.class);
    static final Id EMPTY = Id.of("dungeons.breaker_empty");
    private static final ValueKey<String> EMPTY_TOOL = ValueKey.of("dungeons.breaker_empty_tool", String.class);

    private final RechargeRate rate = new RechargeRate();
    private Settings settings;
    private Alerts alerts;
    private Triggers triggers;
    private InstantSource clock;
    private ValuePublisher<Long> charges, max, seconds;
    private ValuePublisher<BreakerCard> card;
    private String held;
    private String tracked;
    private Charges current;
    private ValuePublisher<String> emptyTool;
    private boolean dungeon;

    @Override
    public void activate(FeatureContext context) {
        var values = context.service(Values.class);
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        clock = context.service(InstantSource.class);
        charges = context.own(values.publish(CHARGES));
        max = context.own(values.publish(MAX));
        seconds = context.own(values.publish(FULL_SECONDS));
        card = context.own(values.publish(DISPLAY));
        emptyTool = context.own(values.publish(EMPTY_TOOL));
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).name("Dungeonbreaker")
                .placement(new Placement(new Placement.Target.Widget(Id.of("dungeons.map")),
                        Anchor.BOTTOM_RIGHT, Anchor.BOTTOM_LEFT, 4, 0, .6f)).show(Show.ALWAYS).rows(2)
                .content(v -> v.get(DISPLAY).map(BreakerCard::render).orElse(Element.EMPTY))
                .preview(DISPLAY, new BreakerCard(17, 20, OptionalLong.of(6))).build()));
        for (var setting : List.of(CARD, SHOW_FULL)) {
            context.own(settings.onChange(setting, ignored -> redraw()));
        }
        context.own(values.observe(SkyblockValues.HELD_ITEM, this::hand));
        context.on(InventorySnapshot.class, this::inventory);
        context.own(context.service(ChatFilter.class).add(context.featureId(), line -> settings.get(HIDE_LINES)
                && (matches(BreakerPatterns.EMPTY, line) || matches(BreakerPatterns.FORBIDDEN, line))
                ? ChatFilter.Decision.HIDE : ChatFilter.Decision.KEEP));
        context.own(context.service(ChatPatterns.class).on(context.featureId(), BreakerPatterns.EMPTY, ignored -> {
            if (dungeon && current != null && tracked.equals(held) && current.charges() > 0) {
                update(tracked, new Charges(0, current.max()), true);
            }
        }));
        context.own(values.observe(SkyblockValues.ISLAND, mode -> island(mode, values)));
        island(values.get(SkyblockValues.ISLAND), values);
    }

    private static boolean matches(TextPattern pattern, String line) {
        return pattern.anchor().filter(line::contains).isPresent() && pattern.compiled().matcher(line).matches();
    }

    private void island(Optional<String> mode, Values values) {
        dungeon = Islands.id(mode.orElse("")).equals("dungeon");
        clear();
        if (dungeon) hand(values.get(SkyblockValues.HELD_ITEM));
    }

    private static String key(SkyblockItem item) {
        return item.uuid().orElse(item.id());
    }

    private void hand(Optional<SkyblockItem> item) {
        if (!dungeon) return;
        held = item.filter(i -> i.id().equals("DUNGEONBREAKER")).map(Breaker::key).orElse(null);
        if (held == null) {
            clear();
        } else {
            item.flatMap(BreakerReading::read).ifPresentOrElse(c -> update(held, c, false), this::clear);
        }
    }

    private void inventory(InventorySnapshot snapshot) {
        if (!dungeon) return;
        SkyblockItem candidate = null;
        for (int slot = 0; slot < 36; slot++) {
            var item = snapshot.slots().get(slot);
            if (item == null || !item.id().equals("DUNGEONBREAKER")) continue;
            if (held != null && !held.equals(key(item))) continue;
            if (candidate == null || key(item).equals(tracked)) candidate = item;
        }
        if (candidate == null) {
            clear();
            return;
        }
        String id = key(candidate);
        BreakerReading.read(candidate).ifPresentOrElse(c -> update(id, c, false), this::clear);
    }

    private void clear() {
        tracked = null;
        current = null;
        rate.baseline();
        emptyTool.clear();
        charges.clear();
        max.clear();
        seconds.clear();
        card.clear();
    }

    private void update(String id, Charges reading, boolean chat) {
        boolean baseline = !id.equals(tracked) || current.max() != reading.max();
        boolean emptied = !baseline && current.charges() > 0 && reading.charges() == 0;
        if (baseline || chat) rate.baseline();
        tracked = id;
        current = reading;
        if (chat) {
            emptyTool.set(id);
        } else {
            emptyTool.clear();
            rate.feed(current.charges(), clock.millis());
        }
        charges.set(current.charges());
        max.set(current.max());
        redraw();
        if (emptied) {
            triggers.fire(EMPTY, Map.of("max", current.max(), "source", chat ? "chat" : "lore"));
            if (settings.get(EMPTY_LINE)) alerts.line("Dungeonbreaker is empty", 2);
        }
    }

    private void redraw() {
        if (current == null) return;
        var estimate = rate.fullIn(current.charges(), current.max());
        estimate.ifPresentOrElse(seconds::set, seconds::clear);
        if (tracked.equals(held) && settings.get(CARD)
                && (current.charges() < current.max() || settings.get(SHOW_FULL))) {
            card.set(new BreakerCard(current.charges(), current.max(), estimate));
        } else {
            card.clear();
        }
    }

    /** Separate scope so the optional slot number can work when the dungeon feature is inactive. */
    @RegisterFeature(id = "dungeons.breaker_slots")
    public static final class Slots implements Feature {
        private static final int YELLOW = 0xFFFF55;
        private static final int RED = 0xFF5555;
        private static final Setting<Boolean> ENABLED = Setting.toggle(ID + ".enabled", true);
        private final Map<SkyblockItem, Optional<SlotDecoration>> cache = new IdentityHashMap<>();
        private Settings settings;
        private Values values;

        @Override
        public void activate(FeatureContext context) {
            settings = context.service(Settings.class);
            values = context.service(Values.class);
            var overlays = context.service(SlotOverlays.class);
            context.own(overlays.add(context.featureId(), (item, menu) -> decorate(item)));
            context.own(overlays.addPlayerSlots(context.featureId(),
                    (slot, item, surface) -> item.isEmpty() ? Optional.empty() : decorate(item.get())));
            context.own(values.observe(EMPTY_TOOL, ignored -> cache.clear()));
        }

        private Optional<SlotDecoration> decorate(SkyblockItem item) {
            if (!item.id().equals("DUNGEONBREAKER") || !settings.get(SLOT) || !settings.get(ENABLED)
                    || (!settings.get(SLOT_EVERYWHERE)
                    && !Islands.id(values.get(SkyblockValues.ISLAND).orElse("")).equals("dungeon"))) {
                return Optional.empty();
            }
            if (cache.size() >= 36) cache.clear();
            return cache.computeIfAbsent(item, tool -> {
                if (values.get(EMPTY_TOOL).filter(key(tool)::equals).isPresent()) {
                    return Optional.of(SlotDecoration.text("0", RED));
                }
                return BreakerReading.read(tool).filter(c -> c.charges() < c.max())
                        .map(c -> SlotDecoration.text(Long.toString(c.charges()), c.charges() == 0 ? RED : YELLOW));
            });
        }
    }
}

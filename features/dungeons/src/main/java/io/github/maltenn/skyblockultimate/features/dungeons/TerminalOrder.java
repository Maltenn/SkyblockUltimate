package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.skyblock.SidebarChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Comfort;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.Map;
import java.util.Optional;

@RegisterFeature(id = "dungeons.terminal_order", islands = {"dungeon"})
public final class TerminalOrder implements Feature {
    public static final Setting<Long> AHEAD = Setting.wholeNumber("dungeons.terminal_order.ahead", 2, 0, 4);
    public static final Setting<Boolean> DIM_DONE = Setting.toggle("dungeons.terminal_order.dim_done", false);
    public static final Setting<Boolean> INSTANT = Setting.toggle("dungeons.terminal_order.instant", true).more();
    public static final Setting<Boolean> FLOOR7_ONLY = Setting.toggle("dungeons.terminal_order.floor7_only", true);
    public static final ValueKey<Long> NEXT = ValueKey.of("dungeon.terminal_order_next", Long.class);
    public static final ValueKey<Long> LEFT = ValueKey.of("dungeon.terminal_order_left", Long.class);
    public static final ValueKey<Long> TOTAL = ValueKey.of("dungeon.terminal_order_total", Long.class);

    private Settings settings;
    private Values values;
    private Triggers triggers;
    private InstantSource clock;
    private SkyblockState game;
    private ValuePublisher<Long> next;
    private ValuePublisher<Long> left;
    private ValuePublisher<Long> total;
    private SlotOverlays overlays;
    private Id owner;
    private Subscription overlay;
    private TermView view;
    private OrderBoard.Board board;
    private long start;
    private int lastDone;
    private boolean opened;
    private boolean cleared;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        triggers = context.service(Triggers.class);
        clock = context.service(InstantSource.class);
        game = context.service(SkyblockState.class);
        values = context.service(Values.class);
        next = context.own(values.publish(NEXT));
        left = context.own(values.publish(LEFT));
        total = context.own(values.publish(TOTAL));
        overlays = context.service(SlotOverlays.class);
        owner = context.featureId();
        context.own((Subscription) this::removeOverlay);
        context.own(values.observe(Comfort.SAFE_COLORS, ignored -> refresh()));
        context.own(settings.onChange(AHEAD, ignored -> refresh()));
        context.own(settings.onChange(DIM_DONE, ignored -> refresh()));
        context.own(settings.onChange(FLOOR7_ONLY, ignored -> refresh()));
        view = new TermView(context, TermKind.ORDER, INSTANT, this::update, this::refresh);
        context.on(SidebarChanged.class, ignored -> {
            if (game.menu().filter(OrderBoard::matches).isPresent() && allowed() != (board != null)) {
                update(false);
            }
        });
        update(true);
    }

    private void refresh() {
        // Invalidate decorations cached against the unchanged menu.
        removeOverlay();
        update(false);
    }

    private void update(boolean newMenu) {
        if (newMenu) {
            start = clock.millis();
            opened = false;
            cleared = false;
            lastDone = 0;
        }
        board = view.menu().flatMap(menu -> OrderBoard.read(menu, settings.get(AHEAD).intValue())).orElse(null);
        if (board == null || !allowed()) {
            board = null;
            removeOverlay();
            next.clear();
            left.clear();
            total.clear();
            return;
        }
        if (overlay == null) {
            overlay = overlays.addMenuSlots(owner, this::decorate);
        }
        boolean settled = view.settled();
        int before = lastDone;
        if (settled) lastDone = board.done();
        long count = board.total();
        long remaining = board.left();
        board.next().ifPresentOrElse(number -> next.set((long) number), next::clear);
        left.set(remaining);
        total.set(count);
        if (!opened && view.complete()) {
            opened = true;
            triggers.fire(Id.of("dungeon.terminal_opened"),
                    Map.of("terminal", "order", "left", remaining, "total", count));
        }
        if (settled && before > 0 && lastDone == 0) {
            triggers.fire(Id.of("dungeon.terminal_reset"), Map.of("terminal", "order", "done_before", (long) before));
        }
        if (settled && !cleared && remaining == 0) {
            cleared = true;
            triggers.fire(Id.of("dungeon.terminal_cleared"), Map.of("terminal", "order",
                    "total", count, "seconds", Math.max(0, clock.millis() - start) / 1000.0));
        }
    }

    private void removeOverlay() {
        if (overlay != null) {
            overlay.close();
            overlay = null;
        }
    }

    private boolean allowed() {
        return !settings.get(FLOOR7_ONLY) || DungeonText.floor(DungeonText.lines(game.sidebar()))
                .map(floor -> floor.equals("F7") || floor.equals("M7")).orElse(true);
    }

    private Optional<SlotDecoration> decorate(MenuItem item, Menu menu) {
        if (board == null || !menu.equals(game.menu().orElse(null))) return Optional.empty();
        int slot = item.slot();
        boolean words = Comfort.safeColors(values);
        if (board.nextSlots().contains(slot)) return Optional.of(TerminalMark.of(0x403adf86, TerminalMark.CLICK, words));
        int index = board.followingSlots().indexOf(slot);
        if (index >= 0) {
            return Optional.of(TerminalMark.of(index == 0 ? 0x283adf86 : 0x183adf86, "+" + (index + 1), words));
        }
        if (settings.get(DIM_DONE)) {
            for (var pane : board.panes()) {
                if (pane.slot() == slot && pane.done()) {
                    return Optional.of(TerminalMark.of(0x90000000, TerminalMark.DONE, words));
                }
            }
        }
        return Optional.empty();
    }
}

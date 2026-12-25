package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.util.*;

@RegisterFeature(id = "dungeons.terminal_melody", islands = {"dungeon"})
public final class TerminalMelody implements Feature {
    private static final String ID = "dungeons.terminal_melody";
    public static final Setting<Boolean> BUTTON = Setting.toggle(ID + ".button", true);
    public static final Setting<Boolean> FLOOR7_ONLY = Setting.toggle(ID + ".floor7_only", true);
    public static final ValueKey<Long> LEFT = ValueKey.of("dungeon.terminal_melody_left", Long.class);
    public static final ValueKey<Long> TOTAL = ValueKey.of("dungeon.terminal_melody_total", Long.class);
    static final int COLUMN = 0x70bb9af7, NOW = 0x803adf86;

    private Settings settings;
    private Triggers triggers;
    private SkyblockState game;
    private SlotOverlays overlays;
    private Id owner;
    private ValuePublisher<Long> left, total;
    private Subscription overlay;
    private MelodyBoard board;
    private boolean opened;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        triggers = context.service(Triggers.class);
        game = context.service(SkyblockState.class);
        overlays = context.service(SlotOverlays.class);
        owner = context.featureId();
        var values = context.service(Values.class);
        left = context.own(values.publish(LEFT));
        total = context.own(values.publish(TOTAL));
        context.own((Subscription) this::removeOverlay);
        for (var setting : List.of(BUTTON, FLOOR7_ONLY)) {
            context.own(settings.onChange(setting, ignored -> {
                removeOverlay();
                update();
            }));
        }
        context.on(MenuChanged.class, change -> {
            if (change.opened()) opened = false;
            update();
        });
        context.on(SidebarChanged.class, ignored -> {
            if (board != null && !allowed()) update();
        });
        update();
    }

    private boolean allowed() {
        return !settings.get(FLOOR7_ONLY) || DungeonText.floor(DungeonText.lines(game.sidebar()))
                .map(floor -> floor.equals("F7") || floor.equals("M7")).orElse(true);
    }

    private void update() {
        board = allowed() ? game.menu().flatMap(MelodyBoard::read).orElse(null) : null;
        if (board == null) {
            removeOverlay();
            left.clear();
            total.clear();
            return;
        }
        if (overlay == null) overlay = overlays.addMenuSlots(owner, this::decorate);
        left.set((long) board.left());
        total.set((long) board.total());
        if (opened) return;
        opened = true;
        triggers.fire(Id.of("dungeon.terminal_opened"),
                Map.of("terminal", "melody", "left", (long) board.left(), "total", (long) board.total()));
    }

    private void removeOverlay() {
        if (overlay != null) overlay.close();
        overlay = null;
    }

    private Optional<SlotDecoration> decorate(MenuItem item, Menu menu) {
        if (board == null || !menu.equals(game.menu().orElse(null))) return Optional.empty();
        return mark(board, item.slot(), settings.get(BUTTON));
    }

    static Optional<SlotDecoration> mark(MelodyBoard board, int slot, boolean button) {
        if (button && board.now() && slot == board.button()) return Optional.of(SlotDecoration.highlight(NOW));
        if (slot == board.target()) return Optional.of(SlotDecoration.highlight(board.now() ? NOW : COLUMN));
        return Optional.empty();
    }
}

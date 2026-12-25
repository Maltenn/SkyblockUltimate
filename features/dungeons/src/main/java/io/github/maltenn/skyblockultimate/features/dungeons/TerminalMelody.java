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
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * The Melody terminal: the button of the row being played turns amber one step ahead and green while a click counts,
 * so the eye can stay where the mouse is. Only marks slots; the player clicks.
 */
@RegisterFeature(id = "dungeons.terminal_melody", islands = {"dungeon"})
public final class TerminalMelody implements Feature {
    public static final Setting<Boolean> GET_READY = Setting.toggle("dungeons.terminal_melody.get_ready", true);
    /** {@code wait}, {@code next} (one step to go) or {@code now}. */
    public static final ValueKey<String> STEP = ValueKey.of("dungeon.terminal_melody_step", String.class);

    private static final SlotDecoration NOW = SlotDecoration.highlight(0xb03adf86);
    private static final SlotDecoration NEXT = SlotDecoration.highlight(0x90f0b429);
    private static final SlotDecoration GOAL = SlotDecoration.highlight(0x60d05cf0);

    private MelodyBoard board;
    private MelodyBoard.Step step;
    private Subscription overlay;
    private boolean opened;

    @Override
    public void activate(FeatureContext context) {
        Settings settings = context.service(Settings.class);
        SkyblockState game = context.service(SkyblockState.class);
        SlotOverlays overlays = context.service(SlotOverlays.class);
        Triggers triggers = context.service(Triggers.class);
        ValuePublisher<String> shown = context.own(context.service(Values.class).publish(STEP));
        context.own(this::close);
        context.on(MenuChanged.class, change -> {
            if (change.opened()) opened = false;
            MelodyBoard before = change.opened() ? null : board;
            board = game.menu().flatMap(MelodyBoard::read).orElse(null);
            if (board == null) {
                close();
                shown.clear();
                return;
            }
            // The same picture sent twice must not forget where the pane is heading.
            if (!board.equals(before)) step = board.step(before);
            shown.set(step.name().toLowerCase(Locale.ROOT));
            if (overlay == null) {
                overlay = overlays.addMenuSlots(context.featureId(),
                        (item, menu) -> decorate(item, menu, game, settings.get(GET_READY)));
            }
            if (!opened) {
                opened = true;
                triggers.fire(Id.of("dungeon.terminal_opened"), Map.of("terminal", "melody"));
            }
        });
    }

    private void close() {
        if (overlay != null) {
            overlay.close();
            overlay = null;
        }
    }

    private Optional<SlotDecoration> decorate(MenuItem item, Menu menu, SkyblockState game, boolean getReady) {
        if (board == null || !menu.equals(game.menu().orElse(null))) return Optional.empty();
        if (item.slot() == board.button()) {
            return switch (step) {
                case NOW -> Optional.of(NOW);
                case NEXT -> getReady ? Optional.of(NEXT) : Optional.empty();
                case WAIT -> Optional.empty();
            };
        }
        return item.slot() == board.goal() ? Optional.of(GOAL) : Optional.empty();
    }
}

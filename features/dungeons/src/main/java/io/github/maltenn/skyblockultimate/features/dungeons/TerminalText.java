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

@RegisterFeature(id = "dungeons.terminal_text", islands = {"dungeon"})
public final class TerminalText implements Feature {
    public static final Setting<Boolean> DIM_OTHERS = Setting.toggle("dungeons.terminal_text.dim_others", true);
    public static final Setting<Boolean> INSTANT = Setting.toggle("dungeons.terminal_text.instant", true).more();
    public static final Setting<Boolean> FLOOR7_ONLY = Setting.toggle("dungeons.terminal_text.floor7_only", true);
    public static final ValueKey<String> TERMINAL = ValueKey.of("dungeon.terminal", String.class);
    public static final ValueKey<String> LETTER = ValueKey.of("dungeon.terminal_letter", String.class);
    public static final ValueKey<Long> LEFT = ValueKey.of("dungeon.terminal_left", Long.class);

    private Settings settings;
    private Values values;
    private Triggers triggers;
    private InstantSource clock;
    private SkyblockState game;
    private ValuePublisher<String> terminal;
    private ValuePublisher<String> letter;
    private ValuePublisher<Long> left;
    private SlotOverlays overlays;
    private Id owner;
    private Subscription overlay;
    private TermView view;
    private StartsWith.Board board;
    private long start;
    private boolean opened;
    private boolean cleared;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        triggers = context.service(Triggers.class);
        clock = context.service(InstantSource.class);
        game = context.service(SkyblockState.class);
        values = context.service(Values.class);
        terminal = context.own(values.publish(TERMINAL));
        letter = context.own(values.publish(LETTER));
        left = context.own(values.publish(LEFT));
        overlays = context.service(SlotOverlays.class);
        owner = context.featureId();
        context.own((Subscription) this::removeOverlay);
        context.own(settings.onChange(DIM_OTHERS, ignored -> refresh()));
        context.own(values.observe(Comfort.SAFE_COLORS, ignored -> refresh()));
        view = new TermView(context, TermKind.STARTS_WITH, INSTANT, this::update, this::refresh);
        context.own(settings.onChange(FLOOR7_ONLY, ignored -> update(false)));
        context.on(SidebarChanged.class, ignored -> {
            if (game.menu().flatMap(TerminalMenu::kind).isPresent() && allowed() != (board != null)) {
                update(false);
            }
        });
        update(true);
    }

    private void refresh() {
        // Re-register to drop cached answers even when the menu snapshot hasn't changed.
        removeOverlay();
        update(false);
    }

    private void update(boolean newMenu) {
        if (newMenu) {
            start = clock.millis();
            opened = false;
            cleared = false;
        }
        board = view.menu().flatMap(StartsWith::read).orElse(null);
        if (board == null || !allowed()) {
            board = null;
            removeOverlay();
            terminal.clear();
            letter.clear();
            left.clear();
            return;
        }
        if (overlay == null) {
            addOverlay();
        }
        String initial = String.valueOf(board.letter());
        long remaining = board.targets().size();
        terminal.set("starts_with");
        letter.set(initial);
        left.set(remaining);
        if (!opened && view.complete()) {
            opened = true;
            triggers.fire(Id.of("dungeon.terminal_opened"),
                    Map.of("terminal", "starts_with", "letter", initial, "left", remaining));
        }
        if (!cleared && remaining == 0 && view.settled()) {
            cleared = true;
            triggers.fire(Id.of("dungeon.terminal_cleared"), Map.of("terminal", "starts_with",
                    "letter", initial, "seconds", Math.max(0, clock.millis() - start) / 1000.0));
        }
    }

    private void addOverlay() {
        overlay = overlays.addMenuSlots(owner, this::decorate);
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
        if (board != null && menu.equals(game.menu().orElse(null))) {
            if (board.targets().contains(item.slot())) {
                return Optional.of(TerminalMark.of(0x403adf86, TerminalMark.CLICK, Comfort.safeColors(values)));
            }
            if (settings.get(DIM_OTHERS) && board.others().contains(item.slot())) {
                return Optional.of(TerminalMark.of(0x90000000, TerminalMark.WRONG, Comfort.safeColors(values)));
            }
        }
        return Optional.empty();
    }
}

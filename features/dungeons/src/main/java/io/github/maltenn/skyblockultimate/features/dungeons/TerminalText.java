package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.MenuClick;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.skyblock.SidebarChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@RegisterFeature(id = "dungeons.terminal_text", islands = {"dungeon"})
public final class TerminalText implements Feature {
    public static final Setting<Boolean> DIM_OTHERS = Setting.toggle("dungeons.terminal_text.dim_others", true);
    public static final Setting<Boolean> FLOOR7_ONLY = Setting.toggle("dungeons.terminal_text.floor7_only", true);
    public static final ValueKey<String> TERMINAL = ValueKey.of("dungeon.terminal", String.class);
    public static final ValueKey<String> LETTER = ValueKey.of("dungeon.terminal_letter", String.class);
    public static final ValueKey<Long> LEFT = ValueKey.of("dungeon.terminal_left", Long.class);

    private Settings settings;
    private Triggers triggers;
    private InstantSource clock;
    private SkyblockState game;
    private ValuePublisher<String> terminal;
    private ValuePublisher<String> letter;
    private ValuePublisher<Long> left;
    private SlotOverlays overlays;
    private Id owner;
    private Subscription overlay;
    private StartsWith.Board board;
    private final TerminalVisit visit = new TerminalVisit();
    /** Items that always glint look the same after their click, so their answered clicks are kept here. */
    private final Set<Integer> clicked = new HashSet<>();
    private Click pending;
    private int glinting;

    private enum Result { GLINTS, WRONG, OTHER }
    /** Only the first click on a screen counts: Hypixel closes that screen in answer. */
    private record Click(int slot, Result result) {}

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        triggers = context.service(Triggers.class);
        clock = context.service(InstantSource.class);
        game = context.service(SkyblockState.class);
        var values = context.service(Values.class);
        terminal = context.own(values.publish(TERMINAL));
        letter = context.own(values.publish(LETTER));
        left = context.own(values.publish(LEFT));
        overlays = context.service(SlotOverlays.class);
        owner = context.featureId();
        context.own((Subscription) this::removeOverlay);
        context.own(settings.onChange(DIM_OTHERS, ignored -> {
            // Re-register to drop cached answers even when the menu snapshot hasn't changed.
            removeOverlay();
            if (board != null) {
                addOverlay();
            }
        }));
        context.on(MenuChanged.class, change -> update(change.opened()));
        context.on(MenuClick.class, this::click);
        context.own(settings.onChange(FLOOR7_ONLY, ignored -> update(false)));
        context.on(SidebarChanged.class, ignored -> {
            if (game.menu().flatMap(TerminalMenu::kind).isPresent() && allowed() != (board != null)) {
                update(false);
            }
        });
        update(true);
    }

    private void update(boolean newMenu) {
        if (newMenu) visit.opened(clock.millis());
        else if (game.menu().isEmpty()) visit.closed(clock.millis());
        Menu menu = game.menu().orElse(null);
        board = menu == null ? null : StartsWith.read(menu).orElse(null);
        if (board == null || !allowed()) {
            board = null;
            removeOverlay();
            terminal.clear();
            letter.clear();
            left.clear();
            return;
        }
        boolean filling = TerminalVisit.filling(menu);
        var step = filling ? TerminalVisit.Step.SAME : visit.board(menu.title(), clock.millis());
        if (!filling) answer(step, board.done().size());
        board = StartsWith.read(menu, clicked).orElseThrow();
        if (overlay == null) {
            addOverlay();
        }
        String initial = String.valueOf(board.letter());
        long remaining = board.targets().size();
        terminal.set("starts_with");
        letter.set(initial);
        left.set(remaining);
        if (filling) return;
        if (step == TerminalVisit.Step.NEW) {
            triggers.fire(Id.of("dungeon.terminal_opened"),
                    Map.of("terminal", "starts_with", "letter", initial, "left", remaining));
        }
        if (remaining == 0 && visit.clear()) {
            triggers.fire(Id.of("dungeon.terminal_cleared"), Map.of("terminal", "starts_with",
                    "letter", initial, "seconds", visit.seconds(clock.millis())));
        }
    }

    private void click(MenuClick event) {
        if (board == null || pending != null) return;
        int slot = event.slot();
        boolean glints = board.targets().contains(slot) && game.menu().flatMap(menu -> menu.item(slot))
                .filter(item -> TerminalMenu.NATIVE_GLINT.contains(item.itemId())).isPresent();
        pending = new Click(slot, glints ? Result.GLINTS
                : board.others().contains(slot) ? Result.WRONG : Result.OTHER);
    }

    /** A reopened screen answers the click. If another item began to glint, the click on that one counted. */
    private void answer(TerminalVisit.Step step, int glints) {
        if (step == TerminalVisit.Step.NEW || glints < glinting) {
            clicked.clear();
        } else if (step == TerminalVisit.Step.REOPENED && pending != null && glints == glinting) {
            if (pending.result() == Result.GLINTS) clicked.add(pending.slot());
            if (pending.result() == Result.WRONG) clicked.clear();
        }
        if (step != TerminalVisit.Step.SAME) pending = null;
        glinting = glints;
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
                return Optional.of(SlotDecoration.highlight(0x403adf86));
            }
            if (settings.get(DIM_OTHERS) && board.others().contains(item.slot())) {
                return Optional.of(SlotDecoration.highlight(0x90000000));
            }
        }
        return Optional.empty();
    }
}

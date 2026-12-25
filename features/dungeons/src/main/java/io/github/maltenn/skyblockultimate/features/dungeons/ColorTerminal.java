package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SidebarChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** One session per visit to a terminal. Both colour terminals only draw marks from server snapshots. */
abstract class ColorTerminal<B> implements Feature {
    static final SlotDecoration DIM = SlotDecoration.highlight(0x90000000);

    private final String terminal;
    private final TextPattern title;
    private final Setting<Boolean> floorOnly;
    private final List<Setting<Boolean>> options;
    final Map<Integer, SlotDecoration> marks = new HashMap<>();
    Settings settings;
    private SkyblockState game;
    private Triggers triggers;
    private InstantSource clock;
    private SlotOverlays overlays;
    private Id owner;
    private Subscription overlay;
    private List<ValuePublisher<?>> publishers;
    private final TerminalVisit visit = new TerminalVisit();

    ColorTerminal(String terminal, TextPattern title, Setting<Boolean> floorOnly, List<Setting<Boolean>> options) {
        this.terminal = terminal;
        this.title = title;
        this.floorOnly = floorOnly;
        this.options = options;
    }

    abstract List<ValuePublisher<?>> publish(Values values);
    abstract Optional<B> read(Menu menu);
    abstract void prepare(B board);

    @Override
    public final void activate(FeatureContext context) {
        game = context.service(SkyblockState.class);
        settings = context.service(Settings.class);
        triggers = context.service(Triggers.class);
        clock = context.service(InstantSource.class);
        overlays = context.service(SlotOverlays.class);
        owner = context.featureId();
        publishers = publish(context.service(Values.class));
        publishers.forEach(context::own);
        context.own((Subscription) this::removeOverlay);
        context.own(settings.onChange(floorOnly, ignored -> refresh()));
        for (var option : options) context.own(settings.onChange(option, ignored -> refresh()));
        context.on(MenuChanged.class, change -> update(change.opened()));
        context.on(SidebarChanged.class, ignored -> {
            if (game.menu().filter(menu -> title.compiled().matcher(menu.title()).matches()).isPresent()
                    && allowed() != (overlay != null)) update(false);
        });
        update(true);
    }

    private void refresh() {
        removeOverlay(); // Drop cached decorations even when the menu itself hasn't changed.
        update(false);
    }

    private void removeOverlay() {
        if (overlay != null) {
            overlay.close();
            overlay = null;
        }
    }

    private boolean allowed() {
        return !settings.get(floorOnly) || DungeonText.floor(DungeonText.lines(game.sidebar()))
                .map(floor -> floor.equals("F7") || floor.equals("M7")).orElse(true);
    }

    private void update(boolean newMenu) {
        if (newMenu) visit.opened(clock.millis());
        else if (game.menu().isEmpty()) visit.closed(clock.millis());
        var board = game.menu().flatMap(this::read);
        marks.clear();
        if (board.isEmpty() || !allowed()) {
            removeOverlay();
            publishers.forEach(ValuePublisher::clear);
            return;
        }
        if (overlay == null) {
            overlay = overlays.addMenuSlots(owner, (item, menu) -> menu.equals(game.menu().orElse(null))
                    ? Optional.ofNullable(marks.get(item.slot())) : Optional.empty());
        }
        prepare(board.get());
    }

    final void progress(int done, int total, boolean lostProgress, Map<String, Object> opening) {
        var menu = game.menu().orElseThrow();
        if (TerminalVisit.filling(menu)) return;
        if (visit.board(menu.title(), clock.millis()) == TerminalVisit.Step.NEW) {
            triggers.fire(Id.of("dungeon.terminal_opened"), opening);
        }
        int before = visit.done(done);
        if (before > 0 && lostProgress) {
            triggers.fire(Id.of("dungeon.terminal_reset"), Map.of("terminal", terminal, "done_before", (long) before));
        }
        if (done == total && visit.clear()) {
            triggers.fire(Id.of("dungeon.terminal_cleared"), Map.of("terminal", terminal,
                    "total", (long) total, "seconds", visit.seconds(clock.millis())));
        }
    }
}

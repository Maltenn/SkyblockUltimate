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
import io.github.maltenn.skyblockultimate.api.skyblock.SidebarChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Comfort;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** One session per open menu. Both colour terminals only draw marks from server snapshots. */
abstract class ColorTerminal<B> implements Feature {
    private final String terminal;
    private final TermKind kind;
    private final Setting<Boolean> instant;
    private final Setting<Boolean> floorOnly;
    private final List<Setting<Boolean>> options;
    final Map<Integer, SlotDecoration> marks = new HashMap<>();
    Settings settings;
    static final SlotDecoration DIM = SlotDecoration.highlight(0x90000000);
    /** Whether a mark also says in a sign what its colour says. */
    boolean words;
    private Values values;
    private SkyblockState game;
    private Triggers triggers;
    private InstantSource clock;
    private SlotOverlays overlays;
    private Id owner;
    private Subscription overlay;
    private List<ValuePublisher<?>> publishers;
    private TermView view;
    private long start;
    private boolean opened;
    private boolean cleared;
    private int lastDone;

    ColorTerminal(String terminal, TermKind kind, Setting<Boolean> instant, Setting<Boolean> floorOnly,
                  List<Setting<Boolean>> options) {
        this.terminal = terminal;
        this.kind = kind;
        this.instant = instant;
        this.floorOnly = floorOnly;
        this.options = options;
    }

    abstract List<ValuePublisher<?>> publish(Values values);
    abstract Optional<B> read(Menu menu);
    abstract void prepare(B board);
    /** A new attempt begins. */
    void fresh() {}

    final SlotDecoration dim(String sign) { return TerminalMark.of(0x90000000, sign, words); }

    @Override
    public final void activate(FeatureContext context) {
        game = context.service(SkyblockState.class);
        settings = context.service(Settings.class);
        triggers = context.service(Triggers.class);
        clock = context.service(InstantSource.class);
        overlays = context.service(SlotOverlays.class);
        owner = context.featureId();
        values = context.service(Values.class);
        publishers = publish(values);
        publishers.forEach(context::own);
        context.own((Subscription) this::removeOverlay);
        context.own(values.observe(Comfort.SAFE_COLORS, ignored -> refresh()));
        context.own(settings.onChange(floorOnly, ignored -> refresh()));
        for (var option : options) context.own(settings.onChange(option, ignored -> refresh()));
        view = new TermView(context, kind, instant, this::update, this::refresh);
        context.on(SidebarChanged.class, ignored -> {
            if (game.menu().flatMap(TermKind::of).filter(kind::equals).isPresent()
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
        if (newMenu) {
            fresh();
            start = clock.millis();
            opened = false;
            cleared = false;
            lastDone = 0;
        }
        var board = view.menu().flatMap(this::read);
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
        words = Comfort.safeColors(values);
        prepare(board.get());
    }

    final void progress(int done, int total, boolean lostProgress, Map<String, Object> opening) {
        boolean settled = view.settled();
        int before = lastDone;
        if (settled) lastDone = done;
        if (!opened) {
            opened = true;
            triggers.fire(Id.of("dungeon.terminal_opened"), opening);
        }
        if (settled && before > 0 && lostProgress) {
            triggers.fire(Id.of("dungeon.terminal_reset"), Map.of("terminal", terminal, "done_before", (long) before));
        }
        if (settled && !cleared && done == total) {
            cleared = true;
            triggers.fire(Id.of("dungeon.terminal_cleared"), Map.of("terminal", terminal,
                    "total", (long) total, "seconds", Math.max(0, clock.millis() - start) / 1000.0));
        }
    }
}

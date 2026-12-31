package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.item.MenuClick;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import java.time.InstantSource;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * The open terminal of one kind for its helper: the server's board with the player's own waiting clicks in it, and one
 * attempt across the reopening that Hypixel may do after a click (Skyblocker ContainerSolverManager.java).
 */
final class TermView {
    private static final long REOPEN = 500;

    private final FeatureContext context;
    private final TermKind kind;
    private final InstantSource clock;
    private final SkyblockState game;
    private final Settings settings;
    private final Setting<Boolean> instant;
    private final TermClicks clicks;
    private final Runnable redraw;
    private Subscription timer;
    private String title;
    private Long closed;
    private int own;
    private boolean sure = true;

    /**
     * @param update called with every change, true for a new attempt
     * @param redraw called when only the player's own clicks changed the board, so cached marks must go
     */
    TermView(FeatureContext context, TermKind kind, Setting<Boolean> instant, Consumer<Boolean> update, Runnable redraw) {
        this(context, kind, instant, update, redraw, (slot, late) -> {});
    }

    /** Only listens for clicks the terminal did not take, whatever the helper of this terminal is set to. */
    static void listen(FeatureContext context, TermKind kind, TermClicks.Wasted wasted) {
        new TermView(context, kind, null, fresh -> {}, () -> {}, wasted);
    }

    private TermView(FeatureContext context, TermKind kind, Setting<Boolean> instant, Consumer<Boolean> update,
                     Runnable redraw, TermClicks.Wasted wasted) {
        this.context = context;
        this.kind = kind;
        this.instant = instant;
        this.redraw = redraw;
        clock = context.service(InstantSource.class);
        game = context.service(SkyblockState.class);
        settings = context.service(Settings.class);
        clicks = new TermClicks(kind, (slot, late) -> {
            if (closed == null) wasted.click(slot, late);
        });
        context.on(MenuChanged.class, change -> update.accept(read(change.menu().orElse(null), change.reset(), change.opened())));
        context.on(MenuClick.class, this::click);
        if (instant != null) context.own(settings.onChange(instant, on -> {
            clicks.clear();
            read(game.menu().orElse(null), false, false);
            redraw.run();
        }));
        read(game.menu().orElse(null), false, true);
    }

    private boolean read(Menu menu, boolean reset, boolean opened) {
        long now = clock.millis();
        if (menu == null || TermKind.of(menu).orElse(null) != kind) {
            // Another menu in between ends the attempt.
            if (menu != null || reset) title = null;
            else if (title != null && closed == null) closed = now;
            return opened;
        }
        boolean fresh = !menu.title().equals(title) || opened && (closed == null || now - closed > REOPEN);
        title = menu.title();
        closed = null;
        if (fresh) {
            clicks.clear();
            own = 0;
        } else if (opened) clicks.reopened();
        clicks.server(menu);
        return fresh;
    }

    /** False where a click may do something else than we expect, so only the server's word counts. */
    void sure(boolean sure) {
        if (this.sure == sure) return;
        this.sure = sure;
        if (!sure) clicks.clear();
    }

    /** The player's clicks in this menu since the last call. */
    int takeClicks() {
        int count = own;
        own = 0;
        return count;
    }

    private void click(MenuClick click) {
        if (closed != null || game.menu().filter(m -> m.title().equals(title) && !m.items().isEmpty()).isEmpty()) return;
        own++;
        if (!sure || !clicks.click(click.slot(), click.button(), instant == null || settings.get(instant), clock.millis())) return;
        if (timer == null) timer = context.scheduler().every(2, this::tick);
        redraw.run();
    }

    private void tick() {
        boolean changed = clicks.expire(clock.millis());
        if (clicks.idle()) {
            timer.close();
            timer = null;
        }
        if (changed && closed == null) redraw.run();
    }

    /** Nothing of ours is in the board, so its progress is real. */
    boolean settled() { return clicks.settled() && complete(); }

    /** False while the items still arrive. */
    boolean complete() {
        return game.menu().filter(menu -> !TermClicks.whole(menu)).isEmpty();
    }

    /** The open board of this kind as it will be once the server has the player's clicks. */
    Optional<Menu> menu() {
        return game.menu().map(open -> TermKind.of(open).orElse(null) == kind && !open.items().isEmpty()
                ? clicks.view() : open);
    }
}

package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays.Guide;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.ui.Comfort;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * A slot of an F7 terminal lights up red for a moment when the click on it was for nothing: a wrong or finished slot, or a
 * click the server never took. Only a picture. No click is held back, changed or repeated.
 */
@RegisterFeature(id = "dungeons.wasted_clicks", islands = {"dungeon"})
public final class WastedClicks implements Feature {
    static final long SHOWN = 400;
    /** With a line this slow an answer that is only late looks like a lost click. */
    private static final long SLOW = 400;
    private static final ValueKey<Long> PING = ValueKey.of("connection.ping", Long.class);

    private final Map<Integer, Long> flashes = new HashMap<>();
    private FeatureContext context;
    private InstantSource clock;
    private Values values;
    private Subscription marks;

    @Override
    public void activate(FeatureContext context) {
        this.context = context;
        clock = context.service(InstantSource.class);
        values = context.service(Values.class);
        for (var kind : TermKind.values()) {
            if (kind != TermKind.MELODY) TermView.listen(context, kind, this::wasted);
        }
        // Hypixel opens a terminal again after a click, so the flash stays over that. Another menu ends it.
        context.on(MenuChanged.class, change -> {
            if (change.reset() || change.menu().filter(m -> TermKind.of(m).isEmpty()).isPresent()) stop();
        });
        context.own((Subscription) this::stop);
    }

    private void wasted(int slot, boolean late) {
        if (late && values.get(PING).orElse(0L) >= SLOW) return;
        flashes.put(slot, clock.millis());
        if (marks != null) return;
        marks = context.service(SlotOverlays.class).addGuides(context.featureId(), this::mark);
        context.scheduler().after(10, this::end);
    }

    private void end() {
        if (marks == null) return;
        long now = clock.millis();
        flashes.values().removeIf(at -> now - at >= SHOWN);
        if (flashes.isEmpty()) stop();
        else context.scheduler().after(10, this::end);
    }

    private void stop() {
        flashes.clear();
        if (marks != null) marks.close();
        marks = null;
    }

    private Optional<Guide> mark(int slot, Menu menu) {
        Long at = flashes.get(slot);
        if (at == null) return Optional.empty();
        long age = clock.millis() - at;
        if (age < 0 || age >= SHOWN || TermKind.of(menu).isEmpty()) return Optional.empty();
        int alpha = (int) (0xC0 * (SHOWN - age) / SHOWN);
        return Optional.of(new Guide("", TerminalMark.of(alpha << 24 | 0xF7506E, TerminalMark.WRONG, Comfort.safeColors(values))));
    }
}

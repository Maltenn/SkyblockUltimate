package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.MinionHelper.*;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.ServerChanged;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.BlockUsed;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.EntityUsed;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.function.BooleanSupplier;

/** One island visit only. Positions never enter the profile's minion records. */
final class OpenedMinions {
    private final LinkedHashMap<Vec3, Long> opened = new LinkedHashMap<>();
    private final Settings settings;
    private final InstantSource clock;
    private final ValuePublisher<Long> count;
    private final WorldShapes.Handle shapes;
    private final FeatureContext context;
    private Subscription timer;
    private EntityUsed pending;

    OpenedMinions(FeatureContext context, BooleanSupplier onIsland) {
        this.context = context;
        settings = context.service(Settings.class);
        clock = context.service(InstantSource.class);
        var values = context.service(Values.class);
        count = context.own(values.publish(OPENED));
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        settings.get(MARK_OPENED);
        settings.get(MARK_SECONDS);
        settings.get(MARK_COLOR);
        context.own(settings.onChange(MARK_OPENED, ignored -> clear()));
        context.own(settings.onChange(MARK_SECONDS, ignored -> draw()));
        context.own(settings.onChange(MARK_COLOR, ignored -> draw()));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> clear()));
        context.on(ServerChanged.class, ignored -> clear());
        context.on(BlockUsed.class, ignored -> pending = null);
        context.on(EntityUsed.class, use -> {
            if (settings.get(MARK_OPENED) && onIsland.getAsBoolean()) pending = use;
        });
        context.on(MenuChanged.class, this::menu);
    }

    private void menu(MenuChanged event) {
        if (pending == null || !event.opened()) return;
        var use = pending;
        pending = null;
        long now = clock.millis();
        if (now < use.atMillis() || now - use.atMillis() > 1000
                || !event.menu().orElseThrow().type().equals("minion")) return;
        opened.putLast(use.position(), now);
        if (opened.size() > 60) opened.pollFirstEntry();
        draw();
    }

    private void clear() {
        pending = null;
        opened.clear();
        draw();
    }

    private void draw() {
        long cutoff = clock.millis() - settings.get(MARK_SECONDS) * 1000;
        while (!opened.isEmpty() && opened.firstEntry().getValue() <= cutoff) opened.pollFirstEntry();
        if (opened.isEmpty()) {
            if (timer != null) timer.close();
            timer = null;
            count.clear();
            shapes.set(List.of());
            return;
        }
        if (timer == null) timer = context.scheduler().every(5, () -> {
            if (clock.millis() - opened.firstEntry().getValue() >= settings.get(MARK_SECONDS) * 1000) draw();
        });
        String hex = settings.get(MARK_COLOR);
        int rgb = hex.length() == 6 && hex.chars().allMatch(HexFormat::isHexDigit)
                ? HexFormat.fromHexDigits(hex) : 0x55BBFF;
        var marks = new ArrayList<Shape>(opened.size());
        for (Vec3 feet : opened.keySet()) {
            int alpha = marks.size() == opened.size() - 1 ? 0xFF : 0x80;
            marks.add(new Shape.Outline(Box.around(feet, .65, 1.15), (alpha << 24) | rgb, false, false));
        }
        shapes.set(marks);
        count.set((long) opened.size());
    }
}

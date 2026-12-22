package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.time.Duration;
import java.util.List;
import java.util.Map;

@RegisterFeature(id = "dungeons.rare_room", islands = {"dungeon"})
public final class RareRoom implements Feature {
    public static final Setting<Boolean> ALERT = Setting.toggle("dungeons.rare_room.alert", true);
    public static final ValueKey<String> POSSIBLE = ValueKey.of("dungeon.rare_room_possible", String.class);
    public static final ValueKey<Long> DECLARED = ValueKey.of("dungeon.puzzles_declared", Long.class);

    /** A rejoin in the first minute, when it can still be announced, is the same run. */
    private static final Told TOLD = new Told(Duration.ofMinutes(2));
    private Told.News news;
    private Values values;
    private RareRoomSignal signal = new RareRoomSignal();
    private SkyblockState game;
    private Alerts alerts;
    private Triggers triggers;
    private ValuePublisher<String> possible;
    private ValuePublisher<Long> declared;
    private boolean alert;
    private TabList snapshot;
    private List<String> last = List.of();

    @Override
    public void activate(FeatureContext context) {
        game = context.service(SkyblockState.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        news = TOLD.open(context);
        values = context.service(Values.class);
        possible = context.own(values.publish(POSSIBLE));
        declared = context.own(values.publish(DECLARED));
        var settings = context.service(Settings.class);
        alert = settings.get(ALERT);
        context.own(settings.onChange(ALERT, value -> alert = value));
        context.on(ProfileChanged.class, ignored -> {
            signal = new RareRoomSignal();
            signal.sidebar(DungeonText.lines(game.sidebar()));
            reset();
        });
        context.on(SidebarChanged.class, event -> sidebar(event.sidebar()));
        context.on(TabWidgetChanged.class, event -> {
            if (event.name().contains("Puzzles")) read();
        });
        sidebar(game.sidebar());
        read();
        context.scheduler().every(10, this::read);
    }

    private void sidebar(Sidebar sidebar) {
        if (signal.sidebar(DungeonText.lines(sidebar))) reset();
    }

    private void reset() {
        // Ignore the previous run's tab until the server refreshes it.
        snapshot = game.tabList();
        last = DungeonText.lines(snapshot);
        possible.clear();
        declared.clear();
    }

    private void read() {
        if (signal.done()) return;
        var tab = game.tabList();
        if (tab.equals(snapshot)) return;
        snapshot = tab;
        var lines = DungeonText.lines(tab);
        if (lines.equals(last)) return;
        last = lines;
        var count = PuzzleBoard.declared(lines);
        if (count.isEmpty()) return;
        int puzzles = count.getAsInt();
        declared.set((long) puzzles);
        if (!signal.fire(puzzles)) return;
        possible.set("Trinity");
        if (news.again("Trinity " + values.get(SkyblockValues.SERVER).orElse(""))) return;
        if (alert) alerts.line("Possible Trinity · " + puzzles + " puzzles", 4);
        triggers.fire(POSSIBLE.id(), Map.of("room", "Trinity", "puzzles", (long) puzzles,
                "floor", signal.floor(), "seconds", signal.seconds()));
    }
}

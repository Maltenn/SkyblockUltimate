package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.command.ShareOffers;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.time.Duration;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@RegisterFeature(id = "dungeons.rare_room", islands = {"dungeon"})
public final class RareRoom implements Feature {
    public static final Setting<Boolean> ALERT = Setting.toggle("dungeons.rare_room.alert", true);
    /** Any name the room reader knows works. The first three are Skyblocker's (RareRoomAlert.java). */
    public static final Setting<String> ROOMS = Setting.text("dungeons.rare_room.rooms", "Trinity, Tomioka, Duncan");
    public static final Setting<Boolean> SHARE = Setting.toggle("dungeons.rare_room.share", true);
    public static final ValueKey<String> FOUND = ValueKey.of("dungeon.rare_room", String.class);
    public static final ValueKey<String> POSSIBLE = ValueKey.of("dungeon.rare_room_possible", String.class);
    public static final ValueKey<Long> DECLARED = ValueKey.of("dungeon.puzzles_declared", Long.class);

    /** A rejoin in the first minute, when it can still be announced, is the same run. */
    private static final Told TOLD = new Told(Duration.ofMinutes(2));
    /** A room stays found for the whole run. A new run ends the news early. */
    private static final Told ENTERED = new Told(Duration.ofMinutes(45));
    private static final long SHARE_MILLIS = 60_000;
    private final Set<String> entered = new HashSet<>();
    private Set<String> wanted = Set.of();
    private Told.News news, rooms;
    private ShareOffers.Handle offers;
    private Settings settings;
    private ValuePublisher<String> found;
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
        RoomReading.READING.join(context);
        game = context.service(SkyblockState.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        news = TOLD.open(context);
        rooms = ENTERED.open(context);
        offers = context.own(context.service(ShareOffers.class).open(context.featureId(), ignored -> { }));
        values = context.service(Values.class);
        possible = context.own(values.publish(POSSIBLE));
        declared = context.own(values.publish(DECLARED));
        found = context.own(values.publish(FOUND));
        settings = context.service(Settings.class);
        alert = settings.get(ALERT);
        context.own(settings.onChange(ALERT, value -> alert = value));
        wanted = names(settings.get(ROOMS));
        context.own(settings.onChange(ROOMS, text -> wanted = names(text)));
        context.own(settings.onChange(SHARE, on -> {
            if (!on) offers.clear();
        }));
        ProfileSwitch.on(context, () -> {
            signal = new RareRoomSignal();
            signal.sidebar(DungeonText.lines(game.sidebar()));
            reset();
            leave();
        });
        context.on(SidebarChanged.class, event -> sidebar(event.sidebar()));
        context.on(TabWidgetChanged.class, event -> {
            if (event.name().contains("Puzzles")) read();
        });
        sidebar(game.sidebar());
        read();
        context.own(values.observe(DungeonRooms.INFO, room -> room.ifPresent(this::enter)));
        values.get(DungeonRooms.INFO).ifPresent(this::enter);
        context.scheduler().every(10, this::read);
    }

    private void sidebar(Sidebar sidebar) {
        if (!signal.sidebar(DungeonText.lines(sidebar))) return;
        reset();
        if (signal.restarted()) leave();
    }

    private void reset() {
        // Ignore the previous run's tab until the server refreshes it.
        snapshot = game.tabList();
        last = DungeonText.lines(snapshot);
        possible.clear();
        declared.clear();
    }

    private void leave() {
        found.clear();
        offers.clear();
        for (String room : entered) rooms.over(room + " " + server());
        entered.clear();
    }

    private String server() {
        return values.get(SkyblockValues.SERVER).orElse("");
    }

    private static Set<String> names(String text) {
        return Arrays.stream(text.split(",")).map(s -> s.strip().toLowerCase(Locale.ROOT))
                .filter(s -> !s.isEmpty()).collect(Collectors.toUnmodifiableSet());
    }

    /** You are standing in this room: its blocks were read, so this is no guess. */
    private void enter(RoomInfo room) {
        String name = room.name();
        if (!wanted.contains(name.toLowerCase(Locale.ROOT)) || !entered.add(name)) return;
        found.set(name);
        if (rooms.again(name + " " + server())) return;
        if (alert) alerts.line(name + " room", 4);
        if (settings.get(SHARE)) offers.set(new ShareOffers.Offer(name + "@" + server(), name,
                ShareOffers.Channel.PARTY, name + " room found!", SHARE_MILLIS, true));
        triggers.fire(Id.of("dungeon.rare_room_found"), Map.of("room", name, "type", room.type(),
                "floor", signal.floor(), "seconds", signal.seconds(), "expected", name.equals(values.get(POSSIBLE).orElse(""))));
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
        if (!signal.fire(puzzles) || entered.contains("Trinity")) return;
        possible.set("Trinity");
        if (news.again("Trinity " + server())) return;
        if (alert) alerts.line("Possible Trinity · " + puzzles + " puzzles", 4);
        triggers.fire(POSSIBLE.id(), Map.of("room", "Trinity", "puzzles", (long) puzzles,
                "floor", signal.floor(), "seconds", signal.seconds()));
    }
}

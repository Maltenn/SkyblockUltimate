package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.time.InstantSource;
import java.util.*;

/**
 * Which boss room the team is in and which phase runs, from the boss's own lines. Boss rooms never rotate, and a master
 * floor has the one of its normal floor. Reads for whoever needs it, so no switch of another feature silences it.
 */
final class BossRoom implements Feature {
    static final SharedReading<BossRoom> READING = new SharedReading<>(BossRoom::new);
    /** World coordinates are the marks' own. */
    static final RoomFrame FRAME = new RoomFrame(0, 0, 0, 0);

    /** @param phase one of {@link #phases}, empty on a floor without any */
    record Place(int floor, String phase) {
        String room() { return name(floor); }
    }

    static final ValueKey<Place> PLACE = ValueKey.of("dungeon.boss_place", Place.class);

    /** By floor, in the order they come. The words are typed, saved and shared: never rename one. */
    private static final List<List<String>> PHASES = List.of(List.of("first", "second"), List.of("first", "second"),
            List.of("guardians", "professor", "ultimate"), List.of(), List.of(), List.of("terracottas", "giants", "sadan"),
            List.of("maxor", "storm", "terminals", "goldor", "necron", "dragons"));

    /** Each line starts this phase. */
    private static final Map<TextPattern, Place> CUES = Map.ofEntries(
            Map.entry(SplitCues.BONZO.cue(), new Place(1, "second")), Map.entry(SplitCues.SCARF.cue(), new Place(2, "second")),
            Map.entry(SplitCues.GUARDIANS.cue(), new Place(3, "professor")), Map.entry(SplitCues.PROFESSOR.cue(), new Place(3, "ultimate")),
            Map.entry(SplitCues.TERRACOTTAS.cue(), new Place(6, "giants")), Map.entry(SplitCues.GIANTS.cue(), new Place(6, "sadan")),
            Map.entry(SplitCues.MAXOR.cue(), new Place(7, "storm")), Map.entry(SplitCues.STORM.cue(), new Place(7, "terminals")),
            Map.entry(SplitCues.TERMS.cue(), new Place(7, "goldor")), Map.entry(SplitCues.GOLDOR.cue(), new Place(7, "necron")),
            Map.entry(SplitCues.NECRON.cue(), new Place(7, "dragons")));

    static String name(int floor) { return "Floor " + floor + " boss"; }

    /** 0 for a room that is no boss room. */
    private static int floor(String room) {
        for (int floor = 1; floor <= PHASES.size(); floor++) if (name(floor).equals(room)) return floor;
        return 0;
    }

    static boolean is(String room) { return floor(room) > 0; }

    static List<String> phases(String room) {
        int floor = floor(room);
        return floor == 0 ? List.of() : PHASES.get(floor - 1);
    }

    static List<String> names() {
        var names = new ArrayList<String>();
        for (int floor = 1; floor <= PHASES.size(); floor++) names.add(name(floor));
        return names;
    }

    /** The fight in progress. It waits out a disconnect. */
    private static final class Fight {
        private Place place;
    }

    private static final KeptRun<Fight> RUN = new KeptRun<>();
    private final RunClock run = new RunClock();
    private Fight fight = new Fight();
    private Values values;
    private InstantSource clock;
    private ValuePublisher<Place> output;
    private Place shown;

    @Override public void activate(FeatureContext context) {
        values = context.service(Values.class);
        clock = context.service(InstantSource.class);
        RUN.open(context);
        output = context.own(values.publish(PLACE));
        var chat = context.service(ChatPatterns.class);
        var id = context.featureId();
        context.own(chat.on(id, SplitCues.ENTRY, m -> {
            int floor = SplitCues.BOSSES.indexOf(m.group("boss"));
            if (floor > 0) reach(new Place(floor, PHASES.get(floor - 1).isEmpty() ? "" : PHASES.get(floor - 1).getFirst()));
        }));
        CUES.forEach((cue, place) -> context.own(chat.on(id, cue, _ -> {
            // Necron's last line ends F7 and starts the dragons in M7.
            if (!place.phase().equals("dragons") || "M7".equals(run.floor())) reach(place);
        })));
        for (var over : List.of(SplitCues.START, SplitCues.END, DungeonStats.TEAM_SCORE)) context.own(chat.on(id, over, _ -> leave()));
        context.on(ProfileChanged.class, e -> {
            // The first profile line after a rejoin is not a switch.
            if (e.previous().isPresent()) leave();
        });
        context.on(SidebarChanged.class, e -> sidebar(e.sidebar()));
        sidebar(context.service(SkyblockState.class).sidebar());
    }

    private void sidebar(Sidebar sidebar) {
        boolean known = run.floor() != null;
        if (run.update(DungeonText.lines(sidebar)) && known) fight = new Fight();
        var heard = fight.place;
        fight = RUN.sync(values, run, clock.millis(), fight);
        // A line can come after a rejoin and before the sidebar.
        if (heard != null) reach(heard);
        show();
    }

    private void reach(Place next) {
        var now = fight.place;
        // A phase never comes back.
        if (now != null && now.floor() == next.floor() && order(next) < order(now)) return;
        fight.place = next;
        show();
    }

    private static int order(Place place) { return PHASES.get(place.floor() - 1).indexOf(place.phase()); }

    /** Empties the fight that a rejoin would find, too. */
    private void leave() {
        fight.place = null;
        show();
    }

    private void show() {
        if (Objects.equals(shown, fight.place)) return;
        shown = fight.place;
        if (shown == null) output.clear();
        else output.set(shown);
    }
}

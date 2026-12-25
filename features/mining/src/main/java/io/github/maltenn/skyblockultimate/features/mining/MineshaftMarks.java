package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.command.ShareOffers;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.time.InstantSource;
import java.util.*;

@RegisterFeature(id = "mining.mineshaft_marks", islands = {MiningTab.MINESHAFT})
public final class MineshaftMarks implements Feature {
    private static final String PREFIX = "mining.mineshaft_marks.";
    public static final Setting<Boolean> CORPSES = Setting.toggle(PREFIX + "corpses", true);
    public static final Setting<String> LOOTED = Setting.choice(PREFIX + "looted", "dim", "dim", "show", "hide").onlyIf(CORPSES);
    public static final Setting<Boolean> WALLS = Setting.toggle(PREFIX + "through_walls", true);
    public static final Setting<Boolean> EXIT = Setting.toggle(PREFIX + "exit", true);
    public static final Setting<Boolean> LADDER = Setting.toggle(PREFIX + "ladder", true);
    public static final Setting<Boolean> LINE = Setting.toggle(PREFIX + "all_found_line", true);
    /** Offers a found corpse to the Share key. Nothing is sent without its press, and nothing shows without a bound key. */
    public static final Setting<Boolean> SHARE = Setting.toggle(PREFIX + "share", true);
    private static final long SHARE_MILLIS = 30_000;
    static final Setting<String> STATE = Setting.text(PREFIX + "state", "");

    public static final ValueKey<Long> FOUND = ValueKey.of("mining.mineshaft_corpses_found", Long.class);
    public static final ValueKey<Long> LOOT_COUNT = ValueKey.of("mining.mineshaft_corpses_looted", Long.class);
    public static final ValueKey<Long> TOTAL = ValueKey.of("mining.mineshaft_corpses_total", Long.class);
    public static final ValueKey<Long> LEFT = ValueKey.of("mining.mineshaft_corpses_left", Long.class);
    public static final ValueKey<String> NEXT = ValueKey.of("mining.mineshaft_corpse_next", String.class);
    public static final ValueKey<Long> DISTANCE = ValueKey.of("mining.mineshaft_corpse_distance", Long.class);
    public static final ValueKey<Long> EXIT_DISTANCE = ValueKey.of("mining.mineshaft_exit_distance", Long.class);
    public static final ValueKey<Boolean> CONFIRMED = ValueKey.of("mining.mineshaft_ladder_confirmed", Boolean.class);

    private Settings settings;
    private Alerts alerts;
    private Triggers triggers;
    private PlayerPosition player;
    private Mobs mobs;
    private InstantSource clock;
    private SkyblockState skyblock;
    private WorldShapes.Handle shapes;
    private ShareOffers.Handle offers;
    private ValuePublisher<Long> found, looted, size, left, distance, exitDistance;
    private ValuePublisher<String> next;
    private ValuePublisher<Boolean> confirmed;
    private String server;
    // A server change can precede the level swap. Never reuse that shaft's snapshot.
    private PlayerPosition.Arrival lastArrival;
    private long deadline;
    private ShaftEntrance.Exit exit;
    private ShaftEntrance.Ladder ladder;
    private ShaftCorpses corpses;
    private final Map<CorpseType, Integer> tabLoot = new EnumMap<>(CorpseType.class);
    private int total, reads;
    private boolean complete, exitVisible, ladderVisible;
    private boolean awaitingRestore;
    private Vec3 feet;

    @Override
    public void activate(FeatureContext context) {
        Values values = context.service(Values.class);
        if (!Islands.id(values.get(SkyblockValues.ISLAND).orElse("")).equals("glacite_mineshafts")) return;
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        clock = context.service(InstantSource.class);
        player = context.service(PlayerPosition.class);
        skyblock = context.service(SkyblockState.class);
        mobs = context.service(Mobs.class);
        // During world transfer let the previous world's readers drain before requesting a scan.
        if (player.available()) context.own(mobs.need());
        else context.scheduler().after(1, () -> context.own(mobs.need()));
        context.own(mobs.watchWorn(Set.of(CorpseType.LAPIS.helmet(), CorpseType.UMBER.helmet(),
                CorpseType.TUNGSTEN.helmet(), CorpseType.VANGUARD.helmet())));
        context.own(mobs.watchBlocks(Set.of(ShaftEntrance.BLOCK), 16, 12));
        offers = context.own(context.service(ShareOffers.class).open(context.featureId(), ignored -> { }));
        context.own(settings.onChange(SHARE, on -> {
            if (!on) offers.clear();
        }));
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        shapes.category(MarkerLook.HELPERS);
        found = context.own(values.publish(FOUND));
        looted = context.own(values.publish(LOOT_COUNT));
        size = context.own(values.publish(TOTAL));
        left = context.own(values.publish(LEFT));
        distance = context.own(values.publish(DISTANCE));
        next = context.own(values.publish(NEXT));
        exitDistance = context.own(values.publish(EXIT_DISTANCE));
        confirmed = context.own(values.publish(CONFIRMED));

        lastArrival = null;
        start(values.get(SkyblockValues.SERVER).orElse(""));
        sampleEntrance();
        context.scheduler().every(1, this::sampleEntrance);
        context.on(ServerChanged.class, ignored -> {
            start("");
            awaitingRestore = false; // A transfer is a new shaft even before the sidebar catches up.
        });
        context.own(values.observe(SkyblockValues.SERVER, id -> id.ifPresent(this::identify)));
        MiningTab.watch(context, "Frozen Corpses", widget -> tab(widget.map(TabWidget::lines).orElse(List.of())));
        context.on(MobsUpdated.class, ignored -> read());
        context.on(EntityUsed.class, event -> clicked(event.position()));
        context.own(context.service(ChatPatterns.class).on(context.featureId(), CorpsePatterns.HEADER,
                line -> CorpseType.of(line.group("type")).ifPresent(this::loot)));
        for (var setting : List.of(CORPSES, LOOTED, WALLS, EXIT, LADDER)) {
            context.own(settings.onChange(setting, ignored -> draw()));
        }
    }

    private void start(String id) {
        server = id;
        awaitingRestore = id.isEmpty() && !settings.get(STATE).isEmpty();
        deadline = clock.millis() + 5000;
        feet = null;
        total = 0;
        tabLoot.clear();
        ShaftState state = ShaftState.restore(settings.get(STATE), id)
                .orElse(new ShaftState(id, null, null, List.of(), false));
        exit = state.exit();
        ladder = state.ladder();
        corpses = new ShaftCorpses(state.corpses());
        complete = state.complete();
        if (exit != null) {
            feet = player.feet().orElse(null);
            player.arrival().ifPresent(arrival -> lastArrival = arrival);
        }
        refresh(true);
    }

    // The sidebar can first identify a shaft after the arrival read.
    private void identify(String id) {
        if (id.equals(server)) return;
        if (!server.isEmpty()) {
            start(id);
            return;
        }
        server = id;
        var saved = awaitingRestore ? ShaftState.restore(settings.get(STATE), id) : Optional.<ShaftState>empty();
        awaitingRestore = false;
        if (saved.isPresent()) {
            var baseline = saved.get();
            if (baseline.exit() != null) {
                exit = baseline.exit();
                ladder = baseline.ladder();
            }
            complete = baseline.complete();
            corpses.merge(baseline.corpses());
            corpses.reconcile(tabLoot);
        }
        save();
        refresh(true);
    }

    private void sampleEntrance() {
        if (exit != null || clock.millis() > deadline) return;
        var arrival = player.arrival().orElse(null);
        feet = player.feet().orElse(null);
        if (arrival != null && arrival != lastArrival) {
            lastArrival = arrival;
            exit = ShaftEntrance.exit(arrival.feet(), arrival.look().yaw());
        } else {
            var look = player.look();
            if (feet == null || look.isEmpty()) return;
            exit = ShaftEntrance.exit(feet, look.get().yaw());
        }
        ladder = ShaftEntrance.ladderGuess(exit);
        save();
        refresh(true);
    }

    private void read() {
        sampleEntrance();
        feet = player.feet().or(mobs::player).orElse(null);
        var refined = ladder == null ? null : ShaftEntrance.refine(ladder, mobs.blocks());
        boolean changed = !Objects.equals(ladder, refined);
        ladder = refined;
        var added = corpses.read(mobs.wornItems());
        if (!added.isEmpty()) {
            changed = true;
            corpses.reconcile(tabLoot);
        }
        if (awaitingRestore) {
            // Sightings may repeat saved spots. Never announce a baseline before the server is known.
            refresh(changed);
            return;
        }
        report(added, changed);
    }

    private void clicked(Vec3 at) {
        var spot = corpses.click(at, mobs.wornItems());
        if (spot.isEmpty()) return;
        corpses.reconcile(tabLoot);
        if (awaitingRestore) refresh(true);
        else report(List.of(spot.get()), true);
    }

    private void report(List<ShaftCorpses.Spot> added, boolean changed) {
        boolean finished = !added.isEmpty() && !complete && total > 0 && corpses.found() == total;
        complete |= finished;
        if (changed) save();
        refresh(changed || ++reads % 10 == 0);
        long count = corpses.found() - added.size();
        for (var spot : added) {
            Vec3 p = spot.marker();
            triggers.fire(Id.of("mining.mineshaft_corpse_found"), Map.of("type", spot.type().label(),
                    "x", (long) p.x(), "y", (long) p.y(), "z", (long) p.z(), "found", ++count, "total", (long) total));
            if (settings.get(SHARE)) share(spot, p);
        }
        if (finished) {
            long remaining = total - corpses.looted();
            triggers.fire(Id.of("mining.mineshaft_corpses_complete"), Map.of("total", (long) total, "unlooted", remaining));
            if (settings.get(LINE)) alerts.line("All " + total + (total == 1 ? " corpse" : " corpses") + " found"
                    + (remaining > 0 ? " · " + remaining + " to loot" : ""), 4);
        }
    }

    /** The form SkyHanni and Skyblocker read in party chat. */
    private void share(ShaftCorpses.Spot spot, Vec3 p) {
        String what = spot.type().label() + " Corpse";
        offers.set(new ShareOffers.Offer(server + "@" + p, what, ShareOffers.Channel.PARTY,
                "x: " + (long) p.x() + ", y: " + (long) p.y() + ", z: " + (long) p.z() + " | (" + what + ")",
                SHARE_MILLIS, true));
    }

    private void loot(CorpseType type) {
        feet = player.feet().or(mobs::player).orElse(null);
        if (feet != null && corpses.loot(type, feet, mobs.wornItems())) {
            save();
            refresh(true);
        }
    }

    private void tab(List<String> lines) {
        int before = total;
        total = 0;
        tabLoot.clear();
        var pattern = skyblock.compiled(ShaftMarkPatterns.STATUS);
        for (String line : lines) {
            var match = pattern.matcher(line);
            if (!match.matches()) continue;
            total++;
            if (match.group("state").equals("LOOTED")) {
                CorpseType.of(match.group("type")).ifPresent(type -> tabLoot.merge(type, 1, Integer::sum));
            }
        }
        boolean changed = corpses.reconcile(tabLoot);
        if (changed) save();
        refresh(changed || total != before);
    }

    private void save() {
        if (server.isEmpty()) return;
        String text = new ShaftState(server, exit, ladder,
                corpses.rows().stream().filter(ShaftCorpses.Saved::seen).toList(), complete).encode();
        if (!settings.get(STATE).equals(text)) settings.set(STATE, text);
    }

    private void refresh(boolean redraw) {
        found.set((long) corpses.found());
        looted.set((long) corpses.looted());
        confirmed.set(ladder != null && ladder.confirmed());
        if (total > 0) size.set((long) total);
        else size.clear();
        if (total > 0 && total >= corpses.found()) left.set((long) total - corpses.found());
        else left.clear();
        var nearest = feet == null ? null : corpses.next(feet);
        if (nearest == null) {
            next.clear();
            distance.clear();
        } else {
            next.set(nearest.type().label());
            distance.set(Math.round(nearest.feet().distanceTo(feet)));
        }
        if (exit != null && feet != null) exitDistance.set(Math.round(exit.position().distanceTo(feet)));
        else exitDistance.clear();
        boolean farExit = exit != null && feet != null && exit.position().distanceTo(feet) > 8;
        boolean farLadder = ladder != null && feet != null && ladder.position().distanceTo(feet) > 8;
        if (redraw || exitVisible != farExit || ladderVisible != farLadder) {
            exitVisible = farExit;
            ladderVisible = farLadder;
            draw();
        }
    }

    private void draw() {
        List<Shape> marks = new ArrayList<>();
        if (exitVisible && settings.get(EXIT)) {
            Vec3 p = exit.position();
            marks.add(new Shape.Outline(Box.around(p, 1, 1), 0xffffff55, false, true));
            marks.add(new Shape.Label(p.add(0, 1, 0), "Exit", 0xffffff55, true, true));
            if (settings.get(CORPSES) && total > corpses.found()) {
                String summary = (total - corpses.found()) + " of " + total + " corpses not found";
                marks.add(new Shape.Label(p.add(0, 1.4, 0), summary, 0xffaaaaaa, true, false));
            }
        }
        if (ladderVisible && settings.get(LADDER)) {
            marks.add(new Shape.Label(ladder.position(), ladder.confirmed() ? "Ladder" : "Ladder, about here",
                    0xffffff55, true, true));
        }
        if (settings.get(CORPSES)) {
            for (var row : corpses.rows()) {
                if (row.seen()) mark(marks, row);
            }
        }
        shapes.set(marks);
    }

    private void mark(List<Shape> marks, ShaftCorpses.Saved row) {
        var spot = row.spot();
        var type = spot.type();
        if (row.looted()) {
            if (settings.get(LOOTED).equals("hide")) return;
            if (settings.get(LOOTED).equals("dim")) {
                marks.add(new Shape.Label(spot.marker(), type.label() + " · looted", 0xffaaaaaa, false, true));
                return;
            }
        }
        int color = switch (type) {
            case LAPIS -> 0xff5555ff;
            case UMBER -> 0xffffaa00;
            case TUNGSTEN, UNKNOWN -> 0xffaaaaaa;
            case VANGUARD -> 0xff55ffff;
        };
        boolean walls = settings.get(WALLS);
        String text = type.label() + " corpse" + (type.key().isPresent() ? " · needs a key" : "") + (row.looted() ? " · looted" : "");
        marks.add(new Shape.Outline(Box.around(spot.feet(), 1, 2), color, false, walls));
        marks.add(new Shape.Label(spot.marker(), text, color, walls, true));
    }
}

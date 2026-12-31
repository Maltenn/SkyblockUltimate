package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Activity;
import io.github.maltenn.skyblockultimate.api.skyblock.Doing;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidget;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.BlockMined;
import io.github.maltenn.skyblockultimate.api.world.GuideLines;
import io.github.maltenn.skyblockultimate.api.world.MarkStyle;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.TargetBlock;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths;
import io.github.maltenn.skyblockultimate.api.world.Waypoints;
import io.github.maltenn.skyblockultimate.api.world.MarkerLook;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@RegisterFeature(id = "mining.tunnel_gems", islands = {MiningTab.DWARVEN_MINES})
public final class TunnelGems implements Feature {
    private static final String ID = "mining.tunnel_gems";
    public static final Setting<Boolean> MARKERS = Setting.toggle(ID + ".markers", true);
    public static final Setting<String> MARK = MarkStyle.place(ID + ".mark", MarkStyle.OUTLINE).onlyIf(MARKERS);
    public static final Setting<String> SHOW = Setting.choice(ID + ".show", "commission", "all", "commission");
    /** The ten gems of the Tunnels. */
    public static final Setting<String> GEM = Setting.choice(ID + ".gem", "none", "none", "onyx", "aquamarine",
            "citrine", "peridot", "ruby", "amethyst", "jade", "sapphire", "amber", "topaz");
    public static final Setting<Long> MAX = Setting.wholeNumber(ID + ".max", 6, 1, 20);
    public static final Setting<Long> RANGE = Setting.wholeNumber(ID + ".range", 96, 16, 256);
    /** Tunnel gems come back after 3 minutes: docs/game/guides/glacite-tunnels.md. Sooner, the way leads back to an empty vein. */
    public static final Setting<Long> RECENT_SECONDS = Setting.wholeNumber(ID + ".recent_seconds", 180, 0, 600);
    public static final Setting<Boolean> LEARN = Setting.toggle(ID + ".learn", true).more();
    public static final Setting<Boolean> HUD = Setting.toggle(ID + ".hud", true);
    public static final Setting<String> LEARNED = Setting.text(ID + ".learned", "");

    public static final ValueKey<Long> KNOWN = ValueKey.of(ID + "_known", Long.class);
    public static final ValueKey<String> NEXT = ValueKey.of(ID + "_next", String.class);
    public static final ValueKey<Long> DISTANCE = ValueKey.of(ID + "_next_distance", Long.class);
    public static final ValueKey<String> WANTED = ValueKey.of(ID + "_wanted", String.class);
    public static final ValueKey<String> MISSING = ValueKey.of(ID + "_missing", String.class);
    static final ValueKey<VeinCard> CARD = ValueKey.of(ID + "_card", VeinCard.class);

    private final VeinBook book = new VeinBook();
    private final Set<Gem.Type> asked = new LinkedHashSet<>();
    /** What commissions ask for and the gem the player chose. */
    private final Set<Gem.Type> wanted = new LinkedHashSet<>();
    private Gem.Type chosen;
    /** Where the player is being led for the chosen gem. */
    private Vec3 goal;
    /** When the player was last at a bundled place. */
    private final Map<Vec3, Long> visits = new HashMap<>();
    private final Map<Vec3, Mining> mining = new HashMap<>();
    private final Set<Vec3> arrived = new HashSet<>();
    private Settings settings;
    private InstantSource clock;
    private PlayerPosition player;
    private Values values;
    private Triggers triggers;
    private Waypoints waypoints;
    private WorldShapes.Handle shapes, path;
    private ShortestWalk walk;
    private Doing doing;
    /** The vein it picked last, or null. */
    private Vec3 onFoot;
    private WalkedPaths.Trail trail, ownTrail, chosenTrail, chosenOwnTrail;
    /** To the chosen gem, and to a commission gem while the commission route leads nowhere. */
    private GuideLines.Line farm, spare;
    private WalkedPaths.Route way = WalkedPaths.Route.NONE;
    private boolean wayWalls;
    private List<Shape> drawn = List.of();
    private ValuePublisher<Long> known, distance;
    private ValuePublisher<String> next, commissions, missing;
    private ValuePublisher<VeinCard> card;
    private VeinCard previous;
    /** The vein to go to now. */
    private GemVein first;
    private String area;
    private TargetBlock last;
    private String saved;
    private long nextSave;

    @Override
    public void activate(FeatureContext context) {
        VeinStock.READING.join(context);
        settings = context.service(Settings.class);
        clock = context.service(InstantSource.class);
        player = context.service(PlayerPosition.class);
        triggers = context.service(Triggers.class);
        waypoints = context.service(Waypoints.class);
        doing = context.service(Doing.class);
        context.own(doing.onChange(this::refresh));
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        shapes.style(MARK);
        shapes.category(MarkerLook.HELPERS);
        path = context.own(context.service(WorldShapes.class).add(List.of()));
        path.category(MarkerLook.HELPERS);
        trail = context.service(WalkedPaths.class).trail();
        walk = new ShortestWalk(context.service(WalkedPaths.class));
        ownTrail = context.service(WalkedPaths.class).trail();
        chosenTrail = context.service(WalkedPaths.class).trail();
        chosenOwnTrail = context.service(WalkedPaths.class).trail();
        values = context.service(Values.class);
        known = context.own(values.publish(KNOWN));
        distance = context.own(values.publish(DISTANCE));
        next = context.own(values.publish(NEXT));
        commissions = context.own(values.publish(WANTED));
        missing = context.own(values.publish(MISSING));
        card = context.own(values.publish(CARD));
        var lines = context.service(GuideLines.class);
        farm = context.own(lines.join(context.featureId(), GuideLines.Rank.CHOSEN, this::refresh));
        spare = context.own(lines.join(context.featureId(), GuideLines.Rank.SPARE, this::refresh));
        saved = settings.get(LEARNED);
        book.load(saved);
        context.own((Subscription) this::save);
        context.own(settings.onChange(LEARNED, text -> {
            if (text.equals(saved)) return;
            saved = text;
            book.load(text);
            resetVisit();
        }));
        for (Setting<?> option : List.of(MARKERS, MARK, SHOW, MAX, RANGE, RECENT_SECONDS, HUD, LEARN)) {
            context.own(settings.onChange(option, ignored -> refresh()));
        }
        context.own(settings.onChange(GEM, ignored -> {
            want();
            refresh();
        }));
        want();
        context.own(values.observe(SkyblockValues.SERVER, ignored -> resetVisit()));
        context.own(values.observe(SkyblockValues.AREA, ignored -> location()));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> location()));
        context.own(waypoints.onChange(this::refresh));
        CommissionBoard.watch(context, widget -> {
            var gems = new LinkedHashSet<Gem.Type>();
            for (var job : CommissionTargets.open(widget.map(TabWidget::lines).orElse(List.of()))) {
                String name = CommissionPlaces.gem(job.commission()).orElse("");
                for (Gem.Type gem : Gem.Type.values()) if (gem.label().equals(name)) gems.add(gem);
            }
            // Progress alone changes nothing here, and the veins are looked at twice a second anyway.
            if (List.copyOf(gems).equals(List.copyOf(asked))) return;
            asked.clear();
            asked.addAll(gems);
            want();
            refresh();
        });
        context.on(BlockMined.class, event -> {
            if (area != null) player.feet().ifPresent(p -> observe(event.block(), event.position(), p, true));
        });
        context.scheduler().every(4, this::sample);
        context.scheduler().every(10, () -> {
            if (area != null) {
                refresh();
                // Looked at after the plan: what is found out counts from the next one on.
                if (first != null) VeinStock.READING.running(values).ifPresent(s -> s.check(first.gem().label(), first.anchor()));
            }
            if (book.changed() && clock.millis() >= nextSave) save();
        });
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).hiddenByDefault().name("hud." + ID)
                .show(Show.WHEN_ACTIVE).activity(NEXT, KNOWN).rows(2)
                .happening(r -> !r.get(WANTED).orElse("").isEmpty())
                .placement(Placement.screen(Anchor.TOP_LEFT, 4, 214))
                .content(r -> r.get(CARD).map(VeinCard::render).orElse(Element.EMPTY))
                .preview(CARD, VeinCard.PREVIEW).build()));
        location();
    }

    private void want() {
        String name = settings.get(GEM);
        chosen = null;
        goal = null;
        for (Gem.Type gem : Gem.Type.values()) if (gem.id().equals(name)) chosen = gem;
        wanted.clear();
        if (chosen != null) wanted.add(chosen);
        wanted.addAll(asked);
    }

    private void location() {
        String name = values.get(SkyblockValues.AREA).orElse("");
        area = MiningTab.DWARVEN_MINES.equals(values.get(SkyblockValues.ISLAND).orElse(""))
                && MiningPatterns.GLACITE.compiled().matcher(name).matches() ? name : null;
        last = null;
        refresh();
    }

    private void resetVisit() {
        mining.clear();
        visits.clear();
        goal = null;
        arrived.clear();
        last = null;
        refresh();
    }

    private void save() {
        if (!book.changed()) return;
        saved = book.save();
        nextSave = clock.millis() + 10_000;
        settings.set(LEARNED, saved);
    }

    private void sample() {
        if (area == null || !settings.get(LEARN) || !player.targetAvailable()) return;
        Vec3 feet = player.feet().orElse(null);
        if (feet == null) return;
        TargetBlock target = player.target().orElse(null);
        if (Objects.equals(last, target)) return;
        last = target;
        if (target != null) observe(target.block(), target.position(), feet, false);
    }

    private void observe(String id, Vec3 block, Vec3 feet, boolean broken) {
        Gem.Type gem = BlockTable.lookup(id, MiningTab.DWARVEN_MINES, area).flatMap(BlockTable.Row::gem).orElse(null);
        if (gem == null) return;
        if (!settings.get(LEARN)) {
            for (GemVein v : book.known()) {
                if (v.gem() == gem && block.x() >= v.minX() && block.x() <= v.maxX()
                        && block.y() >= v.minY() && block.y() <= v.maxY()
                        && block.z() >= v.minZ() && block.z() <= v.maxZ()) {
                    recordBreak(v.anchor());
                    return;
                }
            }
            int x = (int) block.x(), y = (int) block.y(), z = (int) block.z();
            GemVein place = TunnelSpots.nearest(new GemVein(gem, x, y, z, x, y, z, block, 1));
            if (place != null) recordBreak(place.anchor());
            return;
        }
        var result = book.see(gem, block, feet.add(0, 1.62, 0), broken);
        if (result == null) return;
        Vec3 anchor = result.vein().anchor();
        for (Vec3 old : result.merged()) {
            if (old.equals(anchor)) continue;
            if (arrived.remove(old)) arrived.add(anchor);
            Mining prior = mining.remove(old);
            if (prior != null) mining.merge(anchor, prior, Mining::combine);
        }
        if (broken) recordBreak(anchor);
        if (result.learned()) {
            triggers.fire(Id.of("mining.tunnel_gem_learned"), Map.of("gem", gem.label(),
                    "x", Math.round(anchor.x()), "y", Math.round(anchor.y()), "z", Math.round(anchor.z()),
                    "known", (long) book.known().size()));
        }
    }

    private static final class Mining {
        int breaks;
        long lastBreak;
        boolean left;

        Mining combine(Mining other) {
            breaks += other.breaks;
            if (other.lastBreak > lastBreak) {
                lastBreak = other.lastBreak;
                left = other.left;
            }
            return this;
        }
    }

    private void recordBreak(Vec3 anchor) {
        Mining state = mining.computeIfAbsent(anchor, ignored -> new Mining());
        if (state.left) state.breaks = 0;
        state.breaks++;
        state.lastBreak = clock.millis();
        state.left = false;
    }

    private Map<Vec3, Long> ages(Vec3 feet) {
        Map<Vec3, Long> ages = new HashMap<>();
        long now = clock.millis();
        mining.forEach((anchor, state) -> {
            if (anchor.distanceTo(feet) > 8) state.left = true;
            long age = (now - state.lastBreak) / 1000;
            if (state.left && state.breaks >= 5 && age < settings.get(RECENT_SECONDS)) ages.put(anchor, age);
        });
        return ages;
    }

    /** What comes last, with the seconds since the player was there: mined veins, and places that had none. */
    private Map<Vec3, Long> done(Map<Vec3, Long> ages, List<GemVein> places, Vec3 feet) {
        long now = clock.millis();
        // Passing a place on the way to somewhere else is no visit.
        boolean passing = farm.waits();
        Map<Vec3, Long> done = new HashMap<>(ages);
        for (GemVein place : places) {
            Vec3 at = place.anchor();
            if (!passing && at.distanceTo(feet) <= 6) visits.put(at, now);
            Long last = visits.get(at);
            Mining mined = mining.get(at);
            // A place where the player mined a whole vein comes back like any other vein.
            if (last != null && at.distanceTo(feet) > 8 && (mined == null || mined.breaks < 5)) {
                done.put(at, (now - last) / 1000);
            }
        }
        return done;
    }

    /** A vein that is nearly mined out, or that somebody else emptied, comes last at once, not only after walking away. */
    private void out(VeinStock stock, List<GemVein> veins, Map<Vec3, Long> done) {
        long now = clock.millis();
        for (GemVein v : veins) {
            String gem = v.gem().label();
            stock.backAt(gem, v.anchor()).ifPresent(back -> {
                if (back > now) done.put(v.anchor(), (now - back + VeinStock.regrowth(gem)) / 1000);
            });
        }
    }

    /** The vein of the chosen gem that is the shortest walk first, where ways are known. */
    private List<GemVein> nearestOnFoot(List<GemVein> ranked, Map<Vec3, Long> done, Vec3 feet) {
        if (chosen == null || !settings.get(MARKERS)) return ranked;
        // Those of the chosen gem come first, and of them those that are not done.
        int open = 0;
        while (open < ranked.size() && ranked.get(open).gem() == chosen && !done.containsKey(ranked.get(open).anchor())) open++;
        // While another guide leads nobody asks for ways, and the last answer stays.
        var one = farm.waits() ? ranked.subList(0, open).stream().filter(v -> v.anchor().equals(onFoot)).toList()
                : walk.of("", ranked.subList(0, open), GemVein::anchor, feet, goal);
        onFoot = one.size() == 1 ? one.getFirst().anchor() : null;
        if (onFoot == null || one.getFirst() == ranked.getFirst()) return ranked;
        var sorted = new ArrayList<>(ranked);
        sorted.remove(one.getFirst());
        sorted.addFirst(one.getFirst());
        return sorted;
    }

    /**
     * Keeps the way to one vein of the chosen gem. Without this the vein mined last would become the nearest again
     * once {@link #RECENT_SECONDS} are over, and turn the player round halfway to the next.
     */
    private List<GemVein> hold(List<GemVein> straight, Map<Vec3, Long> done, Vec3 feet) {
        var ranked = nearestOnFoot(straight, done, feet);

        int first = 0;
        while (first < ranked.size() && ranked.get(first).gem() != chosen) first++;
        if (first == ranked.size()) {
            goal = null;
            return ranked;
        }
        Vec3 best = ranked.get(first).anchor();
        if (goal != null && !goal.equals(best) && !done.containsKey(goal) && goal.distanceTo(feet) > 6
                && mining.containsKey(best)) {
            for (int i = first + 1; i < ranked.size(); i++) {
                if (!ranked.get(i).anchor().equals(goal)) continue;
                var kept = new ArrayList<>(ranked);
                kept.add(first, kept.remove(i));
                return kept;
            }
        }
        goal = best;
        return ranked;
    }

    private void refresh() {
        Vec3 feet = area == null ? null : player.feet().orElse(null);
        if (feet == null) {
            known.clear();
            commissions.clear();
            missing.clear();
            updateNext(null, null);
            publish(null);
            display(List.of());
            lead(null, List.of(), Map.of(), null);
            return;
        }
        boolean onlyWanted = settings.get(SHOW).equals("commission");
        var own = book.known();
        var places = TunnelSpots.unseen(own).stream().filter(v -> !onlyWanted || wanted.contains(v.gem())).toList();
        var veins = new ArrayList<>(own);
        veins.addAll(places);
        var ages = ages(feet);
        var done = done(ages, places, feet);
        var stock = VeinStock.READING.running(values).filter(s -> !s.allGood()).orElse(null);
        if (stock != null) out(stock, veins, done);
        var ranked = hold(
                VeinPicks.pick(veins, feet, chosen, wanted, done, Double.MAX_VALUE, Integer.MAX_VALUE), done, feet);
        var gaps = wanted.stream().filter(g -> ranked.stream().noneMatch(v -> v.gem() == g)).toList();
        known.set((long) own.size());
        commissions.set(names(wanted));
        missing.set(names(gaps));
        long range = settings.get(RANGE);
        var picks = ranked.stream().filter(v -> !onlyWanted || wanted.contains(v.gem()))
                // The next vein of the chosen gem counts from anywhere: it may lie across the Tunnels.
                .filter(v -> v.distance(feet) <= range || v.gem() == chosen && v.anchor().equals(goal))
                .limit(settings.get(MAX)).toList();
        updateNext(picks.isEmpty() ? null : picks.getFirst(), feet);
        // A gem to farm is the player's own choice. Without one, veins wait for the first ore or commission.
        if (chosen == null && !doing.begun(Activity.COMMISSIONS) && !doing.begun(Activity.MINING)) {
            draw(List.of());
            lead(null, List.of(), Map.of(), feet);
        } else {
            // No mark on a vein that has nothing left, unless there is no other to go to.
            draw(stock == null ? picks : picks.stream()
                    .filter(v -> v == picks.getFirst() || !stock.out(v.gem().label(), v.anchor())).toList());
            lead(picks.isEmpty() ? null : picks.getFirst(), ranked, done, feet);
        }
        publish(settings.get(HUD) && (!own.isEmpty() || !wanted.isEmpty())
                ? VeinCard.make(ranked, wanted, gaps, ages, feet, player.look(), own.size()) : null);
    }

    private static String names(Collection<Gem.Type> gems) {
        return gems.stream().map(Gem.Type::label).collect(Collectors.joining(", "));
    }

    private void updateNext(GemVein first, Vec3 feet) {
        this.first = first;
        if (feet != null) arrived.removeIf(p -> p.distanceTo(feet) > 12);
        if (first == null) {
            next.clear();
            distance.clear();
            return;
        }
        next.set(first.gem().label());
        distance.set(Math.round(first.distance(feet)));
        if (first.distance(feet) <= 6 && arrived.add(first.anchor())) {
            triggers.fire(Id.of("mining.tunnel_gem_arrived"), Map.of("gem", first.gem().label(),
                    "wanted", wanted.contains(first.gem())));
        }
    }

    private void publish(VeinCard current) {
        if (Objects.equals(previous, current)) return;
        previous = current;
        if (current == null) card.clear();
        else card.set(current);
    }

    private void draw(List<GemVein> picks) {
        if (!settings.get(MARKERS)) {
            display(List.of());
            return;
        }
        List<Shape> marks = new ArrayList<>();
        boolean walls = MarkStyle.throughWalls(settings.get(MARK));
        var points = waypoints.on(MiningTab.DWARVEN_MINES);
        for (GemVein v : picks) {
            if (points.stream().anyMatch(w -> v.distance(w.center()) <= 8)) continue;
            int color = rgb(v.gem()) | (wanted.contains(v.gem()) ? 0xff000000 : 0x88000000);
            if (v.place()) {
                // Where to go, not what is there: a faint disc to stand on instead of a vein's outline.
                color = WalkedPaths.Route.faint(color);
                marks.add(new Shape.Round(v.anchor().add(0, .05, 0), 1.5, color, false));
                marks.add(new Shape.Label(v.anchor().add(0, 1.6, 0), v.gem().label() + " spot",
                        rgb(v.gem()) | 0xaa000000, walls, true));
                continue;
            }
            marks.add(new Shape.Outline(v.box().grow(.05), color, false, walls));
            marks.add(new Shape.Label(v.anchor().add(0, .6, 0), v.gem().label(), color, walls, true));
        }
        display(marks);
    }

    /** One line: to the chosen gem, or else to a commission gem while the commission route leads nowhere. */
    private void lead(GemVein first, List<GemVein> ranked, Map<Vec3, Long> done, Vec3 feet) {
        GemVein to = first != null && first.gem() == chosen && settings.get(MARKERS) ? first : null;
        var next = WalkedPaths.Route.NONE;
        // The commission route takes the line within this call, before a commission gem can.
        if (to == null) farm.rest();
        else if (!farm.waits()) {
            // At the vein, or where the known ground ends beside it, there is no way left to draw.
            boolean there = farm.leads() && to.distance(feet) <= 12;
            if (to.distance(feet) > 6) next = chosenTrail.to(feet, to.anchor());
            if (next.isEmpty() && to.place() && !there) {
                to = ranked.stream().filter(v -> !v.place() && v.gem() == chosen && !done.containsKey(v.anchor())
                        && v.distance(feet) > 6).findFirst().orElse(null);
                if (to != null) next = chosenOwnTrail.to(feet, to.anchor());
            }
            farm.lead(!next.isEmpty() || there);
        }
        if (feet == null || farm.leads() || values.get(CommissionRoute.LEADS).orElse(false)) spare.rest();
        else if (!spare.waits()) {
            long range = settings.get(RANGE);
            var near = ranked.stream().filter(v -> asked.contains(v.gem()) && v.distance(feet) <= range).toList();
            to = near.isEmpty() ? null : near.getFirst();
            next = way(trail, to, feet);
            // A bundled place without a known way does not count: the nearest vein the player saw is better.
            if (next.isEmpty() && to != null && to.place() && to.distance(feet) > 6
                    && trail.to(feet, to.anchor()).isEmpty()) {
                to = near.stream().filter(v -> !v.place()).findFirst().orElse(null);
                next = way(ownTrail, to, feet);
            }
            if (to == null) spare.rest();
            else spare.lead(!next.isEmpty());
        }
        boolean walls = MarkStyle.throughWalls(settings.get(MARK));
        if (next != way || walls != wayWalls) {
            way = next;
            wayWalls = walls;
            path.set(next.isEmpty() ? List.of() : next.lines(rgb(to.gem()) | 0xff000000, walls));
        }
    }

    private WalkedPaths.Route way(WalkedPaths.Trail trail, GemVein to, Vec3 feet) {
        boolean wants = to != null && settings.get(MARKERS) && to.distance(feet) > 6
                && waypoints.on(MiningTab.DWARVEN_MINES).stream().noneMatch(w -> to.distance(w.center()) <= 8);
        return wants ? trail.to(feet, to.anchor()) : WalkedPaths.Route.NONE;
    }

    private void display(List<Shape> marks) {
        if (drawn.equals(marks)) return;
        drawn = List.copyOf(marks);
        shapes.set(drawn);
    }

    static int rgb(Gem.Type gem) {
        return switch (gem) {
            case ONYX -> 0xd5c7ed;
            case PERIDOT -> 0x99f26a;
            case AQUAMARINE -> 0x52dbff;
            case CITRINE -> 0xffbd61;
            case JADE -> 0x49ecad;
            case RUBY -> 0xff6079;
            case SAPPHIRE -> 0x739dff;
            case AMBER -> 0xff9047;
            case TOPAZ -> 0xffea51;
            case AMETHYST -> 0xca82ff;
            case JASPER -> 0xff84da;
            case OPAL -> 0xf1fdff;
        };
    }
}

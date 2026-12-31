package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.time.InstantSource;
import java.util.*;

/**
 * When cut trees are back, and which one is next. Logs come from the block changes the server sends, and whether a tree
 * stands is only looked at along a clear line from the player's eyes. Nothing shows until the player has cut down a tree,
 * and it ends soon after they stop.
 */
@RegisterFeature(id = "foraging.tree_regrow", islands = {"galatea", "foraging_2", "torrhus_canyon", "foraging_3"})
public final class TreeRegrow implements Feature {
    private static final String PREFIX = "foraging.tree_regrow.";
    public static final Setting<Boolean> READY = Setting.toggle(PREFIX + "ready", true);
    public static final Setting<Boolean> LINE = Setting.toggle(PREFIX + "line", true);
    public static final Setting<Boolean> WARN = Setting.toggle(PREFIX + "warn", true);

    /** Seconds until the first cut tree near the player is back. */
    public static final ValueKey<Long> LEFT = ValueKey.of("foraging.tree_regrow_left", Long.class);
    public static final ValueKey<Long> GROWING = ValueKey.of("foraging.trees_growing", Long.class);
    public static final ValueKey<Double> DISTANCE = ValueKey.of("foraging.tree_next_distance", Double.class);

    private static final Set<String> BLOCKS;
    static {
        var blocks = new HashSet<>(Set.of("minecraft:mangrove_roots", "minecraft:muddy_mangrove_roots"));
        for (String log : AxeTrees.LOGS) {
            if (AxeTrees.kind("galatea", log).isPresent() || AxeTrees.kind("torrhus_canyon", log).isPresent()) blocks.add(log);
        }
        BLOCKS = Set.copyOf(blocks);
    }

    /** Leads and marks for this long after the last log, or longer while an axe is in hand. */
    private static final long AFTER_MS = 2 * 60_000, WAITING_MS = 10 * 60_000;
    /** Marks this far, looks for the next one further. */
    private static final double SIGHT = 48, REACH = 96, AT = 6;
    private static final int LOOKS = 6, MARKS = 10, ROUND = 40;
    private static final long GATHER_MS = 10_000;
    /** A tree that is back so soon is worth going to now. */
    private static final long SOON_MS = 5000;
    private static final long WARN_MS = 4000;
    /** While nobody knows when the first log comes, it may come from now on: time enough to step out of the trunk. */
    private static final long STEP_OUT_MS = 5000;
    /** Seen gone this long after its time: no longer worth a way or a word, but its real time can still be learned. */
    private static final long LATE_MS = 20_000;
    private static final long GIVEN_UP_MS = 15 * 60_000;
    /** Logs that came back this long ago without the rest: the rest came out of sight. */
    private static final long STALLED_MS = 15_000;
    private static final int GREEN = 0xFF55FF55, QUIET = 0x9055FF55, GREY = 0xFFAAAAAA, PATH = 0xFF8FD694;
    /** Trees that no list has, in the order the player first cut them down. */
    private static final Kept<List<ForestTree>> FOUND = new Kept<>(ArrayList::new);
    private static final int FOUND_MOST = 64;

    private Values values;
    private Settings settings;
    private Mobs mobs;
    private PlayerPosition player;
    private VisibleBlocks sight;
    private SkyblockState state;
    private Alerts alerts;
    private Doing doing;
    private InstantSource clock;
    private Tracker tracker;
    private ValuePublisher<Long> left, growing;
    private ValuePublisher<Double> distance;
    private WorldShapes.Handle marks, path;
    private GuideLines.Line ground;
    private RoundLead<ForestTree> lead;
    private Subscription blocks;
    private final RegrowTimes times = new RegrowTimes();
    private ForestTrees trees;
    private String island = "";
    /** The kind the player cuts, once they cut one down. */
    private String kind = "";
    private boolean begun, shown;
    private long lastOwn = -1;
    private int turn, from;
    private Set<ForestTree> covered = Set.of();
    private long gathered;
    private List<Shape> drawn = List.of();
    private WalkedPaths.Route way = WalkedPaths.Route.NONE;

    @Override
    public void activate(FeatureContext context) {
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        mobs = context.service(Mobs.class);
        player = context.service(PlayerPosition.class);
        sight = context.service(VisibleBlocks.class);
        state = context.service(SkyblockState.class);
        alerts = context.service(Alerts.class);
        doing = context.service(Doing.class);
        clock = context.service(InstantSource.class);
        tracker = context.service(Trackers.class).tracker(Id.of("foraging_tree_regrow"));
        FOUND.open(context);
        left = context.own(values.publish(LEFT));
        growing = context.own(values.publish(GROWING));
        distance = context.own(values.publish(DISTANCE));
        marks = context.own(context.service(WorldShapes.class).add(List.of()));
        marks.category(MarkerLook.HELPERS);
        marks.meaning(0x55FF55, Tone.SUCCESS);
        path = context.own(context.service(WorldShapes.class).add(List.of()));
        path.category(MarkerLook.ROUTE);
        lead = new RoundLead<>(context.service(WalkedPaths.class), tree -> tree.stand, tree -> tree.stand, AT);
        ground = context.own(context.service(GuideLines.class).join(context.featureId(), GuideLines.Rank.STARTED, this::update));
        context.own(mobs.need());
        context.own(mobs.watchTexts());
        var changes = context.service(BlockChanges.class);
        if (changes.available()) blocks = context.own(changes.watch(BLOCKS));
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> times.decode(tracker.label("times").orElse(""))));
        times.decode(tracker.label("times").orElse(""));
        context.on(GameContextChanged.class, e -> reset());
        context.on(ServerChanged.class, e -> reset());
        context.on(BlockChanged.class, this::changed);
        context.on(BlockMined.class, mined -> {
            String wood = wood(mined.block());
            if (wood != null) cut(wood, mined.position(), true);
        });
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), TreeProgress.HELPED, m -> helped(m.group("type"))));
        context.own(chat.on(context.featureId(), TreeProgress.TIMBER, m -> helped(m.group("type"))));
        context.on(MobsUpdated.class, e -> read());
        for (var setting : List.of(READY, LINE)) context.own(settings.onChange(setting, on -> update()));
        context.scheduler().every(10, this::update);
        context.own(doing.onChange(this::update));
        reset();
    }

    /** Another server, where every tree is in a state of its own. */
    private void reset() {
        rest();
        island = Islands.id(values.get(SkyblockValues.ISLAND).orElse(""));
        trees = null;
        begun = false;
        kind = "";
        lastOwn = -1;
        trees();
    }

    private ForestTrees trees() {
        var progress = state.compiled(TreePatterns.PROGRESS);
        var order = state.compiled(TreePatterns.PROTECTED);
        if (trees != null && trees.uses(progress, order)) return trees;
        trees = new ForestTrees(progress, order);
        if (island.equals("galatea")) for (var place : TreePlaces.GALATEA) trees.add(place.tree());
        for (var tree : FOUND.of(values)) if (here(tree.kind)) trees.add(tree.elsewhere());
        return trees;
    }

    private boolean here(String kind) { return island.equals(kind.equals("helix") ? "torrhus_canyon" : "galatea"); }

    private String wood(String block) {
        if (!BLOCKS.contains(block)) return null;
        if (block.endsWith("_roots")) return here("mangrove") ? "mangrove" : null;
        return AxeTrees.kind(island, block).orElse(null);
    }

    private void changed(BlockChanged change) {
        String from = wood(change.from()), to = wood(change.to());
        if (Objects.equals(from, to)) return;
        if (from != null) cut(from, change.position(), false);
        if (to != null) trees.grew(to, change.position(), clock.millis());
    }

    private void cut(String wood, Vec3 log, boolean own) {
        long now = clock.millis();
        trees.cut(wood, log, now, own);
        if (own) mine(wood, now);
    }

    private void helped(String type) {
        long now = clock.millis();
        String wood = type.strip().toLowerCase(Locale.ROOT);
        var feet = feet();
        if (feet == null || trees.helped(wood, feet, now) == null) return;
        mine(wood, now);
        begun = true;
    }

    private void mine(String wood, long now) {
        kind = wood;
        lastOwn = now;
    }

    private Vec3 feet() { return player.feet().or(mobs::player).orElse(null); }

    private void read() {
        Vec3 feet = feet();
        if (feet == null) return;
        long now = clock.millis();
        var tags = mobs.nameTags();
        if (!mobs.texts().isEmpty()) {
            tags = new ArrayList<>(tags);
            tags.addAll(mobs.texts());
        }
        trees().read(tags, feet, now, tree -> look(feet, tree.trunk != null ? tree.trunk : tree.place.add(0, 2, 0)) != Sight.HIDDEN);
        settle(feet, now);
    }

    private void settle(Vec3 feet, long now) {
        for (var tree : trees.all()) {
            if (!tree.fallen() || tree.judged || now - tree.fell < 1500) continue;
            tree.judged = true;
            if (tree.own) {
                begun = true;
                if (tree.size == ForestTree.Size.ANY && tree.place.distanceTo(feet) <= 2 * AT) tree.stand = feet;
                remember(tree);
            } else if (!sees(feet, tree, false)) {
                // Somebody else's, out of sight: the player cannot know.
                tree.forget(false);
            }
        }
        trees.settle(now, grown -> {
            boolean seen = sees(feet, grown.tree(), true);
            if (seen && grown.complete() && times.learn(grown.tree(), grown.first(), grown.full())
                    && values.get(SkyblockValues.PROFILE_ID).filter(id -> !id.isEmpty()).isPresent()) {
                tracker.setLabel("times", times.encode());
            }
            return seen;
        });
    }

    private void remember(ForestTree tree) {
        if (tree.size != ForestTree.Size.ANY) return;
        var found = FOUND.of(values);
        for (var known : found) {
            if (!known.kind.equals(tree.kind) || known.place.distanceTo(tree.place) > AT) continue;
            known.guarded |= tree.guarded;
            return;
        }
        found.add(tree.elsewhere());
        if (found.size() > FOUND_MOST) found.removeFirst();
    }

    /** Whether the player has a clear line to a place where a log of this tree was, or to a log that is back. */
    private boolean sees(Vec3 feet, ForestTree tree, boolean log) {
        var cells = List.copyOf(log ? tree.back : tree.gone);
        int step = Math.max(1, cells.size() / 5);
        for (int i = 0; i < cells.size(); i += step) {
            var look = look(feet, cells.get(i));
            if (look == (log ? Sight.LOG : Sight.OPEN)) return true;
        }
        return false;
    }

    private enum Sight { LOG, OPEN, HIDDEN }

    /** What the player sees where a log belongs: a block there, nothing, or something in front of it. */
    private Sight look(Vec3 feet, Vec3 cell) {
        if (!sight.available() || !sight.shown(cell)) return Sight.HIDDEN;
        var hit = sight.pathHit(List.of(feet.add(0, 1.62, 0), cell.add(.5, .5, .5)));
        return hit.map(at -> at.block().equals(cell) ? Sight.LOG : Sight.HIDDEN).orElse(Sight.OPEN);
    }

    private long remaining(ForestTree tree, long now) {
        var time = times.of(tree);
        return time == null ? -1 : Math.max(0, tree.fell + time.full() - now);
    }

    private static boolean late(ForestTree tree, long now) { return tree.overdue >= 0 && now - tree.overdue > LATE_MS; }

    private boolean awake(long now) {
        if (doing.picked().filter(Activity.TREES::equals).isPresent()) return !kind.isEmpty();
        if (!begun || lastOwn < 0) return false;
        long since = now - lastOwn;
        return since <= AFTER_MS || since <= WAITING_MS && values.get(SkyblockValues.HELD_ITEM).filter(item -> "AXE".equals(item.type())
                || AxeTrees.AXES.contains(item.id()) || AxeTrees.CHOPPERS.contains(item.id())).isPresent();
    }

    private void rest() {
        if (lead != null) lead.rest();
        if (ground != null) ground.rest();
        covered = Set.of();
        gathered = 0;
        if (!shown) return;
        shown = false;
        draw(List.of());
        follow(WalkedPaths.Route.NONE);
        left.clear();
        growing.clear();
        distance.clear();
    }

    private void update() {
        long now = clock.millis();
        Vec3 feet = feet();
        // Picked before the first cut: the nearest tree says which kind.
        if (feet != null && kind.isEmpty() && doing.picked().filter(Activity.TREES::equals).isPresent()) {
            trees().all().stream().filter(tree -> tree.known).min(Comparator.comparingDouble(tree -> tree.place.distanceTo(feet)))
                    .ifPresent(tree -> kind = tree.kind);
        }
        if (feet == null || blocks == null || !awake(now)) {
            rest();
            return;
        }
        shown = true;
        var near = trees.all().stream().filter(tree -> tree.known && tree.kind.equals(kind) && tree.place.distanceTo(feet) <= REACH)
                .sorted(Comparator.comparingDouble(tree -> tree.place.distanceTo(feet))).limit(ROUND).toList();
        look(near, feet, now);
        var next = next(near, feet, now);
        if (settings.get(WARN)) warn(near, feet, now);
        marks(near, next, feet, now);
    }

    /** A few trees at a time, in turns, so that the far ones are looked at as well. */
    private void look(List<ForestTree> near, Vec3 feet, long now) {
        turn++;
        int count = 0, looks = 0;
        while (count < near.size() && near.get(count).place.distanceTo(feet) <= SIGHT) count++;
        for (int i = 0; i < count && looks < LOOKS; i++) {
            if (check(near.get((from + i) % count), feet, now) && ++looks == LOOKS) from = (from + i + 1) % count;
        }
    }

    /** Looks at a tree if that can tell anything. A tree that is being cut or has time left needs no look. */
    private boolean check(ForestTree tree, Vec3 feet, long now) {
        if (tree.cutting(now)) return false;
        if (tree.fallen()) {
            if (remaining(tree, now) > 0 || tree.gone.isEmpty()) return false;
            var cells = tree.gone.iterator();
            for (int i = turn % tree.gone.size(); i > 0; i--) cells.next();
            var look = look(feet, cells.next());
            if (look == Sight.LOG && (tree.lastBack < 0 || now - tree.lastBack > STALLED_MS)) tree.forget(true);
            else if (look == Sight.OPEN) {
                if (tree.overdue < 0) tree.overdue = now;
                else if (now - tree.fell > GIVEN_UP_MS) {
                    tree.lose();
                }
            }
            return true;
        }
        Vec3 log = tree.trunk != null ? tree.trunk : tree.place.add(0, 1 + turn % 4, 0);
        switch (look(feet, log)) {
            case LOG -> {
                tree.trunk = log;
                tree.standing = true;
                tree.missing = false;
            }
            case OPEN -> {
                // The listed place may be off by a block, so an open view only counts where a log was seen before.
                if (tree.trunk != null) {
                    tree.standing = false;
                    tree.missing = true;
                }
            }
            case HIDDEN -> { }
        }
        return true;
    }

    /** The tree to go to, or null. The line follows it where a way is known. */
    private ForestTree next(List<ForestTree> near, Vec3 feet, long now) {
        var open = new ArrayList<ForestTree>();
        ForestTree first = null;
        long least = Long.MAX_VALUE;
        for (var tree : near) {
            if (tree.guarded || tree.missing || late(tree, now)) continue;
            long remaining = tree.fallen() ? remaining(tree, now) : 0;
            if (remaining < 0) continue;
            if (remaining <= SOON_MS) open.add(tree);
            else if (remaining < least) {
                least = remaining;
                first = tree;
            }
        }
        // All are down: the one that is back first.
        if (open.isEmpty() && first != null) open.add(first);
        if (!settings.get(LINE) || open.isEmpty()) {
            lead.rest();
            ground.rest();
            follow(WalkedPaths.Route.NONE);
            return open.isEmpty() ? null : open.getFirst();
        }
        // The nearest ones change with every step, so what the round covers is looked at now and then only.
        if (now - gathered >= GATHER_MS || Collections.disjoint(covered, open)) {
            covered = new HashSet<>(open);
            gathered = now;
        }
        var places = open.stream().filter(covered::contains).toList();
        var next = ground.waits() ? lead.pause(feet, places) : lead.next(feet, places);
        var route = next == null ? WalkedPaths.Route.NONE : lead.follow(feet);
        ground.lead(!route.isEmpty() || next != null && ground.leads() && lead.there(feet));
        follow(route);
        return next == null ? open.getFirst() : next;
    }

    private void follow(WalkedPaths.Route route) {
        if (route == way) return;
        way = route;
        path.set(ParkQuests.line(route, PATH));
    }

    /** Only where a log comes back inside the player's own body. */
    private void warn(List<ForestTree> near, Vec3 feet, long now) {
        Vec3 low = new Vec3(Math.floor(feet.x()), Math.floor(feet.y() + .01), Math.floor(feet.z()));
        Vec3 high = low.add(0, 1, 0);
        for (var tree : near) {
            if (!tree.fallen() || tree.warned) continue;
            var time = times.of(tree);
            long from = times.learned(tree) ? time.first() - WARN_MS : STEP_OUT_MS;
            if (now < tree.fell + from || time != null && now > tree.fell + time.full()) continue;
            boolean inside = tree.gone.contains(low) && !tree.back.contains(low) || tree.gone.contains(high) && !tree.back.contains(high);
            if (!inside) continue;
            tree.warned = true;
            alerts.urgent("The tree grows back where you stand", 3);
        }
    }

    private void marks(List<ForestTree> near, ForestTree next, Vec3 feet, long now) {
        var shapes = new ArrayList<Shape>();
        long first = Long.MAX_VALUE, down = 0;
        for (var tree : near) {
            // Nobody should wait for one that costs a fine.
            if (tree.guarded) continue;
            double away = tree.place.distanceTo(feet);
            Vec3 label = tree.place.add(.5, 2.5, .5);
            if (tree.fallen()) {
                long remaining = remaining(tree, now);
                if (remaining < 0 || late(tree, now)) continue;
                if (remaining > 0) {
                    down++;
                    first = Math.min(first, remaining);
                }
                if (away > SIGHT || shapes.size() >= MARKS) continue;
                String text = remaining > 0 ? about(tree) + time(remaining) : tree.overdue >= 0 ? "Soon" : "";
                if (!text.isEmpty()) shapes.add(new Shape.Label(label, text, GREY, false, false));
            } else if (tree == next && away > AT) {
                if (tree.standing) shapes.add(trunk(tree, GREEN));
                shapes.add(new Shape.Label(label, "Next tree", GREEN, false, true));
            } else if (settings.get(READY) && tree.standing && !tree.cutting(now) && away > AT && away <= SIGHT
                    && shapes.size() < MARKS) {
                shapes.add(trunk(tree, QUIET));
            }
        }
        draw(shapes);
        growing.set(down);
        if (first == Long.MAX_VALUE) left.clear();
        else left.set(Math.ceilDiv(first, 1000L));
        if (next == null) distance.clear();
        else distance.set(Math.round(next.place.distanceTo(feet) * 10) / 10.0);
    }

    private String about(ForestTree tree) { return times.sure(tree) ? "" : times.learned(tree) ? "~" : "Back within "; }

    private static Shape trunk(ForestTree tree, int argb) {
        Vec3 foot = tree.place;
        return new Shape.Outline(new Box(foot, foot.add(1, 3, 1)).grow(.01), argb, false, false);
    }

    static String time(long millis) {
        return SkyblockCalendar.countdown(Math.ceilDiv(millis, 1000L));
    }

    private void draw(List<Shape> shapes) {
        if (shapes.equals(drawn)) return;
        drawn = List.copyOf(shapes);
        marks.set(drawn);
    }
}

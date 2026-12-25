package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.command.ClipboardText;
import io.github.maltenn.skyblockultimate.api.command.ModCommands;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.features.mining.NaturalVeins.Spot;
import java.time.InstantSource;
import java.util.*;
import java.util.stream.Collectors;

@RegisterFeature(id = "mining.hollows_veins", islands = {MiningTab.CRYSTAL_HOLLOWS}, enabledByDefault = false)
public final class HollowsVeins implements Feature {
    static final String ID = "mining.hollows_veins";
    public static final Setting<Boolean> SINGLES = Setting.toggle(ID + ".singles", false);
    public static final Setting<Boolean> PLACES = Setting.toggle(ID + ".places", true);
    public static final Setting<Boolean> WALLS = Setting.toggle(ID + ".through_walls", false);
    public static final Setting<Long> RANGE = Setting.wholeNumber(ID + ".range", 48, 8, 128);
    public static final Setting<Long> MAX = Setting.wholeNumber(ID + ".max", 5, 1, 15);
    public static final Setting<String> FILTER = Setting.choice(ID + ".gem", "all", "all", "commission",
            "ruby", "amethyst", "jade", "sapphire", "amber", "topaz", "jasper");

    /** How far a place to look at shows, and how far from a vein of the player's own it stands for the same one. */
    private static final int LOOK = 24, SAME = 8;

    private record Mark(Gem.Type gem, Vec3 center) {}
    private static final class Visit {
        final long start;
        final Set<Mark> gone = new HashSet<>();
        final Set<Vec3> supports = new LinkedHashSet<>();
        Visit(long start) { this.start = start; }
    }
    private static final Set<String> BLOCKS = BlockTable.ROWS.stream()
            .filter(row -> row.gem().filter(NaturalVeins.GEMS::contains).isPresent())
            .map(BlockTable.Row::vanillaId).collect(Collectors.toUnmodifiableSet());
    private static final Map<Values, LinkedHashMap<String, Visit>> VISITS = new WeakHashMap<>();
    private final Set<String> wanted = new HashSet<>();
    private Values values;
    private Settings settings;
    private Party party;
    private InstantSource clock;
    private PlayerPosition player;
    private VisibleBlocks visible;
    private Mobs mobs;
    private ClipboardText clipboard;
    private WorldShapes.Handle shapes;
    private List<Shape> drawn = List.of();
    private Setting<String> saved;
    private NaturalVeins book;
    private HollowsBook places;
    private Visit visit;
    private String server = "";
    private BlockUsed click;
    private Subscription need, watch;
    private Spot checking;
    private int cursor;

    @Override public void activate(FeatureContext c) {
        values = c.service(Values.class);
        settings = c.service(Settings.class);
        party = c.service(Party.class);
        clock = c.service(InstantSource.class);
        player = c.service(PlayerPosition.class);
        visible = c.service(VisibleBlocks.class);
        mobs = c.service(Mobs.class);
        clipboard = c.service(ClipboardText.class);
        shapes = c.own(c.service(WorldShapes.class).add(List.of()));
        places = HollowsBook.of(values, settings, clock.millis());
        c.own((Subscription) () -> { stopWatching(); flush(); });
        c.on(BlockBroken.class, e -> mine(e.block(), e.position(), e.atMillis()));
        c.own(c.service(BlockChanges.class).watch(BLOCKS));
        c.on(BlockChanged.class, this::changed);
        c.on(BlockUsed.class, e -> click = e);
        c.on(ItemUsed.class, this::placement);
        MiningTab.watch(c, "Commissions", widget -> {
            wanted.clear();
            for (var job : CommissionTargets.open(widget.map(TabWidget::lines).orElse(List.of())))
                wanted.add(job.material());
        });
        c.own(c.service(ModCommands.class).add(c.featureId(), "veins", this::command));
        c.scheduler().every(10, this::refresh);
        c.scheduler().every(200, this::flush);
        c.own(values.observe(SkyblockValues.SERVER, ignored -> refresh()));
        refresh();
    }

    private boolean ready() {
        if (!MiningTab.CRYSTAL_HOLLOWS.equals(Islands.id(values.get(SkyblockValues.ISLAND).orElse("")))) return false;
        if (book == null) {
            String name = party.localName().orElse("");
            if (name.isBlank()) return false;
            saved = Setting.text(ID + ".book_" + name.toLowerCase(Locale.ROOT), "");
            book = NaturalVeins.load(settings.get(saved));
        }
        String id = values.get(SkyblockValues.SERVER).orElse("");
        if (!server.equals(id)) {
            stopWatching();
            server = id;
            long now = clock.millis();
            var visits = VISITS.computeIfAbsent(values, ignored -> new LinkedHashMap<>());
            String key = saved.id() + "/" + server;
            visit = visits.computeIfAbsent(key, ignored -> new Visit(now));
            if (now - visit.start > 520 * 60_000L) visits.put(key, visit = new Visit(now));
            if (visits.size() > 8) visits.pollFirstEntry();
            places.arrive(server, now);
        }
        return !server.isBlank();
    }

    private void flush() {
        if (book != null && book.dirty) {
            settings.set(saved, book.save());
            book.dirty = false;
        }
    }

    // UseBlock precedes ItemUsed for the same click. The face and server acceptance are unknown.
    private void placement(ItemUsed use) {
        if (click == null || Math.abs(use.atMillis() - click.atMillis()) > 100
                || !use.item().id().contains("STAINED_GLASS") || !ready()) return;
        visit.supports.add(click.position());
        if (visit.supports.size() > 1024) visit.supports.remove(visit.supports.iterator().next());
    }

    static Gem.Type gem(String block) {
        return BlockTable.lookup(block, MiningTab.CRYSTAL_HOLLOWS, "").flatMap(BlockTable.Row::gem)
                .filter(NaturalVeins.GEMS::contains).orElse(null);
    }

    // Mining islands break blocks on the server (docs/game/mining.md), so the client may never predict
    // a break. The block under our crosshair is ours. Other changes can be another player's.
    private void changed(BlockChanged e) {
        if (gem(e.from()) == null || gem(e.to()) != null
                || player.target().filter(aim -> aim.position().equals(e.position())).isEmpty()) return;
        mine(e.from(), e.position(), e.atMillis());
    }

    private void mine(String block, Vec3 p, long now) {
        Gem.Type type = gem(block);
        if (type == null || !ready()) return;
        var zone = HollowsZone.of(values.get(SkyblockValues.AREA).orElse(""));
        if (zone == null || zone == HollowsZone.NUCLEUS) return;
        for (var entry : places.spots(server).entrySet())
            if (entry.getKey().area && entry.getValue().pos().distanceTo(p) <= 16) return;
        for (Vec3 support : visit.supports) if (support.distanceTo(p) <= 1) return;
        book.learn(type, p, server, now);
    }

    private boolean include(Spot spot) {
        if ((!spot.known() && !settings.get(SINGLES)) || visit.gone.contains(new Mark(spot.gem, spot.center())))
            return false;
        return switch (settings.get(FILTER)) {
            case "all" -> true;
            case "commission" -> wanted.contains("Gemstone") || wanted.contains(spot.gem.label());
            default -> settings.get(FILTER).equals(spot.gem.id());
        };
    }

    private void refresh() {
        Vec3 feet = player.feet().orElse(null);
        boolean look = settings.get(PLACES);
        if (!ready() || feet == null || player.blinded() || book.size() == 0 && !look) {
            stopWatching();
            draw(List.of());
            return;
        }
        if (checking != null && checking.center().distanceTo(feet) <= 12 && visible.available()) {
            for (BlockArea area : mobs.areas()) {
                if (absent(checking, feet, area, visible)) visit.gone.add(new Mark(checking.gem, checking.center()));
            }
        }
        int range = settings.get(RANGE).intValue();
        int most = settings.get(MAX).intValue();
        var own = book.near(feet, range);
        var nearby = own.stream().filter(this::include).limit(most).toList();
        int close = 0;
        List<Shape> marks = new ArrayList<>();
        for (Spot s : nearby) {
            Vec3 center = s.center();
            double distance = feet.distanceTo(center);
            if (distance <= 12) close++;
            int rgb = Crystal.byName(s.gem.label()).map(c -> c.argb).orElse(s.gem == Gem.Type.RUBY ? 0xffff5555 : 0xffff55ff);
            int alpha = (int) (255 - 155 * distance / range);
            String label = s.gem.label() + (s.known() ? "" : " ?");
            marks.add(new Shape.Label(center.add(0, 1, 0), label, alpha << 24 | rgb & 0xffffff, settings.get(WALLS), true));
        }
        List<Spot> checks = new ArrayList<>(nearby.subList(0, close));
        if (look && nearby.size() < most) {
            for (Spot s : places(feet, Math.min(LOOK, range), most - nearby.size(), own)) {
                Vec3 center = s.center();
                double distance = feet.distanceTo(center);
                if (distance <= 12) checks.add(s);
                int alpha = (int) (150 - 100 * distance / LOOK);
                marks.add(new Shape.Outline(new Box(s.min, s.max.add(1, 1, 1)).grow(.05), alpha << 24 | 0xffffff, false, false));
            }
        }
        draw(marks);
        Spot next = checks.isEmpty() || !visible.available() ? null : checks.get(Math.floorMod(cursor++, checks.size()));
        if (next == null) stopWatching();
        else if (next != checking) {
            if (watch != null) watch.close();
            if (need == null) need = mobs.need();
            checking = next;
            int pad = padding(next);
            watch = mobs.watchArea(next.min.add(-pad, -pad, -pad), next.max.add(pad, pad, pad));
        }
    }

    // A place has no gem. In sight without any gem it is hidden for this lobby, like a vein.
    private List<Spot> places(Vec3 feet, int range, int most, List<Spot> own) {
        if (settings.get(FILTER).equals("commission") && wanted.stream().noneMatch(HollowsVeins::gemJob)) return List.of();
        var zone = HollowsZone.of(values.get(SkyblockValues.AREA).orElse(""));
        if (zone == null || zone == HollowsZone.NUCLEUS) return List.of();
        return NaturalPlaces.bundled().near(feet, range, most, p -> {
            Vec3 center = p.add(.5, .5, .5);
            return !visit.gone.contains(new Mark(null, center))
                    && own.stream().noneMatch(s -> s.center().distanceTo(center) <= SAME);
        }).stream().map(p -> {
            // Kept while it is being checked, so that its watched box stays the same one.
            if (checking != null && checking.gem == null && checking.min.equals(p)) return checking;
            Spot s = new Spot(null);
            s.add(p);
            return s;
        }).toList();
    }

    private static boolean gemJob(String material) {
        return material.equals("Gemstone") || NaturalVeins.GEMS.stream().anyMatch(g -> g.label().equals(material));
    }

    // A player may have broken only the outermost block. Include neighbours where the
    // resulting box still fits the 1024-cell limit shared by area watchers.
    private static int padding(Spot s) {
        double volume = (s.max.x() - s.min.x() + 3) * (s.max.y() - s.min.y() + 3) * (s.max.z() - s.min.z() + 3);
        return volume <= 1024 ? 1 : 0;
    }

    // A missing snapshot or an obstructed view is inconclusive. Never expose the contents of the box.
    static boolean absent(Spot s, Vec3 feet, BlockArea area, VisibleBlocks visible) {
        int pad = padding(s);
        int width = 1 + 2 * pad;
        if (!area.min().equals(s.min.add(-pad, -pad, -pad)) || area.sizeX() != s.max.x() - s.min.x() + width
                || area.sizeY() != s.max.y() - s.min.y() + width || area.sizeZ() != s.max.z() - s.min.z() + width) return false;
        Vec3 eye = feet.add(0, 1.5, 0);
        var hit = visible.pathHit(List.of(eye, s.center()));
        if (!visible.available() || hit.isPresent() && !s.blocks.contains(hit.get().block())) return false;
        for (String id : area.ids()) {
            Gem.Type found = gem(id);
            if (found != null && (s.gem == null || found == s.gem)) return false;
        }
        return true;
    }

    private void stopWatching() {
        if (watch != null) watch.close();
        if (need != null) need.close();
        watch = need = null;
        checking = null;
    }

    private void draw(List<Shape> marks) {
        if (!marks.equals(drawn)) shapes.set(drawn = List.copyOf(marks));
    }

    private static final String NONE = "No veins remembered yet. Mine gemstones in the Crystal Hollows to add them";

    private String command(String input) {
        if (!ready()) return "Go to the Crystal Hollows first";
        switch (input) {
            case "", "count":
                if (book.size() == 0) return NONE;
                return book.size() + (book.size() == 1 ? " vein" : " veins") + " remembered, " + book.known()
                        + " mined in more than one lobby";
            case "copy":
                if (book.size() == 0) return NONE;
                return clipboard.write(book.share()) ? "Copied " + book.size() + (book.size() == 1 ? " waypoint" : " waypoints")
                        : "Could not copy. Try again";
            case "forget", "forget nearest":
                Vec3 feet = player.feet().orElse(null);
                if (book.size() == 0) return NONE;
                Spot closest = feet == null ? null : book.near(feet, settings.get(RANGE).intValue()).stream().findFirst().orElse(null);
                if (closest == null) return "No remembered vein near you. Stand next to the one to forget";
                book.remove(closest);
                flush();
                refresh();
                return "Forgot " + closest.waypoint();
            case "clear":
                if (book.size() == 0) return NONE;
                return "This forgets every vein (" + book.size() + "). To go on: /sbu veins clear confirm";
            case "clear confirm":
                book.clear();
                flush();
                refresh();
                return "Forgot every vein";
            default:
                return "Try /sbu veins, /sbu veins share, /sbu veins remove or /sbu veins clear";
        }
    }
}

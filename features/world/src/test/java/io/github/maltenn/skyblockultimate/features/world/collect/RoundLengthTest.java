package io.github.maltenn.skyblockultimate.features.world.collect;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths.Ground;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths.Route;
import io.github.maltenn.skyblockultimate.features.world.GeneratedModule;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Collects every place on the real bundled ways, on foot along the line: with the round, and as before it. */
class RoundLengthTest {
    private static final double PACE = 4, LEAP = 10;
    private ReplayHarness game;
    private WalkedPaths paths;

    /** What a player walked, how often the guide changed its mind, and the places in the order they were reached. */
    private record Walk(double blocks, int changes, List<Vec3> order) {}

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        paths = game.kernel().services().get(WalkedPaths.class);
    }

    private static String resource(String name) throws IOException {
        try (var in = RoundLengthTest.class.getResourceAsStream("/data/world/" + name)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static Vec3 block(String x, String y, String z) {
        return new Vec3(Integer.parseInt(x.strip()) + .5, Integer.parseInt(y.strip()) + .5, Integer.parseInt(z.strip()) + .5);
    }

    private static List<Vec3> souls(String island) throws IOException {
        List<Vec3> all = new ArrayList<>();
        for (var each : JsonParser.parseString(resource("fairy_souls.json")).getAsJsonObject().getAsJsonObject("islands").getAsJsonArray(island)) {
            var at = each.getAsJsonArray();
            all.add(block(at.get(0).getAsString(), at.get(1).getAsString(), at.get(2).getAsString()));
        }
        return all;
    }

    private static List<Vec3> rows(String file, int column) throws IOException {
        List<Vec3> all = new ArrayList<>();
        for (String line : resource(file).lines().toList()) {
            String[] row = line.split(",", -1);
            if (!line.startsWith("#") && row.length > column + 2 && row[column].matches("-?\\d+"))
                all.add(block(row[column], row[column + 1], row[column + 2]));
        }
        return all;
    }

    private void visit(String mode) {
        game.warp("mini1A", mode, "Apple", "00000000-0000-0000-0000-000000000001");
        game.ticks(20);
        assertTrue(paths.here());
    }

    /** The guide without a round: the nearest place in a straight line, as before. */
    private WalkedPaths before() {
        return new WalkedPaths() {
            @Override public Subscription learn(Id owner) { return paths.learn(owner); }
            @Override public Subscription mapped(Id owner) { return paths.mapped(owner); }
            @Override public Trail trail() { return paths.trail(); }
            @Override public boolean here() { return paths.here(); }
            @Override public long known() { return paths.known(); }
            @Override public boolean forget() { return paths.forget(); }
            @Override public Round round() {
                return new Round() {
                    @Override public void over(List<Vec3> places, List<Integer> before) { }
                    @Override public List<Integer> from(Vec3 feet) { return null; }
                };
            }
        };
    }

    private Walk collect(WalkedPaths known, Vec3 from, List<Vec3> places) {
        var lead = new Lead<Vec3>(known, game.kernel().services().get(Settings.class), p -> p, Vec3::distanceTo, false);
        var missing = new ArrayList<>(places);
        var order = new ArrayList<Vec3>();
        Vec3 feet = from, last = null;
        double walked = 0;
        int changes = 0;
        lead.choose(feet, missing, true);
        lead.follow(feet, true);
        for (int step = 0; !missing.isEmpty(); step++) {
            assertTrue(step < 20_000, "no end, left " + missing.size());
            Vec3 target = lead.choose(feet, missing, true);
            if (last != null && !target.equals(last)) changes++;
            last = target;
            Route way = lead.follow(feet, true);
            double pace = PACE;
            var points = new ArrayList<>(way.points());
            var ground = new ArrayList<>(way.ground());
            points.add(target);
            ground.add(Ground.WALKED);
            for (int i = 0; i < points.size() && pace > 0; i++) {
                Vec3 to = points.get(i);
                double away = feet.distanceTo(to);
                if (i > 0 && ground.get(i) == Ground.LEAP) {
                    walked += LEAP;
                    pace = 0;
                    feet = to;
                } else if (away <= pace) {
                    walked += away;
                    pace -= away;
                    feet = to;
                } else {
                    double t = pace / away;
                    feet = feet.add((to.x() - feet.x()) * t, (to.y() - feet.y()) * t, (to.z() - feet.z()) * t);
                    walked += pace;
                    pace = 0;
                }
            }
            if (feet.distanceTo(target) < .1) {
                missing.remove(target);
                order.add(target);
                last = null;
            }
            game.ticks(10);
        }
        return new Walk(walked, changes, order);
    }

    /** Both lengths over the places a way leads to, and that ours is at most this share of the other. */
    private List<Vec3> shorter(String name, Vec3 from, List<Vec3> places, double share) {
        var round = paths.round();
        round.over(places, List.of());
        var known = round.from(from).stream().map(places::get).toList();
        var old = collect(before(), from, known);
        var now = collect(paths, from, known);
        System.out.printf(Locale.ROOT, "%s, %d of %d places have a way: nearest first %.0f blocks, round %.0f%n",
                name, known.size(), places.size(), old.blocks, now.blocks);
        assertTrue(now.blocks <= old.blocks * share, now.blocks + " of " + old.blocks);
        assertEquals(0, now.changes, "never changes its mind on the way");
        assertEquals(new HashSet<>(known), new HashSet<>(now.order));

        // With the others too: none is dropped, and they wait.
        var all = collect(paths, from, places);
        System.out.printf(Locale.ROOT, "  all of them, straight where no way is known: %.0f and %.0f%n",
                collect(before(), from, places).blocks, all.blocks);
        assertEquals(new HashSet<>(places), new HashSet<>(all.order));
        var late = all.order.subList(known.size(), places.size()).stream().filter(known::contains).toList();
        assertTrue(late.size() <= 1, "without a way before the rest: " + late);
        return known;
    }

    @Test
    void hub() throws IOException {
        visit("hub");
        assertEquals(81, shorter("Fairy Souls in the Hub", new Vec3(.5, 77, -1.5), souls("hub"), .93).size());
    }

    @Test
    void den() throws IOException {
        visit("combat_1");
        var relics = rows("spider_relics.csv", 1);
        var known = shorter("Relics in the Spider's Den", new Vec3(-237.5, 50, -239.5), relics, .95);
        int pit = known.indexOf(relics.get(23));
        assertTrue(pit < 0 || pit == known.size() - 1, "no way out of relic 24: " + pit);
    }

    @Test
    void rift() throws IOException {
        visit("rift");
        assertEquals(40, shorter("Enigma Souls in the Rift", new Vec3(-44.5, 122, 69.5), rows("enigma_souls.csv", 2), .85).size());
    }
}

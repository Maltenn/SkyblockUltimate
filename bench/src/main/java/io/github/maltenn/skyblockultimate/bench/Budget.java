package io.github.maltenn.skyblockultimate.bench;

import io.github.maltenn.skyblockultimate.core.CostMeter;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/**
 * The most one feature may cost each time something happens, on average over the recordings.
 *
 * <p>The bytes are the real check: they come out nearly the same on every machine, and wasteful
 * code shows in them. They are about twice what the costliest feature took when the budget was
 * made. The times only catch disasters (a runaway expression, a loop in a loop), because a busy
 * build machine is easily ten times slower; they are the fastest of several rounds ({@link Bench#shares}).
 */
final class Budget {
    record Limit(int micros, int bytes) {
    }

    /** By kind of work, as {@link Bench} names it. Joining and changing island happen on a loading screen. */
    static final Map<String, Limit> LIMITS = Map.ofEntries(
            Map.entry("tick", new Limit(60, 2_000)),
            Map.entry("frame after tick", new Limit(60, 1_000)),
            Map.entry("fact action bar", new Limit(60, 1_000)),
            Map.entry("fact entities", new Limit(700, 30_000)),
            Map.entry("fact chat, busy", new Limit(400, 16_000)),
            Map.entry("fact scoreboard", new Limit(200, 8_000)),
            Map.entry("fact tab list", new Limit(1_000, 35_000)),
            Map.entry("fact menu contents", new Limit(1_500, 200_000)),
            Map.entry("fact menu opened", new Limit(800, 35_000)),
            Map.entry("slots after tick", new Limit(150, 10_000)),
            Map.entry("tooltip", new Limit(150, 12_000)));

    /**
     * For the made-up {@link Scenes}. The bytes are a little above the costliest feature on 2026-12-23 without the
     * compiler's escape analysis, which is the most a slow machine can show; the times are about ten times normal.
     */
    static final Map<String, Limit> SCENES = Map.ofEntries(
            Map.entry("inventory change", new Limit(400, 18_000)),
            Map.entry("player slots", new Limit(150, 10_000)),
            Map.entry("player slots unchanged", new Limit(100, 500)),
            Map.entry("player slots, menu", new Limit(250, 11_000)),
            Map.entry("player slots, menu unchanged", new Limit(100, 500)),
            Map.entry("diana tick", new Limit(150, 2_500)),
            Map.entry("diana frame", new Limit(100, 5_500)),
            Map.entry("diana mobs", new Limit(250, 6_000)),
            Map.entry("diana inventory", new Limit(400, 18_000)),
            Map.entry("diana held item", new Limit(2_500, 52_000)),
            Map.entry("diana chat", new Limit(700, 23_000)),
            Map.entry("diana burrow", new Limit(700, 7_500)),
            Map.entry("diana spade", new Limit(2_500, 40_000)),
            Map.entry("diana prices", new Limit(600, 13_000)),
            Map.entry("rift tick", new Limit(60, 1_200)),
            Map.entry("rift frame", new Limit(100, 4_500)),
            Map.entry("rift mobs", new Limit(200, 6_500)),
            Map.entry("rift inventory", new Limit(400, 18_000)),
            Map.entry("rift time", new Limit(100, 1_000)),
            Map.entry("rift sidebar", new Limit(100, 2_000)),
            Map.entry("rift chat", new Limit(150, 2_500)));

    /**
     * For {@link AreaScenes}, made the same way (#1258). {@code panel} holds for every panel
     * beside the menu together and for each feature alone.
     */
    static final Map<String, Limit> AREAS = Map.ofEntries(
            Map.entry("hunting box", new Limit(4_100, 71_000)),
            Map.entry("hunting box, slots", new Limit(145, 500)),
            Map.entry("hunting box, panel", new Limit(1_700, 24_500)),
            Map.entry("attributes", new Limit(4_500, 40_000)),
            Map.entry("attributes, slots", new Limit(145, 630)),
            Map.entry("attributes, panel", new Limit(1_500, 15_500)),
            Map.entry("confirm fusion", new Limit(600, 11_000)),
            Map.entry("confirm fusion, slots", new Limit(100, 500)),
            Map.entry("confirm fusion, panel", new Limit(300, 9_700)),
            Map.entry("fusion box", new Limit(3_100, 17_000)),
            Map.entry("fusion box, slots", new Limit(225, 500)),
            Map.entry("fusion box, panel", new Limit(1_050, 13_000)),
            Map.entry("forest tree", new Limit(1_350, 20_500)),
            Map.entry("forest tree, slots", new Limit(155, 2_050)),
            Map.entry("forest tree, panel", new Limit(1_850, 24_000)),
            Map.entry("bestiary", new Limit(1_450, 24_000)),
            Map.entry("bestiary, slots", new Limit(850, 2_000)),
            Map.entry("bestiary, panel", new Limit(1_650, 23_500)),
            Map.entry("mountain tree", new Limit(1_000, 19_000)),
            Map.entry("mountain tree, slots", new Limit(185, 5_100)),
            Map.entry("mountain tree, panel", new Limit(2_500, 48_500)),
            Map.entry("croesus", new Limit(590, 18_500)),
            Map.entry("croesus, slots", new Limit(205, 5_100)),
            Map.entry("croesus, panel", new Limit(890, 11_000)),
            Map.entry("party finder", new Limit(890, 20_500)),
            Map.entry("party finder, slots", new Limit(100, 630)),
            Map.entry("party finder, panel", new Limit(1_250, 11_000)),
            Map.entry("kuudra inventory", new Limit(340, 8_500)),
            Map.entry("kuudra tick", new Limit(200, 1_150)),
            Map.entry("kuudra mobs", new Limit(220, 3_300)),
            Map.entry("kuudra purse", new Limit(790, 13_500)),
            Map.entry("kuudra frame", new Limit(125, 3_900)),
            Map.entry("isle purse", new Limit(260, 13_500)),
            Map.entry("isle frame", new Limit(100, 1_400)),
            Map.entry("sludge tick", new Limit(100, 500)),
            Map.entry("sludge mobs", new Limit(440, 7_700)),
            Map.entry("crowd tick", new Limit(100, 500)),
            Map.entry("crowd mobs", new Limit(100, 2_350)),
            Map.entry("dungeon tick", new Limit(100, 600)),
            Map.entry("dungeon sidebar", new Limit(520, 5_200)),
            Map.entry("dungeon mobs", new Limit(240, 10_500)),
            Map.entry("dungeon frame", new Limit(190, 5_100)),
            Map.entry("garden tick", new Limit(100, 500)),
            Map.entry("garden harvest", new Limit(660, 16_000)),
            Map.entry("garden frame", new Limit(100, 1_450)),
            Map.entry("mining tick", new Limit(100, 500)),
            Map.entry("mined block", new Limit(185, 4_200)),
            Map.entry("mining frame", new Limit(100, 1_900)),
            Map.entry("souls tick", new Limit(100, 900)),
            Map.entry("soul found", new Limit(700, 36_000)),
            Map.entry("souls frame", new Limit(100, 10_500)));

    /** For {@link PlayScenes}, made the same way. */
    static final Map<String, Limit> PLAY = Map.ofEntries(
            Map.entry("role tick", new Limit(240, 1_500)),
            Map.entry("role mobs", new Limit(200, 900)),
            Map.entry("role sidebar", new Limit(1_200, 5_000)),
            Map.entry("role frame", new Limit(120, 2_600)),
            Map.entry("own sidebar", new Limit(1_600, 13_000)),
            Map.entry("own chat", new Limit(600, 12_000)),
            Map.entry("own frame", new Limit(100, 650)),
            Map.entry("replace line", new Limit(110, 600)),
            Map.entry("marks unchanged", new Limit(100, 100)),
            Map.entry("marks moved", new Limit(100, 5_000)),
            Map.entry(GuideScenes.MOBS, new Limit(100, 750)),
            Map.entry(GuideScenes.FRAME, new Limit(100, 800)));

    /**
     * One limit for every guide and one for every island by the last word of the work, so that a new guide or island
     * has one as well. Made the same way.
     */
    static final Map<String, Limit> GUIDES = Map.of("still", new Limit(120, 1_000), "walk", new Limit(450, 2_400),
            "off", new Limit(350, 2_350));
    static final Map<String, Limit> ISLANDS = Map.of("tick", new Limit(100, 600), "mobs", new Limit(450, 3_600),
            "frame", new Limit(100, 1_100), "inventory", new Limit(700, 9_500));
    /**
     * For one line of chat, whatever it says. It is heard once a round, so a pause of the machine is all there is to its
     * time: only a disaster counts. The costliest saves a long list for each of several drops.
     */
    static final Limit LINE = new Limit(10_000, 70_000);

    /** Work of one feature that already cost far more than the rest. Make it cheaper and drop its line; add none. */
    record Own(String work, String owner) {
    }

    static final Map<Own, Limit> OWN = Map.of();

    private Budget() {
    }

    /** Every owner over a limit, in words; empty when all is well. */
    static List<String> over(Bench.Shares shares) {
        List<String> out = new ArrayList<>();
        over(LIMITS, shares, out);
        over(SCENES, shares, out);
        over(AREAS, shares, out);
        over(PLAY, shares, out);
        Map<String, Limit> tour = new TreeMap<>();
        shares.counts().keySet().forEach(work -> limit(work).ifPresent(limit -> tour.put(work, limit)));
        over(tour, shares, out);
        return out;
    }

    private static Optional<Limit> limit(String work) {
        String kind = work.substring(work.lastIndexOf(' ') + 1);
        return Optional.ofNullable(work.startsWith(TourScenes.LINE) ? LINE : work.startsWith(TourScenes.AT) ? ISLANDS.get(kind)
                : work.startsWith(GuideScenes.GUIDE) ? GUIDES.get(kind) : null);
    }

    private static void over(Map<String, Limit> limits, Bench.Shares shares, List<String> out) {
        limits.forEach((work, common) -> {
            long count = shares.counts().getOrDefault(work, 0L);
            for (CostMeter.Cost cost : shares.owners().getOrDefault(work, List.of())) {
                if (cost.owner().equals(ReplayHarness.BACKGROUND)) {
                    continue; // not on the client thread in the game
                }
                Limit limit = OWN.getOrDefault(new Own(work, cost.owner().toString()), common);
                double micros = cost.nanos() / 1e3 / count;
                long bytes = cost.bytes() / count;
                if (micros > limit.micros() || bytes > limit.bytes()) {
                    out.add(String.format(Locale.ROOT, "%s, each \"%s\": %.1f us of %d, %,d bytes of %,d",
                            cost.owner(), work, micros, limit.micros(), bytes, limit.bytes()));
                }
            }
        });
    }
}
